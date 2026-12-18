package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.Rail
import kotlin.math.roundToInt

/** Positions in shelf coordinates, independent of TV density and overall shelf zoom. */
internal class RailRow(
    val first: Float, val step: Float, val baseline: Float, val tints: List<Color>,
) {
    companion object {
        fun forShelf(grid: GridMetrics, percent: Int, tints: List<Color>): RailRow {
            val shelf = grid.shelfPlate
            val slot = grid.shelfSlot(0)
            val width = shelf.right - shelf.left
            val height = shelf.bottom - shelf.top
            val bottom = if (grid.firstGap.value > 0f) height - grid.clearanceV else
                slot.y - shelf.top + grid.shelfTileH * (.5f + percent / 200f)
            return RailRow((slot.x + grid.shelfTileW / 2 - shelf.left) / width,
                grid.shelfPitch / width, bottom / height, tints)
        }

        fun sample(width: Float, height: Float) = RailRow(.26f, .24f, .5f + minOf(.34f, .06f * width / height),
            listOf(Color(0xFFED304B), Color.Cyan, Color(0xFF9C7BFF)))
    }
}

/** A 1536-unit strip. Only the small bend in the section follows the existing focus spring. */
internal class LiveRail(
    private val rail: Rail, material: PlateMaterial, finish: Finish, private val row: RailRow, private val side: Float,
) : PlateLayer {
    private val silver = rail == Rail.Silver
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val reflection = finish.reflection / 100f
    private val opacity = finish.opacity / 100f
    private val dye = if (finish.blend > 0) finish.tintGradient(RectF(0f, 0f, 1536f, 34f)) else null
    private val blend = finish.blend / 100f
    private val metal = LinearGradient(0f, 4f, 0f, 29f,
        intArrayOf(0xfffaf9ff.toInt(), 0xffc7bccc.toInt(), 0xff928ba0.toInt(), 0xfffaf3eb.toInt(),
            0xffe4b979.toInt(), 0xff665447.toInt()), null, Shader.TileMode.CLAMP)
    private val tint = LinearGradient(0f, 0f, 1536f, 0f, material.colors.map { it.toArgb() }.toIntArray(),
        null, Shader.TileMode.CLAMP)
    private val native = material == if (silver) PlateMaterial.Palladium else PlateMaterial.Ion
    private val line = LinearGradient(0f, 0f, 1536f, 0f,
        intArrayOf(0x0025AFFF, 0xFF4598FF.toInt(), 0xFFEDFFFF.toInt(), 0xFF66CEFF.toInt(), 0x0025AFFF),
        floatArrayOf(0f, .12f, .52f, .86f, 1f), Shader.TileMode.CLAMP)
    private fun pool(rgb: Int) = RadialGradient(0f, 0f, 1f,
        intArrayOf(rgb or -0x1000000, (rgb and 0xffffff) or 0x70000000, rgb and 0xffffff),
        floatArrayOf(0f, .43f, 1f), Shader.TileMode.CLAMP)
    private val reflections = row.tints.map { pool(it.toArgb()) }
    private val hot = pool(if (silver) 0xFF9628 else 0x00FBFF)
    private val white = pool(0xFFFFFF)
    private val shade = pool(0x151528)

    private var bend = 0f
    private var halfSpan = 0f

    // Use the position of the last drawn spring, including the arched tips.
    fun heightAt(body: Rect, at: Float, bottom: Boolean): Float {
        val scale = body.width * (1f + side * 2) / 1536f
        val x = (at - body.left + body.width * side) / scale
        if (x !in 2f..1534f) return Float.NaN
        val end = minOf(x, 1536f - x)
        val focus = if (halfSpan > 0f) smooth(1f - kotlin.math.abs(x - bend) / halfSpan) else 0f
        val offset = when {
            !silver -> 22f - 21f * focus
            bottom -> 28f + 17f * focus - 48f * (1f - end / 104f).coerceAtLeast(0f).let { it * it }
            else -> 8f - 28f * (1f - end / 92f).coerceAtLeast(0f).let { it * it }
        }
        return body.top + body.height * row.baseline + scale * offset
    }

    fun draw(canvas: Canvas, body: Rect, active: Int, travel: Float, alpha: Float) {
        val scale = body.width * (1f + side * 2) / 1536f
        if (scale <= 0f || alpha <= 0f) return
        val spacing = body.width * row.step / scale
        val first = (row.first + side) * body.width / scale
        val selected = active in row.tints.indices
        val x = (first + active * spacing + travel * body.width / scale).coerceIn(95f, 1441f)
        val radius = minOf(145f, spacing * .65f, x - 65f, 1471f - x)
        bend = x
        halfSpan = if (selected) radius else 0f
        val k = alpha * opacity
        fun coat(shader: Shader, strength: Float, stroke: Float = 0f) {
            paint.shader = shader
            paint.alpha = (k * strength * 255f).roundToInt().coerceIn(0, 255)
            paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth = stroke
        }
        fun light(u: Float, v: Float, rx: Float, ry: Float, shader: Shader, strength: Float) {
            canvas.save()
            canvas.translate(u, v)
            canvas.scale(rx, ry)
            coat(shader, strength)
            canvas.drawCircle(0f, 0f, 1f, paint)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(body.left - body.width * side, body.top + body.height * row.baseline)
        canvas.scale(scale, scale)
        val y = if (silver) 8f else 22f
        light(768f, y + 16f, 767f, 34f, shade, if (silver) .59f else .32f)
        path.rewind()
        if (silver) {
            path.moveTo(2f, -20f)
            path.quadTo(35f, 8f, 92f, 8f)
            path.lineTo(1444f, 8f)
            path.quadTo(1501f, 8f, 1534f, -20f)
            path.quadTo(1504f, 27f, 1432f, 28f)
            if (selected) {
                path.lineTo(x + radius, 28f)
                path.cubicTo(x + radius * .52f, 28f, x + radius * .35f, 45f, x, 45f)
                path.cubicTo(x - radius * .35f, 45f, x - radius * .52f, 28f, x - radius, 28f)
            }
            path.lineTo(104f, 28f)
            path.quadTo(32f, 27f, 2f, -20f)
            path.close()
            coat(metal, 1f)
            canvas.drawPath(path, paint)
            coat(tint, if (native) .28f else .88f)
            canvas.drawPath(path, paint)
            if (dye != null) {
                coat(dye, blend)
                canvas.drawPath(path, paint)
            }
            canvas.save()
            canvas.clipPath(path)
            for (i in reflections.indices) {
                light(first + i * spacing, 14f, spacing * .49f, 34f, reflections[i], .77f * reflection)
            }
            if (selected) {
                light(x, 28f, radius, 52f, hot, .98f)
                light(x, 30f, radius * .71f, 23f, white, 1f)
            }
            canvas.restore()
            coat(metal, 1f, 1.5f)
            canvas.drawPath(path, paint)
        } else {
            path.moveTo(0f, y)
            if (selected) {
                path.lineTo(x - radius, y)
                path.cubicTo(x - radius * .5f, y, x - radius * .64f, 1f, x, 1f)
                path.cubicTo(x + radius * .64f, 1f, x + radius * .5f, y, x + radius, y)
            }
            path.lineTo(1536f, y)
            for (stroke in 1..4) {
                coat(tint, .072f, stroke * 5f)
                canvas.drawPath(path, paint)
            }
            coat(if (native) line else tint, 1f, if (native) 2.2f else 3.6f)
            canvas.drawPath(path, paint)
            if (dye != null) {
                coat(dye, blend, 3.6f)
                canvas.drawPath(path, paint)
            }
        }
        for (i in reflections.indices) {
            light(first + i * spacing, y + (if (silver) 23f else 1f), spacing * .61f, 30f,
                reflections[i], reflection * .38f)
        }
        if (selected) {
            val at = if (silver) 45f else 2f
            light(x, at, radius * 1.32f, 50f, hot, .65f)
            light(x, at, radius * .73f, 10f, hot, .92f)
            if (silver) light(x, 35f, radius * .53f, 12f, white, .9f)
            light(x, at, radius * .51f, 3.8f, white, 1f)
        }
        canvas.restore()
    }
}
