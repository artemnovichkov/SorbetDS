package me.magnum.melonds.ui.emulator.render

import me.magnum.melonds.MelonEmulator
import me.magnum.melonds.domain.model.Point
import me.magnum.melonds.domain.model.Rect
import me.magnum.melonds.domain.model.layout.LayoutComponent
import me.magnum.melonds.ui.common.LayoutComponentView
import me.magnum.melonds.ui.emulator.RuntimeLayoutView
import java.util.WeakHashMap

/**
 * Makes the area of a screen 16:9, see GPU3D_Widescreen.h. It grows to the sides if it has the surface for itself and there is room, otherwise it
 * gets lower.
 */
internal fun Rect.toWidescreen(surfaceWidth: Int, sharesSurface: Boolean): Rect {
    val wideWidth = height * 16 / 9
    if (!sharesSurface && wideWidth <= surfaceWidth) {
        val left = (x + (width - wideWidth) / 2).coerceIn(0, surfaceWidth - wideWidth)
        return Rect(left, y, wideWidth, height)
    }
    val lowHeight = (width * 9 / 16).coerceAtMost(height)
    return Rect(x, y + (height - lowHeight) / 2, width, lowHeight)
}

/** The area of the other DS screen, which shows a map, on top of this one: at the top right, next to the button with the item. */
internal fun Rect.toCornerMap(): Rect {
    val mapHeight = height * 27 / 100
    val mapWidth = mapHeight * 4 / 3
    return Rect(x + width - width * 36 / 256 - mapWidth, y + height * 3 / 100, mapWidth, mapHeight)
}

/**
 * Which DS screen gets 16:9: the only one on a panel as wide as that. If both screens share a panel it is the top one.
 */
internal fun isWideScreen(screen: LayoutComponent, surfaceWidth: Int, surfaceHeight: Int, sharesSurface: Boolean): Boolean {
    if (sharesSurface) return screen == LayoutComponent.TOP_SCREEN
    return surfaceHeight > 0 && surfaceWidth * 9 >= surfaceHeight * 16 * 0.95f
}

/**
 * Resolves the area of the DS [screen] which [view] shows. The view gets the same area, so touches match the picture.
 */
internal fun RuntimeLayoutView.placeScreen(view: LayoutComponentView, screen: LayoutComponent, widescreen: Boolean, sharesSurface: Boolean): Rect {
    val base = getPresetRect(view.component) ?: view.layoutRect ?: view.getRect()
    val isWide = widescreen && isWideScreen(screen, width, height, sharesSurface)
    val rect = if (isWide) base.toWidescreen(width, sharesSurface) else base
    if (view.layoutParamsRect() != rect) {
        view.setPositionAndSize(Point(rect.x, rect.y), rect.width, rect.height)
    }
    return rect
}

/**
 * Tells the emulator which DS screens are 16:9 on any of the panels.
 */
internal object WideScreens {
    private val bySurface = WeakHashMap<Any, Set<LayoutComponent>>()

    fun update(surface: Any, layoutView: RuntimeLayoutView, screens: Set<LayoutComponent>, widescreen: Boolean, sharesSurface: Boolean) {
        bySurface[surface] = screens.filterTo(mutableSetOf()) {
            widescreen && isWideScreen(it, layoutView.width, layoutView.height, sharesSurface)
        }
        apply()
    }

    fun remove(surface: Any) {
        if (bySurface.remove(surface) != null) apply()
    }

    private fun apply() {
        val wide = bySurface.values.flatten()
        MelonEmulator.setWideScreens(LayoutComponent.TOP_SCREEN in wide, LayoutComponent.BOTTOM_SCREEN in wide)
    }
}

/** Games with the 3D scene on the bottom screen: Animal Crossing: Wild World and Zelda: Phantom Hourglass. */
internal fun playsOnBottomScreen(gameCode: String): Boolean = gameCode.take(3) in setOf("ADM", "AZE")
