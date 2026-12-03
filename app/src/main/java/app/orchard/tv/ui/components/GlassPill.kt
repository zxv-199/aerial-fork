/*
 * The glass surface of a small control, as iOS 26's liquid glass draws a button: a thin sheet of
 * white glass with a lit rim, a sheen along its top and a shadow under its far edge. A pill at rest
 * is barely there; focused, it fills with the tint (white by default) so a remote user still sees
 * where the focus is from across the room, and a red tint marks the one control that deletes.
 */
package app.orchard.tv.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A glass pill surface for a control of any width and a height that sets the corner (a capsule).
 *
 * [focus] 0 at rest, 1 while focused; animate it, so the glass fills rather than cuts. [on] marks
 * a chosen value with a slightly denser sheet. [tint] is the colour the glass fills with at focus.
 */
fun Modifier.glassPill(focus: Float = 0f, on: Boolean = false, tint: Color = Color.White, corner: Dp? = null): Modifier = drawBehind {
    val f = focus.coerceIn(0f, 1f)
    val radiusPx = corner?.toPx() ?: (size.height / 2f)
    val radius = CornerRadius(radiusPx)
    val fill = if (f > 0.001f) lerp(Color.White.copy(alpha = 0.13f), tint, f) else Color.White.copy(alpha = if (on) 0.19f else 0.12f)
    drawRoundRect(color = fill, cornerRadius = radius)
    // The sheet's sheen: brightest along the top edge, gone by the middle, as light from above.
    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.20f * (1f - 0.6f * f)),
            0.55f to Color.White.copy(alpha = 0f),
            1f to Color.White.copy(alpha = 0.04f),
            startY = 0f,
            endY = size.height,
        ),
        cornerRadius = radius,
    )
    // The rim: white, brightest at the top left where the light falls, never quite gone.
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.22f + 0.38f * f),
                Color.White.copy(alpha = 0.55f),
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        style = Stroke(1.2.dp.toPx()),
        cornerRadius = radius,
    )
    // A hairline of shadow inside the rim: the far wall of the glass, so the pill has thickness.
    if (f < 0.99f) {
        val inset = 1.6.dp.toPx()
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.10f * (1f - f)),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius((radiusPx - inset).coerceAtLeast(0f)),
            style = Stroke(0.8.dp.toPx()),
        )
    }
}
