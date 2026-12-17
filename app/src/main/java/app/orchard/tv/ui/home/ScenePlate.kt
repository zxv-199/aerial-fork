package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateArtwork
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlin.math.roundToInt

/** A scene has a single physical horizon. Its native colours already contain the matching
 * finish. Paint a different material through its silhouette only, preserving the highlights. */
internal fun bakeScene(
    resources: Resources, art: PlateArtwork, material: PlateMaterial, w: Int, h: Int, body: RectF,
    sample: PlateSample?, finish: Finish, job: Job?,
): ImageBitmap {
    val source = BitmapFactory.decodeResource(resources, art.drawable, BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = when {
            w <= 480 -> 4
            w <= 970 -> 2
            else -> 1
        }
    })
    val image = RectF(0f, h - w / art.frameAspect, w.toFloat(), h.toFloat())
    val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = (255 * finish.opacity + 50) / 100 }
    val result: Bitmap
    val canvas: Canvas
    try {
        job?.ensureActive()
        result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        canvas = Canvas(result)
        canvas.drawBitmap(source, null, image, paint)
    } finally {
        // The CPU canvas has consumed the original. Release it before allocating a material layer.
        source.recycle()
    }
    try {
        job?.ensureActive()
        val paired = PlateOutline.entries.first { it.artwork === art }.matchingMaterial
        val water = RectF(image.left, image.top + image.height() * art.bottom,
            image.right, image.bottom)
        if (paired != material || finish.blend > 0 || finish.frost != 100) {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            if (paired == material && finish.frost == 100) {
                paint.shader = finish.tintGradient(water)
                paint.alpha = finish.blend * 255 / 100
                canvas.drawRect(image, paint)
            } else {
                paint.alpha = if (paired == material) 68 else 186
                val layer = canvas.saveLayer(image, paint)
                paintPlateSurface(canvas, image, water, material, sample, finish, sampleBody = body)
                canvas.restoreToCount(layer)
            }
        }
        // Sample only ambient illumination, never lay a still video frame across the scene.
        lightPlate(canvas, body, sample, finish.reflection / 2)
        job?.ensureActive()
        return result.asImageBitmap()
    } catch (failure: Throwable) {
        result.recycle()
        throw failure
    }
}

/** One low, soft footprint per real app. Focus glints travel separately on RimTrack. */
internal class SceneContact(private val row: RailRow, material: PlateMaterial, reflection: Int) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strength = reflection * .01f
    private fun pool(rgb: Int) = RadialGradient(0f, 0f, 1f, rgb or -0x1000000,
        rgb and 0xffffff, Shader.TileMode.CLAMP)
    private val shade = pool(0x010717)
    private val lights = row.tints.mapIndexed { i, tint ->
        val palette = material.colors
        val index = ((row.first + i * row.step) * palette.lastIndex).roundToInt().coerceIn(palette.indices)
        pool(androidx.compose.ui.graphics.lerp(palette[index], tint, .42f).toArgb())
    }

    fun draw(canvas: Canvas, body: Rect, seat: Float, alpha: Float) {
        if (alpha <= 0f || strength <= 0f) return
        val pitch = row.step * body.width
        val y = body.top + body.height * row.baseline
        val depth = (seat - y).coerceIn(0f, pitch * .26f)
        val intensity = alpha * strength / (1f + depth / pitch * 5f)
        for (i in lights.indices) {
            val x = body.left + (row.first + i * row.step) * body.width
            canvas.save()
            canvas.translate(x, seat)
            canvas.scale(.54f * pitch, .064f * pitch + depth * .35f)
            paint.alpha = (intensity * 124f).roundToInt().coerceAtMost(255)
            paint.shader = shade
            canvas.drawCircle(0f, 0f, 1f, paint)
            paint.alpha = (intensity * 109f).roundToInt().coerceAtMost(255)
            paint.shader = lights[i]
            canvas.drawCircle(0f, .7f, 1.1f, paint)
            canvas.restore()
        }
    }
}
