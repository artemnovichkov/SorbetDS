package me.magnum.melonds.ui.emulator.render

import me.magnum.melonds.domain.model.Rect

/**
 * Makes the area of the top screen 16:9, see GPU3D_Widescreen.h. It grows to the sides if it has the surface for itself and there is room, otherwise it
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
