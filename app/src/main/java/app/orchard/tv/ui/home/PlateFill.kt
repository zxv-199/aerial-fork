package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.PlateMaterial
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** An existing wallpaper image positioned in the same screen space as HomeBackground. */
internal data class PlateSample(val bitmap: Bitmap, val screen: IntSize, val shelf: Rect)

internal fun decodePlateBitmap(resources: Resources, drawable: Int): Bitmap =
    BitmapFactory.decodeResource(resources, drawable, BitmapFactory.Options().apply { inScaled = false })

/** Replace the alpha mask already on [canvas] with the material, including its edge highlights. */
internal fun paintPlateFill(
    canvas: Canvas,
    resources: Resources,
    surface: RectF,
    body: RectF,
    material: PlateMaterial,
    sample: PlateSample?,
    finish: app.orchard.tv.settings.Finish = app.orchard.tv.settings.Finish(),
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    paint.alpha = (255 * finish.opacity + 50) / 100
    val layer = canvas.saveLayer(surface, paint)
    paint.alpha = 255
    paint.xfermode = null

    val frost = (material.frost * finish.frost / 100f + (finish.frost - 100).coerceAtLeast(0) / 100f).coerceIn(0f, 1f)
    if (sample != null && (frost > 0f || material == PlateMaterial.WaterRipple)) {
        if (material == PlateMaterial.WaterRipple) {
            drawRippleBackdrop(canvas, sample, body, paint)
        } else {
            paint.shader = backdropShader(sample, body)
            paint.alpha = (255 * frost).roundToInt()
            canvas.drawRect(surface, paint)
        }
    }

    val texture = material.texture?.let { decodePlateBitmap(resources, it) }
    val colors = material.colors.map { it.toArgb() }.toIntArray()
    paint.shader = if (material.horizontalGradient) {
        LinearGradient(body.left, 0f, body.right, 0f, colors, null, Shader.TileMode.CLAMP)
    } else if (texture == null) {
        LinearGradient(0f, body.top, 0f, body.bottom, colors, null, Shader.TileMode.CLAMP)
    } else {
        val cover = maxOf(body.width() / texture.width, body.height() / texture.height)
        BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(cover, cover)
                postTranslate(body.centerX() - texture.width * cover / 2f, body.centerY() - texture.height * cover / 2f)
            })
        }
    }
    paint.alpha = material.opacity
    canvas.drawRect(surface, paint)

    when (material) {
        PlateMaterial.Tide, PlateMaterial.Sunstone, PlateMaterial.Hoarfrost, PlateMaterial.Tea,
        PlateMaterial.Horizon, PlateMaterial.Chart, PlateMaterial.Glasswork, PlateMaterial.Vermilion,
        PlateMaterial.Grooves, PlateMaterial.Lilac -> drawIllustratedFinish(canvas, surface, material)
        PlateMaterial.BlueIce, PlateMaterial.Lacquer, PlateMaterial.MistJade,
        PlateMaterial.RoseSatin, PlateMaterial.Nebula, PlateMaterial.Carbon ->
            drawStudioFinish(canvas, surface, material)
        PlateMaterial.PrismGlass, PlateMaterial.EmberGold, PlateMaterial.AbyssBlue,
        PlateMaterial.PetalSilk, PlateMaterial.EclipseGold, PlateMaterial.PeacockJade ->
            drawGlassLight(canvas, body, material, paint)
        PlateMaterial.WaterRipple -> drawRippleHighlights(canvas, body, paint)
        PlateMaterial.IridescentFilm -> {
            val colorsAtEdge = intArrayOf(0x66AA87F9, 0x00AA87F9, 0x297DF3EB, 0x00A0D2EF, 0x70FFD0AA)
            val band = body.height() * .16f
            val upper = body.bottom - band
            val tint = LinearGradient(body.left, 0f, body.right, 0f, colorsAtEdge, null, Shader.TileMode.CLAMP)
            val fade = LinearGradient(0f, upper, 0f, body.bottom, Color.TRANSPARENT, Color.WHITE, Shader.TileMode.CLAMP)
            paint.shader = ComposeShader(tint, fade, PorterDuff.Mode.DST_IN)
            canvas.drawRect(body.left, upper, body.right, body.bottom, paint)
        }
        else -> Unit
    }

    if (finish.blend > 0) {
        fun tint(offset: Int) = Color.HSVToColor(floatArrayOf((finish.hue + offset) % 360f, .72f, 1f))
        paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom,
            intArrayOf(tint(0), tint(36), tint(82)), null, Shader.TileMode.CLAMP)
        paint.alpha = 255 * finish.blend / 100
        canvas.drawRect(surface, paint)
    }
    canvas.restoreToCount(layer)
    texture?.recycle()
}

/** Reflections are baked inside the same material mask, so light still follows a different rim. */
private fun drawGlassLight(canvas: Canvas, body: RectF, material: PlateMaterial, paint: Paint) {
    // Normalized ellipses let the reflections extend softly beyond the nominal plate body.
    val layer = canvas.save()
    canvas.translate(body.left, body.top)
    canvas.scale(body.width(), body.height())
    fun light(x: Float, y: Float, rx: Float, ry: Float, argb: Int) {
        val checkpoint = canvas.save()
        canvas.translate(x, y)
        canvas.scale(rx, ry)
        paint.shader = RadialGradient(0f, 0f, 1f, argb, argb and 0xFFFFFF, Shader.TileMode.CLAMP)
        canvas.drawRect(-1f, -1f, 1f, 1f, paint)
        canvas.restoreToCount(checkpoint)
    }
    when (material) {
        PlateMaterial.PrismGlass -> {
            light(.08f, .08f, .42f, .84f, 0x8400DCFF.toInt())
            light(.51f, 1.07f, .43f, .40f, 0x88856BFF.toInt())
            light(.96f, .52f, .33f, .84f, 0x77FF39B4)
        }
        PlateMaterial.EmberGold -> {
            light(.5f, 1.15f, .55f, .62f, 0xB8FF6E19.toInt())
            light(.12f, 0f, .31f, .43f, 0x97FFBE5B.toInt())
            light(.88f, 0f, .31f, .43f, 0x97FFBE5B.toInt())
        }
        PlateMaterial.AbyssBlue -> {
            light(.42f, -.08f, .70f, .62f, 0x832DB6FF.toInt())
            light(.67f, 1.09f, .53f, .38f, 0x9D1EFFF3.toInt())
        }
        PlateMaterial.PetalSilk -> {
            light(.15f, .88f, .45f, .88f, 0x88C771FF.toInt())
            light(.50f, -.14f, .43f, .52f, 0x86FFE3DA.toInt())
            light(.87f, .72f, .38f, .92f, 0x81FF60B1.toInt())
        }
        PlateMaterial.EclipseGold -> {
            light(.50f, -.1f, .36f, .76f, 0xAAFFAB42.toInt())
            light(.50f, .99f, .46f, .22f, 0x66FAC074)
        }
        PlateMaterial.PeacockJade -> {
            light(.13f, .40f, .33f, .72f, 0x790190FC)
            light(.50f, 1.05f, .46f, .65f, 0xA109E198.toInt())
            light(.87f, .40f, .33f, .72f, 0x790190FC)
        }
        else -> Unit
    }
    canvas.restoreToCount(layer)
}

private fun PlateSample.wallpaperRect(body: RectF): RectF {
    val x = body.width() / shelf.width
    val y = body.height() / shelf.height
    val left = body.left - shelf.left * x
    val top = body.top - shelf.top * y
    return RectF(left, top, left + screen.width * x, top + screen.height * y)
}

private fun backdropShader(sample: PlateSample, body: RectF): BitmapShader {
    val image = sample.bitmap
    val wallpaper = sample.wallpaperRect(body)
    return BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply {
            setScale(wallpaper.width() / image.width, wallpaper.height() / image.height)
            postTranslate(wallpaper.left, wallpaper.top)
        })
    }
}

private fun drawRippleBackdrop(canvas: Canvas, sample: PlateSample, body: RectF, paint: Paint) {
    val wallpaper = sample.wallpaperRect(body)
    val columns = 24
    val rows = 18
    val vertices = FloatArray((columns + 1) * (rows + 1) * 2)
    val amplitude = body.height() * .055f
    var offset = 0
    for (row in 0..rows) {
        val y = wallpaper.top + row * wallpaper.height() / rows
        val band = ((y - body.top) / body.height()).coerceIn(0f, 1f)
        val strength = sin(PI * band) * amplitude
        for (column in 0..columns) {
            val x = wallpaper.left + column * wallpaper.width() / columns
            vertices[offset++] = x
            vertices[offset++] = y + (sin(column * .5 + band * 2) * strength).toFloat()
        }
    }
    paint.shader = null
    paint.alpha = 164
    canvas.drawBitmapMesh(sample.bitmap, columns, rows, vertices, 0, null, 0, paint)
}

private fun drawRippleHighlights(canvas: Canvas, body: RectF, paint: Paint) {
    val left = body.left
    val right = body.right
    val width = body.width()
    val height = body.height()
    val lower = body.top + height * .76f
    val wave = Path().apply {
        moveTo(left, lower)
        cubicTo(left + width * .19f, lower - height * .24f, left + width * .25f, lower + height * .11f, left + width * .47f, lower)
        cubicTo(left + width * .69f, lower - height * .09f, left + width * .81f, lower - height * .27f, right, lower - height * .12f)
    }
    paint.shader = LinearGradient(left, 0f, right, 0f, intArrayOf(0x0EE3F8FF, 0x4FE3F8FF, 0x00E3F8FF, 0x3DC1EFFF, 0x02B1D9E9), null, Shader.TileMode.CLAMP)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = height * .045f
    canvas.drawPath(wave, paint)
    paint.strokeWidth = height * .013f
    canvas.translate(0f, height * .023f)
    canvas.drawPath(wave, paint)
    canvas.translate(0f, -height * .023f)
}

/** A single continuous reflection across the glass and its ornaments, baked off the UI thread. */
internal fun lightPlate(canvas: Canvas, body: RectF, sample: PlateSample?, strength: Int) {
    // Finish the material and the ornament in the same light. SRC_ATOP preserves every
    // transparent pixel, including the fine spray, as well as the owner's glass opacity.
    if (sample == null || strength == 0) return
    val surface = RectF(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat())
    val coat = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        shader = backdropShader(sample, body)
        alpha = (strength * .085f).roundToInt()
    }
    canvas.drawRect(surface, coat)

    // Diffuse skylight wraps around the shoulders, with a narrower return at the lower lip.
    val height = body.height()
    val slope = minOf(body.width() * .025f, height * .21f)
    val edge = LinearGradient(body.left, body.top - slope, body.left - slope * height / body.width(),
        body.bottom, intArrayOf(0x46FFFFFF, 0x30FFFFFF, 0x00FFFFFF, 0x0008182D, 0x44041329, 0x1802223A),
        floatArrayOf(0f, .12f, .38f, .65f, .92f, 1f), Shader.TileMode.CLAMP)
    coat.alpha = strength
    coat.shader = edge
    canvas.drawRect(surface, coat)

    val light = LinearGradient(0f, body.top, 0f, body.bottom,
        intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x58FFFFFF),
        floatArrayOf(0f, .21f, .82f, 1f), Shader.TileMode.CLAMP)
    coat.shader = ComposeShader(backdropShader(sample, body), light, PorterDuff.Mode.DST_IN)
    canvas.drawRect(surface, coat)
}
