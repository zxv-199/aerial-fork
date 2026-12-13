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
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.PlateMaterial
import kotlin.math.roundToInt
import kotlin.math.sin

/** An existing wallpaper image positioned in the same screen space as HomeBackground. */
internal data class PlateSample(val bitmap: Bitmap, val screen: IntSize, val shelf: Rect)

internal fun decodePlateBitmap(resources: Resources, drawable: Int, width: Int): Bitmap =
    BitmapFactory.decodeResource(resources, drawable, BitmapFactory.Options().apply {
        inScaled = false
        // Each picker tile is below 400 px. Decode at half resolution, preserving fine diamonds.
        inSampleSize = if (width <= 400) 2 else 1
    })

/** Replace the alpha mask already on [canvas] with the material, including its edge highlights. */
internal fun paintPlateFill(
    canvas: Canvas,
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
    if (sample != null && frost > 0f) {
        paint.shader = backdropShader(sample, body)
        paint.alpha = (255 * frost).roundToInt()
        canvas.drawRect(surface, paint)
    }

    val colors = material.colors.map { it.toArgb() }.toIntArray()
    paint.shader = if (material.horizontalGradient) {
        LinearGradient(body.left, 0f, body.right, 0f, colors, null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(0f, body.top, 0f, body.bottom, colors, null, Shader.TileMode.CLAMP)
    }
    paint.alpha = material.opacity
    canvas.drawRect(surface, paint)
    drawInclusions(canvas, surface, body, material, paint)

    if (finish.blend > 0) {
        fun tint(offset: Int) = Color.HSVToColor(floatArrayOf((finish.hue + offset) % 360f, .72f, 1f))
        paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom,
            intArrayOf(tint(0), tint(36), tint(82)), null, Shader.TileMode.CLAMP)
        paint.alpha = 255 * finish.blend / 100
        canvas.drawRect(surface, paint)
    }
    canvas.restoreToCount(layer)
}

/** Pigment and specks live in the material band, clipped by the actual inside edge of each rim. */
private fun drawInclusions(canvas: Canvas, bounds: RectF, body: RectF, material: PlateMaterial, paint: Paint) {
    val w = body.width()
    val h = body.height()
    val unit = minOf(w / 1060f, h / 140f)
    paint.alpha = 255
    fun glow(u: Float, v: Float, rx: Float, ry: Float, color: Int) {
        canvas.save()
        canvas.translate(body.left + u * w, body.top + v * h)
        canvas.scale(rx * w, ry * h)
        paint.shader = RadialGradient(0f, 0f, 1f, color, color and 0xffffff, Shader.TileMode.CLAMP)
        canvas.drawRect(-1f, -1f, 1f, 1f, paint)
        canvas.restore()
    }
    when (material) {
        PlateMaterial.Snow -> {
            glow(.5f, 0f, .55f, .45f, 0x6855BDFF)
            glow(.5f, 1f, .58f, .52f, 0x604DA9FF)
        }
        PlateMaterial.Merlot -> {
            glow(.5f, 1.08f, .34f, .36f, 0x9DCC320A.toInt())
            glow(.5f, 0f, .56f, .38f, 0x72A0190D)
            return
        }
        PlateMaterial.Polar -> {
            glow(.22f, .92f, .36f, .55f, 0x8913E4B8.toInt())
            glow(.85f, .08f, .26f, .59f, 0x9A974BFF.toInt())
            // Tilt translucent shafts of light. A soft falloff keeps them continuous on 4K.
            repeat(26) { i ->
                val x = body.left + w * ((i % 7) * .173f + (i / 7) * .021f)
                val y = body.top + h * (.3f + .17f * sin(i * 1.8f))
                val hue = if (i % 4 == 0) 0x378666FF else 0x243CFFD6
                canvas.save()
                canvas.translate(x, y)
                canvas.skew(-.46f, 0f)
                canvas.scale(w * (.015f + .008f * (i % 3)), h * .7f)
                paint.shader = RadialGradient(0f, 0f, 1f, hue, hue and 0x00ffffff, Shader.TileMode.CLAMP)
                canvas.drawRect(-1f, -1f, 1f, 1f, paint)
                canvas.restore()
            }
        }
        else -> return
    }
    // Fixed seeds keep the grain still while a slider moves.
    paint.shader = null
    val rng = kotlin.random.Random(material.id)
    repeat(if (material == PlateMaterial.Snow) 2100 else 530) {
        val u = rng.nextFloat()
        val v = rng.nextFloat()
        paint.color = Color.argb((rng.nextInt(35, 210) * (.45f + kotlin.math.abs(v - .5f))).toInt(), 205, 239, 255)
        canvas.drawCircle(bounds.width() * u, bounds.height() * v, (.28f + rng.nextFloat() * .8f) * unit, paint)
    }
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
