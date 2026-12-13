package app.orchard.tv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.orchard.tv.R

@Composable
internal fun rememberCrystalWingFrame(): CrystalWingFrame {
    val wing = painterResource(R.drawable.crystal_wing)
    val clasp = painterResource(R.drawable.crystal_clasp)
    return remember(wing, clasp) { CrystalWingFrame(wing, clasp) }
}

/** Mirrored end pieces in the artwork's coordinates. Only the rails stretch with the shelf. */
internal class CrystalWingFrame(private val wing: Painter, private val clasp: Painter) {
    private val wingSize = Size(301f, 516f)
    private val claspSize = Size(405f, 95f)
    private val railFinish = Color(0xFF96A3B5)
    // Soft caustics beneath each socket tie the clear wing to the glass without recoloring it.
    private val prism = Brush.radialGradient(
        0f to Color(0x88E9F9FF), .27f to Color(0x556FDEFF),
        .58f to Color(0x336997F0), 1f to Color(0x00876AE1),
        center = Offset.Zero, radius = 1f,
    )
    private val glints = Brush.horizontalGradient(
        0f to Color.Transparent, .11f to Color.White, .22f to Color.Transparent,
        .78f to Color.Transparent, .89f to Color.White, 1f to Color.Transparent,
    )

    fun draw(scope: DrawScope, r: Rect, alpha: Float, zoom: Float, referenceClearance: Float) = with(scope) {
        // Extend the side posts on tall shelves while keeping the jewels in proportion.
        val unit = minOf(r.height / 392f, 120.dp.toPx() * zoom / 392f, r.width / 1000f)
        val room = minOf(r.left, size.width - r.right) - 2.dp.toPx()
        val clearance = if (zoom < 1f) minOf(room, referenceClearance * zoom) else room
        val featherScale = minOf(unit, (clearance / 259f).coerceAtLeast(0f))
        if (unit <= 0f) return@with
        fun rail(y: Float) {
            val overlap = 70f * unit
            inset(r.left + overlap, y - 5f * unit, size.width - r.right + overlap, size.height - y - 6f * unit) {
                drawRect(railFinish, alpha = alpha * .30f)
                val strip = Size(size.width, 6f * unit)
                drawRect(railFinish, Offset(0f, 2f * unit), strip, alpha * .92f)
                drawRect(glints, Offset(0f, 2f * unit), strip, alpha * .9f)
                drawRect(Color.White, Offset(0f, 2f * unit), Size(size.width, unit), alpha * .72f)
            }
        }
        rail(r.top)
        rail(r.bottom)
        fun end(edge: Float, direction: Float) {
            withTransform({
                translate(edge, 0f)
                scale(direction, 1f, Offset.Zero)
            }) {
                val middle = r.center.y - 8f * unit
                if (featherScale > 0f) {
                    withTransform({
                        translate(-65f * featherScale, middle)
                        scale(235f * featherScale, 193f * unit, Offset.Zero)
                    }) { drawCircle(prism, 1f, Offset.Zero, alpha) }
                }
                fun postAndClasp(y: Float, inward: Float) {
                    val shoulder = Offset(15f * unit, y + inward * 56f * unit)
                    val socket = Offset(4f * unit, middle)
                    drawLine(railFinish, shoulder, socket, 25f * unit, alpha = alpha * .68f)
                    val glint = Offset(10f * unit, 0f)
                    drawLine(Color.White, shoulder - glint, socket - glint, 3f * unit, alpha = alpha * .92f)
                    drawLine(Color(0xFFDBE8FF), shoulder + glint, socket + glint, 4f * unit, alpha = alpha * .88f)
                    withTransform({
                        translate(-6f * unit, y - inward * 22f * unit)
                        scale(unit, inward * unit, Offset.Zero)
                    }) { with(clasp) { draw(claspSize, alpha) } }
                }
                postAndClasp(r.top, 1f)
                postAndClasp(r.bottom, -1f)
                if (featherScale > 0f) {
                    withTransform({
                        translate(-259f * featherScale, middle - 344f * featherScale)
                        scale(featherScale, featherScale, Offset.Zero)
                    }) { with(wing) { draw(wingSize, alpha) } }
                }
            }
        }
        end(r.left, 1f)
        end(r.right, -1f)
    }
}
