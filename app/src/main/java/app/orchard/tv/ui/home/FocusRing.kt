/*
 * One glass frame for the whole Home screen.
 *
 * tvOS 26 does not draw a ring per card: there is a single sheet of glass that slides from the
 * old tile to the new one, stretching as it is dragged, and settles on a spring. Per-tile rings
 * cannot do that — the old one has to be gone before the new one appears, so a move reads as a
 * blink rather than as travel.
 *
 * The tiles only report where their frame belongs (FocusRingState.bounds, in window pixels); one
 * layer above them springs towards it every frame.
 *
 * The spring is integrated by hand rather than driven by Animatable. Home moves its tiles every
 * frame while it scrolls and while the shelf shrinks, so a new target arrives every frame; an
 * Animatable restarted that often never travels. Here the target simply moves under the spring,
 * which follows it — and the speed it is still carrying is drawn out as the stretch.
 */
package app.orchard.tv.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import kotlin.math.abs

/** Where the one glass frame is, and who is asking for it. */
@Stable
class FocusRingState {
    /** The frame's place in window pixels, already grown past the tile: written by the tile's layout. */
    var bounds by mutableStateOf<Rect?>(null)

    /** Focused tiles. The frame fades out when the last one lets go. */
    var holders by mutableStateOf(0)
        private set

    fun hold() {
        holders++
    }

    fun release() {
        if (holders > 0) holders--
    }
}

/** The one frame, shared by every tile on Home. Null where there is no such layer (dialogs). */
val LocalFocusRingState = compositionLocalOf<FocusRingState?> { null }

/** The gap between the artwork and the frame, and the frame's own thickness. */
internal val FrameGap = 5.dp
internal val FrameWidth = 2.5.dp

/**
 * The frame's colour, by [AerialSettings.ringStyle]: cool white unless the owner picked another
 * pane — smoke, graphite and the rest, the same set the plate under the row offers (the owner,
 * 2026-12-02: "the white frame, give it a few of those too").
 */
internal fun ringColor(style: Int): Color = when (style) {
    AerialSettings.RING_WHITE -> Color(0xFFFDFEFF)
    AerialSettings.RING_WARM -> Color(0xFFFFF2DE)
    AerialSettings.RING_GOLD -> Color(0xFFE8CEA0)
    AerialSettings.RING_MIST -> Color(0xFFBFD8F5)
    AerialSettings.RING_NAVY -> Color(0xFF3E5382)
    AerialSettings.RING_SMOKE -> Color(0xFFA6ACB2)
    AerialSettings.RING_GRAPHITE -> Color(0xFF54585F)
    AerialSettings.RING_BLACK -> Color(0xFF17181B)
    else -> Color(0xFFF2F9FF)
}

/**
 * The inks the focus marks on the apps are drawn with, by [AerialSettings.focusAccent]. Kept apart
 * from the accent the bars around them use: pastel is a lit three-colour wash, the rest one tint.
 */
internal object FocusInk {
    private val pastel = listOf(Color(0xFFFFB4D8), Color(0xFFC8B6FF), Color(0xFFA9E8DC))
    private val aurora = listOf(Color(0xFF52FFD4), Color(0xFF42CFFF), Color(0xFF7A7FFF), Color(0xFFD56CFF))
    private val candy = listOf(Color(0xFFFF70B7), Color(0xFFFFBA6B), Color(0xFFFFF178), Color(0xFF70FFD1))
    private val rainbow = listOf(
        Color(0xFFFF5D70), Color(0xFFFF9E58), Color(0xFFFFF178), Color(0xFF4CFFA8),
        Color(0xFF42CFFF), Color(0xFF8B5CFF), Color(0xFFFF4FD8),
    )
    private val cyber = listOf(Color(0xFF00F5FF), Color(0xFF6E5CFF), Color(0xFFFF3DDC))
    private val sakura = listOf(Color(0xFFFF6FB5), Color(0xFFFF9E58), Color(0xFFFFE27A))
    private val frost = listOf(Color(0xFFEAF9FF), Color(0xFF8FD8FF), Color(0xFF3AC6FF))
    private val galaxy = listOf(Color(0xFF7A3CFF), Color(0xFF3D7BFF), Color(0xFFFF4FB8))
    private val neonPink = listOf(Color(0xFFFF2D95), Color(0xFFFF6FB5), Color(0xFFFFC2E6))
    private val auroraFire = listOf(
        Color(0xFF52FFD4), Color(0xFF42CFFF), Color(0xFFFF9E58), Color(0xFFFF5D70),
    )
    private val glowingAccents = setOf(
        AerialSettings.FOCUS_PASTEL, AerialSettings.FOCUS_NEON, AerialSettings.FOCUS_CYAN,
        AerialSettings.FOCUS_MAGENTA, AerialSettings.FOCUS_LIME, AerialSettings.FOCUS_LASER,
        AerialSettings.FOCUS_AURORA, AerialSettings.FOCUS_CANDY, AerialSettings.FOCUS_RAINBOW,
        AerialSettings.FOCUS_CYBER, AerialSettings.FOCUS_SAKURA, AerialSettings.FOCUS_FROST,
        AerialSettings.FOCUS_GALAXY, AerialSettings.FOCUS_NEON_PINK, AerialSettings.FOCUS_AURORA_FIRE,
    )
    // Solid accents are immutable too. Keep their tiny lists instead of allocating them again in
    // every focus draw; quick navigation can ask for these several times in one frame.
    private val solidPalettes = HashMap<Int, List<Color>>()
    private val solidStops = HashMap<Int, List<Color>>()

    /** Neon and prismatic inks get a wider bloom than the quiet solid tints. */
    val glowing: Boolean
        get() = AerialSettings.focusAccent in glowingAccents

    fun color(style: Int = AerialSettings.focusAccent): Color = when (style) {
        AerialSettings.FOCUS_ICE -> Color(0xFFEAF6FF)
        AerialSettings.FOCUS_NEON -> Color(0xFF4CFFA8)
        AerialSettings.FOCUS_SUNSET -> Color(0xFFFF9E58)
        AerialSettings.FOCUS_MINT -> Color(0xFF7BE8D0)
        AerialSettings.FOCUS_VIOLET -> Color(0xFFB78CFF)
        AerialSettings.FOCUS_ROSE -> Color(0xFFFFA3B6)
        AerialSettings.FOCUS_CHAMPAGNE -> Color(0xFFFFD8A2)
        AerialSettings.FOCUS_CYAN -> Color(0xFF28E7FF)
        AerialSettings.FOCUS_MAGENTA -> Color(0xFFFF4FD8)
        AerialSettings.FOCUS_LIME -> Color(0xFFC6FF4A)
        AerialSettings.FOCUS_BLUE -> Color(0xFF5C9DFF)
        AerialSettings.FOCUS_LASER -> Color(0xFF8B5CFF)
        AerialSettings.FOCUS_LAVA -> Color(0xFFFF5D47)
        AerialSettings.FOCUS_AURORA -> Color(0xFF65DFFF)
        AerialSettings.FOCUS_CANDY -> Color(0xFFFF9E9E)
        AerialSettings.FOCUS_RAINBOW -> Color(0xFF8BDFFF)
        AerialSettings.FOCUS_CYBER -> Color(0xFF35E7FF)
        AerialSettings.FOCUS_SAKURA -> Color(0xFFFF8FC4)
        AerialSettings.FOCUS_FROST -> Color(0xFFBFEFFF)
        AerialSettings.FOCUS_GALAXY -> Color(0xFF7A6BFF)
        AerialSettings.FOCUS_NEON_PINK -> Color(0xFFFF3D9E)
        AerialSettings.FOCUS_AURORA_FIRE -> Color(0xFFFF8A5C)
        else -> Color(0xFFEFC6FF)
    }

    /** Solid colours without transparent end stops, for rims, particles and corner lights. */
    fun palette(style: Int = AerialSettings.focusAccent): List<Color> = when (style) {
        AerialSettings.FOCUS_PASTEL -> pastel
        AerialSettings.FOCUS_AURORA -> aurora
        AerialSettings.FOCUS_CANDY -> candy
        AerialSettings.FOCUS_RAINBOW -> rainbow
        AerialSettings.FOCUS_CYBER -> cyber
        AerialSettings.FOCUS_SAKURA -> sakura
        AerialSettings.FOCUS_FROST -> frost
        AerialSettings.FOCUS_GALAXY -> galaxy
        AerialSettings.FOCUS_NEON_PINK -> neonPink
        AerialSettings.FOCUS_AURORA_FIRE -> auroraFire
        else -> solidPalettes.getOrPut(style) { listOf(color(style)) }
    }

    /** The bright core of a bar: a colour wash for prismatic inks, a faded tint for the rest. */
    fun stops(style: Int = AerialSettings.focusAccent): List<Color> = when (style) {
        AerialSettings.FOCUS_PASTEL -> pastel
        AerialSettings.FOCUS_AURORA -> aurora
        AerialSettings.FOCUS_CANDY -> candy
        AerialSettings.FOCUS_RAINBOW -> rainbow
        AerialSettings.FOCUS_CYBER -> cyber
        AerialSettings.FOCUS_SAKURA -> sakura
        AerialSettings.FOCUS_FROST -> frost
        AerialSettings.FOCUS_GALAXY -> galaxy
        AerialSettings.FOCUS_NEON_PINK -> neonPink
        AerialSettings.FOCUS_AURORA_FIRE -> auroraFire
        else -> solidStops.getOrPut(style) {
            val ink = color(style)
            listOf(Color.Transparent, ink, ink, Color.Transparent)
        }
    }
}

/** The frame of a focused tile in window pixels: [FOCUSED_SCALE] of the tile, plus the gap. */
internal fun frameRectOf(
    bounds: Rect,
    gapPx: Float,
    scale: Float = 1.15f,
): Rect {
    val growX = bounds.width * (scale - 1f) / 2f
    val growY = bounds.height * (scale - 1f) / 2f
    return Rect(
        bounds.left - growX - gapPx,
        bounds.top - growY - gapPx,
        bounds.right + growX + gapPx,
        bounds.bottom + growY + gapPx,
    )
}

/** Four springs, stepped together: where the frame is, how big it is, and how fast it is going. */
private class FrameSpring {
    var x = Float.NaN
    var y = 0f
    var w = 0f
    var h = 0f
    var vx = 0f
    var vy = 0f
    var vw = 0f
    var vh = 0f

    var tx = 0f
    var ty = 0f
    var tw = 0f
    var th = 0f

    fun snapTo(r: Rect) {
        x = r.left
        y = r.top
        w = r.width
        h = r.height
        vx = 0f
        vy = 0f
        vw = 0f
        vh = 0f
        tx = r.left
        ty = r.top
        tw = r.width
        th = r.height
    }

    fun step(dt: Float) {
        if (x.isNaN()) return
        // The place: a spring that overshoots a touch, as the sheet does on tvOS. The size hangs
        // back a little, so the frame is drawn out on the way and settles after the corners.
        val kPos = 700f
        val cPos = 38f
        vx += (kPos * (tx - x) - cPos * vx) * dt
        vy += (kPos * (ty - y) - cPos * vy) * dt
        x += vx * dt
        y += vy * dt

        val kSize = 420f
        val cSize = 30f
        vw += (kSize * (tw - w) - cSize * vw) * dt
        vh += (kSize * (th - h) - cSize * vh) * dt
        w += vw * dt
        h += vh * dt
    }
}

/**
 * The single frame. Sits in the tiles' own box, after them, so it draws over their edges.
 */
@Composable
fun FocusRingLayer(state: FocusRingState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val cornerPx = with(density) { 22.dp.toPx() }
    var origin by remember { mutableStateOf(Offset.Zero) }

    val spring = remember { FrameSpring() }
    // Read in the draw phase only: the layer repaints, never recomposes, on every frame of a move.
    val left = remember { mutableFloatStateOf(0f) }
    val top = remember { mutableFloatStateOf(0f) }
    val width = remember { mutableFloatStateOf(0f) }
    val height = remember { mutableFloatStateOf(0f) }
    val stretchX = remember { mutableFloatStateOf(0f) }
    val stretchY = remember { mutableFloatStateOf(0f) }
    val alpha = remember { mutableFloatStateOf(0f) }

    val show = state.holders > 0
    LaunchedEffect(show) {
        if (!show) {
            // Fade out where it stopped: the next focus springs from there.
            var a = alpha.floatValue
            while (a > 0.02f) {
                withFrameNanos { }
                a = (a - 0.12f).coerceAtLeast(0f)
                alpha.floatValue = a
            }
            alpha.floatValue = 0f
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            val ns = withFrameNanos { it }
            val first = lastNs == 0L
            val dt = if (first) 1f / 60f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            lastNs = ns
            val b = state.bounds
            if (b != null) {
                if (spring.x.isNaN()) {
                    spring.snapTo(b)
                } else {
                    spring.tx = b.left
                    spring.ty = b.top
                    spring.tw = b.width
                    spring.th = b.height
                }
            }
            spring.step(dt)
            if (alpha.floatValue < 1f) alpha.floatValue = (alpha.floatValue + 0.09f).coerceAtMost(1f)
            left.floatValue = spring.x
            top.floatValue = spring.y
            width.floatValue = spring.w
            height.floatValue = spring.h
            // The sheet is dragged by its leading edge: whatever speed it still carries is drawn
            // out along the way, then taken back as it lands. That is the swelling in the clip,
            // and it needs no separate animation.
            stretchX.floatValue = (abs(spring.vx) * 0.016f).coerceAtMost(spring.w * 0.28f)
            stretchY.floatValue = (abs(spring.vy) * 0.016f).coerceAtMost(spring.h * 0.28f)
        }
    }

    val shadow = remember { Color.Black }
    val rim = FocusInk.color()
    Canvas(
        modifier.onGloballyPositioned { origin = it.boundsInWindow().topLeft },
    ) {
        val a = alpha.floatValue
        if (a < 0.01f || width.floatValue <= 0f) return@Canvas
        // Stretched about its centre, as the blob is.
        val sx = stretchX.floatValue
        val sy = stretchY.floatValue
        val w = width.floatValue + sx
        val h = height.floatValue + sy
        val l = left.floatValue - sx / 2f - origin.x
        val t = top.floatValue - sy / 2f - origin.y
        val corner = CornerRadius(cornerPx, cornerPx)
        val dp = this.density
        val gapPx = FrameGap.toPx()

        // Under the frame: three widening strokes instead of a blur, which a hardware canvas on
        // Android 11 drops.
        for ((spread, alphaOut) in listOf(16f to 0.07f, 9f to 0.10f, 4f to 0.14f)) {
            drawRoundRect(
                color = shadow.copy(alpha = alphaOut * a),
                topLeft = Offset(l + 0.6f * dp, t + 3f * dp),
                size = Size(w, h),
                cornerRadius = corner,
                style = Stroke(spread * dp),
            )
        }
        // A dark line outside the glass keeps it from melting into a bright picture.
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.32f * a),
            topLeft = Offset(l, t),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(1.2f * dp),
        )
        // The body of the sheet, seen in the margin around the artwork (the tiles draw over its
        // middle): cool white, brighter along the top edge where the light falls.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    rim.copy(alpha = 0.17f * a),
                    rim.copy(alpha = 0.07f * a),
                    rim.copy(alpha = 0.12f * a),
                ),
                startY = t,
                endY = t + h,
            ),
            topLeft = Offset(l + 0.6f * dp, t + 0.6f * dp),
            size = Size(w - 1.2f * dp, h - 1.2f * dp),
            cornerRadius = CornerRadius(cornerPx - 0.6f * dp, cornerPx - 0.6f * dp),
        )
        // The rim itself: bright at the top, dimmer at the sides, lit again along the bottom.
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    rim.copy(alpha = 0.95f * a),
                    rim.copy(alpha = 0.34f * a),
                    rim.copy(alpha = 0.82f * a),
                ),
                startY = t,
                endY = t + h,
            ),
            topLeft = Offset(l + dp, t + dp),
            size = Size(w - 2f * dp, h - 2f * dp),
            cornerRadius = CornerRadius(cornerPx - dp, cornerPx - dp),
            style = Stroke(FrameWidth.toPx()),
        )
        // The inner edge of the sheet: a shade where the glass folds down to the artwork, which
        // is what gives it a thickness rather than an outline.
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.16f * a),
            topLeft = Offset(l + gapPx - 2.6f * dp, t + gapPx - 2.6f * dp),
            size = Size(w - 2f * (gapPx - 2.6f * dp), h - 2f * (gapPx - 2.6f * dp)),
            cornerRadius = CornerRadius((cornerPx - gapPx + 2.6f * dp).coerceAtLeast(1f)),
            style = Stroke(1.4f * dp),
        )
    }
}
