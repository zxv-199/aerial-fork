package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.content.res.Resources
import androidx.core.graphics.withSave
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.apps.TileArt
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.ui.components.smoothRectPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import java.util.WeakHashMap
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

/** Studio uses the same shell with a reference gradient instead of decoding an app banner. */
internal class TileFaceDrawing(
    art: TileArt?, w: Int, h: Int, val style: IconStyle, private val unit: Float, resources: Resources? = null,
) {
    private val bounds = Rect(0f, 0f, w.toFloat(), h.toFloat())
    private val contour = tileContour(bounds, style, unit).asAndroidPath()
    private val sky = style.pairedOutline?.let(SkyStyle::forOutline)
    private val detail = if (resources == null || sky == null || sky.outline.artwork.scene || sky == SkyStyle.Ruby || h < 22) null
        else SkyCraft(resources, sky)
    private val layers = mutableListOf<Pair<android.graphics.Path, Paint>>()

    init {
        val keepArtwork = sky == null && (style == IconStyle.Rounded || style == IconStyle.SoftGlass || (art != null && art.fore == null))
        val base = if (keepArtwork && art != null) {
            val bitmap = art.back.asAndroidBitmap()
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(w.toFloat() / bitmap.width, h.toFloat() / bitmap.height) })
            }
        } else when (style) {
            IconStyle.Obsidian -> shade(Color(0xFF242D37), Color(0xFF080B10), diagonal = true)
            IconStyle.Enamel -> shade(
                lerp(Color(0xFF52657A), art?.tint ?: Color(0xFF328AFE), .36f),
                lerp(Color(0xFF171D28), art?.tint ?: Color(0xFF328AFE), .18f),
            )
            IconStyle.Laminate -> shade(Color(0xFF31445E), Color(0xFF182434), Color(0xFF0D1521))
            IconStyle.Nacre -> shade(Color(0xFF445366), Color(0xFF242A36), Color(0xFF344051))
            IconStyle.Porcelain -> shade(Color(0xFFB6D1CC), Color(0xFF5A817F), Color(0xFF3C595E))
            IconStyle.Titanium -> shade(Color(0xFF39444E), Color(0xFF202933), Color(0xFF444F59), diagonal = true)
            IconStyle.AmberLens -> shade(Color(0xFF8C6347), Color(0xFF50372F), Color(0xFF34272B))
            IconStyle.Rounded, IconStyle.SoftGlass -> shade(Color(0xFF38B9FF), Color(0xFF154EDB), diagonal = true)
            else -> collectionGlass(checkNotNull(sky))
        }
        layer(contour, base)
        when (style) {
            IconStyle.SoftGlass -> {
                layer(contour, shade(Color(0x24FFFFFF), Color.Transparent, Color(0x18001122)))
                rim(.95f * unit, shade(Color(0x9FFFFFFF), Color(0x1FFFFFFF), Color(0x47CFDDF0)))
            }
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
            else -> collectionEdges(checkNotNull(sky))
        }
        if (sky == null) reflection()
    }

    private fun reflection() {
        // Single baked reflection on the lens. Keep the foreground artwork unobscured.
        val gleam = android.graphics.Path().apply {
            addOval(-bounds.width * .14f, -bounds.height * .67f, bounds.width * .91f,
                bounds.height * .15f, android.graphics.Path.Direction.CW)
            op(contour, android.graphics.Path.Op.INTERSECT)
        }
        layer(gleam, shade(Color(0x21FFFFFF), Color.Transparent, diagonal = true))
        rim(.65f * unit, shade(Color(0x52FFFFFF), Color.Transparent, Color(0x31213E60), diagonal = true))
    }

    private fun collectionGlass(theme: SkyStyle): Shader {
        val edge = Color(theme.edge)
        val body = Color(theme.body)
        val night = Color(0xFF070918)
        return when (theme) {
            SkyStyle.Ruby -> shade(Color(0xFF7D0926), Color(0xFF360511), Color(0xFF1E0309), Color(0xFF5A0415))
            SkyStyle.Koi -> shade(Color(0xFF309894), Color(0xFF094A4B), Color(0xFF053437), Color(0xFF1B6868))
            SkyStyle.Vinyl, SkyStyle.Onyx -> shade(Color(0xFF42353A), Color(0xFF0A0C10), Color(0xFF201D23), diagonal = true)
            SkyStyle.Crane -> shade(Color(0xFF77818D), Color(0xFF252532), Color(0xFF13131F), Color(0xFF514048))
            SkyStyle.Delft, SkyStyle.Celadon, SkyStyle.Magnolia ->
                shade(Color(theme.light), lerp(body, edge, .48f), lerp(edge, night, .35f), body)
            SkyStyle.SilverArc, SkyStyle.Wings, SkyStyle.Chain, SkyStyle.Crown ->
                shade(lerp(body, night, .22f), lerp(edge, night, .74f), lerp(edge, night, .85f), lerp(body, night, .42f))
            else -> shade(lerp(body, edge, .62f), lerp(edge, night, .60f), lerp(edge, night, .81f), lerp(body, night, .56f))
        }
    }

    // These paths are baked into the existing tile cache, below the app's own logo.
    private fun collectionEdges(theme: SkyStyle) {
        val light = Color(theme.light)
        val edge = Color(theme.edge)
        val body = if (theme == SkyStyle.Ruby) Color(0xFFFF0039) else Color(theme.body)
        val clear = Color.Transparent
        val glint = shade(light.copy(.95f), body.copy(.24f), light.copy(.68f), body, diagonal = true)
        val w = bounds.width
        val h = bounds.height
        fun stroke(path: android.graphics.Path, width: Float, shader: Shader) {
            val strip = android.graphics.Path()
            Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = width * unit
            }.getFillPath(path, strip)
            strip.op(contour, android.graphics.Path.Op.INTERSECT)
            layer(strip, shader)
        }
        when (theme) {
            SkyStyle.Shatter, SkyStyle.Ruby, SkyStyle.Sapphire, SkyStyle.Chain, SkyStyle.Frost, SkyStyle.Crown, SkyStyle.Aqua -> {
                val cuts = android.graphics.Path()
                val bevels = android.graphics.Path()
                val planes = android.graphics.Path()
                for (left in listOf(true, false)) for (top in listOf(true, false)) {
                    fun x(f: Float) = w * if (left) f else 1f - f
                    fun y(f: Float) = h * if (top) f else 1f - f
                    val span = if (theme == SkyStyle.Sapphire) .145f else .24f
                    cuts.apply {
                        moveTo(x(0f), y(0f)); lineTo(x(span), y(0f)); lineTo(x(0f), y(.37f)); close()
                    }
                    bevels.apply {
                        moveTo(x(.035f), y(.065f)); lineTo(x(.16f), y(0f)); lineTo(x(.116f), y(.19f)); close()
                        moveTo(x(0f), y(.32f)); lineTo(x(.113f), y(.18f)); lineTo(x(.022f), y(.126f)); close()
                    }
                    planes.apply {
                        moveTo(x(.045f), y(.06f)); lineTo(x(.30f), y(.39f)); lineTo(x(.157f), y(.17f)); close()
                    }
                }
                for (path in listOf(cuts, bevels, planes)) path.op(contour, android.graphics.Path.Op.INTERSECT)
                layer(cuts, shade(body, edge, body.copy(.37f), body))
                layer(bevels, shade(edge, light, edge, if (theme == SkyStyle.Ruby) body else light, diagonal = true))
                layer(planes, shade(light.copy(.31f), clear, body.copy(.1f), light.copy(.27f)))
            }
            SkyStyle.Transit, SkyStyle.Crane, SkyStyle.Speedway, SkyStyle.Onyx, SkyStyle.Wings, SkyStyle.Fan -> {
                for (i in 0..2) {
                    val f = .055f * i
                    val strip = if (i == 1) shade(edge, body, edge) else glint
                    facet(floatArrayOf(0f,.26f+f, .24f+f,0f, .34f+f,0f, 0f,.30f+f), strip)
                    facet(floatArrayOf(1f,.74f-f, .76f-f,1f, .66f-f,1f, 1f,.70f-f), strip)
                }
            }
            SkyStyle.Gravity, SkyStyle.Moon, SkyStyle.Orbit, SkyStyle.Vinyl, SkyStyle.Nebula -> {
                val grooves = android.graphics.Path()
                if (theme == SkyStyle.Vinyl) {
                    for (i in 0..6) grooves.addCircle(.50f*w,.50f*h, (.72f+.037f*i)*h, android.graphics.Path.Direction.CW)
                } else {
                    grooves.addOval(-.05f*w, .05f*h, 1.05f*w, .95f*h, android.graphics.Path.Direction.CW)
                    grooves.transform(Matrix().apply { setRotate(-13f, w*.5f, h*.5f) })
                }
                stroke(grooves, if (theme == SkyStyle.Vinyl) .4f else .7f, glint)
            }
            SkyStyle.Grove, SkyStyle.Bamboo, SkyStyle.Ginkgo, SkyStyle.Plum, SkyStyle.Wisteria, SkyStyle.Magnolia,
            SkyStyle.Butterfly, SkyStyle.Peacock, SkyStyle.Delft -> {
                val vine = android.graphics.Path().apply {
                    moveTo(0f, h*.69f)
                    quadTo(w*.01f, h*.01f, w*.37f, h*.07f)
                    moveTo(w*.08f, h*.20f)
                    quadTo(w*.16f, h*.03f, w*.28f, h*.12f)
                }
                vine.addPath(android.graphics.Path(vine), Matrix().apply { setRotate(180f,w/2,h/2) })
                stroke(vine, .64f, glint)
            }
            else -> {
                val waves = android.graphics.Path()
                for (i in 0..1) {
                    waves.moveTo(0f, (.69f+i*.12f)*h)
                    waves.cubicTo(.31f*w,1.29f*h,.63f*w,(.67f+i*.22f)*h,w,.87f*h)
                    waves.moveTo(0f, (.23f-i*.13f)*h)
                    waves.cubicTo(.46f*w,-.22f*h,.72f*w,.36f*h,w,.09f*h)
                }
                stroke(waves, if (theme == SkyStyle.Filament) .55f else 1.2f, glint)
            }
        }
        layer(contour, LinearGradient(0f, 0f, 0f, h,
            intArrayOf(light.copy(.44f).toArgb(), 0, 0, body.copy(.29f).toArgb()),
            floatArrayOf(0f, .115f, .83f, 1f), Shader.TileMode.CLAMP))
        rim(1.25f * unit, shade(light, light.copy(.6f), edge, light))
        rim(.52f * unit, glint)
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
        val craft = detail ?: return
        val w = bounds.width
        val h = bounds.height
        val d = when {
            craft.ink || craft.sky == SkyStyle.Wisteria || craft.sky == SkyStyle.Peacock -> h*.29f
            craft.cut || craft.sky == SkyStyle.Vinyl -> h*.18f
            else -> h*.236f
        }
        canvas.withSave {
            clipPath(contour)
            for (side in 0..1) {
                if (side == 1) rotate(180f, w*.5f, h*.5f)
                when (craft.sky) {
                    SkyStyle.Moon, SkyStyle.Orbit, SkyStyle.Nebula -> {
                        craft.stamp(this, w*.14f, h*.23f, d, d)
                        craft.stamp(this, w*.214f, h*.16f, d*.36f, d*.36f)
                    }
                    SkyStyle.Koi -> craft.stamp(this, w*.117f, h*.255f, d*1.17f, d, 8f)
                    SkyStyle.Wings, SkyStyle.Butterfly -> craft.stamp(this, w*.114f, h*.234f, d*1.44f, d)
                    SkyStyle.Bamboo -> craft.stamp(this, w*.142f, h*.217f, d*1.48f, d)
                    SkyStyle.Crane, SkyStyle.Speedway -> Unit
                    else -> craft.stamp(this, w*.111f, h*.213f, d, d)
                }
            }
        }
    }
}

/** Only a background supplied by an app or tinted with its own colour depends on that app.
 * Collection shells never include the logo. Keep their cache keys free of catalog references. */
internal data class ShellPixels(
    val owner: TileArt?, val w: Int, val h: Int, val style: IconStyle, val unit: Float,
)

/** The frame cache and the direct painter must use identical dimensions and corner radii. */
internal data class TileFace(
    val art: TileArt, val w: Int, val h: Int, val style: IconStyle, val unit: Float,
) {
    private val shared = style.pairedOutline != null || (art.fore != null && when (style) {
        IconStyle.Obsidian, IconStyle.Laminate, IconStyle.Nacre, IconStyle.Porcelain,
        IconStyle.Titanium, IconStyle.AmberLens -> true
        else -> false
    })
    val pixels = ShellPixels(if (shared) null else art, w, h, style, unit)
    val bytes: Long get() = w.toLong() * h * 4

    fun enlarged(): TileFace {
        val width = focusedPx(w.toFloat())
        return copy(w = width, h = focusedPx(h.toFloat()), unit = unit * width / w)
    }

    fun painter(resources: Resources? = null) = TileFaceDrawing(art, w, h, style, unit, resources)
}

internal fun needsLargeFace(scale: Float) = scale > (1f + FOCUSED_SCALE) / 2f

/** Prioritise the current row and the shelf transition within the existing bitmap budget. */
internal fun GridMetrics.facePlan(
    apps: List<AppEntry>, nearby: IntRange, row: Int, density: Float, style: IconStyle,
    iconScale: Float, shelfScale: Float, reduced: Boolean, budget: Int, column: Int = 0,
    direction: Int = 0,
): Set<TileFace> {
    if (apps.isEmpty() || !density.isFinite() || density <= 0f || budget <= 0) return emptySet()
    val wanted = linkedSetOf<TileFace>()
    val charged = hashSetOf<ShellPixels>()
    var remaining = budget.toLong()

    fun include(index: Int, shelf: Boolean = false, focused: Boolean = false, single: Boolean = false) {
        if (index < 0 || index > apps.lastIndex / columns) return
        val width = if (shelf) shelfTileW else tileW
        val height = if (shelf) shelfTileH else tileH
        val gap = if (shelf) shelfGap else this@facePlan.gap
        val scale = iconScale * if (shelf) shelfScale else 1f
        val zoom = if (focused && !reduced) tileFocusZoom(width, gap, iconScale) else 1f
        val large = needsLargeFace(scale * zoom)
        if (focused && large == needsLargeFace(scale)) return
        val w = (width.value * density).roundToInt()
        val h = (height.value * density).roundToInt()
        if (w <= 0 || h <= 0) return
        val start = index * columns
        val count = minOf(columns, apps.size - start)
        val first = column.coerceIn(0, count - 1)
        val slots = if (single) 1 else count
        for (offset in 0 until slots) {
            val art = apps[start + (first + offset) % count].art
            if (art.placeholder) continue
            val rest = TileFace(art, w, h, style, density)
            val face = if (large) rest.enlarged() else rest
            if (face.pixels !in charged) {
                if (face.bytes > remaining) continue
                charged.add(face.pixels)
                remaining -= face.bytes
            }
            wanted.add(face)
        }
    }

    // On a 4K display a single lifted face can take most of the cache.
    include(row, shelf = row == 0, focused = true, single = true)
    if (row == 0) {
        include(0, shelf = true)
        include(0, shelf = true, focused = true)
        if (apps.size > columns) {
            include(1)
            include(0)
            include(1, focused = true)
        }
    } else {
        include(row)
        include(row, focused = true)
        if (row == 1) {
            include(0)
            include(0, shelf = true)
            include(0, shelf = true, focused = true)
        }
    }
    // Prefer the leading row over an equally distant row that is leaving the screen.
    val next = row + direction
    if (direction != 0 && next in nearby && next > 0 && row > 0) {
        include(next, focused = true, single = true)
        include(next)
    }
    // Near the bottom the focused row can change without changing the scroll offset.
    for (index in nearby.sortedBy { kotlin.math.abs(it - row) }) {
        if (index != row && (row > 1 || index > 1)) include(index)
    }
    return wanted
}

/** The selected app first, then the next row from the same column. Always a subset
 * of the settled plan, including the actual resolution used at the current zoom. */
internal fun GridMetrics.leadingFaces(
    plan: Set<TileFace>, apps: List<AppEntry>, row: Int, direction: Int, column: Int,
): Set<TileFace> {
    if (plan.isEmpty() || apps.isEmpty() || direction == 0) return emptySet()
    val first = (row + direction) * columns
    val count = minOf(columns, apps.size - first)
    val lead = linkedSetOf(plan.first())
    if (first < 0 || count <= 0) return lead
    val art = apps[first + column.coerceIn(0, count - 1)].art
    plan.filterTo(lead) { it.art === art }
    val incoming = (first until first + count).mapTo(hashSetOf()) { apps[it].art }
    plan.filterTo(lead) { it.art in incoming }
    return lead
}

/** A bounded cache of pre-rendered faces. The original tile artwork is owned by the catalog. */
object TileFaces {
    private const val CACHE_BYTES = 8 * 1024 * 1024
    private val made = object : LruCache<ShellPixels, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: ShellPixels, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private var generation = 0
    // Main thread only. A miss tracks this app, not every bake in the grid. No bitmap
    // or strong reference to catalog artwork survives here when a package is removed.
    private val revisions = WeakHashMap<TileArt, MutableIntState>()
    // Guarded by made. Visiting another row with a hot shell may still introduce new logos.
    private val warmedLogos = WeakHashMap<TileArt, Boolean>()
    internal fun revisionOf(art: TileArt) = revisions.getOrPut(art) { mutableIntStateOf(0) }.intValue

    // Misses for one common shell share a notification, including apps outside the warm plan.
    private val sharedRevisions = java.util.EnumMap<IconStyle, MutableIntState>(IconStyle::class.java)
    internal fun revisionOf(face: TileFace) = if (face.pixels.owner != null) revisionOf(face.art)
        else sharedRevisions.getOrPut(face.style) { mutableIntStateOf(0) }.intValue

    internal val budget get() = made.maxSize()
    internal fun resize(bytes: Int) = made.resize(bytes)

    // Keep no strong reference outside the byte-limited cache. Match shared shells
    // by the cached bitmap so a style change cannot pin an old app or its logo.
    private val returnRow = WeakHashMap<ImageBitmap, Boolean>()

    internal fun markReturnRow(wanted: Set<TileFace>, row: Set<TileArt>) = synchronized(made) {
        returnRow.clear()
        for (face in wanted) if (face.art in row) ready(face)?.let { returnRow[it] = true }
    }

    internal fun coolDown() = synchronized(made) {
        BannerMarks.trim()
        dropPainters()
        generation++
        val cached = made.snapshot()
        if (cached.values.any { it in returnRow }) {
            for ((key, value) in cached) if (value !in returnRow) made.remove(key)
        } else {
            made.trimToSize(made.maxSize() / 2)
        }
    }

    fun trimMemory() = synchronized(made) {
        BannerMarks.trim()
        dropPainters()
        warmedLogos.clear()
        returnRow.clear()
        generation++
        // A display list may still refer to an evicted bitmap.
        made.evictAll()
    }

    internal fun ready(face: TileFace): ImageBitmap? = made.get(face.pixels)

    // UI-thread only. While auditioning, the home thumbnail baker is asleep. The six
    // cold draws can use one set of paths and shaders for each size, without a bitmap.
    private val painters = object : LinkedHashMap<ShellPixels, TileFaceDrawing>(4, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<ShellPixels, TileFaceDrawing>?) = size > 4
    }
    private var painterResources: Resources? = null

    internal fun direct(face: TileFace, resources: Resources): TileFaceDrawing {
        if (face.pixels.owner != null) return face.painter(resources)
        if (painterResources !== resources) {
            painters.clear()
            painterResources = resources
        }
        return painters.getOrPut(face.pixels) {
            TileFaceDrawing(null, face.w, face.h, face.style, face.unit, resources)
        }
    }

    internal fun dropPainters() {
        painters.clear()
        painterResources = null
    }

    /** Reuse one private drawing surface per run of equal sizes. Only immutable copies
     * reach the renderer; an evicted image may still be referenced by a display list. */
    private class FaceBuffer {
        private var bitmap: Bitmap? = null
        private var canvas = Canvas()

        fun render(key: TileFace, resources: Resources?): Bitmap {
            val old = bitmap
            val surface = if (old == null || old.width != key.w || old.height != key.h) {
                close()
                createBitmap(key.w, key.h).also {
                    bitmap = it
                    canvas.setBitmap(it)
                }
            } else old.apply { eraseColor(android.graphics.Color.TRANSPARENT) }
            key.painter(resources).draw(canvas)
            return surface.copy(Bitmap.Config.ARGB_8888, false)
        }

        fun close() {
            canvas.setBitmap(null)
            bitmap?.recycle()
            bitmap = null
        }
    }

    /** Discard old sizes and styles after navigation settles, without evicting the next row. */
    internal fun retain(wanted: Set<TileFace>) = synchronized(made) {
        val keep = wanted.mapTo(hashSetOf()) { it.pixels }
        for (key in made.snapshot().keys) if (key !in keep) made.remove(key)
    }

    /** Protect warm entries before inserting new ones. Never queue multiple workers per row. */
    internal suspend fun prepare(wanted: Set<TileFace>, resources: Resources? = null) {
        val requestedGeneration = synchronized(made) { generation }
        val todo = synchronized(made) {
            wanted.filter { ready(it) == null || (it.art.fore != null && it.art !in warmedLogos) }
        }
        if (todo.isEmpty()) return
        val changed = mutableSetOf<TileArt>()
        val shared = mutableSetOf<IconStyle>()
        try {
            withContext(Dispatchers.Default) {
                val buffer = FaceBuffer()
                try {
                    for (face in todo) {
                        ensureActive()
                        if (synchronized(made) { generation != requestedGeneration }) break
                        if (face.bytes > budget) continue
                        face.art.fore?.let { logo ->
                            if (synchronized(made) { warmedLogos.put(face.art, true) == null }) logo.prepareToDraw()
                        }
                        val key = face.pixels
                        if (made.get(key) != null) continue
                        val bitmap = runCatching { buffer.render(face, resources) }.getOrNull() ?: continue
                        val accepted = synchronized(made) {
                            if (!isActive || generation != requestedGeneration || made.get(key) != null) false
                            else {
                                made.put(key, bitmap.asImageBitmap())
                                true
                            }
                        }
                        if (accepted) {
                            if (key.owner == null) shared.add(face.style) else changed.add(face.art)
                            bitmap.prepareToDraw()
                        } else bitmap.recycle()
                    }
                } finally {
                    buffer.close()
                }
            }
        } finally {
            // A row change can cancel the batch after a successful insert. Wake those misses
            // even if the next plan finds every corresponding key already warm.
            if (changed.isNotEmpty() || shared.isNotEmpty()) withContext(NonCancellable + Dispatchers.Main.immediate) {
                if (synchronized(made) { requestedGeneration == generation }) {
                    for (art in changed) revisions[art]?.let { it.intValue++ }
                    for (style in shared) sharedRevisions[style]?.let { it.intValue++ }
                }
            }
        }
    }
}
