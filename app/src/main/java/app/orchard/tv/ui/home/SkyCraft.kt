package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.*
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import app.orchard.tv.R
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.settings.SkyStyle.*

/** Transparent inlays are compiled alongside the shelf. The ID is shared by the time,
 * the painted sky and samples. No drawable lookup or full shelf decoding on a minute tick. */
internal class SkyCraft(resources: Resources, val sky: SkyStyle) {
    private val stamp = when (sky) {
        Frost -> R.drawable.crest_frost
        Lantern -> R.drawable.crest_lantern
        Chain -> R.drawable.inlay_chain
        Wings -> R.drawable.crest_wings
        Bamboo -> R.drawable.crest_bamboo
        Butterfly -> R.drawable.inlay_butterfly
        Crown -> R.drawable.crest_crown
        Sapphire -> R.drawable.crest_sapphire
        Rose -> R.drawable.crest_rose
        Ruby -> R.drawable.crest_ruby
        Aqua -> R.drawable.crest_aqua
        Onyx -> R.drawable.crest_onyx
        Tide -> R.drawable.crest_tide
        Wisteria -> R.drawable.crest_wisteria
        Ginkgo -> R.drawable.crest_ginkgo
        Orbit -> R.drawable.crest_orbit
        Nebula -> R.drawable.crest_nebula
        Plum -> R.drawable.crest_plum
        Surge -> R.drawable.crest_surge
        Manta -> R.drawable.crest_manta
        Peacock -> R.drawable.crest_peacock
        Fan -> R.drawable.crest_fan
        Magnolia -> R.drawable.crest_magnolia
        Speedway -> R.drawable.crest_speedway
        Delft -> R.drawable.crest_delft
        Koi -> R.drawable.crest_koi
        Vinyl -> R.drawable.crest_vinyl
        Crane -> R.drawable.inlay_crane
        Gravity -> R.drawable.crest_gravity
        Whale -> R.drawable.crest_whale
        Alpine -> R.drawable.crest_alpine
        Phoenix -> R.drawable.crest_phoenix
        Transit -> R.drawable.crest_transit
        Grove -> R.drawable.crest_grove
        Metropolis -> R.drawable.crest_metropolis
        Shatter -> R.drawable.crest_shatter
        Hanabi -> R.drawable.crest_hanabi
        Dragons -> R.drawable.crest_dragons
        Aurora, Veil, Moon, SilverArc, Filament, Celadon -> 0
    }
    private val gem = if (stamp == 0) null else prism(resources, stamp)
    private val texture = when (sky) {
        Veil, Aurora -> prism(resources, R.drawable.dial_veil)
        Chain -> prism(resources, R.drawable.dial_chain)
        Butterfly -> prism(resources, R.drawable.dial_butterfly)
        Moon, Frost -> prism(resources, R.drawable.moon_prism)
        Crane -> prism(resources, R.drawable.dial_crane)
        else -> gem
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    val cut = sky == Shatter || sky == Transit || sky == Onyx || sky == Crane || sky == Speedway || sky == Sapphire
    val ink = sky == Plum || sky == Bamboo || sky == Koi || sky == Fan || sky == Delft || sky == Magnolia
    val flowing = sky == Whale || sky == Phoenix || sky == Surge || sky == Manta || sky == Aurora || sky == Nebula || sky == Veil
    val gemwork = sky == Chain || sky == Wings || sky == Sapphire || sky == Aqua || sky == Ruby ||
        sky == Crown || sky == Rose || sky == Butterfly || sky == Frost || sky == Wisteria
    private fun ramp(x: Float, y: Float, vararg colors: Long) = LinearGradient(0f, 0f, x, y,
        IntArray(colors.size) { colors[it].toInt() }, null, Shader.TileMode.MIRROR)

    fun base(size: Float): Shader = with(sky) {
        when (sky) {
            Vinyl -> SweepGradient(size * .54f, size * .51f,
                intArrayOf(0xff231b22.toInt(), 0xffa89180.toInt(), 0xff332936.toInt(), 0xff121523.toInt(),
                    0xff735544.toInt(), 0xff1d1f2b.toInt(), 0xff231b22.toInt()), null)
            Gravity, Dragons -> ramp(size * 3.6f, 0f, body, light, edge, 0xFFC3F3FF)
            Alpine -> ramp(0f, size, 0xFFFFA060, light, 0xFFB7D5FF, edge)
            Phoenix, Hanabi -> ramp(0f, size, light, body, edge, body)
            Grove -> ramp(size * .2f, size, 0xFFFFE590, light, body, edge)
            Shatter, Whale -> ramp(size * .45f, size, edge, light, body, 0xFFF1FFFF, edge)
            Tide, Celadon, Moon, Rose -> RadialGradient(size * .36f, size * .28f, size * .9f,
                intArrayOf(Color.WHITE, light.toInt(), body.toInt(), edge.toInt(), light.toInt()), null, Shader.TileMode.MIRROR)
            Onyx -> ramp(size * .23f, size, 0xFF111827, 0xFF46495B, 0xFF0B111C, 0xFF584938, 0xFF0D111B)
            Speedway, Filament -> ramp(size * 2.5f, size * .2f, 0xFF12DBFE, light, edge, body, 0xFFFAF7FF)
            Plum -> ramp(0f, size, 0xFFFFF1ED, 0xFFFFF2E3, 0xFFEBA99D, 0xFFA31B38)
            Bamboo -> ramp(size * .15f, size, light, 0xFFF9E3A9, body, 0xFF5D9168)
            Fan, Lantern, Ginkgo -> ramp(size * .5f, size * .36f, 0xFF9C5729, light, 0xFFFFD080, body, light)
            Koi -> ramp(size * .3f, size, 0xFFFFFEF0, 0xFF7AEADE, 0xFF179C9D, 0xFF90F1DB)
            Delft -> ramp(0f, size, 0xFFF5FFFF, 0xFFBCDFFF, 0xFFFCFFFF, 0xFF6E9ED8)
            Orbit, Nebula, Manta -> ramp(size * .65f, size, light, body, 0xFF37387D, edge, light)
            else -> ramp(size * .4f, size * .64f, light, body, edge, body, light)
        }
    }

    fun pattern(size: Float): Paint? = texture?.let { art ->
        val depth = size * when (sky) {
            Plum, Delft, Rose, Crown, Bamboo -> .41f
            Chain, Moon, Frost -> .58f
            Lantern, Magnolia, Peacock, Fan, Onyx, Surge -> 1.02f
            else -> .77f
        }
        Paint(paint).apply {
            alpha = when (sky) {
                Frost, Plum, Bamboo, Magnolia, Ginkgo, Koi -> 96
                Vinyl, Tide, Lantern, Manta, Crane -> 115
                Delft, Fan, Peacock -> 164
                else -> if (sky.outline.artwork.scene) 104 else 202
            }
            shader = BitmapShader(art, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
                setLocalMatrix(Matrix().apply {
                    val scale = depth / maxOf(art.width, art.height)
                    setScale(scale, scale)
                    postRotate(when { cut -> 30f; ink -> -16f; flowing -> -25f; else -> 12f })
                })
            }
        }
    }

    private val symbol = when (sky) {
        Celadon -> "M0 16Q-15 16 -19 -4Q-4 -2 0 16Q4 -2 19 -4Q15 16 0 16Z M0 6Q-12 -9 0 -21Q12 -9 0 6Z M-14 18H14L10 21H-10Z"
        SilverArc -> "M-20 -6Q0 9 20 -6Q0 17 -20 -6Z M0 -21L3 -12 12 -10 3 -8 0 0 -3 -8 -12 -10 -3 -12Z"
        Filament -> "M-20 1H-10L-4 -17 3 9 8 -3H18V0H10L2 21 -4 -6 -8 4H-20Z"
        Veil, Aurora -> "M-18 14Q0 -31 19 -12Q-4 -19 -18 14Z M-18 15Q7 -17 19 -9Q-3 0 -11 20Z M-9 20Q22 -14 19 -6Q15 16 -9 20Z"
        else -> "M0 -22L4 -5 20 0 4 5 0 22 -4 5 -20 0 -4 -5Z"
    }.let(PathParser::createPathFromPathData)
    private val iconColor = Paint(paint).apply { shader = base(35f) }
    private val iconEdge = Paint(paint).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = sky.light.toInt()
    }
    fun stamp(c: Canvas, x: Float, y: Float, width: Float, height: Float, angle: Float = 0f) = c.withSave {
        translate(x, y)
        if (angle != 0f) rotate(angle)
        if (gem == null) {
            scale(width / 40f, height / 44f)
            drawPath(symbol, iconColor)
            drawPath(symbol, iconEdge)
        } else {
            box.set(-width / 2, -height / 2, width / 2, height / 2)
            drawBitmap(gem, null, box, paint)
        }
    }
}
