package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Hardware Canvas supports vertices from API 29. Software rendering also uses
 * the mesh so renderer tests exercise the same geometry as recent TVs. */
internal fun Canvas.canBatchRain() = !isHardwareAccelerated || Build.VERSION.SDK_INT >= 29

/** Fixed buffers per painter, flushed before reuse. Android counts floats
 * (not points) in vertexCount, and indices address pairs of coordinates. */
private class RainMesh(
    bitmap: Bitmap?, private val columns: Int, capacity: Int, private val ink: Paint,
) {
    private val points = FloatArray(capacity * columns * 4)
    private val colors = IntArray(points.size / 2)
    private val texture = if (bitmap == null) null else FloatArray(points.size)
    private val indices = ShortArray(capacity * (columns - 1) * 6).also { out ->
        var at = 0
        for (i in 0 until capacity) for (j in 0 until columns - 1) {
            val a = i * columns * 2 + j
            out[at++] = a.toShort()
            out[at++] = (a + 1).toShort()
            out[at++] = (a + columns).toShort()
            out[at++] = (a + columns).toShort()
            out[at++] = (a + 1).toShort()
            out[at++] = (a + columns + 1).toShort()
        }
    }
    private var floats = 0

    fun flush(c: Canvas) {
        if (floats == 0) return
        c.drawVertices(Canvas.VertexMode.TRIANGLES, floats, points, 0, texture, 0, colors, 0,
            indices, 0, floats / (columns * 4) * (columns - 1) * 6, ink)
        floats = 0
    }

    private fun point(x: Float, y: Float, color: Int, u: Float, v: Float) {
        val at = floats
        points[at] = x
        points[at + 1] = y
        colors[at / 2] = color
        if (texture != null) {
            texture[at] = u
            texture[at + 1] = v
        }
        floats += 2
    }

    fun sprite(c: Canvas, x: Float, y: Float, w: Float, h: Float, alpha: Int, type: Int) {
        if (floats == points.size) flush(c)
        val u = type * 64f
        val color = (alpha shl 24) or 0xFFFFFF
        point(x - w, y - h, color, u, 0f)
        point(x + w, y - h, color, u + 64f, 0f)
        point(x - w, y + h, color, u, 64f)
        point(x + w, y + h, color, u + 64f, 64f)
    }

    // All streaks are near vertical. The two outer bands supply a one-pixel
    // coverage ramp even on devices which ignore antialiasing on vertices.
    fun stroke(c: Canvas, x: Float, y: Float, endX: Float, endY: Float, width: Float, color: Int,
               pixel: Float, shift: Float = 0f) {
        val a = color ushr 24
        val dy = endY - y
        if (a == 0 || dy <= 0f) return
        if (floats == points.size) flush(c)
        val slope = (endX - x) / dy
        val stretch = sqrt(1f + slope * slope)
        val edge = .5f * (width + pixel) * stretch
        val center = .5f * abs(width - pixel) * stretch
        val rgb = color and 0xFFFFFF
        val solid = rgb or ((a * min(1f, width / pixel) * min(1f, dy / pixel)).toInt() shl 24)
        val overlap = min(width * .32f, dy * .25f)
        row(x, y - overlap, edge, center, rgb, solid, shift)
        row(endX, endY + overlap, edge, center, rgb, solid, shift)
    }

    private fun row(x: Float, y: Float, edge: Float, core: Float, clear: Int, color: Int, shift: Float) {
        val u = x - shift
        point(x - edge, y, clear, u - edge, y - 2f)
        point(x - core, y, color, u - core, y - 2f)
        point(x + core, y, color, u + core, y - 2f)
        point(x + edge, y, clear, u + edge, y - 2f)
    }
}

internal class RainStreaks(bitmap: Bitmap? = null, light: Int = 100) {
    private val lines = RainMesh(bitmap, 4, 512, Paint(Paint.FILTER_BITMAP_FLAG).apply {
        if (bitmap != null) {
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(android.graphics.Matrix().apply { setScale(960f / bitmap.width, 540f / bitmap.height) })
            }
            colorFilter = glassExposure(light)
        }
    })

    fun add(c: Canvas, x: Float, y: Float, xx: Float, yy: Float, width: Float, color: Int, pixel: Float, shift: Float = 0f) {
        lines.stroke(c, x, y, xx, yy, width, color, pixel, shift)
    }

    fun flush(c: Canvas) = lines.flush(c)
}

internal class RainSprites(atlas: Bitmap) {
    private val sprites = RainMesh(atlas, 2, 576, Paint(Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(atlas, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    })

    fun add(c: Canvas, x: Float, y: Float, w: Float, h: Float, alpha: Int, type: Int) {
        sprites.sprite(c, x, y, w, h, alpha, type)
    }

    fun flush(c: Canvas) = sprites.flush(c)
}
