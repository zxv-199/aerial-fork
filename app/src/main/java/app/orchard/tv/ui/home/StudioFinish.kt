package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Paint once into the shelf raster. Thin rails use the output resolution, not a scaled bitmap. */
internal fun drawStudioRim(
    canvas: Canvas, outline: PlateOutline, bounds: RectF, density: Float, contour: (Float) -> Path,
) {
    val foil = when (outline) {
        PlateOutline.Glacier -> listOf(0xFF3B76C8, 0xFFA4FBFF, 0xFFF3FFFF, 0xFF627DE6, 0xFFBBA9FF, 0xFF86F9FF)
        PlateOutline.Kintsugi -> listOf(0xFF854012, 0xFFFFDB83, 0xFFFFF7D8, 0xFFC0813B, 0xFFFFE492, 0xFF9F6022)
        PlateOutline.Porcelain -> listOf(0xFF367F78, 0xFFAEE9C4, 0xFFFEFFF4, 0xFFE1CA89, 0xFF82E1CA, 0xFF2D8F82)
        PlateOutline.Chiffon -> listOf(0xFFC45691, 0xFFFFBDA3, 0xFFFFF5D8, 0xFFEA79AD, 0xFFF0B8FC, 0xFFE85C75)
        PlateOutline.Gravity -> listOf(0xFF7855FF, 0xFF78C2FF, 0xFFFFF5FF, 0xFFCF83FF, 0xFF6A55EB, 0xFF6CF1FF)
        PlateOutline.Velocity -> listOf(0xFF44212B, 0xFFFF3C16, 0xFFFFEDE3, 0xFFFE3723, 0xFFB32115, 0xFFFF8652)
        else -> error("No studio rim for $outline")
    }.map { it.toInt() }.toIntArray()
    val w = bounds.width()
    val h = bounds.height()
    // A 7.2-unit rail stays in the gutter even in the narrowest three-column layout.
    val unit = minOf(density, w / 740f)
    val shader = LinearGradient(0f, h, w * .32f, 0f, foil, null, Shader.TileMode.MIRROR)
    val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    fun line(path: Path, width: Float, alpha: Int, color: Int? = null) {
        brush.shader = if (color == null) shader else null
        brush.color = color ?: Color.WHITE
        brush.alpha = alpha
        brush.strokeWidth = (width * unit).coerceAtLeast(.55f)
        canvas.drawPath(path, brush)
    }
    val ratio = unit / density
    val lip = contour(2.15f * ratio)
    line(lip, 4.3f, 205, 0xFF151A2C.toInt())
    line(lip, 3.5f, 238)
    line(lip, 1.4f, 135, Color.WHITE)
    line(contour(4.7f * ratio), .76f, 202)
    val path = Path()
    val light = Paint(Paint.ANTI_ALIAS_FLAG)
    val inside = contour(3.8f * ratio)
    val margin = w * .044f
    // Reflect rail details around the horizontal centre. Keep the full area between them clear.
    repeat(2) { edge ->
        val save = canvas.save()
        if (edge == 1) canvas.rotate(180f, w / 2f, h / 2f)
        val start = minOf(h * .52f, w * .099f)
        val span = w - 2f * start
        fun x(t: Float) = start + t * span
        fun y(t: Float) = t * unit
        // Carry the top rail through the end cap. Clip facets and reflections to the bevel,
        // leaving the complete focused tile opening clear, even for a square icon mask.
        val end = canvas.save()
        canvas.clipPath(inside)
        canvas.clipRect(0f, 0f, margin, h)
        light.shader = LinearGradient(0f, 0f, margin, 0f, foil[3], foil[1] and 0xFFFFFF, Shader.TileMode.CLAMP)
        light.alpha = 162
        canvas.drawRect(0f, 0f, margin, h, light)
        when (outline) {
            PlateOutline.Glacier -> {
                val apex = margin * .87f
                repeat(7) { i ->
                    path.rewind()
                    path.moveTo(0f, i * h / 7)
                    path.lineTo(apex, h * .57f)
                    path.lineTo(0f, (i + 1) * h / 7)
                    path.close()
                    light.shader = LinearGradient(0f, 0f, apex, 0f, foil[i % 6], foil[(i + 2) % 6], Shader.TileMode.CLAMP)
                    light.alpha = if (i % 2 == 0) 192 else 74
                    canvas.drawPath(path, light)
                    line(path, .72f, 224)
                }
            }
            PlateOutline.Kintsugi -> {
                path.rewind()
                path.moveTo(margin * .53f, y(2f))
                path.lineTo(margin * .53f, h * .33f)
                path.lineTo(margin * .87f, h * .5f)
                path.lineTo(margin * .53f, h * .67f)
                path.lineTo(margin * .53f, h - y(2f))
                path.moveTo(margin * .53f, h * .33f)
                path.lineTo(margin * .19f, h * .5f)
                path.lineTo(margin * .53f, h * .67f)
                line(path, 3.4f, 185, foil[0])
                line(path, 1.35f, 255)
                light.shader = null
                light.color = foil[2]
                canvas.drawCircle(margin * .53f, h * .5f, y(3.6f), light)
            }
            PlateOutline.Porcelain, PlateOutline.Chiffon, PlateOutline.Gravity -> {
                val silk = outline == PlateOutline.Chiffon
                val orbit = outline == PlateOutline.Gravity
                repeat(if (silk) 7 else 3) { i ->
                    val offset = if (silk) .1f * i else .17f * i
                    val at = margin * (.3f + offset)
                    path.rewind()
                    path.moveTo(margin * 1.18f, h * .025f)
                    path.cubicTo(at, h * .1f, if (silk) margin - at else at, h * .37f,
                        if (orbit) at else margin * (.85f - offset), h * .5f)
                    path.cubicTo(if (silk) margin - at else at, h * .63f, at, h * .9f, margin * 1.18f, h * .975f)
                    line(path, if (i == 0) 2.1f else .86f, 238 - 16 * i)
                }
                if (orbit) {
                    light.shader = RadialGradient(margin * .47f, h / 2f, y(10f), foil[2], foil[4] and 0xFFFFFF, Shader.TileMode.CLAMP)
                    light.alpha = 255
                    canvas.drawCircle(margin * .47f, h / 2f, y(10f), light)
                    light.shader = null
                    light.color = foil[2]
                    canvas.drawCircle(margin * .47f, h / 2f, y(3.4f), light)
                }
            }
            PlateOutline.Velocity -> repeat(5) { i ->
                val row = (.29f + .115f * i) * h
                path.rewind()
                path.moveTo(margin * .41f, row)
                path.lineTo(margin * .82f, row - h * .09f)
                line(path, 5.5f, 198, foil[0])
                line(path, 3.4f, 255, foil[1])
                line(path, 1f, 230, foil[2])
            }
            else -> Unit
        }
        canvas.restoreToCount(end)
        light.shader = null
        when (outline) {
            PlateOutline.Glacier -> {
                repeat(26) { i ->
                    val a = x(i / 26f)
                    val b = x((i + 1) / 26f)
                    val v = y(if (i % 3 == 0) 6.6f else 4.8f)
                    path.rewind()
                    path.moveTo(a, y(.8f))
                    path.lineTo(b, y(1.1f))
                    path.lineTo(a + (b - a) * .35f, v)
                    path.close()
                    light.shader = LinearGradient(a, 0f, b, v, foil[i % 6], foil[(i + 2) % 6], Shader.TileMode.CLAMP)
                    light.alpha = 175
                    canvas.drawPath(path, light)
                    line(path, .48f, 221)
                }
            }
            PlateOutline.Kintsugi -> {
                repeat(4) { i ->
                    val at = x(.108f + i * .256f)
                    path.rewind()
                    path.moveTo(at - y(29f), y(2f))
                    path.lineTo(at - y(8f), y(5.5f))
                    path.lineTo(at, y(3.8f))
                    path.lineTo(at + y(7f), y(6.7f))
                    path.lineTo(at + y(38f), y(2f))
                    line(path, 1.1f, 250)
                    canvas.drawCircle(at, y(3.7f), y(2.4f), light.apply { color = foil[2] })
                }
            }
            PlateOutline.Gravity, PlateOutline.Chiffon, PlateOutline.Porcelain -> {
                val orbit = outline == PlateOutline.Gravity
                val silk = outline == PlateOutline.Chiffon
                val turns = if (orbit) 1.5f else if (silk) 3f else 5f
                repeat(if (silk) 5 else 3) { i ->
                    path.rewind()
                    for (j in 0..180) {
                        val t = j / 180f
                        val wave = sin(PI * (2 * turns * t + i * .37f)) * sin(PI * t)
                        val dy = 4.1f + (if (orbit) 2.7f else 2.15f) * wave.toFloat()
                        if (j == 0) path.moveTo(x(t), y(dy)) else path.lineTo(x(t), y(dy))
                    }
                    line(path, if (i == 0 && silk) 2.7f else .64f, if (i == 0) 234 else 149)
                }
            }
            PlateOutline.Velocity -> {
                for (t in listOf(.06f, .77f)) {
                    repeat(7) { i ->
                        val p = x(t) + i * y(6f)
                        path.rewind()
                        path.moveTo(p, y(1f))
                        path.lineTo(p - y(3f), y(6f))
                        line(path, 2.65f, 245 - 21 * i, foil[1])
                    }
                }
                path.rewind()
                path.moveTo(x(.32f), y(4.1f))
                path.lineTo(x(.68f), y(4.1f))
                line(path, 2f, 255, foil[1])
            }
            else -> Unit
        }
        // Soft pools of reflected light are confined to the metal lip.
        for (t in listOf(.045f, .41f, .88f)) {
            val spot = canvas.save()
            canvas.translate(x(t), y(2.45f))
            canvas.scale(if (outline == PlateOutline.Gravity) 3f else 8f, 1f)
            light.shader = RadialGradient(0f, 0f, y(4.2f), foil[2], foil[1] and 0xFFFFFF, Shader.TileMode.CLAMP)
            light.alpha = 235
            canvas.drawCircle(0f, 0f, y(4.2f), light)
            canvas.restoreToCount(spot)
        }
        canvas.restoreToCount(save)
    }
}

/** Texture coordinates follow the visible surface, including a frame's non-stretching ends. */
internal fun drawStudioFinish(canvas: Canvas, area: RectF, material: PlateMaterial) {
    val w = area.width()
    val h = area.height()
    val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    val path = Path()
    val seed = Random(material.id)
    val u = minOf(w / 780f, h / 96f)
    fun glaze(color: Int, x: Float, y: Float, radius: Float) {
        brush.shader = RadialGradient(w * x, h * y, h * radius, color, color and 0xFFFFFF, Shader.TileMode.CLAMP)
        canvas.drawRect(area, brush)
    }
    when (material) {
        PlateMaterial.BlueIce -> {
            glaze(0x8866FFFF.toInt(), .2f, .06f, 2f)
            glaze(0x6CB98BFF, .84f, .84f, 1.6f)
            repeat(36) { i ->
                val x = w * i / 33f
                val end = x - h * (.16f + seed.nextFloat() * .9f)
                path.rewind()
                path.moveTo(x, 0f)
                path.lineTo(x + w * .064f, 0f)
                path.lineTo(end, h)
                path.close()
                brush.shader = LinearGradient(x, 0f, end, h, 0x38E2FFFF, 0x030586BE, Shader.TileMode.CLAMP)
                canvas.drawPath(path, brush)
            }
        }
        PlateMaterial.Lacquer -> {
            glaze(0x756A421C, .41f, .96f, 1.7f)
            brush.shader = null
            brush.style = Paint.Style.STROKE
            repeat(10) { i ->
                val start = (i + .3f) * w / 10
                var x = start
                path.rewind()
                path.moveTo(x, 0f)
                repeat(17) { j ->
                    x += (seed.nextFloat() - .62f) * h * .28f
                    val y = (j + 1) * h / 17f
                    path.lineTo(x, y)
                    if (j % 5 == 1) {
                        path.rLineTo(h * .064f, h * .045f)
                        path.rLineTo(h * .026f, h * .11f)
                        path.moveTo(x, y)
                    }
                }
                brush.color = 0x54CC792B
                brush.strokeWidth = 2.2f * u
                canvas.drawPath(path, brush)
                brush.color = 0xCEFFF0A0.toInt()
                brush.strokeWidth = .66f * u
                canvas.drawPath(path, brush)
            }
        }
        PlateMaterial.MistJade, PlateMaterial.RoseSatin -> {
            val jade = material == PlateMaterial.MistJade
            val color = if (jade) 0x48D1FFDC else 0x64FFE3B4
            repeat(if (jade) 24 else 7) {
                glaze(color, seed.nextFloat(), seed.nextFloat() * 1.4f - .2f, if (jade) .25f + seed.nextFloat() else 1.24f)
            }
            brush.style = Paint.Style.STROKE
            repeat(38) { i ->
                path.rewind()
                val y = h * i / 29f
                path.moveTo(0f, y)
                path.cubicTo(.22f * w, y - h * .94f, .32f * w, h - y * .45f, w * .62f, y * .67f)
                path.cubicTo(.84f * w, y * .42f - .32f * h, w * .83f, y + h * .36f, w, y)
                brush.shader = null
                brush.color = if (jade) 0x18ECFFE5 else if (i % 8 < 4) 0x2BFFE3C1 else 0x1B632450
                brush.strokeWidth = if (jade) .45f * u else 1.65f * u
                canvas.drawPath(path, brush)
            }
        }
        PlateMaterial.Nebula -> {
            glaze(0x885922E3.toInt(), .29f, .05f, 2f)
            glaze(0x723C9BDB, .75f, .99f, 2.8f)
            brush.shader = null
            repeat(550) { i ->
                val x = seed.nextFloat() * w
                val y = seed.nextFloat() * h
                val size = if (i % 27 == 0) 1.25f else .28f + seed.nextFloat() * .50f
                brush.color = Color.argb(seed.nextInt(70, 243), 212, 230, 255)
                canvas.drawCircle(x, y, size * u, brush)
                if (size > 1) {
                    brush.strokeWidth = .46f * u
                    canvas.drawLine(x - 3 * u, y, x + 3 * u, y, brush)
                    canvas.drawLine(x, y - 3 * u, x, y + 3 * u, brush)
                }
            }
        }
        PlateMaterial.Carbon -> {
            val pitch = (u * 3.2f).coerceAtLeast(1.5f)
            brush.shader = LinearGradient(0f, 0f, pitch, pitch, 0x02B5CFFF, 0x4597A2B5, Shader.TileMode.REPEAT)
            canvas.drawRect(area, brush)
            brush.shader = LinearGradient(0f, pitch, pitch, 0f, 0x1A172235, 0x88000000.toInt(), Shader.TileMode.REPEAT)
            canvas.drawRect(area, brush)
            glaze(0x95C82B0C.toInt(), 0f, .7f, 1.3f)
            glaze(0x95C82B0C.toInt(), 1f, .3f, 1.3f)
        }
        else -> return
    }
    brush.style = Paint.Style.FILL
    brush.color = Color.WHITE
    brush.shader = LinearGradient(0f, 0f, 0f, h,
        intArrayOf(0x7AFFFFFF, 0x14FFFFFF, 0x00000000, 0x27091124, 0x55FFFFFF),
        floatArrayOf(0f, .14f, .43f, .88f, 1f), Shader.TileMode.CLAMP)
    canvas.drawRect(area, brush)
}
