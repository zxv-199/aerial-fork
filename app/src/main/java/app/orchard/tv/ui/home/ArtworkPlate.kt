package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Canvas as BitmapCanvas
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect as PixelRect
import android.graphics.RectF
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.PlateArtwork
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.SceneProfiles
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.isStudio
import app.orchard.tv.R
import app.orchard.tv.wallpaper.boxBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal val ArtworkSide = 56.dp

@Composable
internal fun ArtworkPlate(
    outline: PlateOutline,
    material: PlateMaterial,
    shelf: Rect,
    referenceShelf: Rect,
    expanded: Rect,
    tileClearance: PlateClearance,
    wallpaperSample: ImageBitmap?,
    progress: () -> Float,
    scroll: () -> Float,
    collapse: Float,
    toSaver: () -> Float,
    rimFocus: State<Float>,
) {
    val resources = LocalContext.current.resources
    val density = LocalDensity.current.density
    var screen by remember { mutableStateOf(IntSize.Zero) }
    val artwork = outline.artwork
    val rasterLock = remember { Mutex() }
    val isCrystal = outline == PlateOutline.CrystalWings
    // Reuse the raster while resizing. Only wallpaper-backed glass samples the new position.
    val finish = SceneProfiles.finish.copy(weight = 100, speed = 100, glow = 100)
    val usesGlass = material.frost > 0f || material == PlateMaterial.WaterRipple || finish.frost > 100
    val sourceShelf = if (wallpaperSample == null || !usesGlass) referenceShelf else shelf
    val sourceScale = sourceShelf.width / referenceShelf.width
    val available = (minOf(referenceShelf.left, screen.width - referenceShelf.right) - 2f * density).coerceAtLeast(0f)
    val clearance = PlateClearance(tileClearance.horizontal * sourceScale, tileClearance.vertical * sourceScale)
    val outsets = outline.outsets(sourceShelf.width, clearance)
    val side = outsets?.side ?: if (artwork == null) 0f else minOf(ArtworkSide.value * density, available) * sourceScale
    val topLimit = if (artwork?.compactRim == true) 7f else 27f
    val bottomLimit = if (artwork?.compactRim == true) 8f else 16f
    val top = outsets?.top ?: artwork?.let { minOf(topLimit * density * sourceScale, sourceShelf.height * it.top / (it.bottom - it.top)) } ?: 0f
    val bottom = outsets?.bottom ?: artwork?.let { minOf(bottomLimit * density * sourceScale, sourceShelf.height * (1f - it.bottom) / (it.bottom - it.top)) } ?: 0f
    val frame by produceState<PlateRaster?>(null, resources, outline, material, sourceShelf, clearance, density, screen, wallpaperSample, finish) {
        if (screen.width <= 0 || screen.height <= 0 || sourceShelf.width <= 0f || sourceShelf.height <= 0f) return@produceState
        value = rasterLock.withLock {
            withContext(Dispatchers.Default) {
                ensureActive()
                val sample = wallpaperSample?.asAndroidBitmap()?.takeUnless {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.config == Bitmap.Config.HARDWARE
                }?.let { PlateSample(it, screen, sourceShelf) }
                val image = if (artwork == null) {
                    bakeContourFill(resources, outline, material, sourceShelf, density * sourceScale, sample, outsets, finish)
                } else {
                    bakePlateArtwork(resources, artwork, material, sourceShelf, clearance, side, top, bottom, sample, finish)
                }
                ensureActive()
                val inset = (side + clearance.horizontal) / (sourceShelf.width + 2 * side)
                val height = sourceShelf.height + top + bottom
                val opening = Rect(inset, (top + clearance.vertical) / height,
                    1f - inset, 1f - (bottom + clearance.vertical) / height)
                val (spill, track) = plateSpill(image, opening, isCrystal)
                PlateRaster(image, spill, sourceShelf.width, sourceShelf.height, side, top, bottom, outline, track)
            }
        }
    }
    val crystal = if (isCrystal || frame?.outline == PlateOutline.CrystalWings) rememberCrystalWingFrame() else null
    Canvas(Modifier.fillMaxSize().onSizeChanged { screen = it }) {
        val raster = frame ?: return@Canvas
        val distance = scroll()
        // Tall pendants must fade before the shelf expands into the incoming grid row.
        val fadeEnd = if (outsets != null) .20f else .55f
        val p = (distance / (collapse * fadeEnd).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val fade = p * p * (3f - 2f * p)
        val alpha = (1f - fade) * (1f - toSaver())
        if (alpha < .01f) return@Canvas
        val rect = if (shelf == expanded) shelf else lerp(shelf, expanded, progress().coerceIn(0f, 1f))
        val growth = if (outsets != null) 0f else 14f * density * fade
        val body = rect.translate(0f, -distance).inflate(growth)
        val xScale = body.width / raster.width
        val yScale = body.height / raster.height
        // During expansion, squeezing the ends into the viewport would push them over the apps.
        val outerSide = if (outsets != null) raster.side * xScale
            else minOf(raster.side * xScale, body.left, size.width - body.right).coerceAtLeast(0f)
        val x = (body.left - outerSide).roundToInt()
        val y = (body.top - raster.top * yScale).roundToInt()
        val w = (body.width + 2f * outerSide).roundToInt()
        val h = (body.height + (raster.top + raster.bottom) * yScale).roundToInt()
        val padX = (w * SPILL_PAD.toFloat() / (raster.spill.width - 2 * SPILL_PAD)).roundToInt()
        val padY = (h * SPILL_PAD.toFloat() / (raster.spill.height - 2 * SPILL_PAD)).roundToInt()
        drawImage(
            raster.spill, dstOffset = IntOffset(x - padX, y - padY),
            dstSize = IntSize(w + 2 * padX, h + 2 * padY), alpha = alpha, filterQuality = FilterQuality.Low,
        )
        drawImage(
            raster.image, dstOffset = IntOffset(x, y), dstSize = IntSize(w, h),
            alpha = alpha, filterQuality = FilterQuality.Low,
        )
        if (raster.outline == PlateOutline.CrystalWings) {
            val zoom = rect.width / referenceShelf.width
            crystal?.draw(this, body, alpha, zoom, available)
        }
    }
    val current = frame
    if (current != null && current.outline == outline) {
        val dx = minOf(current.side * shelf.width / current.width, shelf.left, screen.width - shelf.right)
        val dy = shelf.height / current.height
        val bounds = Rect(shelf.left - dx, shelf.top - current.top * dy,
            shelf.right + dx, shelf.bottom + current.bottom * dy)
        RimMotion(outline, current.track, bounds, shelf, rimFocus)
    }
}

private data class PlateRaster(
    val image: ImageBitmap, val spill: ImageBitmap, val width: Float, val height: Float,
    val side: Float, val top: Float, val bottom: Float, val outline: PlateOutline, val track: RimTrack,
)

private const val SPILL_PAD = 12

/** Bake the actual silhouette at low resolution. No live blur or rectangular drop shadow. */
private fun plateSpill(image: ImageBitmap, opening: Rect, crystal: Boolean): Pair<ImageBitmap, RimTrack> {
    val width = minOf(384, image.width)
    val height = (image.height * width.toFloat() / image.width).roundToInt().coerceAtLeast(1)
    val w = width + 2 * SPILL_PAD
    val h = height + 2 * SPILL_PAD
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = BitmapCanvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    val area = PixelRect(SPILL_PAD, SPILL_PAD, w - SPILL_PAD, h - SPILL_PAD)
    val frame = image.asAndroidBitmap()
    canvas.drawBitmap(frame, null, area, paint)
    val pixels = IntArray(w * h)
    out.getPixels(pixels, 0, w, 0, 0, w, h)
    val track = RimTrack(pixels, width, height, SPILL_PAD, opening, crystal)
    // Spread light from bright facets only. Normalizing by coverage avoids dark fringes.
    for (i in pixels.indices) {
        val color = pixels[i]
        val peak = maxOf(Color.red(color), Color.green(color), Color.blue(color))
        val a = Color.alpha(color) * (peak - 80).coerceAtLeast(0) / 175
        pixels[i] = Color.argb(a, Color.red(color) * a / 255, Color.green(color) * a / 255, Color.blue(color) * a / 255)
    }
    boxBlur(pixels, w, h, radius = 3, passes = 3)
    for (i in pixels.indices) {
        val color = pixels[i]
        val a = Color.alpha(color)
        if (a > 0) pixels[i] = Color.argb(a.coerceAtMost(130), Color.red(color) * 255 / a,
            Color.green(color) * 255 / a, Color.blue(color) * 255 / a)
    }
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    paint.setShadowLayer(3.5f, 0f, 2f, 0x99020816.toInt())
    canvas.drawBitmap(frame, null, area, paint)
    paint.clearShadowLayer()
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    repeat(2) { canvas.drawBitmap(frame, null, area, paint) }
    out.prepareToDraw()
    return out.asImageBitmap() to track
}

/** Space already reserved by the layout outside the enlarged app tiles and their focus ring. */
internal data class PlateClearance(val horizontal: Float, val vertical: Float)

internal data class PlateOutsets(val side: Float, val top: Float, val bottom: Float)

internal fun PlateOutline.outsets(width: Float, gap: PlateClearance): PlateOutsets? {
    if (isStudio) {
        // A fixed proportion outside the largest focused tile, including at negative clearances.
        val opening = width - 2f * gap.horizontal
        val rim = opening * .011f - gap.vertical
        val side = opening * (if (illustrated) .078f else .052f)
        return PlateOutsets(side - gap.horizontal, rim, rim)
    }
    return artwork?.takeIf { it.frameAspect > 0f }?.frameOutsets(width, gap)
}

/** Match the atlas opening to the focused row. Only the middle band grows for app names. */
internal fun PlateArtwork.frameOutsets(shelfWidth: Float, clearance: PlateClearance): PlateOutsets {
    val width = (shelfWidth - 2f * clearance.horizontal) / (right - left)
    val height = width / frameAspect
    return PlateOutsets(
        (width - shelfWidth) / 2f,
        height * top - clearance.vertical,
        height * (1f - bottom) - clearance.vertical,
    )
}

/** Use the same section boundaries for the frame and the material, including shelves with app names. */
internal fun bakePlateArtwork(
    resources: Resources, artwork: PlateArtwork, material: PlateMaterial, shelf: Rect,
    clearance: PlateClearance, side: Float, top: Float, bottom: Float, sample: PlateSample?,
    finish: Finish = Finish(),
): ImageBitmap {
    val width = shelf.width + 2f * side
    val height = shelf.height + top + bottom
    // Keep fine filaments at display resolution on a 1080p TV. Bound the raster on 4K sets.
    val scale = if (artwork.frameAspect > 0f) minOf(1f, 1920f / width, 768f / height)
        else minOf(1f, 1440f / width, 512f / height)
    val w = (width * scale).roundToInt().coerceAtLeast(4)
    val h = (height * scale).roundToInt().coerceAtLeast(4)
    val art = decodePlateBitmap(resources, artwork.drawable)
    val band = art.height / 2
    val xSource = sliceEdges(art.width, art.width * artwork.left, art.width * artwork.right)
    val ySource = sliceEdges(band, band * artwork.top, band * artwork.bottom)
    // The rim surrounds the focus area. Its outer decorative sections can contract at the
    // screen edge without stretching into the first or last app.
    val safeX = (side + clearance.horizontal).coerceIn(0f, width / 2f)
    val safeY = if (artwork.frameAspect > 0f) clearance.vertical else clearance.vertical.coerceIn(0f, shelf.height / 2f)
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

    // Prism's cut-out has straight seams in both crossings. Follow the inner glass ribbon
    // instead, mapping its curved ends in the non-stretching part of the nine-slice.
    val loop = if (artwork.drawable == R.drawable.plate_frame_prism_loop) {
        val left = xTarget[1] * .884f
        val topEdge = yTarget[1] * .79f
        val bottomEdge = h - (h - yTarget[2]) * .79f
        Path().apply {
            addRoundRect(left, topEdge, w - left, bottomEdge,
                (xTarget[1] - left) * 2.1f, yTarget[1] * 1.08f, Path.Direction.CW)
        }
    } else null
    if (loop != null) canvas.drawPath(loop, paint) else drawAtlasBand(band)
    val body = RectF(side * scale, top * scale, (side + shelf.width) * scale, (top + shelf.height) * scale)
    paintPlateFill(canvas, resources, RectF(0f, 0f, w.toFloat(), h.toFloat()), body, material, sample, finish)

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
    if (loop != null) {
        canvas.save()
        @Suppress("DEPRECATION")
        canvas.clipPath(loop, android.graphics.Region.Op.DIFFERENCE)
    }
    drawAtlasBand(0)
    if (loop != null) {
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), 0f,
            intArrayOf(0xFF5CF0FF.toInt(), 0xFF8CBAFF.toInt(), 0xFFBA8CFF.toInt(), 0xFFFF92DB.toInt()),
            null, Shader.TileMode.CLAMP)
        paint.strokeWidth = maxOf(w * .0022f, 1f)
        canvas.drawPath(loop, paint)
        paint.shader = null
        paint.color = 0xAAFFFFFF.toInt()
        paint.strokeWidth = maxOf(.6f, w * .00065f)
        canvas.drawPath(loop, paint)
    }
    canvas.restore()
    lightPlate(canvas, body, sample, finish.reflection)
    art.recycle()
    out.prepareToDraw()
    return out.asImageBitmap()
}

internal fun bakeContourFill(
    resources: Resources, outline: PlateOutline, material: PlateMaterial, shelf: Rect, density: Float, sample: PlateSample?,
    outsets: PlateOutsets? = null, finish: Finish = Finish(),
): ImageBitmap {
    val side = outsets?.side ?: 0f
    val top = outsets?.top ?: 0f
    val width = shelf.width + 2 * side
    val height = shelf.height + top + (outsets?.bottom ?: 0f)
    val scale = minOf(1f, (if (outsets == null) 1440f else 1920f) / width, 512f / height)
    val w = (width * scale).roundToInt().coerceAtLeast(1)
    val h = (height * scale).roundToInt().coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val bounds = RectF(0f, 0f, w.toFloat(), h.toFloat())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val canvas = BitmapCanvas(out)
    val rim = if (outline == PlateOutline.CrystalWings) null else InlaidRim(outline, bounds, density * scale)
    if (rim != null) canvas.drawPath(rim.edge, paint) else {
        val corner = 9f * density * scale
        canvas.drawRoundRect(bounds, corner, corner, paint)
    }
    val body = if (outsets == null) bounds else RectF(side * scale, top * scale,
        (side + shelf.width) * scale, (top + shelf.height) * scale)
    paintPlateFill(canvas, resources, bounds, body, material, sample, finish)
    rim?.draw(canvas)
    lightPlate(canvas, body, sample, finish.reflection)
    out.prepareToDraw()
    return out.asImageBitmap()
}

private fun sliceEdges(size: Int, first: Float, last: Float): IntArray {
    val start = first.roundToInt().coerceIn(1, size - 2)
    return intArrayOf(0, start, last.roundToInt().coerceIn(start + 1, size - 1), size)
}
