package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas as BitmapCanvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect as PixelRect
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.PlateArtwork
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun ArtworkPlate(
    outline: PlateOutline,
    material: PlateMaterial,
    shelf: Rect,
    expanded: Rect,
    tileClearance: PlateClearance,
    progress: () -> Float,
    scroll: () -> Float,
    collapse: Float,
    lift: () -> Float,
    toSaver: () -> Float,
) {
    val resources = LocalContext.current.resources
    val density = LocalDensity.current.density
    var screenWidth by remember { mutableIntStateOf(0) }
    val artwork = outline.artwork
    val crystal = if (artwork == null) rememberCrystalWingFrame() else null
    val available = minOf(shelf.left, screenWidth - shelf.right)
    val side = if (artwork != null) minOf(56f * density, (available - 2f * density).coerceAtLeast(0f)) else 0f
    val top = artwork?.let { minOf(27f * density, shelf.height * it.top / (it.bottom - it.top)) } ?: 0f
    val bottom = artwork?.let { minOf(16f * density, shelf.height * (1f - it.bottom) / (it.bottom - it.top)) } ?: 0f
    val frame by produceState<ImageBitmap?>(null, resources, outline, material, shelf, tileClearance, density, screenWidth) {
        if (screenWidth <= 0 || shelf.width <= 0f || shelf.height <= 0f) return@produceState
        value = withContext(Dispatchers.Default) {
            if (artwork == null) {
                bakeCrystalFill(resources, material, shelf, 9f * density)
            } else {
                bakePlateArtwork(resources, artwork, material, shelf, tileClearance, side, top, bottom)
            }
        }
    }
    Canvas(Modifier.fillMaxSize().onSizeChanged { screenWidth = it.width }) {
        val image = frame ?: return@Canvas
        val distance = scroll()
        val p = (distance / (collapse * .55f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val fade = p * p * (3f - 2f * p)
        val alpha = (1f - fade) * (1f - toSaver())
        if (alpha < .01f) return@Canvas
        val rect = if (shelf == expanded) shelf else lerp(shelf, expanded, progress().coerceIn(0f, 1f))
        val body = rect.translate(0f, -distance - lift()).inflate(14f * density * fade)
        val xScale = body.width / shelf.width
        val yScale = body.height / shelf.height
        val outerSide = minOf(side * xScale, body.left, size.width - body.right).coerceAtLeast(0f)
        drawImage(
            image,
            dstOffset = IntOffset((body.left - outerSide).roundToInt(), (body.top - top * yScale).roundToInt()),
            dstSize = IntSize((body.width + 2f * outerSide).roundToInt(), (body.height + (top + bottom) * yScale).roundToInt()),
            alpha = alpha, filterQuality = FilterQuality.Low,
        )
        crystal?.draw(this, body, alpha)
    }
}

/** Space already reserved by the layout outside the enlarged app tiles and their focus ring. */
internal data class PlateClearance(val horizontal: Float, val vertical: Float)

/** Both atlas halves use the same nine sections, so the glass follows the rendered inner edge. */
private fun bakePlateArtwork(
    resources: Resources, artwork: PlateArtwork, material: PlateMaterial, shelf: Rect,
    clearance: PlateClearance, side: Float, top: Float, bottom: Float,
): ImageBitmap {
    val width = shelf.width + 2f * side
    val height = shelf.height + top + bottom
    val scale = minOf(1f, 1440f / width, 512f / height)
    val w = (width * scale).roundToInt().coerceAtLeast(4)
    val h = (height * scale).roundToInt().coerceAtLeast(4)
    val art = decodePlateBitmap(resources, artwork.drawable)
    val texture = material.texture?.let { decodePlateBitmap(resources, it) }
    val band = art.height / 2
    val xSource = sliceEdges(art.width, art.width * artwork.left, art.width * artwork.right)
    val ySource = sliceEdges(band, band * artwork.top, band * artwork.bottom)
    // The rim surrounds the focus area. Its outer decorative sections can contract at the
    // screen edge without stretching into the first or last app.
    val safeX = (side + clearance.horizontal).coerceIn(0f, width / 2f)
    val safeY = clearance.vertical.coerceIn(0f, shelf.height / 2f)
    val xTarget = sliceEdges(w, (safeX * scale - 1f), ((width - safeX) * scale + 1f))
    val yTarget = sliceEdges(h, (top + safeY) * scale, (top + shelf.height - safeY) * scale)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = BitmapCanvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val source = PixelRect()
    val target = PixelRect()
    fun drawAtlasBand(offset: Int) {
        for (row in 0..2) {
            for (column in 0..2) {
                source.set(xSource[column], offset + ySource[row], xSource[column + 1], offset + ySource[row + 1])
                target.set(xTarget[column], yTarget[row], xTarget[column + 1], yTarget[row + 1])
                canvas.drawBitmap(art, source, target, paint)
            }
        }
    }

    drawAtlasBand(band)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    paint.alpha = material.opacity
    paint.shader = materialShader(
        material, texture,
        (side * scale).roundToInt(), (top * scale).roundToInt(),
        ((side + shelf.width) * scale).roundToInt(), ((top + shelf.height) * scale).roundToInt(),
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

    paint.shader = null
    paint.xfermode = null
    paint.alpha = 255
    // Treat the entire app row as protected space. Even an irregular leaf or stone shard
    // can only be drawn outside this area. The material remains visible underneath.
    val detailArea = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        val left = safeX * scale
        val right = (width - safeX) * scale
        val upper = (top + clearance.vertical).coerceAtLeast(0f) * scale
        val lower = (top + shelf.height - clearance.vertical).coerceAtMost(height) * scale
        if (left < right && upper < lower) {
            val radius = minOf(h * .075f, (lower - upper) / 2f, (right - left) / 2f)
            addRoundRect(left, upper, right, lower, radius, radius, Path.Direction.CW)
        }
    }
    canvas.save()
    canvas.clipPath(detailArea)
    drawAtlasBand(0)
    canvas.restore()
    art.recycle()
    texture?.recycle()
    out.prepareToDraw()
    return out.asImageBitmap()
}

private fun bakeCrystalFill(resources: Resources, material: PlateMaterial, shelf: Rect, radius: Float): ImageBitmap {
    val scale = minOf(1f, 1440f / shelf.width, 512f / shelf.height)
    val w = (shelf.width * scale).roundToInt().coerceAtLeast(1)
    val h = (shelf.height * scale).roundToInt().coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val texture = material.texture?.let { decodePlateBitmap(resources, it) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = material.opacity
        shader = materialShader(material, texture, 0, 0, w, h)
    }
    val corner = radius * scale
    BitmapCanvas(out).drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), corner, corner, paint)
    texture?.recycle()
    out.prepareToDraw()
    return out.asImageBitmap()
}

private fun materialShader(
    material: PlateMaterial, texture: Bitmap?, left: Int, top: Int, right: Int, bottom: Int,
): Shader {
    if (texture == null) {
        return LinearGradient(
            left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(),
            material.colors.map { it.toArgb() }.toIntArray(), null, Shader.TileMode.CLAMP,
        )
    }
    val width = (right - left).coerceAtLeast(1)
    val height = (bottom - top).coerceAtLeast(1)
    val cover = maxOf(width.toFloat() / texture.width, height.toFloat() / texture.height)
    return BitmapShader(texture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply {
            setScale(cover, cover)
            postTranslate(
                left + (width - texture.width * cover) / 2f,
                top + (height - texture.height * cover) / 2f,
            )
        })
    }
}

private fun sliceEdges(size: Int, first: Float, last: Float): IntArray {
    val start = first.roundToInt().coerceIn(1, size - 2)
    return intArrayOf(0, start, last.roundToInt().coerceIn(start + 1, size - 1), size)
}

private fun decodePlateBitmap(resources: Resources, drawable: Int): Bitmap =
    BitmapFactory.decodeResource(resources, drawable, BitmapFactory.Options().apply { inScaled = false })
