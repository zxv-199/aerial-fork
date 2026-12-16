package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.PathMeasure
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.R
import app.orchard.tv.ui.components.baked
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** Focus is drawn synchronously on the UI thread. Reuse its paths as focus moves along a row. */
internal class TileFocusCache(private val resources: Resources) {
    // The shelf and grid alternate between two sizes when the first row expands.
    private var last: TileFocus? = null
    private var previous: TileFocus? = null

    /** Build the expanded focus texture off the input path. Only the UI thread owns
     * the two slots and it always wins if a key arrives while the worker is drawing. */
    suspend fun prime(style: FocusStyle, icon: IconStyle, size: Size, dp: Float, accent: Int, weight: Int) {
        fun ready() = last?.matches(style, icon, size, dp, accent, weight) == true ||
            previous?.matches(style, icon, size, dp, accent, weight) == true
        if (ready()) return
        val next = withContext(Dispatchers.Default) {
            TileFocus(resources, style, icon, Rect(Offset.Zero, size), dp, accent, weight)
        }
        if (!ready()) previous = next
    }

    fun get(style: FocusStyle, icon: IconStyle, size: Size, dp: Float, accent: Int, weight: Int = 100): TileFocus {
        fun fits(item: TileFocus) = item.matches(style, icon, size, dp, accent, weight)
        last?.takeIf { fits(it) }?.let { return it }
        val next = previous?.takeIf { fits(it) } ?: TileFocus(resources, style, icon, Rect(Offset.Zero, size), dp, accent, weight)
        previous = last
        last = next
        return next
    }
}

/** Paths and shaders belong to one tile size. Only the selected tile evaluates its motion. */
internal class TileFocus(
    resources: Resources,
    private val style: FocusStyle,
    private val icon: IconStyle,
    private val bounds: Rect,
    private val dp: Float,
    private val accent: Int,
    val weight: Int = 100,
) {
    fun matches(style: FocusStyle, icon: IconStyle, size: Size, dp: Float, accent: Int, weight: Int) =
        this.weight == weight && this.style == style && this.icon == icon && bounds.size == size &&
            this.dp == dp && this.accent == accent

    private val width = bounds.width
    private val height = bounds.height
    private val unit = minOf(dp, height / 34f)
    private val strokeUnit = unit * weight / 100f
    private val edge = tileContour(bounds, icon, dp, 1.2f * unit)
    private val track = Track(edge)
    private val position = FloatArray(2)
    private val segment = Path()
    private val custom = FocusInk.palette(accent)
    private val colors = when (style) {
        FocusStyle.FrostBloom -> colors(0xFF69CEFF, 0xFFDCF8FF, 0xFFEEACFF, accent)
        FocusStyle.Lantern -> colors(0xFFFF9424, 0xFFFFF6BB, 0xFFFFAC35, accent)
        FocusStyle.TwinComet -> colors(0xFF1EFFCC, 0xFF7BD8FF, 0xFFFF55CC, accent)
        FocusStyle.StarGlint -> colors(0xFFAECEFF, 0xFFEFFAFF, 0xFFB4C3FE, accent)
        FocusStyle.Ruby -> colors(0xFFFF1748, 0xFFFFEFEB, 0xFFFF477D, accent)
        FocusStyle.Aqua -> colors(0xFF46CEFF, 0xFFEAFDFF, 0xFF69EDFF, accent)
        FocusStyle.Onyx -> colors(0xFFEAA058, 0xFFFFF4C5, 0xFFFFBA5D, accent)
        FocusStyle.Tide -> colors(0xFF90EDFF, 0xFFFFE9FF, 0xFFFFCA9D, accent)
        FocusStyle.Wisteria -> colors(0xFFB27CFF, 0xFFFEF5FF, 0xFFE4ADFF, accent)
        FocusStyle.Ginkgo -> colors(0xFFFFBB24, 0xFFFFFFCE, 0xFFFFA136, accent)
        FocusStyle.Ember -> colors(0xFFFFFEFB, 0xFFFFF2B5, 0xFFFF971D, accent)
        FocusStyle.Clasp -> colors(0xFF37DFFF, 0xFFE0FCFF, 0xFF00B7FF, accent)
        FocusStyle.Pulse -> colors(0xFF00FDFF, 0xFFBCFFFF, 0xFF16DCFF, accent)
        FocusStyle.Gilt -> colors(0xFFFAA33C, 0xFFFFEDBA, 0xFFF28E18, accent)
    }
    private val band = Brush.linearGradient(colors, Offset.Zero, Offset(width, height))
    private val fine = style == FocusStyle.StarGlint
    private val lip = Stroke((if (fine) .87f else 1.65f) * strokeUnit)
    private val halo = Stroke(3.4f * strokeUnit, cap = StrokeCap.Round)
    private val diffuse = Stroke(6.2f * strokeUnit, cap = StrokeCap.Round)
    private val haze = Stroke(9.9f * strokeUnit, cap = StrokeCap.Round)
    private val trail = Stroke(1.95f * strokeUnit, cap = StrokeCap.Round)
    private val starRadius = unit * 5.2f
    private val flare = Brush.radialGradient(
        listOf(Color.White, colors[0].copy(.4f), colors[0].copy(0f)),
        Offset(starRadius, starRadius), starRadius,
    )
    private val gleam = Stroke(.62f * strokeUnit, cap = StrokeCap.Round)

    private fun colors(a: Long, b: Long, c: Long, accent: Int) =
        listOf(Color(a), Color(b), Color(c)).mapIndexed { index, color ->
            if (accent == AerialSettings.FOCUS_PASTEL) color else lerp(color, custom[index % custom.size], .30f)
        }

    private class Track(val path: Path) {
        val measure = PathMeasure(path.asAndroidPath(), false)
        val length = measure.length
        fun point(fraction: Float, xy: FloatArray, tangent: FloatArray? = null) =
            measure.getPosTan(((fraction % 1f + 1f) % 1f) * length, xy, tangent)
        fun section(out: Path, start: Float, span: Float) {
            val begin = ((start % 1f + 1f) % 1f) * length
            val end = begin + span * length
            val native = out.asAndroidPath()
            native.rewind()
            measure.getSegment(begin, minOf(end, length), native, true)
            if (end > length) measure.getSegment(0f, end - length, native, false)
        }
    }

    private fun point(fraction: Float): Offset {
        track.point(fraction, position)
        return Offset(position[0], position[1])
    }

    // Measure the real contour. Even a capsule and a bevel have different corner positions.
    private val tip = if (!fine && style != FocusStyle.Ginkgo && style != FocusStyle.Pulse) Offset.Zero else point(corner(1f, -1f))
    private fun corner(sx: Float, sy: Float): Float {
        var fraction = 0f
        var best = Float.NEGATIVE_INFINITY
        repeat(128) { i ->
            val p = point(i / 128f)
            val score = sx * p.x + sy * p.y
            if (best < score) {
                best = score
                fraction = i / 128f
            }
        }
        return fraction
    }

    private val ornament = if (style.ornament == 0) null else
        FocusOrnament(resources, style, icon, bounds.size, dp, unit, weight)

    private val clasp = if (style != FocusStyle.Clasp) null else baked(listOf("clasp", R.drawable.crane_clasp)) {
        BitmapFactory.decodeResource(resources, R.drawable.crane_clasp)
    }.asImageBitmap()
    private val outer = when (style) {
        FocusStyle.Gilt, FocusStyle.Pulse -> tileContour(bounds, icon, dp, 4.1f * unit)
        else -> null
    }

    fun draw(scope: DrawScope, phase: Float, entrance: Float = 1f) = with(scope) {
        val pulse = .5f + .5f * cos(phase * 2f * PI.toFloat())
        val power = .68f + .32f * entrance.coerceIn(0f, 1f)
        if (outer != null) {
            val gold = style == FocusStyle.Gilt
            val tint = if (gold) Color(0xFFFFF4D6) else colors.first()
            drawPath(outer, tint, (.24f + .1f * pulse) * power, style = diffuse)
            drawPath(outer, tint, if (gold) .95f else .58f, style = halo)
            drawPath(outer, Color.White, style = gleam)
            drawPath(edge, if (gold) Color.White else tint, .75f, style = halo)
            if (gold) drawPath(edge, band, style = lip)
            else {
                drawPath(edge, Color.White, style = gleam)
                star(tip + Offset(unit * 2, -unit * 2), tint, 3.4f + pulse * 2.3f)
            }
            return@with
        }
        if (ornament != null) {
            ornament.draw(this, power * (.956f + .044f * pulse))
            if (accent != AerialSettings.FOCUS_PASTEL) drawPath(edge, band, alpha = .4f, style = halo)
        } else {
            drawPath(edge, band, alpha = (if (fine) .055f else .1f) * power, style = haze)
            drawPath(edge, band, alpha = (.09f + .055f * pulse) * power, style = diffuse)
            drawPath(edge, band, alpha = (if (fine) .17f else .33f) * power, style = halo)
            drawPath(edge, band, alpha = if (fine || clasp != null || style == FocusStyle.Ember) 1f else .52f, style = lip)
            if (fine) drawPath(edge, Color.White, alpha = .68f, style = gleam)
        }
        when (style) {
            FocusStyle.Gilt, FocusStyle.Pulse -> Unit
            FocusStyle.Ember -> {
                drawPath(edge, Color.White, .92f, style = gleam)
                star(Offset(width * .5f, height + unit), colors.last(), 1.8f + pulse)
            }
            FocusStyle.Clasp -> {
                drawPath(edge, Color.White, .92f, style = gleam)
                val w = minOf(width * .24f, height * .45f, 26f * unit)
                val offset = -5f * unit
                val at = IntOffset(offset.roundToInt(), offset.roundToInt())
                val extent = IntSize(w.roundToInt().coerceAtLeast(1), (w * .71f).roundToInt().coerceAtLeast(1))
                repeat(4) { i ->
                    withTransform({
                        scale(if (i % 2 == 1) -1f else 1f, if (i >= 2) -1f else 1f, bounds.center)
                    }) { drawImage(requireNotNull(clasp), dstOffset = at, dstSize = extent) }
                }
            }
            FocusStyle.StarGlint -> star(tip, colors.first(), 3.5f + 2.2f * pulse)
            FocusStyle.FrostBloom -> {
                star(Offset(width / 2, -unit), colors.first(), 2.6f + 2.6f * pulse)
                star(Offset(width / 2, height + unit), colors.last(), 5f - 2.6f * pulse)
                star(point(phase), colors.first(), 2.7f)
                star(point(phase + .5f), colors.last(), 2.4f)
            }
            FocusStyle.Lantern -> {
                star(Offset(width / 2f, height + unit), colors.first(), 3.5f + 1.9f * pulse)
                star(point(phase), colors[1], 2.6f)
            }
            FocusStyle.Ruby -> {
                star(Offset(width / 2, height + unit), colors.last(), 4f + 2f * pulse)
                star(point(phase), colors[1], 2.7f)
            }
            FocusStyle.Aqua -> {
                star(Offset(width / 2, -unit), colors.first(), 3f + 2.3f * pulse)
                star(Offset(width / 2, height + unit), colors.last(), 5.3f - 2.3f * pulse)
                star(point(phase), colors[1], 2.5f)
            }
            FocusStyle.Onyx -> {
                star(Offset(width / 2, height + 1.6f * unit), colors.last(), 3f + 2f * pulse)
                star(point(phase), colors[1], 2.7f)
                star(point(phase + .5f), colors.first(), 2.7f)
            }
            FocusStyle.Tide -> {
                star(point(phase), colors.first(), 3.2f + pulse)
                star(point(phase + .5f), colors.last(), 4.2f - pulse)
            }
            FocusStyle.Wisteria -> {
                star(point(phase), colors.last(), 3f + 1.6f * pulse)
                star(point(phase - .035f), colors.first(), 2.7f - pulse)
            }
            FocusStyle.Ginkgo -> {
                star(tip, colors[1], 3f + 2.4f * pulse)
                star(point(phase), colors.last(), 2.8f)
            }
            FocusStyle.TwinComet -> {
                comet(phase, colors.first(), .29f)
                comet(phase + .5f, colors.last(), .29f)
            }
        }
    }

    private fun DrawScope.comet(head: Float, tint: Color, span: Float) {
        track.section(segment, head - span, span)
        drawPath(segment, tint, alpha = .23f, style = diffuse)
        drawPath(segment, tint, alpha = .52f, style = lip)
        track.section(segment, head - span * .55f, span * .55f)
        drawPath(segment, tint, alpha = .42f, style = halo)
        drawPath(segment, tint, style = trail)
        track.section(segment, head - span * .21f, span * .21f)
        drawPath(segment, Color.White, style = gleam)
        star(point(head), tint, 4.2f)
    }

    private fun DrawScope.star(at: Offset, tint: Color, radius: Float) {
        val r = radius * unit
        inset(at.x - starRadius, at.y - starRadius, size.width - at.x - starRadius, size.height - at.y - starRadius) {
            drawRect(flare, size = Size(starRadius * 2f, starRadius * 2f), alpha = .85f)
        }
        drawCircle(tint, r * .55f, at, alpha = .28f)
        drawCircle(Color.White, r * .2f, at)
        val x = Offset(r, 0f)
        val y = Offset(0f, r)
        val diagonal = (x + y) * .35f
        val other = (x - y) * .35f
        drawLine(Color.White, at - diagonal, at + diagonal, .42f * strokeUnit)
        drawLine(Color.White, at - other, at + other, .42f * strokeUnit)
        drawLine(Color.White, at - x, at + x, .65f * strokeUnit)
        drawLine(Color.White, at - y, at + y, .5f * strokeUnit)
    }
}
