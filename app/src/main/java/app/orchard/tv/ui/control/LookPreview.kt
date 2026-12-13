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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.ui.home.CrystalWingFrame
import app.orchard.tv.ui.home.PlateClearance
import app.orchard.tv.ui.home.PlateOutsets
import app.orchard.tv.ui.home.TileFocus
import app.orchard.tv.ui.home.bakePlateArtwork
import app.orchard.tv.ui.home.bakeContourFill
import app.orchard.tv.ui.home.outsets
import app.orchard.tv.ui.home.frameOutsets
import app.orchard.tv.ui.home.paintPlateFill
import app.orchard.tv.ui.home.tileContour
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.drawGlyph
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** One shared six-strip backdrop, independent of the live wallpaper and of plate rendering. */
@Composable
internal fun rememberStudioScenery(): ImageBitmap? {
    val resources = LocalContext.current.resources
    val atlas by produceState<ImageBitmap?>(null, resources) {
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
                plateRenderer.withLock { Wallpapers.builtinPicture(resources, wallpaper, 384, 216)?.asImageBitmap() }
            }
        }
    }
    return scenery(atlas, outline, picture)
}

private fun Modifier.scenery(atlas: ImageBitmap?, outline: PlateOutline, picture: ImageBitmap?): Modifier = drawWithCache {
    val band = when (outline) {
        PlateOutline.WhaleTide, PlateOutline.Moonbay, PlateOutline.Mariner, PlateOutline.Peacock -> 0
        PlateOutline.CrystalWings, PlateOutline.Glacier, PlateOutline.IceLace, PlateOutline.SilverRime, PlateOutline.SnowIce -> 1
        PlateOutline.Cloud, PlateOutline.PhoenixFlame, PlateOutline.Palace, PlateOutline.Auspice, PlateOutline.GiltFan -> 2
        PlateOutline.Wisteria, PlateOutline.ButterflyBloom, PlateOutline.RoseWindow, PlateOutline.Rosette, PlateOutline.Iris -> 3
        PlateOutline.NeonPrism, PlateOutline.ArcTraces, PlateOutline.PrismLoop, PlateOutline.Velocity -> 4
        PlateOutline.LunarCrescent, PlateOutline.StardustStream, PlateOutline.Eclipse, PlateOutline.Gravity -> 5
        else -> null
    }
    val shade = Brush.verticalGradient(listOf(Color(0x1608162B), Color(0x79061124)))
    val height = (atlas?.height ?: 0) / 6
    val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
    onDrawBehind {
        if (picture != null) {
            val crop = (picture.width * size.height / size.width.coerceAtLeast(1f)).roundToInt().coerceIn(1, picture.height)
            drawImage(picture, srcOffset = IntOffset(0, (picture.height - crop) / 2),
                srcSize = IntSize(picture.width, crop), dstSize = target)
        } else if (atlas != null && band != null) {
            drawImage(atlas, srcOffset = IntOffset(0, band * height + 1),
                srcSize = IntSize(atlas.width, height - 2), dstSize = target)
        } else drawRect(Color(0xFF263E56))
        drawRect(shade)
    }
}

private class LookPlateImage(
    val bitmap: ImageBitmap,
    val centerY: Float = bitmap.height / 2f,
    val opening: Size = Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
) {
    // Fit the entire raster (including ornaments) before measuring the usable interior.
    fun fit(size: Size, crystal: Boolean): Float = minOf(
        size.width * (if (crystal) .78f else .94f) / bitmap.width,
        size.height * .94f / bitmap.height,
    )
}

private data class LookPlateKey(val outline: PlateOutline?, val material: PlateMaterial)

private val plateImages = object : LruCache<LookPlateKey, LookPlateImage>(3 * 1024 * 1024) {
    override fun sizeOf(key: LookPlateKey, value: LookPlateImage) = value.bitmap.width * value.bitmap.height * 4
}

internal fun trimLookPreviews() = plateImages.trimToSize(384 * 1024)
internal fun resizeLookPreviews(bytes: Int) = plateImages.resize(bytes)
internal fun releaseLookPreviews() {
    plateImages.evictAll()
    crystalWings = null
}

internal suspend fun prepareLookPreview(resources: Resources, outline: PlateOutline?, material: PlateMaterial) {
    loadLookPlate(resources, LookPlateKey(outline, material))
}

private suspend fun loadLookPlate(resources: Resources, key: LookPlateKey): LookPlateImage =
    plateImages.get(key) ?: withContext(Dispatchers.Default) {
        plateRenderer.withLock {
            plateImages.get(key) ?: renderLookPlate(resources, key).also { plateImages.put(key, it) }
        }
    }

private val plateRenderer = Mutex()
@Volatile
private var crystalWings: Pair<ImageBitmap, ImageBitmap>? = null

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
    val wings by produceState(crystalWings, resources, outline) {
        if (outline == PlateOutline.CrystalWings) {
            value = withContext(Dispatchers.Default) {
                plateRenderer.withLock {
                    crystalWings ?: Pair(
                        readSmallBitmap(resources, R.drawable.crystal_wing),
                        readSmallBitmap(resources, R.drawable.crystal_clasp),
                    ).also { crystalWings = it }
                }
            }
        }
    }
    val crystal = if (outline == PlateOutline.CrystalWings) {
        remember(wings) { wings?.let { CrystalWingFrame(BitmapPainter(it.first), BitmapPainter(it.second)) } }
    } else null
    val backdrop = if (sample != null) {
        Modifier.clip(RoundedCornerShape(12.dp)).background(
            Brush.horizontalGradient(listOf(Color(0xFF172638), Color(0xFF303C58), Color(0xFF194147))),
        )
    } else Modifier
    Box(modifier.then(backdrop)) {
        Canvas(Modifier.fillMaxSize()) {
            val image = plate ?: return@Canvas
            val fit = image.fit(size, outline == PlateOutline.CrystalWings)
            val width = (image.bitmap.width * fit).roundToInt().coerceAtLeast(1)
            val height = (image.bitmap.height * fit).roundToInt().coerceAtLeast(1)
            val left = (size.width - width) / 2
            val top = (size.height - height) / 2
            drawImage(image.bitmap, dstOffset = IntOffset(left.roundToInt(), top.roundToInt()), dstSize = IntSize(width, height))
            crystal?.draw(this, Rect(left, top, left + width, top + height), 1f, .5f, left)
        }
        val frame = plate
        if (sample != null && frame != null) {
            TileSample(
                sample.iconStyle, sample.focusStyle, sample.focusAccent, Modifier.fillMaxSize(),
                frame, outline == PlateOutline.CrystalWings,
            )
        }
    }
}

private fun readSmallBitmap(resources: Resources, drawable: Int): ImageBitmap =
    BitmapFactory.decodeResource(resources, drawable, BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = 2
    }).asImageBitmap()

private fun renderLookPlate(resources: Resources, key: LookPlateKey): LookPlateImage {
    val outline = key.outline
    val art = outline?.artwork
    if (art != null) {
        val shelf = Rect(0f, 0f, 260f, 49f)
        val clearance = PlateClearance(11f, 5f)
        val edges = if (art.frameAspect > 0f) art.frameOutsets(shelf.width, clearance)
        else PlateOutsets(28f, 10f, 8f)
        val result = bakePlateArtwork(resources, art, key.material, shelf, clearance, edges.side, edges.top, edges.bottom, null)
        return LookPlateImage(result, edges.top + shelf.height / 2f, shelf.opening(clearance))
    }
    if (outline != null) {
        val shelf = Rect(0f, 0f, 304f, 44f)
        val clearance = PlateClearance(6f, 3f)
        val extra = outline.outsets(shelf.width, clearance)
        val image = bakeContourFill(resources, outline, key.material, shelf, .6f, null, extra)
        return LookPlateImage(image, opening = shelf.opening(clearance))
    }
    val bounds = RectF(0f, 0f, 164f, 42f)
    val bitmap = Bitmap.createBitmap(bounds.width().toInt(), bounds.height().toInt(), Bitmap.Config.ARGB_8888)
    val canvas = BitmapCanvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    canvas.drawRoundRect(bounds, 8f, 8f, paint)
    paintPlateFill(canvas, resources, bounds, bounds, key.material, null)
    bitmap.prepareToDraw()
    return LookPlateImage(bitmap.asImageBitmap())
}

private fun Rect.opening(gap: PlateClearance) = Size(width - 2 * gap.horizontal, height - 2 * gap.vertical)

/** Draw the existing focus effect on recognizable sample tiles without changing Home focus. */
@Composable
internal fun LookTiles(
    icon: IconStyle,
    style: FocusStyle,
    accent: Int,
    modifier: Modifier,
) = TileSample(icon, style, accent, modifier, null, false)

@Composable
private fun TileSample(
    icon: IconStyle,
    style: FocusStyle,
    accent: Int,
    modifier: Modifier,
    frame: LookPlateImage?,
    crystal: Boolean,
) {
    val phase = remember { Animatable(.62f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(style, accent, reduced) {
        if (style.periodMs > 0 && !reduced && frame != null) {
            phase.snapTo(0f)
            phase.animateTo(.74f, tween(1300, easing = Motion.EaseOut))
        } else phase.snapTo(.62f)
    }
    Box(modifier.drawWithCache {
        val scale = frame?.fit(size, crystal) ?: 1f
        val w = if (frame == null) minOf(size.width * .76f, 53.dp.toPx()) else minOf(
            62.dp.toPx(), scale * frame.opening.width / 4.1f, scale * frame.opening.height * .76f / .57f,
        )
        val h = minOf(w * .57f, size.height * .7f)
        val center = size.height / 2f + if (frame == null) 0f else (frame.centerY - frame.bitmap.height / 2f) * scale
        val mid = Rect((size.width - w) / 2, center - h / 2, (size.width + w) / 2, center + h / 2)
        val tiles = if (frame != null) listOf(
            mid.translate(-1.2f * w, 0f) to Glyph.Photo,
            mid to Glyph.Play,
            mid.translate(1.2f * w, 0f) to Glyph.Gear,
        ) else listOf(mid to Glyph.Play)
        val unit = minOf(.5f * density, h / 48f)
        val paths = tiles.map { (box, _) -> tileContour(box, icon, unit) }
        val fill = Brush.verticalGradient(listOf(Color(0xFF434E6A), Color(0xFF202B40)), mid.top, mid.bottom)
        val effect = TileFocus(style, icon, Rect(Offset.Zero, mid.size), unit, accent)
        onDrawBehind {
            tiles.forEachIndexed { index, (box, glyph) ->
                drawPath(paths[index], fill)
                val span = box.height * .56f
                val start = box.center - Offset(span / 2, span / 2)
                inset(start.x, start.y, size.width - start.x - span, size.height - start.y - span) {
                    drawGlyph(glyph, Color.White)
                }
            }
            inset(mid.left, mid.top, size.width - mid.right, size.height - mid.bottom) {
                effect.draw(this, phase.value)
            }
        }
    })
}
