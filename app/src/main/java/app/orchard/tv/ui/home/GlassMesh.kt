package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The liquid-glass lens of `com.kyant.backdrop.effects.lens` (Kyant0/AndroidLiquidGlass, Apache-2.0)
 * worked without `RenderEffect`: that shader needs Android 12 and AGSL needs 13, while this app runs
 * down to 5.0. The same rounded-rect SDF and `circleMap` falloff are evaluated on the CPU for a grid
 * of vertices, each pushed along the SDF gradient, and the wallpaper is drawn through that grid with
 * `Canvas.drawVertices` — a GPU-warped copy of the picture behind the glass, at any API level.
 *
 * The colour split is three passes: red drawn as it is, green and blue offset a little further and
 * added on top, which is what the shader's seven-sample `chromaticAberration` does.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal class GlassMesh(private val bitmap: Bitmap) {

    private val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

    private val paints = Array(3) { channel ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = this@GlassMesh.shader
            colorFilter = ColorMatrixColorFilter(ColorMatrix(channelMatrix(channel)))
            blendMode = if (channel == 0) BlendMode.SRC_OVER else BlendMode.PLUS
            isFilterBitmap = true
        }
    }

    private var cells = 0
    private var verts = FloatArray(0)
    private var texs = FloatArray(0)
    private var indices = ShortArray(0)

    /**
     * Draws the glass ring of [size] at the draw scope's origin, its top-left corner sitting at
     * [texOrigin] on [bitmap] (in bitmap pixels, [texScale] bitmap pixels a screen pixel).
     * [band] is how deep the lens reaches in from the rim, [amount] how far it pushes the picture,
     * [dispersion] how far the colour split reaches apart.
     */
    fun DrawScope.drawMesh(
        texOrigin: Offset,
        texScale: Float,
        corner: Float,
        band: Float,
        amount: Float,
        dispersion: Float,
    ) {
        if (band <= 0f || amount <= 0f) return
        build(cells = 26)

        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        for (channel in 0..2) {
            val spread = when (channel) {
                0 -> amount * (1f - dispersion)
                1 -> amount
                else -> amount * (1f + dispersion)
            }
            fill(verts, texs, w, h, corner, band, spread, texOrigin, texScale)
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawVertices(
                    Canvas.VertexMode.TRIANGLES,
                    (cells + 1) * (cells + 1),
                    verts, 0,
                    texs, 0,
                    null, 0,
                    indices, 0,
                    indices.size,
                    paints[channel],
                )
            }
        }
    }

    /** The ring the mesh is drawn in: everything but the middle, so the artwork stays sharp. */
    fun DrawScope.clipRing(corner: Float, band: Float, draw: DrawScope.() -> Unit) {
        val outer = androidx.compose.ui.graphics.Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
                )
            )
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = band,
                    top = band,
                    right = size.width - band,
                    bottom = size.height - band,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        (corner - band * 0.35f).coerceAtLeast(1f),
                        (corner - band * 0.35f).coerceAtLeast(1f),
                    ),
                )
            )
        }
        clipPath(outer) { draw() }
    }

    private fun paint() {
        for (p in paints) p.alpha = 255
    }

    private fun build(cells: Int) {
        if (this.cells == cells) return
        this.cells = cells
        val n = cells + 1
        val count = n * n
        verts = FloatArray(count * 2)
        texs = FloatArray(count * 2)
        val tris = ShortArray(cells * cells * 6)
        var t = 0
        for (y in 0 until cells) {
            for (x in 0 until cells) {
                val i = y * n + x
                tris[t++] = i.toShort()
                tris[t++] = (i + 1).toShort()
                tris[t++] = (i + n).toShort()
                tris[t++] = (i + 1).toShort()
                tris[t++] = (i + n + 1).toShort()
                tris[t++] = (i + n).toShort()
            }
        }
        indices = tris
    }

    /**
     * Fills the vertex and texture arrays for one channel: the position is pushed along the SDF
     * gradient by the same curve the shader uses, the texture coordinate stays where the pixel is.
     */
    private fun fill(
        verts: FloatArray,
        texs: FloatArray,
        w: Float,
        h: Float,
        corner: Float,
        band: Float,
        amount: Float,
        texOrigin: Offset,
        texScale: Float,
    ) {
        val n = cells + 1
        val hw = w * 0.5f
        val hh = h * 0.5f
        val radius = min(corner, min(hw, hh))
        val gradRadius = min(radius * 1.5f, min(hw, hh))
        var k = 0
        for (gy in 0 until n) {
            val py = h * gy / cells
            for (gx in 0 until n) {
                val px = w * gx / cells
                val cx = px - hw
                val cy = py - hh
                val sd = sdRoundedRect(cx, cy, hw, hh, radius)
                var dx = 0f
                var dy = 0f
                if (-sd < band) {
                    val d = circleMap(1f - (-sd) / band) * amount
                    val g = gradSdRoundedRect(cx, cy, hw, hh, gradRadius)
                    val len = hypot(g.first, g.second)
                    if (len > 1e-4f) {
                        // depth: pull towards the middle as well as along the rim, as the shader does
                        val nx = g.first / len + cx / max(hypot(cx, cy), 1e-4f)
                        val ny = g.second / len + cy / max(hypot(cx, cy), 1e-4f)
                        val nl = hypot(nx, ny)
                        if (nl > 1e-4f) {
                            dx = d * nx / nl
                            dy = d * ny / nl
                        }
                    }
                }
                verts[k] = px + dx
                verts[k + 1] = py + dy
                texs[k] = (texOrigin.x + px) * texScale
                texs[k + 1] = (texOrigin.y + py) * texScale
                k += 2
            }
        }
    }

    private fun channelMatrix(channel: Int): FloatArray {
        val m = FloatArray(20)
        m[channel * 5 + channel] = 1f
        m[18] = 1f // alpha
        return m
    }

    private fun sign(v: Float): Float = when {
        v > 0f -> 1f
        v < 0f -> -1f
        else -> 0f
    }

    private fun sdRoundedRect(x: Float, y: Float, hw: Float, hh: Float, r: Float): Float {
        val cx = abs(x) - (hw - r)
        val cy = abs(y) - (hh - r)
        val outside = hypot(max(cx, 0f), max(cy, 0f)) - r
        val inside = min(max(cx, cy), 0f)
        return outside + inside
    }

    private fun gradSdRoundedRect(x: Float, y: Float, hw: Float, hh: Float, r: Float): Pair<Float, Float> {
        val cx = abs(x) - (hw - r)
        val cy = abs(y) - (hh - r)
        return if (cx >= 0f || cy >= 0f) {
            val nx = max(cx, 0f)
            val ny = max(cy, 0f)
            val len = hypot(nx, ny)
            if (len < 1e-4f) 0f to 0f else sign(x) * nx / len to sign(y) * ny / len
        } else {
            val gx = if (cy <= cx) 1f else 0f
            sign(x) * gx to sign(y) * (1f - gx)
        }
    }

    private fun circleMap(x: Float): Float = 1f - sqrt((1f - x * x).coerceAtLeast(0f))
}

