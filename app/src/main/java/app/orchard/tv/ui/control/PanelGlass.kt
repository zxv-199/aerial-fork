package app.orchard.tv.ui.control

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.ui.components.BackdropLight
import app.orchard.tv.ui.components.backdropLight
import app.orchard.tv.ui.theme.Palette
import kotlin.math.roundToInt

internal val LocalPanelFrost = compositionLocalOf<ImageBitmap?> { null }

// Keep the chosen ink and theme. Strengthen its backing where the wallpaper would wash it out.
internal fun glassOpacity(base: Float, light: Boolean, sample: BackdropLight): Float {
    val risk = if (light) 1f - (.4f * sample.mean + .6f * sample.darkest)
        else .4f * sample.mean + .6f * sample.brightest
    return base + (1f - base) * risk.coerceIn(0f, 1f) * .68f
}

/** Sample the same area as the panel from the wallpaper's existing small, blurred copy. */
@Composable
internal fun Modifier.panelGlass(radius: Dp, tint: Brush, opacity: Float): Modifier {
    val lite = AerialSettings.lite
    val frost = if (lite || opacity >= 1f) null else LocalPanelFrost.current
    val light = Palette.lightPanels
    val accent = Palette.Accent
    val area = remember { mutableStateOf(Rect(.1f, .2f, .9f, .72f)) }
    val positioned = if (frost == null) this else onGloballyPositioned { node ->
        val root = node.findRootCoordinates()
        val w = root.size.width.toFloat()
        val h = root.size.height.toFloat()
        val bounds = root.localBoundingBoxOf(node, clipBounds = false)
        if (w > 0 && h > 0 && !bounds.isEmpty && bounds.left < w && bounds.right > 0) {
            area.value = Rect(bounds.left / w, bounds.top / h, bounds.right / w, bounds.bottom / h)
        }
    }
    return positioned.shadow(if (lite) 0.dp else 9.dp, RoundedCornerShape(radius), clip = true)
        .drawWithCache {
            var strength = opacity
            var src = IntOffset.Zero
            var crop = IntSize.Zero
            if (frost != null) {
                val rect = area.value
                val x = (rect.left * frost.width).roundToInt().coerceIn(0, frost.width - 1)
                val y = (rect.top * frost.height).roundToInt().coerceIn(0, frost.height - 1)
                src = IntOffset(x, y)
                crop = IntSize(
                    (rect.width * frost.width).roundToInt().coerceIn(1, frost.width - x),
                    (rect.height * frost.height).roundToInt().coerceIn(1, frost.height - y),
                )
                strength = glassOpacity(opacity, light, frost.asAndroidBitmap().backdropLight(rect))
            } else {
                strength = maxOf(opacity, .78f)
            }
            val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val gloss = Brush.verticalGradient(
                0f to Color.White.copy(if (light) .28f else .105f),
                .24f to Color.Transparent, .74f to Color.Transparent, 1f to accent.copy(.075f),
            )
            val edge = Brush.linearGradient(
                0f to Color.White.copy(.92f), .34f to Color.White.copy(.34f),
                .68f to accent.copy(.23f), 1f to Color.White.copy(.65f),
            )
            val line = 1.dp.toPx()
            val inset = line * .5f
            val rim = CornerRadius((radius.toPx() - inset).coerceAtLeast(0f))
            val extent = Size(size.width - line, size.height - line)
            val stroke = Stroke(line)
            onDrawBehind {
                if (dst.width > line && dst.height > line) {
                    if (frost != null) drawImage(frost, src, crop, dstSize = dst)
                    drawRect(tint, alpha = strength)
                    if (!lite) drawRect(gloss)
                    drawRoundRect(edge, Offset(inset, inset), extent, rim, style = stroke)
                }
            }
        }
}
