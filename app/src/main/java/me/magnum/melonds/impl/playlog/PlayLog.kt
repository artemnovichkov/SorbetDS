package me.magnum.melonds.impl.playlog

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.BatteryManager
import android.os.Debug
import android.os.PowerManager
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.magnum.melonds.MelonEmulator
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Records how a game runs while somebody plays it, to be read with scripts/playlog.py.
 *
 * A folder per session: frames.csv has every frame, stats.csv heat and memory every few seconds,
 * events.jsonl settings and marks. A mark is a place where something looked wrong: pictures of both
 * screens and a savestate. Nothing leaves the device.
 */
@Singleton
class PlayLog @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: SharedPreferences,
) {
    private class Session(val directory: File) {
        var marks = 0
        var settings = ""
        var ticks = 0
    }

    private val mutex = Mutex()
    private var session: Session? = null

    /** Records until cancelled. */
    suspend fun record(gameCode: String, romName: String) = withContext(Dispatchers.IO) {
        try {
            mutex.withLock { start(gameCode, romName) }
            while (true) {
                delay(INTERVAL)
                mutex.withLock { session?.let { tick(it) } }
            }
        } catch (exception: IOException) {
            Log.w(TAG, "Recording stopped", exception)
        } finally {
            withContext(NonCancellable) {
                mutex.withLock { stop() }
            }
        }
    }

    /**
     * Saves the pictures and whatever [saveState] writes. Returns the number of the mark, or null if
     * nothing is being recorded.
     */
    suspend fun mark(top: Bitmap?, bottom: Bitmap?, saveState: suspend (Uri) -> Boolean): Int? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val session = session ?: return@withLock null
            val time = System.nanoTime()
            val number = session.marks + 1
            val directory = File(session.directory, "mark-$number")
            if (!directory.mkdir()) throw IOException("Cannot create $directory")
            session.marks = number

            val hasState = saveState(Uri.fromFile(File(directory, "state.mln")))
            listOf("top" to top, "bottom" to bottom).forEach { (name, picture) ->
                picture?.let {
                    File(directory, "$name.png").outputStream().use { stream -> it.compress(Bitmap.CompressFormat.PNG, 100, stream) }
                }
            }
            event(session, "mark", time) {
                put("number", number)
                put("state", hasState)
            }
            tick(session)
            number
        }
    }

    private fun start(gameCode: String, romName: String) {
        val root = File(context.getExternalFilesDir(null) ?: context.filesDir, "playlog")
        makeRoom(root)
        val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        val directory = File(root, "$gameCode-$timestamp")
        if (!directory.mkdirs()) throw IOException("Cannot create $directory")

        val session = Session(directory)
        File(directory, "frames.csv").writeText("t_ns,work_us,cpu_us,flags,polygons,textures,scenes,interpolated,cuts\n")
        File(directory, "stats.csv").writeText(
            "t_ns,gpu_busy,gpu_mhz,gpu_c,battery_c,battery_pct,plugged,current_ma,thermal,rss_mb,native_mb,pss_mb,graphics_mb\n",
        )
        val app = context.packageManager.getPackageInfo(context.packageName, 0)
        event(session, "start") {
            put("game", gameCode)
            put("rom", romName)
            put("time", System.currentTimeMillis())
            put("version", app.versionName)
            put("installed", app.lastUpdateTime)
        }
        this.session = session
        MelonEmulator.setPlayLogEnabled(true)
    }

    private fun stop() {
        val session = session ?: return
        this.session = null
        try {
            tick(session)
            event(session, "stop") {}
        } catch (exception: IOException) {
            Log.w(TAG, "Last entries lost", exception)
        } finally {
            MelonEmulator.setPlayLogEnabled(false)
        }
    }

    private fun tick(session: Session) {
        val settings = JSONObject(preferences.all.filterKeys { isSetting(it) }.toSortedMap() as Map<*, *>).toString()
        if (settings != session.settings) {
            session.settings = settings
            event(session, "settings") { put("values", JSONObject(settings)) }
        }

        val frames = MelonEmulator.takePlayLogFrames() ?: return
        // paused
        if (frames.isEmpty()) return
        val rows = StringBuilder(frames.size * 6)
        frames.forEachIndexed { index, value ->
            rows.append(value).append(if (index % FRAME_FIELDS == FRAME_FIELDS - 1) '\n' else ',')
        }
        File(session.directory, "frames.csv").appendText(rows.toString())
        File(session.directory, "stats.csv").appendText(stats(session).joinToString(",", postfix = "\n") { it?.toString().orEmpty() })
        session.ticks++
    }

    private fun stats(session: Session): List<Any?> {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val temperature = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val current = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // takes tens of milliseconds, so not every time
        val memory = if (session.ticks % MEMORY_TICKS == 0) Debug.MemoryInfo().also { Debug.getMemoryInfo(it) } else null
        return listOf(
            System.nanoTime(),
            readNumber("$GPU/gpu_busy_percentage"),
            readNumber("$GPU/gpuclk")?.div(1_000_000),
            readNumber("$GPU/temp")?.div(1000),
            temperature?.div(10f),
            level,
            battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            current / 1000,
            context.getSystemService(PowerManager::class.java).currentThermalStatus,
            File("/proc/self/statm").readText().split(' ').getOrNull(1)?.toLongOrNull()?.div(256),
            Debug.getNativeHeapAllocatedSize() shr 20,
            memory?.totalPss?.div(1024),
            memory?.getMemoryStat("summary.graphics")?.toLongOrNull()?.div(1024),
        )
    }

    private fun readNumber(path: String): Long? = runCatching {
        File(path).readText().trim().takeWhile { it.isDigit() }.toLongOrNull()
    }.getOrNull()

    private inline fun event(session: Session, type: String, time: Long = System.nanoTime(), fill: JSONObject.() -> Unit) {
        val entry = JSONObject().put("t_ns", time).put("type", type).apply(fill)
        File(session.directory, "events.jsonl").appendText("$entry\n")
    }

    private fun isSetting(key: String): Boolean {
        return (key.startsWith("video_") && !key.endsWith("directory") && !key.endsWith("uri"))
            || key in setOf("enable_threaded_rendering", "enable_rewind", "enable_jit", "enable_sustained_performance", "external_display_mode")
    }

    /** Deletes the oldest sessions, those without marks first. */
    private fun makeRoom(root: File) {
        val sessions = root.listFiles { file -> file.isDirectory }.orEmpty()
            .sortedWith(compareBy({ it.resolve("mark-1").exists() }, { it.lastModified() }))
        val sizes = sessions.associateWith { session -> session.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        var total = sizes.values.sum()
        for (session in sessions) {
            if (total <= MAX_BYTES) break
            if (session.deleteRecursively()) total -= sizes.getValue(session)
        }
    }

    private companion object {
        const val TAG = "PlayLog"
        const val GPU = "/sys/class/kgsl/kgsl-3d0"
        const val FRAME_FIELDS = 9
        const val MEMORY_TICKS = 12
        const val MAX_BYTES = 1024L * 1024 * 1024
        val INTERVAL = 5.seconds
    }
}
