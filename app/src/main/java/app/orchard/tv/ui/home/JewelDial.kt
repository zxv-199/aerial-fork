package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings as Settings
import app.orchard.tv.settings.SkyStyle

/** A 284 × 76 dial. The two middle ornaments replace the colon, never the numerals.
 * Paths and shaders live for the full minute. Only the ornaments need a frame clock. */
internal class JewelDial(resources: Resources, time: String, style: Int, dark: Boolean, compact: Boolean) :
    LayeredDial by when (style) {
        Settings.CLOCK_STYLE_MOON -> MoonDial(resources, time, dark, compact)
        in Settings.CLOCK_STYLE_VEIL..Settings.CLOCK_STYLE_CRANE -> InlaidDial(resources, time, style, dark, compact)
        else -> CollectionDial(resources, time, requireNotNull(SkyStyle.of(style)), dark, compact)
    }

private class InlaidDial(resources: Resources, time: String, style: Int, dark: Boolean, compact: Boolean) : LayeredDial {
    private val sky = requireNotNull(SkyStyle.of(style))
    private var split = Int.MAX_VALUE
    private var track: Path? = null
    override val width = 284f
    override val height = 76f
    private val shapes = mutableListOf<Pair<Path, Paint>>()
    private val outline = if (dark) 0xF4151C32 else 0xB0071534
    private val ink = 0xFFF6FCFF

    private fun path(d: String) = PathParser.createPathFromPathData(d)
    private fun layer(p: Path, color: Long, width: Float = 0f, tint: Shader? = null) {
        shapes += p to Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toInt()
            shader = tint
            isFilterBitmap = tint is BitmapShader
            if (width > 0f) {
                this.style = Paint.Style.STROKE
                strokeWidth = width
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
        }
    }

    private fun ramp(x: Float, y: Float, vararg stops: Long) = LinearGradient(
        0f, 0f, x, y, IntArray(stops.size) { stops[it].toInt() }, null, Shader.TileMode.MIRROR,
    )

    private fun star(x: Float, y: Float, r: Float) {
        val p = path("M0 -1 L.19 -.2 1 0 .19 .2 0 1 -.19 .2 -1 0 -.19 -.2Z")
        p.transform(Matrix().apply { setScale(r * .8f, r); postTranslate(x, y) })
        layer(p, ink)
    }

    private fun finish(surface: Bitmap, w: Float, h: Float, angle: Float): BitmapShader =
        BitmapShader(surface, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
            setLocalMatrix(Matrix().apply {
                setScale(w / surface.width, h / surface.height)
                postRotate(angle, 142f, 38f)
            })
        }

    private fun inlay(gem: Bitmap, left: Float, top: Float, right: Float, bottom: Float) {
        val bounds = RectF(minOf(left, right), top, maxOf(left, right), bottom)
        val texture = BitmapShader(gem, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        texture.setLocalMatrix(Matrix().apply {
            setScale((right - left) / gem.width, (bottom - top) / gem.height)
            postTranslate(left, top)
        })
        layer(Path().apply { addRect(bounds, Path.Direction.CW) }, ink, tint = texture)
    }

    init {
        val crane = style == Settings.CLOCK_STYLE_CRANE
        val butterfly = style == Settings.CLOCK_STYLE_BUTTERFLY
        fun sample(id: Int) = prism(resources, id)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 96f
            typeface = Typeface.create(if (butterfly) "serif" else "sans-serif",
                if (compact || !butterfly) Typeface.BOLD else Typeface.NORMAL)
        }
        val digits = Path()
        // Fixed centres prevent the clock from jumping when a narrow digit rolls over.
        for ((i, ch) in time.filter { it.isDigit() }.takeLast(4).padStart(4, '0').withIndex()) {
            val x = 33f + 58f * i + if (i >= 2) 44f else 0f
            if (crane) {
                digits.addPath(armorDigit(ch.digitToInt()), x - if (ch == '1') 45f else 25f, 4f)
            } else {
                val glyph = Path()
                paint.getTextPath(ch.toString(), 0, 1, 0f, 0f, glyph)
                val bounds = RectF()
                glyph.computeBounds(bounds, true)
                val half = (34f * bounds.width() / bounds.height().coerceAtLeast(1f)).coerceAtMost(25f)
                val box = RectF(x - half, 4f, x + half, 72f)
                glyph.transform(Matrix().apply {
                    setRectToRect(bounds, box, Matrix.ScaleToFit.FILL)
                    if (butterfly) postSkew(-.085f, 0f, x, 38f)
                })
                digits.addPath(glyph)
            }
        }
        // Keep the alloy or facets bright even on pale wallpaper. Only the undercut
        // changes contrast. The specular lip is inside a contrasting outer bevel.
        val texture = when (style) {
            Settings.CLOCK_STYLE_VEIL -> finish(sample(R.drawable.dial_veil), 122f, 31f, -16f)
            Settings.CLOCK_STYLE_CHAIN -> finish(sample(R.drawable.dial_chain), 44f, 16f, -8f)
            Settings.CLOCK_STYLE_BUTTERFLY -> finish(sample(R.drawable.dial_butterfly), 36f, 46f, -10f)
            else -> finish(sample(R.drawable.dial_crane), 53f, 74f, -8f)
        }
        val metal = ramp(0f, 38f, 0xFFFFFFFF, 0xFF9DAAC5, 0xFFF4F7FF, 0xFF6B7898, 0xFFF3FBFF)
        val bevel = if (compact) 4.4f else if (dark) 3.4f else 2.6f
        layer(digits, if (dark) 0x56132950 else 0x53010B18, bevel + 2.1f)
        layer(digits, outline, bevel)
        layer(digits, ink, tint = metal)
        if (compact) {
            // At toolbar sizes simplify the cuts and keep a high-contrast core.
            if (dark) layer(digits, 0xFF152239)
            layer(digits, if (dark) 0x52FFFFFF else 0x90FFFFFF, tint = texture)
            for (y in listOf(24f, 52f)) {
                val dot = Path().apply { addCircle(142f, y, 6f, Path.Direction.CW) }
                layer(dot, outline, 3f)
                layer(dot, if (crane) 0xFFFF3542 else ink)
            }
        } else {
            if (crane) {
                val panels = path("M0 3 L119 2 117 14 0 27Z M160 60 L284 44 284 72 165 72Z")
                panels.op(digits, Path.Op.INTERSECT)
                layer(panels, ink, tint = texture)
                layer(panels, 0xBCFFFFFF, .6f)
                val vents = path("M0 16 L118 6 118 10 0 23Z M160 65 L284 51 284 59 160 69Z")
                vents.op(digits, Path.Op.INTERSECT)
                layer(vents, ink, tint = ramp(26f, 6f, 0xFF690114, 0xFFFF203B, 0xFF910210))
            } else {
                layer(digits, ink, tint = texture)
            }
            layer(digits, 0xDBFFFFFF, .85f, metal)
            when (style) {
                Settings.CLOCK_STYLE_CRANE -> {
                    val fins = path("M3 9L63 1H112L124 10H68Z M281 67L221 75H172L160 66H216Z")
                    layer(fins, ink, tint = metal)
                    layer(path("M5 10L62 3H111L117 8 M279 66L222 73H173L167 68"), 0xFFE92134, 1.5f)
                    val wing = sample(R.drawable.inlay_crane)
                    val crest = path("M121 24 L142 34 163 24 156 41 142 53 128 41Z")
                    layer(crest, outline, 1.6f)
                    layer(crest, ink, tint = ramp(0f, 17f, 0xFFEF3940, 0xFF65030F, 0xFFFF4852))
                    track = path("M3 9L62 2H111L124 10 M281 67L222 74H173L160 68")
                    split = shapes.size
                    inlay(wing, 120f, 16f, 143f, 43f)
                    inlay(wing, 164f, 16f, 141f, 43f)
                    layer(path("M128 47 L142 54 156 47 142 61Z"), ink, tint = metal)
                }
                Settings.CLOCK_STYLE_BUTTERFLY -> {
                    val wing = sample(R.drawable.inlay_butterfly)
                    val silk = path("M3 45C31 94 87 68 141 38S252 -16 281 31 M1 49C35 97 81 64 141 38S250 -19 283 27")
                    layer(silk, 0xDCFFD6FF, .8f)
                    for (x in listOf(24f, 67f, 217f, 260f)) {
                        val y = if (x < 142) 65f else 11f
                        inlay(wing, x - 5f, y - 7f, x + 1f, y + 6f)
                        inlay(wing, x + 5f, y - 7f, x - 1f, y + 6f)
                    }
                    split = shapes.size
                    inlay(wing, 118f, 13f, 143f, 63f)
                    inlay(wing, 166f, 13f, 141f, 63f)
                    star(142f, 38f, 6f)
                    star(122f, 15f, 3f)
                }
                Settings.CLOCK_STYLE_CHAIN -> {
                    val gem = sample(R.drawable.inlay_chain)
                    val thread = path("M5 9Q67 49 142 19Q217 -11 279 29 M5 47Q67 87 142 57Q217 27 279 67")
                    track = thread
                    layer(thread, outline, 1.7f)
                    layer(thread, ink, .8f, metal)
                    for (y in listOf(0f, 38f)) for (i in 1..11) {
                        if (i == 6) continue
                        val f = (i % 6) / 6f
                        val right = i > 6
                        val x = if (right) 142f + 150f*f - 13f*f*f else 5f + 124f*f + 13f*f*f
                        val cy = y + if (right) 19f - 60f*f + 70f*f*f else 9f + 80f*f - 70f*f*f
                        if (i % 3 == 0) inlay(gem, x-7f, cy-7f, x+7f, cy+7f)
                        else star(x, cy, if (i % 2 == 0) 2.4f else 3.3f)
                    }
                    split = shapes.size
                    inlay(gem, 123f, 1f, 161f, 38f)
                    inlay(gem, 123f, 38f, 161f, 75f)
                    star(142f, 21f, 4f)
                    star(44f, 8f, 5f)
                    star(265f, 65f, 5f)
                }
                else -> {
                    val folds = path("M1 50C41 91 99 72 141 33C179 -3 248 -3 283 23C240 8 184 7 147 43C108 79 42 91 1 50Z")
                    layer(folds, outline, 1.3f)
                    layer(folds, ink, tint = texture)
                    layer(folds, ink, .7f)
                    layer(path("M5 33Q82 97 142 38T279 43"), 0xC2F9F7FF, .95f)
                    track = path("M1 50C41 91 99 72 141 33C179 -3 248 -3 283 23")
                    split = shapes.size
                    star(146f, 35f, 8f)
                    star(126f, 21f, 4f)
                    star(155f, 56f, 5f)
                }
            }
        }
    }

    private fun paint(c: Canvas, i: Int) {
        val (path, paint) = shapes[i]
        c.drawPath(path, paint)
    }

    override fun drawFace(c: Canvas) {
        for (i in 0 until minOf(split, shapes.size)) paint(c, i)
    }

    private val action by lazy(LazyThreadSafetyMode.NONE) { InlayMotion(sky, track, ::paint) }

    override fun drawAccent(c: Canvas, t: Float) {
        if (split >= shapes.size) return
        if (t <= 0f || t >= 1f) {
            for (i in split until shapes.size) paint(c, i)
        } else action.draw(c, t, split)
    }

    /** Seven bevelled segments, cut to the same angles as the white armour. */
    private fun armorDigit(value: Int): Path {
        val horizontal = path("M4 5 L9 0 41 0 46 5 41 10 9 10Z")
        val vertical = path("M5 5 L10 10 10 28 5 33 0 28 0 10Z")
        return Path().apply {
            val mask = SEGMENTS[value]
            fun add(bit: Int, p: Path, x: Float, y: Float) {
                if (mask and bit != 0) addPath(p, x, y)
            }
            add(1, horizontal, 0f, 0f)
            add(2, vertical, 40f, 0f)
            add(4, vertical, 40f, 30f)
            add(8, horizontal, 0f, 58f)
            add(16, vertical, 0f, 30f)
            add(32, vertical, 0f, 0f)
            add(64, horizontal, 0f, 29f)
            transform(Matrix().apply { setSkew(-.08f, 0f, 25f, 34f) })
        }
    }

    private companion object {
        val SEGMENTS = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)
    }
}
