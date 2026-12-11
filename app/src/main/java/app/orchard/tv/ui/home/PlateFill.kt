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
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    val layer = canvas.saveLayer(surface, paint)
    paint.xfermode = null

    if (sample != null) {
        if (material == PlateMaterial.WaterRipple) {
            drawRippleBackdrop(canvas, sample, body, paint)
        } else {
            paint.shader = backdropShader(sample, body)
            paint.alpha = (255 * material.frost).roundToInt()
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

    canvas.restoreToCount(layer)
    texture?.recycle()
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
