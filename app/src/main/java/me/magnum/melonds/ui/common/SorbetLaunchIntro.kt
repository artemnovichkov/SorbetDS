package me.magnum.melonds.ui.common

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import me.magnum.melonds.R
import me.magnum.melonds.ui.theme.watermelon

private const val INTRO_MILLIS = 900

class BrandIntroTarget {
    var bounds by mutableStateOf(Rect.Zero)
}

val LocalBrandIntroTarget = staticCompositionLocalOf<BrandIntroTarget?> { null }

/** The logo pops up in the middle of the screen and flies to its place in the header. */
@Composable
fun SorbetLaunchIntro(startedAtMillis: Long?, onFinished: () -> Unit, content: @Composable () -> Unit) {
    var finished by rememberSaveable { mutableStateOf(false) }
    val running = startedAtMillis != null && !finished
    val finish = {
        finished = true
        onFinished()
    }
    val target = remember { BrandIntroTarget() }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBrandIntroTarget provides if (running) target else null) {
            content()
        }
        if (running) {
            val remaining = remember(startedAtMillis) {
                (INTRO_MILLIS - (SystemClock.uptimeMillis() - requireNotNull(startedAtMillis))).coerceIn(0L, INTRO_MILLIS.toLong()).toInt()
            }
            val progress = remember { Animatable(1f - remaining.toFloat() / INTRO_MILLIS) }
            LaunchedEffect(Unit) {
                progress.animateTo(1f, tween(remaining, easing = LinearEasing))
                finish()
            }
            BackHandler(onBack = finish)
            val icon = painterResource(R.drawable.sorbet_icon)
            val background = watermelon.bg
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { finish() } }) {
                val appear = EaseOutBack.transform(progress.value.phase(0f, .35f))
                val travel = FastOutSlowInEasing.transform(progress.value.phase(.55f, 1f))
                val start = Rect(center, minOf(168.dp.toPx(), size.minDimension * .44f) / 2 * appear)
                val end = target.bounds.takeIf { it != Rect.Zero } ?: start
                drawRect(background, alpha = 1f - FastOutSlowInEasing.transform(progress.value.phase(.5f, .95f)))
                drawSorbetMark(icon, lerp(start, end, travel))
            }
        }
    }
}

private fun Float.phase(start: Float, end: Float) = ((this - start) / (end - start)).coerceIn(0f, 1f)
