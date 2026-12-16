package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import app.orchard.tv.ui.components.baked

/** A 284 × 76 dial. The two middle ornaments replace the colon, never the numerals.
 * Paths and shaders live for the full minute. No second hand or idle animation is needed. */
internal class JewelDial(resources: Resources, time: String, style: Int, dark: Boolean, compact: Boolean) : ClockPainter {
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
        val moon = style == Settings.CLOCK_STYLE_MOON
        val butterfly = style == Settings.CLOCK_STYLE_BUTTERFLY
        fun sample(id: Int) = baked(listOf("clock-inlay", id)) {
            BitmapFactory.decodeResource(resources, id)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 96f
            typeface = Typeface.create(if (butterfly) "serif" else "sans-serif",
                if (compact || (!moon && !butterfly)) Typeface.BOLD else Typeface.NORMAL)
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
            Settings.CLOCK_STYLE_MOON -> finish(sample(R.drawable.dial_moon), 16f, 38f, 13f)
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
                    val wing = sample(R.drawable.inlay_crane)
                    val crest = path("M121 24 L142 34 163 24 156 41 142 53 128 41Z")
                    layer(crest, outline, 1.6f)
                    layer(crest, ink, tint = ramp(0f, 17f, 0xFFEF3940, 0xFF65030F, 0xFFFF4852))
                    inlay(wing, 120f, 16f, 143f, 43f)
                    inlay(wing, 164f, 16f, 141f, 43f)
                    layer(path("M128 47 L142 54 156 47 142 61Z"), ink, tint = metal)
                }
                Settings.CLOCK_STYLE_BUTTERFLY -> {
                    val wing = sample(R.drawable.inlay_butterfly)
                    inlay(wing, 118f, 13f, 143f, 63f)
                    inlay(wing, 166f, 13f, 141f, 63f)
                    star(142f, 38f, 6f)
                    star(122f, 15f, 3f)
                }
                Settings.CLOCK_STYLE_MOON -> {
                    val orbit = path("M12 53 Q-9 76 47 73 C116 70 226 12 256 8 Q287 0 274 23 " +
                        "M6 60 C-6 101 182 23 218 14 Q268 -3 277 10")
                    layer(orbit, 0x89101C32, 1.75f)
                    layer(orbit, ink, .8f)
                    inlay(sample(R.drawable.inlay_moon), 124f, 13f, 158f, 63f)
                    star(150f, 31f, 7f)
                    star(90f, 64f, 4.2f)
                    star(219f, 14f, 4.8f)
                }
                Settings.CLOCK_STYLE_CHAIN -> {
                    val gem = sample(R.drawable.inlay_chain)
                    inlay(gem, 123f, 1f, 161f, 38f)
                    inlay(gem, 123f, 38f, 161f, 75f)
                    star(142f, 21f, 4f)
                    star(44f, 8f, 5f)
                    star(265f, 65f, 5f)
                }
                else -> {
                    val knots = path("M130 17 Q157 4 150 25 Q139 40 130 17Z M154 58 Q127 71 134 50 Q145 35 154 58Z")
                    layer(knots, outline, 2f)
                    layer(knots, ink, tint = texture)
                    layer(knots, ink, .85f)
                    star(149f, 17f, 4f)
                }
            }
        }
    }

    override fun draw(c: Canvas, second: Int, fraction: Float) {
        for (i in shapes.indices) {
            val (path, paint) = shapes[i]
            c.drawPath(path, paint)
        }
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
