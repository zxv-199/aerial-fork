package app.orchard.tv.ui.home

import android.graphics.PathMeasure
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Focus is drawn synchronously on the UI thread. Reuse its paths as focus moves along a row. */
internal class TileFocusCache {
    // The shelf and grid alternate between two sizes when the first row expands.
    private var last: TileFocus? = null
    private var previous: TileFocus? = null

    fun get(style: FocusStyle, icon: IconStyle, size: Size, dp: Float, accent: Int, weight: Int = 100): TileFocus {
        fun fits(item: TileFocus) = item.weight == weight && item.matches(style, icon, size, dp, accent)
        last?.takeIf { fits(it) }?.let { return it }
        val next = previous?.takeIf { fits(it) } ?: TileFocus(style, icon, Rect(Offset.Zero, size), dp, accent, weight)
        previous = last
        last = next
        return next
    }
}

/** Paths and shaders belong to one tile size. Only the selected tile evaluates its motion. */
internal class TileFocus(
    private val style: FocusStyle,
    private val icon: IconStyle,
    private val bounds: Rect,
    private val dp: Float,
    private val accent: Int,
    val weight: Int = 100,
) {
    fun matches(style: FocusStyle, icon: IconStyle, size: Size, dp: Float, accent: Int) =
        this.style == style && this.icon == icon && bounds.size == size && this.dp == dp && this.accent == accent

    private val width = bounds.width
    private val height = bounds.height
    private val unit = minOf(dp, height / 34f)
    private val strokeUnit = unit * weight / 100f
    private val edge = tileContour(bounds, icon, dp, 1.2f * unit)
    private val inner = tileContour(bounds, icon, dp, -1.35f * unit)
    private val clip = tileContour(bounds, icon, dp)
    private val track = Track(edge)
    private val inside = Track(inner)
    private val position = FloatArray(2)
    private val tangent = FloatArray(2)
    private val segment = Path()
    private val strand = Path()
    private val custom = FocusInk.palette(accent)
    private val ink = FocusInk.color(accent)
    private val underline = FocusInk.stops(accent)
    private val colors = when (style) {
        FocusStyle.TwinRail -> colors(0xFF64EDFF, 0xFFFF8DDE, 0xFF9EA6FF, accent)
        FocusStyle.CrystalLoop -> colors(0xFF89F4FC, 0xFFDFA0FF, 0xFFFCE7D5, accent)
        FocusStyle.OrbitDial -> colors(0xFF8BD2FF, 0xFFF9D594, 0xFFE0F5FF, accent)
        FocusStyle.SilkLoop -> colors(0xFF78F2E8, 0xFFFF9DDB, 0xFFCBB8FF, accent)
        FocusStyle.Shutter -> colors(0xFF6EF8FF, 0xFFFF63CB, 0xFFD2D1FF, accent)
        FocusStyle.Rime -> colors(0xFF8ED0FF, 0xFFEAF7FF, 0xFF9ABCFF, accent)
        FocusStyle.Caustics -> colors(0xFF63EBFF, 0xFFBC94FF, 0xFFFFD48F, accent)
        FocusStyle.Fretwork -> colors(0xFFF9B663, 0xFFFFE7B3, 0xFFFFCF89, accent)
        FocusStyle.TidalAurora -> colors(0xFF54F8DD, 0xFFA588FF, 0xFFB5EFFF, accent)
        FocusStyle.SolarCorona -> colors(0xFFFF974B, 0xFFFFCA66, 0xFFFFF0BC, accent)
        FocusStyle.FireflyArc -> colors(0xFF6DF9E7, 0xFFFF90DF, 0xFFFFDF79, accent)
        FocusStyle.Refraction -> colors(0xFF61EAFF, 0xFFADB0FF, 0xFFE7FCFF, accent)
        FocusStyle.GiltThread -> colors(0xFFEDAE5F, 0xFFFFECB2, 0xFFFFCE7C, accent)
        FocusStyle.Dew -> colors(0xFF68EACA, 0xFFECFFD7, 0xFF7DDDDC, accent)
        FocusStyle.Ribbons -> colors(0xFFFF86BA, 0xFFFFD8AB, 0xFFFFB3F1, accent)
        FocusStyle.Meteor -> colors(0xFF9D8DFF, 0xFF74EBFF, 0xFFFFACFF, accent)
        FocusStyle.Ignition -> colors(0xFFFF4233, 0xFFFF9565, 0xFFFFEADC, accent)
        else -> custom
    }
    private val first = colors.first()
    private val second = colors.getOrElse(1) { lerp(first, Color.White, .5f) }
    private val third = colors.getOrElse(2) { second }
    private val band = Brush.linearGradient(listOf(first, second, third, first), bounds.topLeft, bounds.bottomRight)
    private val ticks by lazy(LazyThreadSafetyMode.NONE) { tickPath() }
    private val frost by lazy(LazyThreadSafetyMode.NONE) { frostPaths() }
    private val meanders by lazy(LazyThreadSafetyMode.NONE) { cornerMeanders().map(::Track) }
    private val crystalSegments by lazy(LazyThreadSafetyMode.NONE) {
        List(8) { index -> Path().also { track.section(it, index / 8f + .005f, .115f) } }
    }
    private val silkPoints by lazy(LazyThreadSafetyMode.NONE) {
        Array(112) { index ->
            track.point(index / 112f, position, tangent)
            val angle = index / 112f * (8 * PI)
            SilkPoint(position[0], position[1], tangent[1], -tangent[0], sin(angle), cos(angle))
        }
    }
    private val lensBrushes by lazy(LazyThreadSafetyMode.NONE) {
        colors.map { Brush.horizontalGradient(listOf(it.copy(alpha = .2f), it, third, third.copy(alpha = .1f)), 0f, width) }
    }

    // Neutral accent presents the design palette from the reference. A chosen accent gently tints it.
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

    private class SilkPoint(
        val x: Float, val y: Float, val normalX: Float, val normalY: Float,
        val sine: Double, val cosine: Double,
    )

    fun draw(scope: DrawScope, phase: Float, entrance: Float = 1f) = with(scope) {
        val movingPoint = .11f + phase
        when (style) {
            FocusStyle.Refraction -> {
                rim(1.85f, .96f)
                repeat(2) { i ->
                    val tip = movingPoint + i * .5f
                    trace(track, tip - .15f, .15f, colors[i], 3.2f)
                    trace(track, tip - .065f, .061f, Color.White, 1.45f)
                    trace(inside, -tip, .17f, third, 1.15f)
                    sparkle(track, tip, third)
                }
            }
            FocusStyle.GiltThread -> {
                rim(1.55f, .98f)
                val span = .12f + .32f * wave(phase)
                trace(inside, movingPoint - span, span, first, 1.05f)
                trace(track, movingPoint - span * .5f, span * .5f, second, 2.3f)
                sparkle(track, movingPoint, second, 2.2f)
                sparkle(inside, movingPoint - span, first, 1.2f)
            }
            FocusStyle.Dew -> {
                rim(1.8f, .93f)
                val tide = wave(phase)
                drawPath(inner, band, alpha = .22f + tide * .54f, style = Stroke(strokeUnit))
                repeat(2) { i ->
                    val center = .16f + i * .5f
                    val reach = .035f + .18f * tide
                    trace(track, center - reach, 2 * reach, second, 1.8f)
                    sparkle(track, center + reach, first, 1.9f)
                    sparkle(track, center - reach, third, 1.9f)
                }
            }
            FocusStyle.Ribbons -> {
                rim(1.4f, .95f)
                val t = movingPoint + .04f * wave(phase * 2)
                trace(track, t, .30f, first, 2.7f)
                trace(inside, t + .23f, .30f, second, 1.75f)
                trace(track, t + .46f, .32f, third, 2.7f)
                trace(inside, t + .71f, .33f, second, 1.75f)
                sparkle(track, t + .27f, second)
                sparkle(track, t + .74f, second)
            }
            FocusStyle.Meteor -> {
                rim(1.8f, .97f)
                comet(track, movingPoint, .32f, second, 2.55f)
                repeat(6) { i ->
                    sparkle(if (i % 2 == 0) track else inside, movingPoint - .23f - i * .043f,
                        colors[i % 3], 1.52f - .17f * i)
                }
                trace(inside, movingPoint + .14f, .17f, third, 1.05f)
            }
            FocusStyle.Ignition -> {
                rim(1.65f, .98f)
                val t = movingPoint - .061f * sin(phase * 4 * PI).toFloat()
                repeat(2) { i ->
                    val lead = t + i * .5f
                    trace(track, lead - .14f, .14f, first, 3.2f)
                    trace(track, lead - .06f, .06f, third, 1.6f)
                    repeat(3) { tick -> trace(track, lead - .18f - .035f * tick, .016f, second, 2.2f) }
                }
            }
            FocusStyle.Underline -> {
                val w = width * .62f
                val h = 4f * dp
                val x = (width - w) / 2
                val y = height + 1.8f * dp
                for ((padding, opacity) in listOf(6f to .09f, 3f to .22f)) {
                    val pad = padding * dp
                    drawRoundRect(ink.copy(alpha = opacity), Offset(x - pad, y - pad / 2),
                        Size(w + 2 * pad, h + pad), CornerRadius((h + pad) / 2))
                }
                drawRoundRect(Brush.horizontalGradient(underline, x, x + w),
                    Offset(x, y), Size(w, h), CornerRadius(h / 2))
            }
            FocusStyle.Aurora -> {
                rim(2.2f, .92f)
                trace(track, phase, .22f, first, 3.2f)
                trace(track, phase + .035f, .13f, Color.White, 1.25f)
                sparkle(track, phase + .11f, Color.White, 1.4f)
            }
            FocusStyle.TidalAurora -> {
                rim(1.5f, .85f)
                comet(track, movingPoint, .36f, first, 2.4f)
                comet(inside, movingPoint + .5f, .31f, second, 1.9f)
            }
            FocusStyle.SolarCorona -> {
                rim(1.5f, .90f)
                val span = .17f + .09f * wave(phase)
                trace(track, movingPoint - span, span, first, 3.8f)
                trace(track, movingPoint - .10f, .10f, second, 2.4f)
                trace(track, movingPoint - .055f, .055f, third, 1.2f)
                sparkle(track, movingPoint, third, 2.0f)
            }
            FocusStyle.FireflyArc -> {
                rim(.95f, .83f)
                repeat(3) { i ->
                    val offset = i / 3f
                    val point = movingPoint + offset + .025f * sin(2 * PI * (phase + offset)).toFloat()
                    comet(track, point, .085f, colors[i], 1.55f)
                }
            }
            FocusStyle.TwinRail -> {
                // Opposite highlights keep both rails legible on white icons and dark glass.
                rim(1.6f, .97f)
                drawPath(inner, Color.Black, alpha = .72f, style = Stroke(2.4f * strokeUnit))
                drawPath(inner, second, alpha = .86f, style = Stroke(.95f * strokeUnit))
                comet(track, movingPoint, .23f, first, 2.25f)
                comet(inside, movingPoint + .5f, .20f, second, 1.9f)
            }
            FocusStyle.CrystalLoop -> {
                rim(2.25f, .97f)
                drawPath(inner, band, alpha = .69f, style = Stroke(.75f * strokeUnit))
                crystalSegments.forEachIndexed { index, path ->
                    val p = index / 8f
                    val light = .45f + .55f * wave(phase - p + .5f)
                    trace(path, colors[index % colors.size].copy(alpha = light),
                        if (index % 2 == 0) 2.0f else 1.4f)
                }
                sparkle(track, movingPoint, third, 1.25f)
            }
            FocusStyle.OrbitDial -> {
                rim(1.05f, .90f)
                drawPath(ticks, band, alpha = .91f, style = Stroke(.75f * strokeUnit, cap = StrokeCap.Round))
                trace(track, movingPoint - .11f, .11f, third, 1.6f)
                sparkle(track, movingPoint, first, 1.4f)
            }
            FocusStyle.SilkLoop -> {
                rim(1.10f, .80f)
                val angle = movingPoint * (8 * PI)
                val sine = sin(angle)
                val cosine = cos(angle)
                for (direction in -1..1 step 2) {
                    strand.asAndroidPath().rewind()
                    for (i in silkPoints.indices) {
                        val point = silkPoints[i]
                        val wave = (point.sine * cosine - point.cosine * sine).toFloat()
                        val sway = direction * wave * 1.25f * unit - .5f * unit
                        val px = point.x + point.normalX * sway
                        val py = point.y + point.normalY * sway
                        if (i == 0) strand.moveTo(px, py) else strand.lineTo(px, py)
                    }
                    strand.close()
                    val color = if (direction > 0f) first else second
                    drawPath(strand, color, alpha = .18f, style = Stroke(3.6f * strokeUnit))
                    drawPath(strand, color, style = Stroke(1.05f * strokeUnit))
                }
                sparkle(track, movingPoint, third, 1.35f)
            }
            FocusStyle.Shutter, FocusStyle.Rime, FocusStyle.Caustics, FocusStyle.Fretwork -> {
                val revealed = wave(phase)
                drawPath(inner, band, alpha = .64f, style = Stroke(.86f * strokeUnit))
                // Inside the tile and outside its main logo area.
                clipPath(clip) {
                    when (style) {
                        FocusStyle.Shutter -> shutters(revealed)
                        FocusStyle.Rime -> {
                            frost.forEachIndexed { index, path ->
                                val light = .22f + .74f * wave(phase - (index % 5) * .10f)
                                drawPath(path, second, alpha = light, style = Stroke(.8f * strokeUnit))
                            }
                            trace(track, .12f, .14f, first, 1.3f)
                            trace(track, .62f, .14f, first, 1.3f)
                        }
                        FocusStyle.Caustics -> caustics(revealed)
                        FocusStyle.Fretwork -> meanders.forEach { track ->
                            drawPath(track.path, second, alpha = .40f, style = Stroke(.85f * strokeUnit))
                            val head = .18f + revealed * .80f
                            trace(track, head - .18f, .18f, second, 1.35f)
                            sparkle(track, head, third, 1.25f)
                        }
                        else -> Unit
                    }
                }
            }
        }
        if (entrance > 0f && entrance < 1f) {
            val light = Color.White.copy(alpha = .82f * wave(entrance))
            trace(track, entrance * .32f - .09f, .10f, light, 1.2f)
        }
    }

    private fun wave(phase: Float) = (.5 - .5 * cos(2 * PI * phase)).toFloat()

    private fun DrawScope.comet(path: Track, head: Float, span: Float, color: Color, width: Float) {
        // Overlapping strokes give the tail a soft taper while crossing the path origin.
        trace(path, head - span, span, color.copy(alpha = .46f), width * .7f)
        trace(path, head - span * .60f, span * .60f, color, width)
        trace(path, head - span * .20f, span * .20f, lerp(color, Color.White, .65f), width * .65f)
        sparkle(path, head, color)
    }

    private fun DrawScope.rim(thickness: Float, alpha: Float) {
        drawPath(edge, Color.Black, alpha = .62f, style = Stroke((thickness + 2.3f) * strokeUnit))
        drawPath(edge, band, alpha = .22f, style = Stroke((thickness + 3.4f) * strokeUnit))
        drawPath(edge, band, alpha = alpha, style = Stroke(thickness * strokeUnit))
    }

    private fun DrawScope.trace(path: Track, start: Float, span: Float, color: Color, width: Float) {
        path.section(segment, start, span)
        trace(segment, color, width)
    }

    private fun DrawScope.trace(path: Path, color: Color, width: Float) {
        drawPath(path, color, alpha = .30f, style = Stroke((width + 2.3f) * strokeUnit, cap = StrokeCap.Round))
        drawPath(path, color, style = Stroke(width * strokeUnit, cap = StrokeCap.Round))
    }

    private fun DrawScope.sparkle(path: Track, point: Float, color: Color, radius: Float = 1.6f) {
        if (!path.point(point, position)) return
        val at = Offset(position[0], position[1])
        val r = radius * unit
        drawCircle(color.copy(alpha = .17f), r * 2.65f, at)
        drawCircle(color.copy(alpha = .55f), r * 1.55f, at)
        drawCircle(Color.White, r * .68f, at)
    }

    private fun tickPath() = Path().apply {
        repeat(56) { i ->
            if (inside.point(i / 56f, position, tangent)) {
                val x = position[0]
                val y = position[1]
                val depth = (if (i % 7 == 0) 4.2f else 2.6f) * unit
                moveTo(x, y)
                lineTo(x - tangent[1] * depth, y + tangent[0] * depth)
            }
        }
    }

    private fun DrawScope.shutters(progress: Float) {
        for (sign in listOf(1f, -1f)) {
            val x = if (sign > 0) 4f * unit else width - 4f * unit
            repeat(3) { row ->
                val y = height / 2 + (row - 1) * 5.1f * unit
                val length = (5f + 8f * progress - row) * unit
                val end = x + sign * length
                val tint = if (row == 1) third else if ((row == 0) == (sign > 0)) first else second
                val brush = Brush.horizontalGradient(listOf(tint, tint.copy(alpha = 0f)), startX = x, endX = end)
                drawLine(brush, Offset(x, y), Offset(end, y), 4.1f * unit, alpha = .24f, cap = StrokeCap.Round)
                drawLine(brush, Offset(x, y), Offset(end, y), 1.55f * unit, cap = StrokeCap.Round)
            }
        }
    }

    private fun frostPaths(): List<Path> = listOf(1f, -1f).flatMap { sign ->
        List(5) { arm ->
            val x = if (sign > 0f) 4f * unit else width - 4f * unit
            val y = if (sign > 0f) 4f * unit else height - 4f * unit
            val dx = (8f + arm * 3f) * unit
            val dy = (19f - arm * 3.1f) * unit
            Path().apply {
                moveTo(x, y)
                quadraticTo(x + sign * dx * .3f, y + sign * dy * .68f, x + sign * dx, y + sign * dy)
                for (i in 1..4) {
                    val k = i / 5f
                    val bx = x + sign * dx * (.6f * k + .4f * k * k)
                    val by = y + sign * dy * (1.36f * k - .36f * k * k)
                    val tip = (4.5f - i * .6f) * unit
                    moveTo(bx + sign * tip, by - sign * tip * .65f)
                    lineTo(bx, by)
                    lineTo(bx - sign * tip * .7f, by + sign * tip)
                }
            }
        }
    }

    private fun DrawScope.caustics(progress: Float) {
        for (i in 0..2) {
            val y = height - (4.4f + i * 1.5f) * unit
            strand.reset()
            strand.moveTo(3f * unit, y - 7f * unit)
            strand.cubicTo(width * .29f, y + 9f * unit, width * (.45f + .10f * progress),
                y - (9f + i * 4f) * unit, width - 3f * unit, y - 2f * unit)
            drawPath(strand, lensBrushes[i], style = Stroke(.9f * strokeUnit))
        }
        val x = width * (.16f + .62f * progress)
        drawCircle(third.copy(alpha = .25f), 3.2f * unit, Offset(x, height - 6f * unit))
        drawCircle(Color.White.copy(alpha = .91f), .75f * unit, Offset(x, height - 6f * unit))
    }

    private fun cornerMeanders(): List<Path> = listOf(1f, -1f).map { sign ->
        val x = if (sign > 0f) 7f * unit else width - 7f * unit
        val y = if (sign > 0f) 4.5f * unit else height - 4.5f * unit
        val pattern = floatArrayOf(26f,0f, 11f,0f, 0f,0f, 0f,12f, 12f,12f, 12f,3f, 3f,3f, 3f,9f, 9f,9f, 9f,5f, 5f,5f)
        Path().apply {
            moveTo(x + sign * pattern[0] * unit, y)
            for (i in 2 until pattern.size step 2) lineTo(x + sign * pattern[i] * unit, y + sign * pattern[i+1] * unit)
        }
    }
}
