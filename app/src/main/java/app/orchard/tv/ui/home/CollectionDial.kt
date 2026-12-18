package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.*
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.settings.SkyStyle.*

/** Keep each pair on fixed bearings. A branch, thread or wake carries the
 * ornament through the numerals without tying that geometry to a particular time. */
internal class CollectionDial(
    resources: Resources, time: String, private val sky: SkyStyle, dark: Boolean, compact: Boolean,
) : LayeredDial {
    override val width = 284f
    override val height = 76f
    private val craft = SkyCraft(resources, sky)
    private val digits = Path()
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = craft.base(76f) }
    private val pattern = craft.pattern(76f)
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        strokeWidth = if (compact) 4.4f else if (dark) 3.6f else 2.6f
        color = if (dark) 0xDF101932.toInt() else 0xAA081327.toInt()
    }
    private val edge = Paint(outline).apply {
        strokeWidth = if (sky == Vinyl || sky == Onyx) 1.5f else if (compact) 1.25f else .66f
        color = sky.light.toInt()
    }
    private val thread = Paint(edge).apply {
        strokeWidth = .65f
        color = sky.light.toInt()
        alpha = 207
    }
    private val strand = Paint(thread).apply { color = sky.body.toInt(); alpha = 160 }
    private val rim = Paint(edge).apply { strokeWidth = 1.6f; color = sky.edge.toInt() }
    private val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 9f, 0xA8FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
    }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val star = path("M0 -6 Q.4 -.6 5 0 Q.4 .6 0 6 Q-.4 .6 -5 0 Q-.4 -.6 0 -6Z")
    private fun path(d: String) = PathParser.createPathFromPathData(d)
    private val trail = when (sky) {
        Frost -> "M4 65 Q31 78 60 66 T122 66 M160 66 Q195 77 222 67 T280 66"
        Lantern -> "M4 5Q36 21 64 7Q98 25 142 6Q186 25 220 7Q248 21 280 5 M142 6V58"
        Aurora -> "M3 53C70 115 156 -47 282 32 M2 48C78 107 149 -36 281 26"
        Wings -> "M7 69Q80 47 142 50Q204 47 277 69 M5 73Q80 52 142 51Q204 52 279 73"
        Bamboo -> "M6 67Q81 80 143 40T279 10 M48 70Q73 59 79 47 M182 20L198 25"
        Crown -> "M8 8Q27 36 64 11Q88 34 112 18L142 32 172 18Q196 34 220 11Q257 36 276 8"
        Sapphire -> "M4 18L17 5H109L123 18 M161 18L175 5H266L280 18 M4 57L17 70H109L123 57 M161 57L175 70H266L280 57"
        Rose -> "M3 48C32 90 82 50 142 38S236 -5 281 26 M3 44C32 99 90 43 142 38S236 -12 281 22"
        Ruby -> "M3 5Q36 33 69 15Q105 36 142 23Q179 36 215 15Q248 33 281 5 M142 23V32"
        Aqua -> "M6 8Q52 27 93 6Q142 35 191 6Q232 27 278 8 M142 21V30"
        Onyx -> "M6 10H53L61 2H111L124 15 M160 61L173 74H223L231 66H277"
        Tide -> "M2 52Q43 89 142 38T282 24 M4 55Q46 92 142 42T282 27"
        Wisteria -> "M2 3Q74 19 119 8T281 5 M6 5Q44 27 88 10"
        Ginkgo -> "M2 65C60 43 82 91 150 54Q236 10 282 34 M70 64Q110 86 147 49"
        Orbit -> "M45 24C-123 115 251 30 275 13Q289 0 240 7 M8 68C87 73 217 27 262 2"
        Nebula -> "M8 20Q93 103 246 27T220 26 M30 24Q162 121 281 15"
        Plum -> "M4 19Q49 -3 122 26L153 38 178 31 M98 20L118 6 M119 25L128 44 M160 36L167 22"
        Surge -> "M1 61Q29 77 74 62T144 60T206 63T282 56 M5 66Q29 82 74 67T144 65T206 68T279 61"
        Manta -> "M0 38C27 115 94 42 142 38Q234 25 278 7 M4 40C48 115 80 49 142 41"
        Peacock -> "M6 68Q104 89 143 42Q184 0 279 9 M7 70Q107 92 145 44Q184 5 281 11"
        Fan -> "M5 70L117 69 142 50 167 69 279 70 M6 66H113 M171 66H278"
        Magnolia -> "M20 72C97 72 119 37 145 38Q201 41 239 3 M141 38Q152 63 176 64"
        Speedway -> "M4 18L16 4H110L126 18 M158 58L174 72H268L280 58 M4 68H96 M188 8H280"
        Delft -> "M4 71H116 M168 71H280 M4 5H116 M168 5H280"
        Koi -> "M1 66C98 35 142 90 221 58T273 58 M2 69C88 43 154 91 217 63T272 64"
        Vinyl -> "M3 59H55L62 53 68 65 76 49 83 57 118 57 M166 17H208L213 10 219 26 225 17H281"
        SilverArc -> "M4 51C17 81 116 65 142 70C168 65 267 81 280 51"
        Filament -> "M1 43H33L39 35 46 49 51 41H124 M160 41H231L238 34 246 51 251 43H283"
        Celadon -> "M2 61Q5 73 39 70H91Q129 70 142 58Q155 70 193 70H245Q279 73 282 61"
        Gravity -> "M0 48C78 50 98 53 124 40Q142 26 160 40C183 52 212 48 284 48"
        Whale -> "M4 63Q23 80 55 68T119 68 M164 67Q186 58 219 68T281 62"
        Alpine -> "M2 70L24 54 36 62 45 59 68 71H111 M162 71H202L220 56 228 62 246 47 281 70"
        Phoenix -> "M3 54C28 90 107 50 142 68C172 48 260 90 281 54 M9 64Q50 79 90 65 M194 65Q237 79 275 64"
        Transit -> "M2 65H117L136 55 M167 65H262L280 56M16 70H108 M176 70H258"
        Grove -> "M5 29Q0 66 28 68T104 67L121 73M167 71Q196 60 230 67T280 37"
        Metropolis -> "M2 60H13V49H19V65H24V55H34V66H52V60H59V67H122M164 67H221V59H227V65H241V52H246V63H271V46H276V64H282"
        Shatter -> "M1 47L17 65 9 61 30 71H112 M170 71H251L279 51 268 66 282 62"
        Hanabi -> "M8 21Q36 -3 66 10T119 8M168 8Q193 19 228 8T278 19"
        Dragons -> "M1 59Q23 78 74 64T139 69 M145 69Q165 58 203 64T283 59"
        else -> error("Inlaid clock")
    }.let(::path)
    private val lines = Path()
    private val threadOnTop = sky == Rose || sky == Orbit || sky == Koi || sky == Filament ||
        sky == Tide || sky == Aurora || sky == Manta || sky == Nebula || sky == Surge

    init {
        val face = when (sky) {
            Transit, Metropolis, Shatter, Speedway, Onyx, Sapphire, Vinyl -> "sans-serif-black"
            Gravity, Dragons, SilverArc, Orbit, Filament, Tide, Nebula -> "sans-serif-light"
            Hanabi, Grove, Phoenix, Lantern, Rose, Wisteria, Ginkgo, Ruby, Peacock, Crown -> "serif"
            Frost, Wings, Aqua, Celadon -> "sans-serif-condensed"
            else -> if (craft.ink) "serif" else "sans-serif"
        }
        val font = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 100f
            typeface = Typeface.create(face, when (sky) {
                Plum, Koi, Wings, Peacock -> Typeface.ITALIC
                Frost, Manta, Speedway, Wisteria, Fan, Aqua, Ruby, Surge -> Typeface.BOLD
                else -> Typeface.NORMAL
            })
        }
        val skew = when {
            sky == Speedway || sky == Transit -> -.19f
            craft.flowing || sky == Ginkgo -> -.11f
            sky == Rose || sky == Bamboo -> -.06f
            else -> 0f
        }
        val top = when (sky) {
            Hanabi, Crown, Aqua, Lantern, Ruby, Wisteria -> 15f
            Sapphire, Speedway, Delft -> 9f
            else -> 4f
        }
        val bottom = when (sky) {
            Whale, Alpine, Phoenix, Transit, Grove, Metropolis, Shatter, Dragons,
            SilverArc, Celadon, Surge, Speedway, Fan, Sapphire, Delft -> 64f
            else -> 71f
        }
        val centers = floatArrayOf(32f, 88f, 196f, 252f)
        for ((i, ch) in time.filter { it.isDigit() }.takeLast(4).padStart(4, '0').withIndex()) {
            val p = Path()
            font.getTextPath(ch.toString(), 0, 1, 0f, 0f, p)
            val b = RectF()
            p.computeBounds(b, true)
            val x = centers[i]
            val half = ((bottom - top) * .54f * b.width() / b.height().coerceAtLeast(1f))
                .coerceIn(if (ch == '1') 8f else 17f, if (skew != 0f) 21f else 24f)
            p.transform(Matrix().apply {
                setRectToRect(b, RectF(x - half, top, x + half, bottom), Matrix.ScaleToFit.FILL)
                postSkew(skew, 0f, x, 38f)
            })
            digits.addPath(p)
            when (sky) {
                Vinyl -> repeat(11) { lines.addCircle(x, 38f, 8f + 2.6f * it, Path.Direction.CW) }
                Bamboo -> { lines.moveTo(x-30, 39f); lines.lineTo(x+30, 31f) }
                Speedway -> repeat(3) { lines.moveTo(x-30, 37f+it*3); lines.lineTo(x+30, 35f+it*3) }
                Onyx, Sapphire -> repeat(3) { lines.moveTo(x-32, 36f+it*9); lines.lineTo(x+30, 2f+it*9) }
                Fan -> repeat(15) { lines.moveTo(x, 77f); lines.lineTo(x-57f+it*8, 0f) }
                Delft -> repeat(6) { lines.addCircle(x+10, 75f, 9f+it*4, Path.Direction.CW) }
                Manta, Surge, Koi, Aurora -> repeat(3) {
                    lines.moveTo(x-30, 51f+it*6)
                    lines.rQuadTo(36f, -16f, 60f, 0f)
                }
                else -> Unit
            }
        }
    }

    private fun Canvas.flare(x: Float, y: Float, scale: Float = 1f) = withSave {
        translate(x, y)
        scale(scale, scale)
        drawCircle(0f, 0f, 9f, glint)
        drawPath(star, white)
    }

    override fun drawFace(c: Canvas) = with(c) {
        if (!threadOnTop) drawPath(trail, thread)
        drawPath(digits, outline)
        drawPath(digits, rim)
        drawPath(digits, body)
        if (pattern != null) drawPath(digits, pattern)
        if (!lines.isEmpty) withSave { clipPath(digits); drawPath(lines, strand) }
        drawPath(digits, edge)
        if (threadOnTop) drawPath(trail, thread)
    }

    private val action by lazy(LazyThreadSafetyMode.NONE) { CollectionMotion(craft, trail, ::ornament) }

    override fun drawAccent(c: Canvas, t: Float) {
        if (t <= 0f || t >= 1f) ornament(c) else action.draw(c, t)
        if (craft.gemwork || craft.flowing) {
            c.flare(48f, 12f, .68f)
            c.flare(244f, 63f, .78f)
        }
    }

    private fun ornament(c: Canvas) = with(c) {
        when (sky) {
            Lantern -> {
                drawRoundRect(127f, 21f, 157f, 51f, 14f, 12f, body)
                drawRoundRect(127f, 21f, 157f, 51f, 14f, 12f, edge)
                drawOval(134f, 21f, 150f, 51f, thread)
                drawLine(142f, 20f, 142f, 67f, edge)
                craft.stamp(c, 134f, 15f, 13f, 20f, -55f)
                withSave { scale(-1f, 1f, 142f, 38f); craft.stamp(c, 134f, 15f, 13f, 20f, -55f) }
                flare(142f, 36f)
                for (i in 0..4) drawLine(139f + i*1.5f, 56f, 138f+i*2, 65f, strand)
            }
            Wings, Sapphire, Onyx -> {
                craft.stamp(c, 130f, 38f, 24f, if (sky == Wings) 29f else 49f)
                withSave { scale(-1f, 1f, 142f, 38f); craft.stamp(c, 130f, 38f, 24f, if (sky == Wings) 29f else 49f) }
                flare(142f, 38f, .75f)
            }
            Rose, Ruby, Aqua -> {
                if (sky == Aqua) craft.stamp(c, 142f, 42f, 30f, 30f, -45f)
                else craft.stamp(c, 142f, 43f, 24f, 39f)
                flare(142f, 24f)
                if (sky == Ruby) for (i in 0..6) {
                    drawCircle(69f + i * 10, 15f + i * 2, 1.3f, white)
                    drawCircle(215f - i * 10, 15f + i * 2, 1.3f, white)
                }
            }
            Ginkgo, Magnolia, Plum, Bamboo -> {
                craft.stamp(c, 142f, 37f, 42f, 46f)
                craft.stamp(c, if (sky == Plum) 116f else 166f, if (sky == Plum) 19f else 55f, 22f, 23f, 26f)
                if (sky == Plum) craft.stamp(c, 162f, 32f, 16f, 16f)
            }
            Frost -> {
                craft.stamp(c, 142f, 37f, 48f, 52f)
                craft.stamp(c, 59f, 62f, 17f, 19f)
                craft.stamp(c, 223f, 14f, 17f, 19f)
            }
            Fan -> craft.stamp(c, 142f, 37f, 31f, 52f, 90f)
            Crown -> { craft.stamp(c, 142f, 25f, 56f, 33f); craft.stamp(c, 142f, 52f, 35f, 22f, 180f) }
            Tide -> { craft.stamp(c, 142f, 38f, 38f, 38f); craft.stamp(c, 115f, 54f, 11f, 11f) }
            Nebula -> { craft.stamp(c, 133f, 37f, 69f, 30f, -27f); flare(146f, 28f) }
            Orbit -> { craft.stamp(c, 142f, 38f, 61f, 46f); flare(38f, 66f, .8f); flare(239f, 9f) }
            Wisteria -> { craft.stamp(c, 143f, 32f, 60f, 65f); craft.stamp(c, 13f, 12f, 23f, 25f) }
            Koi -> { craft.stamp(c, 142f, 39f, 44f, 53f); drawCircle(149f, 68f, 2f, thread) }
            Surge -> craft.stamp(c, 142f, 43f, 55f, 52f)
            Peacock -> craft.stamp(c, 142f, 38f, 46f, 61f)
            Speedway -> craft.stamp(c, 142f, 38f, 37f, 38f, 180f)
            Gravity -> craft.stamp(c, 142f, 40f, 61f, 48f)
            Whale, Alpine -> craft.stamp(c, 142f, 37f, 57f, 34f)
            Phoenix -> craft.stamp(c, 142f, 39f, 56f, 42f)
            Grove -> craft.stamp(c, 142f, 37f, 56f, 34f)
            Transit -> craft.stamp(c, 142f, 37f, 37f, 46f)
            Shatter -> craft.stamp(c, 142f, 39f, 56f, 36f)
            Metropolis -> craft.stamp(c, 142f, 37f, 46f, 43f)
            Hanabi -> craft.stamp(c, 142f, 34f, 55f, 44f)
            Dragons -> { craft.stamp(c, 142f, 38f, 51f, 43f); flare(153f, 38f, .65f) }
            else -> craft.stamp(c, 142f, 38f, 44f, 46f)
        }
    }
}
