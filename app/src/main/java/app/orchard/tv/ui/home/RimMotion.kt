package app.orchard.tv.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Harmony
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.SceneProfiles
import app.orchard.tv.settings.harmony
import app.orchard.tv.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Trace the two reflective edges in the existing spill thumbnail before it is blurred.
 * Keep only heights. Neither the pixels nor the wallpaper are retained by the animation. */
internal class RimTrack(
    pixels: IntArray, width: Int, height: Int, padding: Int, val opening: Rect, crystal: Boolean,
) {
    private val upper: FloatArray
    private val lower: FloatArray

    init {
        fun trace(bottom: Boolean): FloatArray {
            val depth = if (bottom) 1f - opening.bottom else opening.top
            val rows = (height * depth).roundToInt().coerceIn(1, height)
            val stride = width + 2 * padding
            return FloatArray(width) { x ->
                var best = -1
                var row = 0
                // The crystal rails are drawn separately, directly on the glass bounds.
                if (!crystal) for (r in 0 until rows) {
                    val y = if (bottom) height - 1 - r else r
                    val c = pixels[(y + padding) * stride + x + padding]
                    val brightness = ((c shr 16) and 255) + ((c shr 8) and 255) * 2 + (c and 255)
                    val score = (c ushr 24) * (brightness + 80)
                    if (score > best) {
                        best = score
                        row = r
                    }
                }
                val inset = if (crystal) 0f else (row + .5f) / height
                if (bottom) 1f - inset else inset
            }
        }
        upper = trace(false)
        lower = trace(true)
    }

    fun y(x: Float, bottom: Boolean): Float {
        val edge = if (bottom) lower else upper
        val i = (x * edge.lastIndex).roundToInt().coerceIn(0, edge.lastIndex)
        var sum = 0f
        for (k in -3..3) sum += edge[(i + k).coerceIn(0, edge.lastIndex)] * (4 - abs(k))
        return sum / 16f
    }
}

/** A finite response to focus settling. Fast navigation cancels pending passes. */
@Composable
internal fun RimMotion(outline: PlateOutline, track: RimTrack, bounds: Rect, shelf: Rect, focus: State<Float>) {
    if (AerialSettings.lite || !LocalWindowInfo.current.isWindowFocused) return
    val origin = focus.value
    if (origin < 0f || bounds.isEmpty) return
    val finish = SceneProfiles.finish
    val phase = remember(track, origin) { Animatable(0f) }
    LaunchedEffect(phase, finish.speed) {
        delay(105)
        phase.animateTo(1f, tween(1480 * 100 / finish.speed, easing = LinearEasing))
    }
    val family = outline.harmony()
    val start = (shelf.left - bounds.left + origin * shelf.width) / bounds.width
    val density = LocalDensity.current
    val light = remember(family) { RimLight(family) }
    val crystal = outline == PlateOutline.CrystalWings
    val position = with(density) {
        Modifier.offset(bounds.left.toDp(), bounds.top.toDp()).size(bounds.width.toDp(), bounds.height.toDp())
    }
    Spacer(position.graphicsLayer().drawWithCache {
        val opening = track.opening
        val unit = size.width / 1000f
        val outside = if (crystal) unit * 12 else 0f
        onDrawBehind {
            val t = phase.value
            if (t <= 0f || t >= 1f) return@onDrawBehind
            val intensity = finish.glow / 100f
            repeat(2) { side ->
                val end = if (side == 0) opening.left else opening.right
                val duration = .25f + .37f * abs(start - end)
                repeat(2) { rail ->
                    val bottom = rail == 1
                    val p = (t - rail * .065f) / duration
                    if (p > 0f && p < 1f) {
                        val x = start + (end - start) * Motion.Glide.transform(p)
                        val y = track.y(x, bottom) * size.height
                        val power = sin(PI * p).toFloat() * intensity
                        val limit = size.height * (if (bottom) opening.bottom else opening.top)
                        clipRect(top = if (bottom) limit else -outside, bottom = if (bottom) size.height + outside else limit) {
                            light.ray(this, Offset(x * size.width, y), unit, power, bottom)
                        }
                    }
                }
                val arrival = (t - duration * .65f) / (1f - duration * .65f)
                if (arrival > 0f) {
                    val cap = size.width * opening.left
                    val inset = if (crystal) 0f else cap * .52f
                    val center = Offset(if (side == 0) inset else size.width - inset, size.height * opening.center.y)
                    clipRect(left = if (side == 0) -outside else size.width - cap,
                        right = if (side == 0) cap else size.width + outside) {
                        light.tip(this, center, unit, arrival, intensity, side)
                    }
                }
            }
        }
    })
}

private class RimLight(private val family: Harmony) {
    private val tint = FocusInk.color(family.accent)
    private val shine = Brush.radialGradient(
        0f to Color.White, .11f to Color.White.copy(.91f), .32f to tint.copy(.62f),
        1f to tint.copy(0f), center = Offset.Zero, radius = 1f,
    )

    private fun DrawScope.flare(at: Offset, rx: Float, ry: Float, power: Float) {
        withTransform({
            translate(at.x, at.y)
            scale(rx, ry, Offset.Zero)
        }) { drawCircle(shine, 1f, Offset.Zero, power) }
    }

    fun ray(scope: DrawScope, at: Offset, u: Float, power: Float, lower: Boolean) = with(scope) {
        val length = if (lower) 46f else 78f
        flare(at, length * u, 11f * u, power * .55f)
        flare(at, length * u, 2.6f * u, power)
        flare(at, 2.2f * u, 7f * u, power * .8f)
    }

    fun tip(scope: DrawScope, at: Offset, u: Float, t: Float, intensity: Float, side: Int) = with(scope) {
        val power = sin(PI * t).toFloat() * intensity
        val sign = if (side == 0) 1f else -1f
        flare(at, 32f * u, 33f * u, power * .32f)
        when (family) {
            Harmony.Bloom, Harmony.Leaf, Harmony.Sea -> repeat(3) { i ->
                val p = (t * 1.4f - i * .2f).coerceIn(0f, 1f)
                val a = sin(PI * p).toFloat() * intensity
                val drift = 8f * sin(6f * p + i + side) + 11f * (i - 1)
                val dy = if (family == Harmony.Bloom) 48f * p - 12f else 28f - 58f * p
                val point = at + Offset(sign * drift * u, dy * u)
                if (family == Harmony.Bloom) {
                    withTransform({
                        translate(point.x, point.y)
                        rotate(sign * (i * 55f + 145f * p), Offset.Zero)
                        scale(5f * u, 2.3f * u, Offset.Zero)
                    }) { drawCircle(Color(0xFFFFD9FC), 1f, Offset.Zero, a) }
                } else flare(point, 6f * u, 6f * u, a)
            }
            else -> {
                val radius = (9f + 10f * power) * u
                flare(at, radius, 1.9f * u, power)
                flare(at, 2.3f * u, radius, power)
            }
        }
    }
}
