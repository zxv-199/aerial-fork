package app.orchard.tv.ui.home

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import app.orchard.tv.apps.TileArt
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.ui.components.frozen
import app.orchard.tv.ui.components.smoothRectPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal fun tileContour(rect: Rect, style: IconStyle, unit: Float, outset: Float = 0f): Path {
    val bounds = rect.inflate(outset)
    val corner = (style.cornerDp * unit + outset).coerceIn(1f, minOf(bounds.width, bounds.height) / 2f)
    if (style != IconStyle.Obsidian) return smoothRectPath(bounds, corner)
    return Path().apply {
        moveTo(bounds.left + corner, bounds.top)
        lineTo(bounds.right - corner, bounds.top)
        lineTo(bounds.right, bounds.top + corner)
        lineTo(bounds.right, bounds.bottom - corner)
        lineTo(bounds.right - corner, bounds.bottom)
        lineTo(bounds.left + corner, bounds.bottom)
        lineTo(bounds.left, bounds.bottom - corner)
        lineTo(bounds.left, bounds.top + corner)
        close()
    }
}

/** Bakes the shell with the app's background; the original foreground is drawn separately. */
internal class TileFaceDrawing(art: TileArt, w: Int, h: Int, val style: IconStyle, private val unit: Float) {
    private val bounds = Rect(0f, 0f, w.toFloat(), h.toFloat())
    private val contour = tileContour(bounds, style, unit).asAndroidPath()
    private val layers = mutableListOf<Pair<android.graphics.Path, Paint>>()

    init {
        val keepArtwork = style == IconStyle.Rounded || art.fore == null
        val base = if (keepArtwork) {
            val bitmap = art.back.asAndroidBitmap()
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(w.toFloat() / bitmap.width, h.toFloat() / bitmap.height) })
            }
        } else when (style) {
            IconStyle.Obsidian -> shade(Color(0xFF242D37), Color(0xFF080B10), diagonal = true)
            IconStyle.Enamel -> shade(
                lerp(Color(0xFF52657A), art.tint, .36f),
                lerp(Color(0xFF171D28), art.tint, .18f),
            )
            IconStyle.Laminate -> shade(Color(0xFF31445E), Color(0xFF182434), Color(0xFF0D1521))
            IconStyle.Nacre -> shade(Color(0xFF445366), Color(0xFF242A36), Color(0xFF344051))
            IconStyle.Porcelain -> shade(Color(0xFFB6D1CC), Color(0xFF5A817F), Color(0xFF3C595E))
            IconStyle.Titanium -> shade(Color(0xFF39444E), Color(0xFF202933), Color(0xFF444F59), diagonal = true)
            IconStyle.AmberLens -> shade(Color(0xFF8C6347), Color(0xFF50372F), Color(0xFF34272B))
            IconStyle.Rounded -> error("Rounded uses original artwork")
        }
        layer(contour, base)
        when (style) {
            IconStyle.Rounded -> rim(unit, shade(Color(0x71FFFFFF), Color(0x22FFFFFF)))
            IconStyle.Obsidian -> {
                facet(floatArrayOf(0f,.23f, .27f,0f, .43f,0f, 0f,.58f), shade(Color(0x50DBE7F5), Color.Transparent, diagonal = true))
                facet(floatArrayOf(.50f,1f, 1f,.25f, 1f,.69f, .83f,1f), shade(Color.Transparent, Color(0x7439495C), diagonal = true))
                rim(1.35f * unit, shade(Color(0xD8E1EDF9), Color(0x63384659), Color(0xB3A1C1D7), diagonal = true))
            }
            IconStyle.Enamel -> {
                layer(contour, shade(Color(0x2AF5F8FF), Color.Transparent, Color(0x2A050710)))
                rim(.7f * unit, shade(Color(0x93CDE9FF), Color(0x2639435C), Color(0x23495863)))
            }
            IconStyle.Laminate -> {
                if (!keepArtwork) {
                    val divider = bounds.height * .84f
                    facet(floatArrayOf(0f,.84f, 1f,.84f, 1f,1f, 0f,1f), shade(Color(0xF008111F), Color(0xFF121E30)))
                    val lip = android.graphics.Path().apply {
                        addRect(0f, divider, bounds.right, divider + .75f * unit, android.graphics.Path.Direction.CW)
                        op(contour, android.graphics.Path.Op.INTERSECT)
                    }
                    layer(lip, shade(Color(0x87E0F2FF), Color(0xC0A4C9F4), diagonal = true))
                }
                facet(floatArrayOf(0f,0f, .72f,0f, 0f,.64f), shade(Color(0x35BAE1FF), Color.Transparent, diagonal = true))
                rim(1.2f * unit, shade(Color(0xB0CADFF8), Color(0x615B7EAA), Color(0xB7AECBE9)))
            }
            IconStyle.Nacre -> {
                rim(3.6f * unit, shade(Color(0xC7D1EFFD), Color(0x2C767FA5), Color(0x96CFB9ED), Color(0xC7F4DCB6), diagonal = true))
                rim(1f * unit, shade(Color(0xF3DDF1FF), Color(0x43A6ADD1), Color(0xD6EFDDFA), Color(0xEFF9EBD6), diagonal = true))
            }
            IconStyle.Porcelain -> {
                rim(2.5f * unit, shade(Color(0xDFEDF6EB), Color(0x569DBDB7), Color(0xBA466B69)))
                rim(.75f * unit, shade(Color(0xFFEAF6ED), Color(0x7076A19A)))
            }
            IconStyle.Titanium -> {
                facet(floatArrayOf(0f, .13f, .70f, 0f, 1f, 0f, 1f, .04f, 0f, .22f),
                    shade(Color(0x55F4FBFF), Color.Transparent, diagonal = true))
                rim(2.2f * unit, shade(Color(0xFFF1F3F2), Color(0xFF535F6A), Color(0xFFB5C2C9), diagonal = true))
            }
            IconStyle.AmberLens -> {
                val reflection = android.graphics.Path().apply {
                    addOval(-.12f * bounds.width, -.56f * bounds.height, 1.12f * bounds.width,
                        .36f * bounds.height, android.graphics.Path.Direction.CW)
                    op(contour, android.graphics.Path.Op.INTERSECT)
                }
                layer(reflection, shade(Color(0x4AFFF1CC), Color.Transparent))
                rim(1.6f * unit, shade(Color(0xFFE6C994), Color(0x82674D3D), Color(0xFFE9AB6E)))
            }
        }
        // Single baked reflection on the lens. Keep the foreground artwork unobscured.
        val gleam = android.graphics.Path().apply {
            addOval(-bounds.width * .14f, -bounds.height * .67f, bounds.width * .91f,
                bounds.height * .15f, android.graphics.Path.Direction.CW)
            op(contour, android.graphics.Path.Op.INTERSECT)
        }
        layer(gleam, shade(Color(0x21FFFFFF), Color.Transparent, diagonal = true))
        rim(.65f * unit, shade(Color(0x52FFFFFF), Color.Transparent, Color(0x31213E60), diagonal = true))
    }

    private fun shade(first: Color, second: Color, third: Color? = null, fourth: Color? = null, diagonal: Boolean = false) = LinearGradient(
        0f, 0f, if (diagonal) bounds.right else 0f, bounds.bottom,
        listOfNotNull(first, second, third, fourth).map { it.toArgb() }.toIntArray(), null, Shader.TileMode.CLAMP,
    )

    private fun layer(path: android.graphics.Path, shader: Shader) {
        layers.add(path to Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
    }

    private fun facet(points: FloatArray, shader: Shader) {
        val path = android.graphics.Path().apply {
            moveTo(points[0] * bounds.width, points[1] * bounds.height)
            for (i in 2 until points.size step 2) lineTo(points[i] * bounds.width, points[i + 1] * bounds.height)
            close()
            op(contour, android.graphics.Path.Op.INTERSECT)
        }
        layer(path, shader)
    }

    private fun rim(width: Float, shader: Shader) {
        val ring = android.graphics.Path(contour)
        ring.fillType = android.graphics.Path.FillType.EVEN_ODD
        ring.addPath(tileContour(bounds, style, unit, -width).asAndroidPath())
        layer(ring, shader)
    }

    fun draw(canvas: Canvas) {
        for ((path, paint) in layers) canvas.drawPath(path, paint)
    }
}

/** A bounded cache of pre-rendered faces. The original tile artwork is owned by the catalog. */
object TileFaces {
    private const val CACHE_BYTES = 8 * 1024 * 1024
    private data class FaceSize(val w: Int, val h: Int, val style: IconStyle)
    private data class FaceKey(val art: TileArt, val size: FaceSize)
    private val made = object : LruCache<FaceKey, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: FaceKey, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private var rest: FaceSize? = null
    private var generation = 0
    var version by mutableIntStateOf(0); private set

    internal fun resize(bytes: Int) = made.resize(bytes)

    internal fun coolDown() = synchronized(made) {
        generation++
        made.trimToSize(made.maxSize() / 2)
    }

    fun trimMemory() = synchronized(made) {
        generation++
        // A display list may still refer to an evicted bitmap.
        made.evictAll()
    }

    internal fun ready(art: TileArt, w: Int, h: Int, style: IconStyle): ImageBitmap? =
        made.get(FaceKey(art, FaceSize(w, h, style)))

    private fun bake(key: FaceKey, unit: Float, requestedGeneration: Int): Boolean {
        if (made.get(key) != null) return false
        val size = key.size
        val bitmap = createBitmap(size.w, size.h)
        TileFaceDrawing(key.art, size.w, size.h, size.style, unit).draw(Canvas(bitmap))
        val result = bitmap.frozen().asImageBitmap()
        return synchronized(made) {
            if (generation != requestedGeneration || made.get(key) != null) {
                result.asAndroidBitmap().recycle()
                false
            } else {
                made.put(key, result)
                true
            }
        }
    }

    suspend fun prepare(
        arts: List<TileArt>, screenW: Int, density: Float, focused: Boolean = false,
        style: IconStyle = AerialSettings.iconStyle,
    ) {
        if (screenW <= 0 || !density.isFinite() || density <= 0f) return
        val tileW = restTileWidth((screenW / density).dp, AerialSettings.homeColumns).value * density
        prepareSize(arts, tileW, tileW * 9f / 16f, density, style, focused, grid = true)
    }

    internal suspend fun prepareSize(
        arts: List<TileArt>, tileW: Float, tileH: Float, density: Float,
        style: IconStyle, focused: Boolean, grid: Boolean = false,
    ) = coroutineScope {
        if (!tileW.isFinite() || !tileH.isFinite() || density <= 0f || tileW < 1f || tileH < 1f) return@coroutineScope
        val w = tileW.roundToInt()
        val h = tileH.roundToInt()
        val fw = if (focused) focusedPx(tileW) else w
        val fh = if (focused) focusedPx(tileH) else h
        if (fw.toLong() * fh * 4 > made.maxSize()) return@coroutineScope
        val size = FaceSize(fw, fh, style)
        val unit = density * fw / w
        val requestedGeneration = synchronized(made) {
            val next = FaceSize(w, h, style)
            if (grid && !focused && rest != next) {
                rest = next
                trimMemory()
            }
            if (grid && rest != next) return@coroutineScope
            generation
        }
        val todo = arts.distinct().map { FaceKey(it, size) }.filter { made.get(it) == null }
        var added = false
        for (batch in todo.chunked(2)) {
            if (synchronized(made) { generation != requestedGeneration }) break
            val prepared = batch.map { key -> async {
                ensureActive()
                runCatching { bake(key, unit, requestedGeneration) }.getOrDefault(false)
            } }.awaitAll()
            if (prepared.any { it }) added = true
        }
        // One invalidation per warm-up, including the two size variants used on the shelf.
        if (added) withContext(Dispatchers.Main) { version++ }
    }
}
