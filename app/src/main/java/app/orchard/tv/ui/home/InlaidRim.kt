package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import app.orchard.tv.settings.PlateOutline

/** The face and both bevels are derived from the same closed contour at raster size. */
internal class InlaidRim(
    private val style: PlateOutline, private val bounds: RectF, private val unit: Float,
) {
    val edge = contour(.45f)

    private fun contour(insetDp: Float): Path {
        val inset = minOf(insetDp * unit, bounds.width() * .12f, bounds.height() * .12f)
        val width = bounds.width() - 2 * inset
        val height = bounds.height() - 2 * inset
        val cap = minOf(height * .64f, width * .15f)
        return Path().apply {
            moveTo(inset + cap, inset)
            for (right in listOf(true, false)) {
                fun x(t: Float) = if (right) inset + width - cap + t * cap else inset + cap - t * cap
                fun y(t: Float) = if (right) inset + t * height else inset + (1 - t) * height
                fun point(u: Float, v: Float) = lineTo(x(u), y(v))
                fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
                    cubicTo(x(a), y(b), x(c), y(d), x(e), y(f))
                point(0f, 0f)
                when (style) {
                    PlateOutline.DecoGallery -> {
                        point(.56f, 0f); point(.56f, .07f); point(.77f, .07f)
                        point(.77f, .15f); point(1f, .29f); point(1f, .71f)
                        point(.77f, .85f); point(.77f, .93f); point(.56f, .93f)
                        point(.56f, 1f); point(0f, 1f)
                    }
                    PlateOutline.SilverTide -> {
                        curve(.56f, 0f, 1f, .13f, .93f, .35f)
                        curve(.85f, .57f, 1f, .63f, .88f, .81f)
                        curve(.75f, 1f, .40f, 1f, 0f, 1f)
                    }
                    PlateOutline.AmberStrings -> {
                        point(.48f, 0f)
                        curve(.74f, 0f, .79f, .21f, .92f, .35f)
                        curve(1.02f, .45f, 1.02f, .55f, .92f, .65f)
                        curve(.79f, .79f, .74f, 1f, .48f, 1f)
                        point(0f, 1f)
                    }
                    PlateOutline.CeladonScroll -> {
                        curve(.26f, 0f, .23f, .08f, .48f, .08f)
                        curve(.68f, .08f, .84f, .14f, .80f, .30f)
                        curve(.78f, .38f, 1f, .38f, 1f, .50f)
                        curve(1f, .62f, .78f, .62f, .80f, .70f)
                        curve(.84f, .86f, .68f, .92f, .48f, .92f)
                        curve(.23f, .92f, .26f, 1f, 0f, 1f)
                    }
                    else -> error("Unsupported inlaid rim: $style")
                }
            }
            close()
        }
    }

    fun draw(canvas: Canvas) {
        val stops = when (style) {
            PlateOutline.DecoGallery -> intArrayOf(0xFFF4D6A2.toInt(), 0xFF835C37.toInt(), 0xFFFFE3A7.toInt(), 0xFFB38C61.toInt())
            PlateOutline.SilverTide -> intArrayOf(0xFFE7FCFF.toInt(), 0xFF5896B5.toInt(), 0xFFB1E5E8.toInt(), 0xFFD8C7F3.toInt())
            PlateOutline.AmberStrings -> intArrayOf(0xFFB76B3C.toInt(), 0xFFFFD38E.toInt(), 0xFF976043.toInt(), 0xFFFFD8A0.toInt())
            PlateOutline.CeladonScroll -> intArrayOf(0xFFA4CAAF.toInt(), 0xFFFFE9AC.toInt(), 0xFF749F91.toInt(), 0xFFF4E1A2.toInt())
            else -> error("Unsupported inlaid rim: $style")
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 3.1f * unit
            color = 0xFF293136.toInt()
        }
        val bevel = contour(1.8f)
        canvas.drawPath(bevel, paint)
        paint.shader = LinearGradient(0f, 0f, bounds.width() * .50f, bounds.height(),
            stops, null, Shader.TileMode.MIRROR)
        paint.strokeWidth = 1.75f * unit
        canvas.drawPath(bevel, paint)
        paint.strokeWidth = .70f * unit
        canvas.drawPath(contour(4.4f), paint)
        if (style == PlateOutline.AmberStrings) {
            val span = bounds.width() * .32f
            val bow = minOf(bounds.height() * .065f, 5f * unit)
            for (top in listOf(true, false)) {
                val y = if (top) 1.8f * unit else bounds.height() - 1.8f * unit
                val bend = if (top) bow else -bow
                val strings = Path().apply {
                    for (start in listOf(bounds.width() * .07f, bounds.width() * .61f)) {
                        moveTo(start, y)
                        rCubicTo(span * .34f, bend * 2, span * .66f, bend * 2, span, 0f)
                    }
                }
                canvas.drawPath(strings, paint)
            }
        }
    }
}
