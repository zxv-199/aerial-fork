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
import androidx.compose.ui.geometry.Size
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Trace the two reflective edges in the existing spill thumbnail before it is blurred.
 * Keep only heights. Neither the pixels nor the wallpaper are retained by the animation. */
internal class RimTrack(
    pixels: IntArray, width: Int, height: Int, padding: Int, val opening: Rect,
) {
    private val upper: FloatArray
    private val lower: FloatArray

    // The brightest facet is often inside the crystal. For deposits trace the
    // first solid pixels from outside, ignoring the much dimmer halo.
    val roof = FloatArray(width) { Float.NaN }
    val lip = FloatArray(width) { Float.NaN }

    init {
        val stride = width + 2 * padding
        for (x in roof.indices) {
            val first = padding * stride + padding + x
            var peak = 0
            for (y in 0 until height) peak = maxOf(peak, pixels[first + y * stride] ushr 24)
            if (peak < 14) continue
            val threshold = maxOf(10, peak * 2 / 5)
            var a = 0
            var b = height - 1
            while ((pixels[first + a * stride] ushr 24) < threshold) a++
            while ((pixels[first + b * stride] ushr 24) < threshold) b--
            roof[x] = (a + .22f) / height
            lip[x] = (b + .78f) / height
        }
        fun trace(bottom: Boolean): FloatArray {
            val depth = if (bottom) 1f - opening.bottom else opening.top
            val rows = (height * depth).roundToInt().coerceIn(1, height)
            val stride = width + 2 * padding
            return FloatArray(width) { x ->
                var best = -1
                var row = 0
                for (r in 0 until rows) {
                    val y = if (bottom) height - 1 - r else r
                    val c = pixels[(y + padding) * stride + x + padding]
                    val brightness = ((c shr 16) and 255) + ((c shr 8) and 255) * 2 + (c and 255)
                    val score = (c ushr 24) * (brightness + 80)
                    if (score > best) {
                        best = score
                        row = r
                    }
                }
                val inset = (row + .5f) / height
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

/** Destination changes once per key. Only the drawing pass reads the shared shelf spring. */
internal class RimFocus(
    val target: State<Float>, val row: RailRow?, val active: State<Int>, val scene: ThemeScene?, val offset: () -> Float,
)

private const val LOWER_RAIL_DELAY = .065f
private fun railDuration(start: Float, end: Float) = .25f + .37f * abs(start - end)

// Scene plates have no tip flare. End on the first empty frame without speeding up the sweep.
internal fun rimSweepMillis(full: Int, scene: Boolean, start: Float, opening: Rect): Int {
    if (!scene) return full
    val last = maxOf(railDuration(start, opening.left), railDuration(start, opening.right)) + LOWER_RAIL_DELAY
    return ceil(full * last).toInt().coerceIn(1, full)
}

/** A finite response to focus settling. Fast navigation cancels pending passes. */
@Composable
internal fun RimMotion(outline: PlateOutline, track: RimTrack, bounds: Rect, shelf: Rect, focus: RimFocus, opacity: () -> Float) {
    if (AerialSettings.lite || !LocalWindowInfo.current.isWindowFocused) return
    val origin = focus.target.value
    if (origin < 0f || bounds.isEmpty) return
    val finish = SceneProfiles.finish
    if (finish.glow == 0) return
    val scene = outline.artwork.scene
    val family = outline.harmony()
    val start = (shelf.left - bounds.left + origin * shelf.width) / bounds.width
    val density = LocalDensity.current
    val light = remember(outline) { RimLight(family, if (scene) outline.matchingMaterial.colors.last() else null) }
    val position = with(density) { Modifier.offset(bounds.left.toDp(), bounds.top.toDp()) }
    val width = bounds.width.roundToInt().toFloat()
    val opening = track.opening
    val full = 1480 * 100 / finish.speed
    val active = rimSweepMillis(full, scene, start, opening)
    val endPhase = active.toFloat() / full
    val phase = remember(track, origin) { Animatable(0f) }
    LaunchedEffect(phase, full, active) {
        delay(105)
        phase.animateTo(endPhase, tween(active, easing = LinearEasing))
    }
    val unit = width / 1000f
    val intensity = finish.glow / 100f
    fun travelOffset() = focus.offset() * shelf.width / bounds.width
    fun positionOnRail(shift: Float) = (start + shift).coerceIn(opening.left, opening.right)

    // Only the short reflection moves with the spring. Limit its damage to the
    // widest ray and leave the full-width travelling lights in their own node.
    val strip = with(density) { position.size((2 * RAY_RADIUS * unit + 2f).toDp(), bounds.height.toDp()) }
    Spacer(strip.graphicsLayer {
        translationX = positionOnRail(travelOffset()) * width - size.width / 2
    }.drawWithCache {
        onDrawBehind {
            val delta = travelOffset()
            val follow = positionOnRail(delta)
            val energy = (.34f + abs(delta) * 4f).coerceAtMost(.88f) * intensity * opacity()
            // A short, continuous reflection follows the app on the two actual gem traces.
            // Clip to the rails even when the user mixes different focus shapes and frames.
            repeat(2) { rail ->
                if (scene && rail == 0) return@repeat
                val bottom = rail == 1
                val limit = size.height * (if (bottom) opening.bottom else opening.top)
                val at = Offset(size.width / 2, track.y(follow, bottom) * size.height)
                val left = at.x - follow * width
                clipRect(left = left, right = left + width,
                    top = if (bottom) limit else 0f, bottom = if (bottom) size.height else limit) {
                    light.ray(this, at, unit, energy.coerceAtMost(1f), bottom)
                }
            }
        }
    })

    val rails = with(density) { position.size(bounds.width.toDp(), bounds.height.toDp()) }
    Spacer(rails.graphicsLayer().drawWithCache {
        onDrawBehind {
            val t = phase.value
            if (t <= 0f || t >= endPhase) return@onDrawBehind
            val brightness = intensity * opacity()
            repeat(2) { side ->
                val end = if (side == 0) opening.left else opening.right
                val duration = railDuration(start, end)
                repeat(2) sweep@{ rail ->
                    if (scene && rail == 0) return@sweep
                    val bottom = rail == 1
                    val p = (t - rail * LOWER_RAIL_DELAY) / duration
                    if (p > 0f && p < 1f) {
                        val x = start + (end - start) * Motion.Glide.transform(p)
                        val y = track.y(x, bottom) * size.height
                        val power = sin(PI * p).toFloat() * brightness
                        val limit = size.height * (if (bottom) opening.bottom else opening.top)
                        clipRect(top = if (bottom) limit else 0f, bottom = if (bottom) size.height else limit) {
                            light.ray(this, Offset(x * size.width, y), unit, power, bottom)
                        }
                    }
                }
                val arrival = (t - duration * .65f) / (1f - duration * .65f)
                if (!scene && arrival > 0f) {
                    val cap = size.width * opening.left
                    val inset = cap * .52f
                    val center = Offset(if (side == 0) inset else size.width - inset, size.height * opening.center.y)
                    clipRect(left = if (side == 0) 0f else size.width - cap,
                        right = if (side == 0) cap else size.width) {
                        light.tip(this, center, unit, arrival, brightness, side)
                    }
                }
            }
        }
    })
}

private const val RAY_RADIUS = 78f

private class RimLight(private val family: Harmony, color: Color?) {
    private val tint = color ?: FocusInk.color(family.accent)
    private val shine = Brush.radialGradient(
        0f to Color.White, .11f to Color.White.copy(.91f), .32f to tint.copy(.62f),
        1f to tint.copy(0f), center = Offset.Zero, radius = 1f,
    )

    private fun DrawScope.flare(at: Offset, rx: Float, ry: Float, power: Float) {
        withTransform({
            translate(at.x, at.y)
            scale(rx, ry, Offset.Zero)
        }) {
            // The clamped radial gradient ends at zero alpha. A quad gives it the
            // same circular footprint without a separate antialiased ellipse mask.
            drawRect(shine, Offset(-1f, -1f), Size(2f, 2f), power)
        }
    }

    fun ray(scope: DrawScope, at: Offset, u: Float, power: Float, lower: Boolean) = with(scope) {
        val length = if (lower) 46f else RAY_RADIUS
        flare(at, length * u, 11f * u, power * .55f)
        flare(at, length * u, 2.6f * u, power)
        flare(at, 2.2f * u, 7f * u, power * .8f)
    }

    fun tip(scope: DrawScope, at: Offset, u: Float, t: Float, intensity: Float, side: Int) = with(scope) {
        val power = sin(PI * t).toFloat() * intensity
        val sign = if (side == 0) 1f else -1f
        flare(at, 32f * u, 33f * u, power * .32f)
        when (family) {
            Harmony.Bloom, Harmony.Leaf -> repeat(3) { i ->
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
