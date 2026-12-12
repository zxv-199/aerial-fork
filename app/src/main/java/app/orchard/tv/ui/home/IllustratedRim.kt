package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import app.orchard.tv.settings.PlateOutline
import kotlin.math.PI
import kotlin.math.sin

/** One short-lived brush per raster. All coordinates below are in a 1000-unit-wide design space. */
internal class InlayInk(val canvas: Canvas, val height: Float) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val scratch = Path()

    private fun paint(color: Long, width: Float, shader: Shader? = null): Paint {
        pen.shader = shader
        pen.color = color.toInt()
        pen.style = if (width > 0f) Paint.Style.STROKE else Paint.Style.FILL
        pen.strokeWidth = width
        return pen
    }

    fun path(color: Long, width: Float = 0f, build: Path.() -> Unit) {
        scratch.rewind()
        scratch.build()
        canvas.drawPath(scratch, paint(color, width))
    }

    fun line(x: Float, y: Float, x2: Float, y2: Float, color: Long, width: Float = 1f) =
        canvas.drawLine(x, y, x2, y2, paint(color, width))

    fun dot(x: Float, y: Float, radius: Float, color: Long, width: Float = 0f) =
        canvas.drawCircle(x, y, radius, paint(color, width))

    fun glow(x: Float, y: Float, r: Float, color: Long) {
        val shader = RadialGradient(x, y, r, color.toInt(), color.toInt() and 0xFFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint(0xFFFFFFFF, 0f, shader))
    }

    fun wash(vararg colors: Long) {
        val shader = LinearGradient(0f, 0f, 0f, height, colors.map { it.toInt() }.toIntArray(), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 1000f, height, paint(0xFFFFFFFF, 0f, shader))
    }

    fun glint(x: Float, y: Float, radius: Float, color: Long) {
        glow(x, y, radius, color)
        line(x - radius, y, x + radius, y, color, .65f)
        line(x, y - radius * .75f, x, y + radius * .75f, color, .65f)
        dot(x, y, radius * .17f, 0xFFFFFFFF)
    }

    inline fun at(x: Float, y: Float, angle: Float = 0f, block: InlayInk.() -> Unit) {
        val saved = canvas.save()
        canvas.translate(x, y)
        if (angle != 0f) canvas.rotate(angle)
        block()
        canvas.restoreToCount(saved)
    }

    fun leaf(x: Float, y: Float, angle: Float, length: Float, breadth: Float, color: Long, vein: Long) {
        at(x, y, angle) {
            path(color) {
                moveTo(0f, 0f)
                cubicTo(.24f * length, -breadth, .57f * length, -breadth, length, 0f)
                quadTo(.43f * length, breadth * .58f, 0f, 0f)
            }
            path(vein, .65f) {
                moveTo(0f, 0f)
                quadTo(.38f * length, -breadth * .43f, length, 0f)
            }
        }
    }
}

private class Foil(val shadow: Long, val mid: Long, val shine: Long, val flash: Long)

private fun PlateOutline.foil() = when (this) {
    PlateOutline.Moonbay -> Foil(0xFF084C68, 0xFF3DE9E6, 0xFFDAFFFB, 0xFFFFD383)
    PlateOutline.Monarch -> Foil(0xFF591D08, 0xFFED812D, 0xFFFFF0A0, 0xFFFFB450)
    PlateOutline.IceLace -> Foil(0xFF39549D, 0xFF9CEBFF, 0xFFFFFFFF, 0xFFC5CCFF)
    PlateOutline.Bamboo -> Foil(0xFF183C24, 0xFF90BD70, 0xFFEDFFB6, 0xFFE9BD6F)
    PlateOutline.Afterglow -> Foil(0xFF301065, 0xFFFF48C7, 0xFFFFDAFA, 0xFF52EEFF)
    PlateOutline.Compass -> Foil(0xFF502A1A, 0xFFD49C54, 0xFFFFF2BD, 0xFF6DE4DE)
    PlateOutline.RoseWindow -> Foil(0xFF4C175C, 0xFFFF72AC, 0xFFFFDFAB, 0xFFBA90FF)
    PlateOutline.Auspice -> Foil(0xFF621A0D, 0xFFE59632, 0xFFFFEFB5, 0xFFFFB238)
    PlateOutline.Vinyl -> Foil(0xFF20232D, 0xFF879BB8, 0xFFFFFFFF, 0xFF8DE6FC)
    PlateOutline.Wisteria -> Foil(0xFF433268, 0xFFB586FF, 0xFFFFE1FB, 0xFF91EDD4)
    else -> error("Missing inlay for $this")
}

internal fun drawIllustratedRim(
    canvas: Canvas, outline: PlateOutline, bounds: RectF, density: Float, contour: (Float) -> Path,
) {
    val scale = bounds.width() / 1000f
    val h = bounds.height() / scale
    val foil = outline.foil()
    val enamel = LinearGradient(0f, 0f, bounds.width() * .22f, bounds.height() * .22f,
        longArrayOf(foil.mid, foil.shine, foil.flash, foil.shadow, foil.mid, foil.shine)
            .map { it.toInt() }.toIntArray(), null, Shader.TileMode.MIRROR)
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    fun edge(offset: Float, width: Float, color: Long? = null) {
        stroke.shader = if (color == null) enamel else null
        stroke.color = (color ?: 0xFFFFFFFF).toInt()
        stroke.strokeWidth = (width * scale).coerceAtLeast(.55f)
        canvas.drawPath(contour(offset * scale / density), stroke)
    }
    edge(2.7f, 5.3f, foil.shadow)
    edge(2.4f, 3.5f)
    edge(1.6f, .8f, 0xB0FFFFFF)
    edge(6.1f, 1.05f)
    val layer = canvas.save()
    canvas.clipPath(contour(1.8f * scale / density))
    canvas.scale(scale, scale)
    val ink = InlayInk(canvas, h)
    // The shelf reserves 67.47 units on each side and 9.51 above and below the focused row.
    repeat(2) { i ->
        val end = canvas.save()
        if (i == 1) canvas.scale(-1f, 1f, 500f, h / 2)
        canvas.clipRect(0f, 0f, 66f, h)
        ink.endpiece(outline, foil)
        canvas.restoreToCount(end)
        val rail = canvas.save()
        if (i == 1) canvas.rotate(180f, 500f, h / 2)
        canvas.clipRect(0f, 0f, 1000f, 9f)
        ink.rail(outline, foil)
        canvas.restoreToCount(rail)
    }
    canvas.restoreToCount(layer)
}

private fun InlayInk.rail(outline: PlateOutline, foil: Foil) {
    when (outline) {
        PlateOutline.Vinyl -> repeat(196) { i ->
            val x = 71f + i * 4.4f
            val wave = sin(i * .22) + sin(i * .53) + sin(i * .12)
            line(x, 2f, x, 5f + wave.toFloat(), foil.flash, 1.6f)
        }
        PlateOutline.Compass -> repeat(145) { i ->
            val x = 68f + 6f * i
            line(x, 2.6f, x, if (i % 6 == 0) 8f else 5f, foil.shine, .9f)
        }
        PlateOutline.RoseWindow, PlateOutline.Auspice, PlateOutline.IceLace -> repeat(35) { i ->
            val x = 75f + 25f * i
            val radius = if (i % 4 == 1) 6f else 3f
            path(if (i % 2 == 0) foil.flash else foil.shine) {
                moveTo(x - radius, 4.7f); lineTo(x, 2f); lineTo(x + radius, 4.7f); lineTo(x, 7.4f); close()
            }
        }
        PlateOutline.Afterglow -> repeat(3) { i ->
            val x = 89f + i * 14
            line(x, 1f, x - 5f, 7.5f, foil.flash, 6f)
            line(1000f - x, 1f, 995f - x, 7.5f, foil.mid, 6f)
        }
        else -> repeat(2) { i ->
            path(if (i == 0) foil.shine else foil.mid, 1.15f) {
                moveTo(44f, 4.6f)
                repeat(8) { j ->
                    val x = 44f + 114f * j
                    val tilt = if ((i + j) % 2 == 0) 5f else -5f
                    cubicTo(x + 36f, 4.6f + tilt, x + 78f, 4.6f + tilt, x + 114f, 4.6f)
                }
            }
        }
    }
    for (x in listOf(92f, 500f, 908f)) {
        at(x, 4f) {
            canvas.scale(6f, 1f)
            glow(0f, 0f, 5f, 0xECFFFFFF)
        }
        glint(x, 4f, 5f, foil.shine)
    }
}

private fun InlayInk.endpiece(outline: PlateOutline, foil: Foil) {
    val h = height
    val mid = h * .5f
    // Fade fully inside the end cap. The scissor is a safety limit, never a visible seam.
    at(28f, mid) {
        canvas.scale(1f, h / 69f)
        glow(0f, 0f, 36f, foil.shadow)
    }
    // Carry the same two metal rails toward each end without stretching circular details.
    for (sign in listOf(-1f, 1f)) {
        path(foil.mid, 1.25f) {
            moveTo(67f, mid + sign * (mid - 5f))
            quadTo(27f, mid + sign * (mid - 5f), 9f, mid + sign * 12f)
        }
    }
    at(36f, mid) {
        val zoom = minOf(1f, h / 83f)
        canvas.scale(zoom, zoom)
        when (outline) {
            PlateOutline.Moonbay -> {
                glow(0f, -9f, 28f, 0xACFFCD72)
                dot(0f, -9f, 14f, 0xFFFFEDBD)
                dot(-4f, -13f, 4f, 0x28CE842E)
                repeat(5) { j ->
                    val y = j * 5.4f - 1f
                    val tip = 28f - j * 1.8f
                    path(if (j % 2 == 0) 0xFF107D8E else 0xFF0A4166) {
                        moveTo(-35f, y + 6f)
                        cubicTo(-14f, y - 19f, 5f, y + 18f, tip, y - 6f)
                        cubicTo(12f, y + 22f, -13f, y - 8f, -35f, y + 16f)
                        close()
                    }
                    path(if (j % 3 == 0) foil.flash else foil.mid, 1.3f) {
                        moveTo(-35f, y + 6f); cubicTo(-14f, y - 19f, 5f, y + 18f, tip, y - 6f)
                    }
                }
            }
            PlateOutline.Monarch -> {
                at(1f, 0f, -12f) {
                    for (sign in listOf(-1f, 1f)) at(0f, 0f) {
                        canvas.scale(sign, 1f)
                        path(0xFF381323) {
                            moveTo(0f, 2f)
                            cubicTo(0f, -12f, 16f, -26f, 24f, -25f)
                            cubicTo(28f, -23f, 25f, -4f, 16f, 0f)
                            cubicTo(29f, 5f, 17f, 22f, 9f, 19f)
                            quadTo(2f, 17f, 0f, 2f)
                        }
                        path(0xFFFF9827) {
                            moveTo(1f, 1f)
                            quadTo(5f, -13f, 21f, -21f)
                            quadTo(23f, 0f, 1f, 1f)
                        }
                        path(0xFFE35814) {
                            moveTo(1f, 2f)
                            cubicTo(29f, -6f, 11f, 33f, 1f, 2f)
                        }
                        for (i in 0..2) {
                            line(1f, 1f, 20f - i, -18f + i * 5f, 0xC560271A, .9f)
                            dot(23f - i * .55f, -19f + 6f * i, 1.1f, foil.shine)
                            dot(18f - i * 3f, 9f + i * 3.5f, 1.25f, foil.shine)
                        }
                        leaf(1f, 0f, -54f, 17f, 4.2f, foil.flash, foil.shine)
                        leaf(1f, 2f, 39f, 14f, 4f, foil.mid, foil.shine)
                        path(foil.shine, 1f) { moveTo(0f, 0f); quadTo(1f, -15f, 9f, -20f) }
                        dot(9f, -20f, 1.4f, foil.shine)
                    }
                    line(0f, -8f, 0f, 11f, foil.shine, 2.8f)
                }
            }
            PlateOutline.IceLace -> {
                glow(0f, 0f, 30f, 0xCA5DAFFF)
                repeat(6) { i -> at(0f, 0f, i * 60f) {
                    line(0f, 0f, 0f, -26f, foil.mid, 3.3f)
                    line(0f, 0f, 0f, -26f, foil.shine, 1.5f)
                    for (side in listOf(-1f, 1f)) {
                        for (y in listOf(-10f, -16f)) line(0f, y, side * 6f, y - 6f, foil.shine, 1.8f)
                        line(0f, -12f, side * 5f, -3f, foil.shine, 1.15f)
                    }
                    dot(0f, -27f, 1.9f, foil.shine)
                } }
                glint(0f, 0f, 11f, foil.shine)
            }
            PlateOutline.Bamboo -> {
                path(foil.flash, 1.6f) { moveTo(-14f, 36f); quadTo(-13f, -5f, 16f, -35f) }
                for (j in 0..3) {
                    val x = -13f + j * j * 2.2f
                    val y = 23f - 15f * j
                    leaf(x, y, -14f + j * 12f, 31f - 3 * j, 7.8f, 0xFF89BB53, foil.shine)
                    leaf(x, y, -123f - 12f * j, 21f, 6f, 0xFF3D935C, 0xFFCCED7F)
                }
                glint(10f, 10f, 5f, foil.shine)
            }
            PlateOutline.Afterglow -> {
                glow(0f, 0f, 29f, 0xDDFF2689)
                dot(0f, 0f, 23f, 0xFFFF4777)
                repeat(9) { i ->
                    val y = -18f + i * 4.5f
                    val half = kotlin.math.sqrt(23f * 23f - y * y)
                    line(-half, y, half, y, if (i < 4) 0xFFFFBF59 else foil.shadow, 1f + i * .29f)
                }
                line(-28f, 7f, 28f, 7f, foil.flash, 1.6f)
            }
            PlateOutline.Compass -> {
                dot(0f, 0f, 27f, foil.shadow)
                dot(0f, 0f, 25.2f, foil.shine, 1.6f)
                dot(0f, 0f, 23.5f, 0xFF113648)
                repeat(32) { i -> at(0f, 0f, 11.25f * i) {
                    line(0f, -23f, 0f, if (i % 4 == 0) -19f else -21f, foil.mid, .75f)
                } }
                repeat(8) { i -> at(0f, 0f, 45f * i + 22f) {
                    val r = if (i % 2 == 0) 22f else 13f
                    path(foil.shine) { moveTo(-4f, -4f); lineTo(0f, -r); lineTo(0f, 0f); close() }
                    path(foil.mid) { moveTo(4f, -4f); lineTo(0f, -r); lineTo(0f, 0f); close() }
                } }
                dot(0f, 0f, 3f, foil.flash)
            }
            PlateOutline.RoseWindow -> {
                dot(0f, 0f, 26f, 0xFF4E1958)
                dot(0f, 0f, 26f, foil.shine, 1.4f)
                repeat(10) { i -> at(0f, 0f, 36f * i) {
                    path(if (i % 2 == 0) foil.flash else foil.mid) {
                        moveTo(0f, 0f); cubicTo(-22f, -32f, 22f, -32f, 0f, 0f)
                    }
                    path(foil.shine, .95f) { moveTo(0f, 0f); cubicTo(-22f, -32f, 22f, -32f, 0f, 0f) }
                    dot(0f, -19f, 2f, 0xADFFFFFF)
                } }
                dot(0f, 0f, 6f, foil.shine)
                dot(0f, 0f, 4f, 0xFFDB145C)
            }
            PlateOutline.Auspice -> {
                repeat(3) { i -> at(-3f + 3f * i, -21f + i * 21f) {
                    canvas.scale(if (i == 1) 1f else -.74f, if (i == 1) 1f else .74f)
                    path(foil.mid, 4f) {
                        moveTo(29f, 6f)
                        cubicTo(4f, 7f, 4f, -22f, -13f, -10f)
                        cubicTo(-31f, -9f, -30f, 8f, -16f, 8f)
                        cubicTo(-5f, 8f, -5f, -5f, -14f, -3f)
                        quadTo(-19f, 0f, -14f, 2f)
                    }
                    path(foil.shine, 1.45f) {
                        moveTo(29f, 5f); cubicTo(4f, 6f, 3f, -23f, -13f, -11f)
                        cubicTo(-31f, -10f, -30f, 7f, -16f, 7f)
                    }
                } }
            }
            PlateOutline.Vinyl -> {
                dot(0f, 0f, 27f, 0xFF090B11)
                repeat(9) { i -> dot(0f, 0f, 11f + i * 2f, if (i == 8) foil.shine else 0x8867778B, .85f) }
                repeat(2) { i -> at(0f, 0f, 180f * i) {
                    path(0x65CFE5FF) { moveTo(0f, 0f); lineTo(8f, -25f); lineTo(19f, -18f); close() }
                } }
                dot(0f, 0f, 10f, foil.flash)
                dot(0f, 0f, 8.5f, foil.mid)
                dot(0f, 0f, 3.5f, foil.shadow)
            }
            PlateOutline.Wisteria -> {
                for (i in 0..2) {
                    val x = -16f + i * 16
                    val n = if (i == 1) 9 else 6
                    val y = -32f + i * 3
                    path(foil.flash, 1.3f) { moveTo(-5f, -mid); quadTo(x, -36f, x, y + n * 6) }
                    repeat(n) { j ->
                        val angle = if (j % 2 == 0) 51f else 130f
                        leaf(x, y + 6f * j, angle, 15f - j * .72f, 8f - j * .49f,
                            if ((i + j) % 2 == 0) foil.mid else 0xFFE8BDFF, foil.shine)
                    }
                }
                glint(9f, 23f, 4f, foil.shine)
            }
            else -> Unit
        }
    }
}
