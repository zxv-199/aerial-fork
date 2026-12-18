package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Color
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateArtwork
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.SceneProfiles
import app.orchard.tv.ui.components.rememberImageBlend
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.wallpaper.boxBlur
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal fun ArtworkPlate(
    outline: PlateOutline,
    material: PlateMaterial,
    shelf: Rect,
    referenceShelf: Rect,
    expanded: Rect,
    tileClearance: PlateClearance,
    wallpaperSample: ImageBitmap?,
    moving: Boolean,
    progress: () -> Float,
    scroll: () -> Float,
    collapse: Float,
    toSaver: () -> Float,
    rimFocus: RimFocus,
    weather: AtmospherePainter? = null,
) {
    val resources = LocalContext.current.resources
    var screen by remember { mutableStateOf(IntSize.Zero) }
    val artwork = outline.artwork
    val rasterLock = remember { Mutex() }
    // Reuse the raster while resizing. Only wallpaper-backed glass samples the new position.
    val finish = SceneProfiles.finish.copy(weight = 100, speed = 100, glow = 100)
    val usesGlass = material.frost > 0f || finish.frost > 100
    val sourceShelf = if (wallpaperSample == null || !usesGlass || moving) referenceShelf else shelf
    val sourceScale = sourceShelf.width / referenceShelf.width
    val clearance = PlateClearance(tileClearance.horizontal * sourceScale, tileClearance.vertical * sourceScale)
    val (side, top, bottom) = artwork.frameOutsets(sourceShelf.width, clearance, sourceShelf.height)
    val row = rimFocus.row.takeIf { artwork.rail != null }
    val frame by produceState<PlacedPlate?>(null, resources, outline, material, sourceShelf, clearance, screen, wallpaperSample, moving, finish, row) {
        if (screen.width <= 0 || screen.height <= 0 || sourceShelf.width <= 0f || sourceShelf.height <= 0f) return@produceState
        if (artwork.rail != null && row != null) {
            value = PlacedPlate(outline, shelf, LiveRail(artwork.rail, material, finish, row, side / sourceShelf.width))
            return@produceState
        }
        rasterLock.withLock {
            var pending: ImageBitmap? = null
            var glow: ImageBitmap? = null
            try {
                val raster = withContext(Dispatchers.Default) {
                    ensureActive()
                    val sample = wallpaperSample?.asAndroidBitmap()?.takeUnless {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.config == Bitmap.Config.HARDWARE
                    }?.let { PlateSample(it, screen, shelf, moving) }
                    val image = bakePlateArtwork(resources, artwork, material, sourceShelf, clearance,
                        side, top, bottom, sample, finish, coroutineContext.job)
                    pending = image
                    ensureActive()
                    val inset = (side + clearance.horizontal) / (sourceShelf.width + 2 * side)
                    val height = sourceShelf.height + top + bottom
                    val shift = artwork.shift * (1f - 2 * inset)
                    val opening = Rect(inset + shift, (top + clearance.vertical) / height,
                        1f - inset + shift, 1f - (bottom + clearance.vertical) / height)
                    val (spill, track) = plateSpill(image, opening, sample?.light?.mean ?: .5f)
                    glow = spill
                    ensureActive()
                    image.prepareToDraw()
                    spill.prepareToDraw()
                    PlateRaster(image, spill, sourceShelf.width, sourceShelf.height, side, top, bottom, outline, track)
                }
                value = PlacedPlate(outline, shelf, raster)
                pending = null
                glow = null
            } finally {
                // Only buffers that never reached Compose can be recycled immediately.
                pending?.asAndroidBitmap()?.recycle()
                glow?.asAndroidBitmap()?.recycle()
            }
        }
    }
    val fadeDistance = (collapse * .2f).coerceAtLeast(1f)
    val distance by remember(scroll, fadeDistance) {
        derivedStateOf { scroll().coerceAtMost(fadeDistance) }
    }
    val blend = rememberImageBlend(frame, Motion.PlateMs)
    val current = blend.current
    SideEffect { current?.place(outline, shelf) }
    val contact = remember(artwork, material, rimFocus.row, finish.reflection) {
        if (artwork.scene && rimFocus.row != null) SceneContact(rimFocus.row, material, finish.reflection) else null
    }
    val raster = current?.layer as? PlateRaster
    val scene = rimFocus.scene
    val bounds = remember(raster, shelf, outline) {
        if (raster == null || raster.outline != outline) null else {
            val sx = shelf.width / raster.width
            val sy = if (artwork.scene) sx else shelf.height / raster.height
            Rect(shelf.left - raster.side * sx, shelf.bottom - (raster.height + raster.top) * sy,
                shelf.right + raster.side * sx, shelf.bottom + raster.bottom * sy)
        }
    }
    if (weather != null) {
        val surface = remember(current, bounds, screen, shelf, outline) {
            val rail = current?.layer as? LiveRail
            when {
                screen.width <= 0 || screen.height <= 0 -> null
                bounds != null && raster != null -> WeatherSurface(bounds, screen, raster.track, outline)
                rail != null && artwork.rail != null -> WeatherSurface(shelf, screen, null, outline, rail)
                else -> null
            }
        }
        SideEffect { weather.surface = surface }
    }
    val actor = remember(scene, raster, bounds, shelf) {
        if (scene == null || raster == null || bounds == null) null
        else SceneActor(scene, raster.image, raster.track, bounds, shelf)
    }
    Canvas(Modifier.fillMaxSize().onSizeChanged { screen = it }) {
        val shown = current ?: return@Canvas
        if (distance >= fadeDistance) return@Canvas
        val p = (distance / fadeDistance).coerceAtLeast(0f)
        val fade = p * p * (3f - 2f * p)
        val alpha = (1f - fade) * (1f - toSaver())
        if (alpha < .01f) return@Canvas
        val amount = progress().coerceIn(0f, 1f)
        fun drawFrame(item: PlacedPlate, opacity: Float) {
            val base = item.shelf
            val rect = if (amount == 0f) base else lerp(base, expanded, amount)
            val body = rect.translate(0f, -distance)
            if (actor != null && item.layer === raster && amount == 0f && distance == 0f) {
                actor.drawBase(drawContext.canvas.nativeCanvas) { drawPlate(item.layer, body, opacity, rimFocus) }
            } else drawPlate(item.layer, body, opacity, rimFocus)
            val raster = item.layer as? PlateRaster
            if (contact != null && raster?.outline == outline) {
                val seat = body.bottom - body.width * clearance.vertical / sourceShelf.width
                contact.draw(drawContext.canvas.nativeCanvas, body, seat, opacity)
            }
        }
        val t = blend.progress
        if (t < 1f) blend.previous?.let { drawFrame(it, alpha * (1f - t)) }
        drawFrame(shown, alpha * t)
    }
    if (actor != null) SceneLayer(actor) { if (progress() > 0f || distance > 0f) 0f else blend.progress * (1f - toSaver()) }
    if (raster != null && raster.outline == outline) {
        val dx = minOf(raster.side * shelf.width / raster.width, shelf.left, screen.width - shelf.right)
        val dy = shelf.height / raster.height
        val bounds = Rect(shelf.left - dx, shelf.top - raster.top * dy,
            shelf.right + dx, shelf.bottom + raster.bottom * dy)
        RimMotion(outline, raster.track, bounds, shelf, rimFocus) { blend.progress * (1f - toSaver()) }
    }
}

/** Keep the outgoing frame at its last fitted size through decoding and crossfade.
 * Zoom changes for the same design can still reuse an existing raster. */
internal class PlacedPlate(private val outline: PlateOutline, initial: Rect, val layer: PlateLayer) {
    var shelf by mutableStateOf(initial)
        private set

    fun place(requested: PlateOutline, bounds: Rect) {
        if (outline == requested) shelf = bounds
    }
}

private fun DrawScope.drawPlate(raster: PlateLayer, body: Rect, alpha: Float, focus: RimFocus) {
    if (alpha < .005f) return
    if (raster is LiveRail) {
        raster.draw(drawContext.canvas.nativeCanvas, body, focus.active.value, focus.offset(), alpha)
        return
    }
    raster as PlateRaster
    val xScale = body.width / raster.width
    val yScale = if (raster.outline.artwork.scene) xScale else body.height / raster.height
    // During expansion, squeezing the ends into the viewport would push them over the apps.
    val outerSide = raster.side * xScale
    val x = (body.left - outerSide).roundToInt()
    val y = (body.bottom - (raster.height + raster.top) * yScale).roundToInt()
    val w = (body.width + 2f * outerSide).roundToInt()
    val h = ((raster.height + raster.top + raster.bottom) * yScale).roundToInt()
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
}

internal sealed interface PlateLayer

private data class PlateRaster(
    val image: ImageBitmap, val spill: ImageBitmap, val width: Float, val height: Float,
    val side: Float, val top: Float, val bottom: Float, val outline: PlateOutline, val track: RimTrack,
) : PlateLayer

private const val SPILL_PAD = 12

/** Bake the actual silhouette at low resolution. No live blur or rectangular drop shadow. */
internal fun plateSpill(image: ImageBitmap, opening: Rect, brightness: Float): Pair<ImageBitmap, RimTrack> {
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
    val track = RimTrack(pixels, width, height, SPILL_PAD, opening)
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
    // Keep a contact shadow on pale scenery; let the facets carry the edge on a dark one.
    val shadowAlpha = (88f + brightness * 118f).roundToInt()
    paint.setShadowLayer(3f + brightness, 0f, 1.7f + brightness, Color.argb(shadowAlpha, 2, 8, 22))
    canvas.drawBitmap(frame, null, area, paint)
    paint.clearShadowLayer()
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    repeat(2) { canvas.drawBitmap(frame, null, area, paint) }
    return out.asImageBitmap() to track
}

/** Space already reserved by the layout outside the enlarged app tiles and their focus ring. */
internal data class PlateClearance(val horizontal: Float, val vertical: Float)

internal data class PlateOutsets(val side: Float, val top: Float, val bottom: Float)

internal fun PlateOutline.outsets(width: Float, gap: PlateClearance, height: Float? = null) =
    artwork.frameOutsets(width, gap, height)

/** Match the atlas opening to the focused row. Only the middle band grows for app names. */
internal fun PlateArtwork.frameOutsets(shelfWidth: Float, clearance: PlateClearance, shelfHeight: Float? = null): PlateOutsets {
    val width = (shelfWidth - 2f * clearance.horizontal) / (right - left)
    val height = width / frameAspect * rimScaleY
    // Open scenes grow upwards from the seat. Never stretch the picture to fill a taller row.
    val above = if (scene && shelfHeight != null)
        maxOf(0f, height * bottom - shelfHeight + clearance.vertical)
    else height * top - clearance.vertical
    return PlateOutsets(
        (width - shelfWidth) / 2f,
        above,
        height * (1f - bottom) - clearance.vertical,
    )
}

/** Use the same section boundaries for the frame and the material, including shelves with app names. */
internal fun bakePlateArtwork(
    resources: Resources, artwork: PlateArtwork, material: PlateMaterial, shelf: Rect,
    clearance: PlateClearance, side: Float, top: Float, bottom: Float, sample: PlateSample?,
    finish: Finish = Finish(), job: Job? = null,
): ImageBitmap {
    val width = shelf.width + 2f * side
    val height = shelf.height + top + bottom
    // Keep fine filaments at display resolution on a 1080p TV. Bound the raster on 4K sets.
    val scale = minOf(1f, 1920f / width, 768f / height)
    val w = (width * scale).roundToInt().coerceAtLeast(4)
    val h = (height * scale).roundToInt().coerceAtLeast(4)
    if (artwork.rail != null) {
        // Studio thumbnails use the live curve, frozen on their central sample tile.
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val row = RailRow.sample(shelf.width, shelf.height)
        LiveRail(artwork.rail, material, finish, row, side / shelf.width).draw(BitmapCanvas(out),
            Rect(side * scale, top * scale, (side + shelf.width) * scale, (top + shelf.height) * scale), 1, 0f, 1f)
        return out.asImageBitmap()
    }
    if (artwork.scene) return bakeScene(resources, artwork, material, w, h,
        RectF(side * scale, top * scale, (side + shelf.width) * scale, (top + shelf.height) * scale),
        sample, finish, job)
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inMutable = true
        inSampleSize = if (w <= 400) 2 else 1
    }
    val mask = BitmapFactory.decodeResource(resources, artwork.mask, options)
    var trim: Bitmap? = null
    var pending: Bitmap? = null
    try {
        job?.ensureActive()
        val band = mask.height
        val xSource = sliceEdges(mask.width, mask.width * artwork.left, mask.width * artwork.right)
        val ySource = sliceEdges(band, band * artwork.top, band * artwork.bottom)
        // The rim surrounds the focus area. Its outer decorative sections can contract at the
        // screen edge without stretching into the first or last app.
        val safeX = (side + clearance.horizontal).coerceIn(0f, width / 2f)
        val safeY = clearance.vertical
        val xTarget = sliceEdges(w, safeX * scale, (width - safeX) * scale)
        val yTarget = sliceEdges(h, (top + safeY) * scale, (top + shelf.height - safeY) * scale)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        pending = out
        val canvas = BitmapCanvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val source = PixelRect()
        val target = PixelRect()
        fun drawBand(art: Bitmap) {
            for (row in 0..2) {
                for (column in 0..2) {
                    source.set(xSource[column], ySource[row], xSource[column + 1], ySource[row + 1])
                    target.set(xTarget[column], yTarget[row], xTarget[column + 1], yTarget[row + 1])
                    canvas.drawBitmap(art, source, target, paint)
                }
            }
        }

        val body = RectF(side * scale, top * scale, (side + shelf.width) * scale, (top + shelf.height) * scale)
        val surface = RectF(0f, 0f, w.toFloat(), h.toFloat())
        if (finish.opacity == 100) {
            // The nine rectangles partition the output. Mask in place to avoid a second full-size
            // layer for every picker preview and standard finish.
            paintPlateSurface(canvas, surface, body, material, sample, finish)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            drawBand(mask)
            paint.xfermode = null
        } else {
            // User opacity belongs to the combined coats. Scaling the mask instead rounds differently.
            drawBand(mask)
            paintPlateFill(canvas, surface, body, material, sample, finish)
        }

        // Treat the entire app row as protected space. Even an irregular leaf or stone shard
        // can only be drawn outside this area. The material remains visible underneath.
        job?.ensureActive()
        // This is a software canvas. No draw command retains the mask after drawBand returns.
        options.inBitmap = mask
        val detail = try {
            BitmapFactory.decodeResource(resources, artwork.drawable, options)
        } catch (_: IllegalArgumentException) {
            // Some vendor decoders reject reuse, even with identical dimensions.
            options.inBitmap = null
            BitmapFactory.decodeResource(resources, artwork.drawable, options)
        }
        trim = detail
        job?.ensureActive()
        val detailArea = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
            val left = safeX * scale
            val right = (width - safeX) * scale
            val upper = (top + clearance.vertical).coerceAtLeast(0f) * scale
            val lower = (top + shelf.height - clearance.vertical).coerceAtMost(height) * scale
            if (left < right && upper < lower) {
                addRect(left, upper, right, lower, Path.Direction.CW)
            }
        }
        canvas.save()
        canvas.clipPath(detailArea)
        drawBand(detail)
        canvas.restore()
        lightPlate(canvas, body, sample, finish.reflection)
        job?.ensureActive()
        pending = null
        return out.asImageBitmap()
    } finally {
        pending?.recycle()
        if (trim !== mask) trim?.recycle()
        mask.recycle()
    }
}

private fun sliceEdges(size: Int, first: Float, last: Float): IntArray {
    val start = first.roundToInt().coerceIn(1, size - 2)
    return intArrayOf(0, start, last.roundToInt().coerceIn(start + 1, size - 1), size)
}
