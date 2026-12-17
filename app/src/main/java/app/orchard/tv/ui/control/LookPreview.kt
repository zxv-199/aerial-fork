package app.orchard.tv.ui.control

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.ui.home.PlateClearance
import app.orchard.tv.ui.home.TileFaceDrawing
import app.orchard.tv.ui.home.TileFocus
import app.orchard.tv.ui.home.bakePlateArtwork
import app.orchard.tv.ui.home.focusGlass
import app.orchard.tv.ui.home.frameOutsets
import app.orchard.tv.ui.home.paintPlateFill
import app.orchard.tv.ui.home.tileContour
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.drawGlyph
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** One shared six-strip backdrop, independent of the live wallpaper and of plate rendering. */
@Composable
internal fun rememberStudioScenery(needed: Boolean): ImageBitmap? {
    val resources = LocalContext.current.resources
    val atlas by produceState<ImageBitmap?>(null, resources, needed) {
        // Keep an already loaded atlas for immediate reverse navigation within this tab.
        if (!needed || value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            BitmapFactory.decodeResource(resources, R.drawable.studio_landscapes).asImageBitmap().apply { prepareToDraw() }
        }
    }
    return atlas
}

@Composable
internal fun Modifier.studioBackdrop(atlas: ImageBitmap?, outline: PlateOutline, wallpaper: String?): Modifier {
    val resources = LocalContext.current.resources
    if (wallpaper == null) return scenery(atlas, outline, null)
    val picture by key(wallpaper) {
        produceState<ImageBitmap?>(null, resources) {
            value = withContext(Dispatchers.Default) {
                plateRenderer.withLock {
                    val card = if (Wallpapers.resolve(wallpaper)?.kind == WallpaperKind.Builtin)
                        Wallpapers.cachedThumbnail(wallpaper) else null
                    (card ?: Wallpapers.builtinPicture(resources, wallpaper, 384, 216))?.asImageBitmap()
                }
            }
        }
    }
    return scenery(atlas, outline, picture)
}

internal fun sceneryBand(outline: PlateOutline): Int = when (outline) {
    PlateOutline.Frost, PlateOutline.Chain, PlateOutline.Aqua, PlateOutline.Crown -> 1
    PlateOutline.Onyx, PlateOutline.Lantern, PlateOutline.Ruby, PlateOutline.Rose -> 2
    PlateOutline.Aurora, PlateOutline.Wings, PlateOutline.Tide, PlateOutline.Veil -> 4
    PlateOutline.Wisteria, PlateOutline.Butterfly -> 3
    PlateOutline.Moon, PlateOutline.Sapphire, PlateOutline.Orbit, PlateOutline.Manta -> 5
    PlateOutline.Ginkgo, PlateOutline.Bamboo, PlateOutline.Peacock -> 0
    PlateOutline.Plum -> 2
    PlateOutline.Nebula -> 3
    PlateOutline.Surge -> 4
    PlateOutline.Fan -> 2
    PlateOutline.Magnolia -> 3
    PlateOutline.Speedway -> 4
    PlateOutline.Delft -> 1
    PlateOutline.Koi -> 0
    PlateOutline.Vinyl -> 2
    PlateOutline.Crane -> 5
    PlateOutline.SilverArc -> 3
    PlateOutline.Filament -> 4
    PlateOutline.Celadon -> 1
    PlateOutline.Gravity, PlateOutline.Whale, PlateOutline.Alpine, PlateOutline.Phoenix,
    PlateOutline.Transit, PlateOutline.Grove, PlateOutline.Metropolis, PlateOutline.Shatter,
    PlateOutline.Hanabi, PlateOutline.Dragons -> -1
}

private fun Modifier.scenery(atlas: ImageBitmap?, outline: PlateOutline, picture: ImageBitmap?): Modifier = drawWithCache {
    val band = sceneryBand(outline)
    val shade = Brush.verticalGradient(listOf(Color(0x1608162B), Color(0x79061124)))
    val height = (atlas?.height ?: 0) / 6
    val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
    onDrawBehind {
        if (picture != null) {
            val crop = (picture.width * size.height / size.width.coerceAtLeast(1f)).roundToInt().coerceIn(1, picture.height)
            drawImage(picture, srcOffset = IntOffset(0, (picture.height - crop) / 2),
                srcSize = IntSize(picture.width, crop), dstSize = target)
        } else if (band < 0) {
            drawRect(Color(0xFF02050A))
        } else if (atlas != null) {
            drawImage(atlas, srcOffset = IntOffset(0, band * height + 1),
                srcSize = IntSize(atlas.width, height - 2), dstSize = target)
        } else drawRect(Color(0xFF263E56))
        if (band >= 0 || picture != null) drawRect(shade)
    }
}

private class LookPlateImage(
    val bitmap: ImageBitmap,
    val centerY: Float = bitmap.height / 2f,
    val centerX: Float = bitmap.width / 2f,
    val opening: Size = Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
) {
    // Fit the entire raster (including ornaments) before measuring the usable interior.
    fun fit(size: Size): Float = minOf(
        size.width * .94f / bitmap.width,
        size.height * .94f / bitmap.height,
    )
}

private data class LookPlateKey(val outline: PlateOutline?, val material: PlateMaterial)

private val plateImages = object : LruCache<LookPlateKey, LookPlateImage>(3 * 1024 * 1024) {
    override fun sizeOf(key: LookPlateKey, value: LookPlateImage) = value.bitmap.width * value.bitmap.height * 4
}

@Volatile private var plateGeneration = 0L

internal fun trimLookPreviews() = synchronized(plateImages) {
    plateGeneration++
    plateImages.trimToSize(384 * 1024)
}

internal fun resizeLookPreviews(bytes: Int) = plateImages.resize(bytes)
internal fun releaseLookPreviews() = synchronized(plateImages) {
    plateGeneration++
    plateImages.evictAll()
}

internal suspend fun prepareLookPreview(resources: Resources, outline: PlateOutline?, material: PlateMaterial) {
    loadLookPlate(resources, LookPlateKey(outline, material))
}

private suspend fun loadLookPlate(resources: Resources, key: LookPlateKey): LookPlateImage {
    val generation = plateGeneration
    return plateImages.get(key) ?: withContext(Dispatchers.Default) {
        plateRenderer.withLock {
            ensureActive()
            plateImages.get(key)?.let { return@withLock it }
            val image = renderLookPlate(resources, key, coroutineContext.job)
            try {
                ensureActive()
                image.bitmap.prepareToDraw()
                ensureActive()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                image.bitmap.asAndroidBitmap().recycle()
                throw cancelled
            }
            // A memory trim can happen in the middle of a render, even without cancellation.
            synchronized(plateImages) {
                if (generation == plateGeneration) plateImages.put(key, image)
            }
            image
        }
    }
}

private val plateRenderer = Mutex()
@Composable
internal fun LookPlatePreview(
    outline: PlateOutline?,
    material: PlateMaterial,
    modifier: Modifier,
    sample: LookSelection? = null,
) {
    val resources = LocalContext.current.resources
    val key = LookPlateKey(outline, material)
    // A reused grid cell must never flash the previous page's artwork under a new name.
    val plate by key(key) {
        produceState(plateImages.get(key), resources) {
            if (value == null) value = loadLookPlate(resources, key)
        }
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val image = plate ?: return@Canvas
            val fit = image.fit(size)
            val width = (image.bitmap.width * fit).roundToInt().coerceAtLeast(1)
            val height = (image.bitmap.height * fit).roundToInt().coerceAtLeast(1)
            val left = (size.width - width) / 2
            val top = (size.height - height) / 2
            drawImage(image.bitmap, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()), dstSize = IntSize(width, height))
        }
        val frame = plate
        if (sample != null && frame != null) {
            TileSample(
                sample.iconStyle, sample.focusStyle, sample.focusAccent, Modifier.fillMaxSize(),
                frame,
            )
        }
    }
}

private fun renderLookPlate(resources: Resources, key: LookPlateKey, job: Job): LookPlateImage {
    val outline = key.outline
    val art = outline?.artwork
    if (art != null) {
        val shelf = if (art.scene) Rect(0f, 0f, 480f, 66f) else Rect(0f, 0f, 260f, 49f)
        val clearance = PlateClearance(11f, 5f)
        val edges = art.frameOutsets(shelf.width, clearance, shelf.height)
        val result = bakePlateArtwork(resources, art, key.material, shelf, clearance,
            edges.side, edges.top, edges.bottom, null, job = job)
        val opening = shelf.opening(clearance)
        return LookPlateImage(result, edges.top + shelf.height / 2f,
            result.width / 2f + art.shift * opening.width, opening)
    }
    val bounds = RectF(0f, 0f, 164f, 42f)
    val bitmap = Bitmap.createBitmap(bounds.width().toInt(), bounds.height().toInt(), Bitmap.Config.ARGB_8888)
    val canvas = BitmapCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    canvas.drawRoundRect(bounds, 8f, 8f, paint)
    paintPlateFill(canvas, bounds, bounds, key.material, null)
    return LookPlateImage(bitmap.asImageBitmap())
}

private fun Rect.opening(gap: PlateClearance) = Size(width - 2 * gap.horizontal, height - 2 * gap.vertical)

/** Keep the material and contour visible without the user's current focus overlay. */
@Composable
internal fun LookIconSample(icon: IconStyle, modifier: Modifier) {
    val resources = LocalContext.current.resources
    Box(modifier.drawWithCache {
        val width = minOf(size.width * .76f, size.height * 1.35f, 110.dp.toPx()).roundToInt()
        val height = (width * 9f / 16f).roundToInt()
        if (height < 4) return@drawWithCache onDrawBehind {}
        val face = TileFaceDrawing(null, width, height, icon, height / 61f, resources)
        val dx = (size.width - width) / 2f
        val dy = (size.height - height) / 2f
        val span = height * .56f
        onDrawBehind {
            inset(dx, dy) { face.draw(drawContext.canvas.nativeCanvas) }
            inset((size.width - span) / 2f, (size.height - span) / 2f) { drawGlyph(Glyph.Play, Color.White) }
        }
    })
}

/** Draw the existing focus effect on recognizable sample tiles without changing Home focus. */
@Composable
internal fun LookTiles(
    icon: IconStyle,
    style: FocusStyle,
    accent: Int,
    modifier: Modifier,
) = TileSample(icon, style, accent, modifier, null)

// Both layers use the original fractional coordinates. Only the focus reads the animation.
private fun Density.sampleBox(size: Size, frame: LookPlateImage?): Rect {
    val scale = frame?.fit(size) ?: 1f
    val w = if (frame == null) minOf(size.width * .76f, 53.dp.toPx()) else minOf(
        62.dp.toPx(), scale * frame.opening.width / 4.1f, scale * frame.opening.height * .76f / .57f,
    )
    val h = minOf(w * .57f, size.height * .7f)
    val center = size.height / 2f + if (frame == null) 0f else (frame.centerY - frame.bitmap.height / 2f) * scale
    val x = size.width / 2f + if (frame == null) 0f else (frame.centerX - frame.bitmap.width / 2f) * scale
    return Rect(x - w / 2, center - h / 2, x + w / 2, center + h / 2)
}

// Keep only small, static specimens on the GPU. No large buffer for a full preview.
internal fun Modifier.specimenLayer() = graphicsLayer {
    if (size.width * size.height <= 96 * 1024) compositingStrategy = CompositingStrategy.Offscreen
}

@Composable
private fun TileSample(
    icon: IconStyle,
    style: FocusStyle,
    accent: Int,
    modifier: Modifier,
    frame: LookPlateImage?,
) {
    val resources = LocalContext.current.resources
    val phase = remember { Animatable(.62f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(style, accent, reduced) {
        if (style.periodMs > 0 && !reduced && frame != null) {
            phase.snapTo(0f)
            phase.animateTo(.74f, tween(1300, easing = Motion.EaseOut))
        } else phase.snapTo(.62f)
    }
    Box(modifier) {
        val still = if (frame == null) Modifier else Modifier.specimenLayer()
        Box(Modifier.matchParentSize().then(still).drawWithCache {
            val mid = sampleBox(size, frame)
            val w = mid.width
            val h = mid.height
            val tiles = if (frame != null) listOf(
                mid.translate(-1.2f * w, 0f) to Glyph.Photo,
                mid to Glyph.Play,
                mid.translate(1.2f * w, 0f) to Glyph.Gear,
            ) else listOf(mid to Glyph.Play)
            val unit = minOf(.5f * density, h / 48f)
            val paths = tiles.map { (box, _) -> tileContour(box, icon, unit) }
            val face = if (icon.pairedOutline != null && h >= 4f)
                TileFaceDrawing(null, w.roundToInt(), h.roundToInt(), icon, unit, resources) else null
            val fill = Brush.verticalGradient(listOf(Color(0xFF434E6A), Color(0xFF202B40)), mid.top, mid.bottom)
            val glass = focusGlass(style, mid)
            onDrawBehind {
                tiles.forEachIndexed { index, (box, glyph) ->
                    if (face == null) drawPath(paths[index], fill)
                    else inset(box.left, box.top, size.width - box.right, size.height - box.bottom) {
                        face.draw(drawContext.canvas.nativeCanvas)
                    }
                    if (box == mid && glass != null) drawPath(paths[index], glass)
                    val span = box.height * .56f
                    val start = box.center - Offset(span / 2, span / 2)
                    inset(start.x, start.y, size.width - start.x - span, size.height - start.y - span) {
                        drawGlyph(glyph, Color.White)
                    }
                }
            }
        })
        Box(Modifier.matchParentSize().graphicsLayer().drawWithCache {
            val mid = sampleBox(size, frame)
            val unit = minOf(.5f * density, mid.height / 48f)
            val effect = TileFocus(resources, style, icon, Rect(Offset.Zero, mid.size), unit, accent)
            onDrawBehind {
                inset(mid.left, mid.top, size.width - mid.right, size.height - mid.bottom) {
                    effect.draw(this, phase.value)
                }
            }
        })
    }
}
