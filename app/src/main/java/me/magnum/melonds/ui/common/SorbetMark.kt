package me.magnum.melonds.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.magnum.melonds.R

/** The part of the 108 x 108 launcher icon which holds the picture itself. */
private val markBounds = Rect(Offset(20f, 19f), Size(68f, 68f))

internal fun DrawScope.drawSorbetMark(icon: Painter, bounds: Rect) {
    val scale = bounds.width / markBounds.width
    translate(bounds.left - markBounds.left * scale, bounds.top - markBounds.top * scale) {
        with(icon) { draw(Size(108f * scale, 108f * scale)) }
    }
}

@Composable
fun SorbetMark(modifier: Modifier = Modifier, width: Dp = 38.dp) {
    val icon = painterResource(R.drawable.sorbet_icon)
    Canvas(modifier.size(width)) {
        drawSorbetMark(icon, Rect(Offset.Zero, size))
    }
}
