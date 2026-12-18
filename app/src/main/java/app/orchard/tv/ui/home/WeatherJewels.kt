package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import app.orchard.tv.settings.SkyStyle.*
import kotlin.math.PI
import kotlin.math.sin

/** 94 x 64. Keep the centre free for the forecast and the area below it free for precipitation. */
internal class WeatherJewels(private val craft: SkyCraft) {
    private val sky = craft.sky
    private val symmetric = when (sky) {
        Dragons, Wings, Crane, Butterfly, Crown, Sapphire, Rose, Onyx, Moon, SilverArc, Filament, Celadon -> true
        else -> false
    }
    val offset = when {
        symmetric -> 19f
        sky == Ruby || sky == Aqua || sky == Lantern || sky == Orbit || sky == Nebula -> 7f
        else -> 30f
    }
    val cloud: Path = PathParser.createPathFromPathData(when {
        craft.cut -> "M2 36V29L10 21H17L25 10H39L49 24H54L61 31V40L55 45H11Z"
        craft.ink || sky == Celadon || sky == Lantern -> "M20 45C-5 45 0 20 15 24C18 4 42 6 44 20C60 14 68 42 50 45H34C24 45 25 32 33 32Q38 32 37 37C36 34 30 35 32 39Q35 44 43 40Q39 45 20 45Z"
        craft.flowing -> "M2 40C14 38 6 19 23 23C34 1 50 12 50 24C66 25 67 45 46 44C29 41 25 52 2 40Z"
        sky == Vinyl -> "M13 45A12 12 0 1 1 16 21A16 16 0 0 1 47 21A12 12 0 1 1 50 45Z"
        sky == Frost || sky == Chain -> "M4 35L8 24 17 22 24 12 36 10 45 16 48 24 57 26 61 37 53 45H12Z"
        else -> "M15 45C-3 45 -1 22 15 22C20 4 44 7 47 23C64 22 67 45 49 45Z"
    })
    private val setting = PathParser.createPathFromPathData(when (sky) {
        Frost -> "M3 39L17 31 12 15M17 31L36 28M17 31L27 48M17 31L6 21"
        Lantern -> "M4 7Q21 15 45 6T90 5M75 5V53M69 47H81"
        Aurora -> "M1 45C20 18 48 69 92 32M4 50C28 25 52 70 91 37"
        Chain -> "M5 7Q37 22 87 7M5 7Q12 31 23 35"
        Wings, Crane -> "M2 18L24 27 31 41M92 18L70 27 63 41"
        Veil -> "M4 22C18 64 40 8 91 40M4 28C18 70 47 9 91 43"
        Moon, Orbit -> "M26 47C-39 75 57 11 87 15Q108 17 58 39"
        Bamboo -> "M6 61Q10 16 46 4M12 36Q18 12 5 8"
        Butterfly -> "M16 32Q7 7 23 13M78 32Q87 7 71 13"
        Crown -> "M11 15Q29 32 47 16Q65 32 83 15"
        Sapphire -> "M4 31L19 17H31M63 17H75L90 31M18 39L26 49M76 39L68 49"
        Rose -> "M4 38C2 -8 89 69 90 25C90 -8 2 75 4 38"
        Ruby, Aqua -> "M2 6Q42 27 74 7Q86 15 92 9M74 7V20"
        Onyx -> "M5 19L21 34 5 49M89 19L73 34 89 49"
        Tide -> "M3 45Q25 65 52 40T92 34M6 49Q23 69 55 43"
        Wisteria -> "M3 45Q9 2 51 5"
        Ginkgo -> "M4 51Q13 39 25 27M6 52Q47 47 83 52"
        Nebula -> "M2 44Q38 35 91 9M20 41Q58 42 91 13"
        Plum -> "M5 56Q17 36 11 8M13 28Q26 27 33 13M12 46L26 41"
        Surge, Koi -> "M2 46Q19 57 38 46T89 40M6 53Q22 61 39 51T90 44"
        Manta -> "M2 59C24 29 34 12 90 21M9 58Q42 9 90 24"
        Peacock -> "M8 58Q18 35 31 27Q54 7 77 7"
        Fan -> "M8 55L23 40 12 6M8 55L26 42 43 16"
        Magnolia -> "M1 21Q12 48 33 45T78 8M17 41Q14 23 29 17"
        Speedway -> "M1 29H33M4 38H27M10 47H25M63 5H79L91 18"
        Delft -> "M4 32Q18 55 34 44C52 34 11 13 28 10Q36 8 35 16"
        Vinyl -> "M6 19H21L25 9 32 18H53M4 47H22L26 55 32 47H42"
        SilverArc -> "M2 35Q47 61 92 35Q47 68 2 35Z"
        Filament -> "M1 37H12L16 25 19 47 23 37H35M61 37H71L75 25 78 47 82 37H93"
        Celadon -> "M4 26Q6 51 30 47M90 26Q88 51 64 47"
        Gravity -> "M4 32Q18 26 27 33T69 37L90 34"
        Whale -> "M2 40Q11 52 32 43T67 42T92 38"
        Alpine -> "M2 45L14 30 23 38 33 24 52 45H85"
        Phoenix -> "M1 29Q10 55 40 44M3 38Q11 50 22 48"
        Transit -> "M1 43H37L52 34H91M3 49H30"
        Grove -> "M3 41Q9 56 27 43Q38 33 46 44M7 28Q23 17 34 35"
        Metropolis -> "M2 44H9V23H14V39H18V12H23V41H29V20H34V44H77"
        Shatter -> "M4 43L16 23 11 40 29 19 21 43H58"
        Hanabi -> "M2 45Q16 23 34 45M2 48Q16 32 34 48M9 43V50M27 43V50"
        Dragons -> "M2 35Q11 58 46 42Q81 58 92 35"
    })
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sky.light.toInt()
        style = Paint.Style.STROKE
        strokeWidth = if (craft.cut) 1.7f else 1.2f
        strokeCap = Paint.Cap.ROUND
    }
    private val shade = Paint(wire).apply { color = sky.edge.toInt(); strokeWidth += 1.15f }
    private val bead = Paint(wire).apply { style = Paint.Style.FILL }
    private val silk = if (sky == Lantern) Paint(bead).apply {
        shader = android.graphics.RadialGradient(75f, 31f, 17f, 0xFFFFE685.toInt(),
            0xFFC01821.toInt(), android.graphics.Shader.TileMode.CLAMP)
    } else null

    fun behind(c: Canvas) {
        c.drawPath(setting, shade)
        c.drawPath(setting, wire)
    }

    private fun pair(c: Canvas, x: Float, y: Float, w: Float, h: Float, tilt: Float = 0f) {
        craft.stamp(c, x, y, w, h, tilt)
        c.withSave { scale(-1f, 1f, 47f, 32f); craft.stamp(c, x, y, w, h, tilt) }
    }

    fun inlay(c: Canvas, t: Float) {
        val swing = sin(2 * PI * t).toFloat()
        val lift = .5f - .5f * cosine(t)
        when (sky) {
            Frost -> craft.stamp(c, 20f, 32f, 38f, 42f, swing * 5f)
            Lantern -> {
                c.drawRoundRect(60f, 16f, 90f, 46f, 13f, 11f, requireNotNull(silk))
                c.drawRoundRect(60f, 16f, 90f, 46f, 13f, 11f, wire)
                c.drawOval(68f, 16f, 82f, 46f, wire)
                craft.stamp(c, 68f, 13f, 13f, 16f, -43f)
                c.withSave { scale(-1f, 1f, 75f, 13f); craft.stamp(c, 68f, 13f, 13f, 16f, -43f) }
                repeat(3) { c.drawLine(71f + 4 * it, 44f, 71f + 4 * it + swing, 56f, shade) }
            }
            Aurora -> craft.stamp(c, 21f, 31f, 38f, 48f, -12f + 10f * swing)
            Chain -> {
                craft.stamp(c, 19f, 32f, 32f, 35f, swing * 6f)
                craft.stamp(c, 8f, 9f, 12f, 12f)
                craft.stamp(c, 83f, 9f, 12f, 12f)
            }
            Wings -> pair(c, 15f, 32f, 30f, 32f, 8f * swing)
            Veil -> craft.stamp(c, 20f, 33f, 33f, 35f, 40f + swing * 7f)
            Moon -> pair(c, 12f, 32f - 4f * lift, 15f, 21f, swing * 7f)
            Bamboo -> craft.stamp(c, 26f, 29f, 51f, 52f, 5f * swing)
            Butterfly -> {
                val fold = 11f * (.5f - .5f * cosine(6f * t)) * envelope(t)
                pair(c, 16f + fold / 2, 35f - 3f * lift, 29f - fold, 44f - fold * .36f, 6f * swing)
            }
            Crown -> craft.stamp(c, 47f, 13f - 2f * lift, 41f, 25f)
            Sapphire -> pair(c, 13f, 32f, 23f - 7f * lift, 36f)
            Rose -> pair(c, 14f, 31f, 21f, 27f, 20f + swing * 11f)
            Ruby -> craft.stamp(c, 74f + swing, 31f, 28f, 40f, -4f * swing)
            Aqua -> craft.stamp(c, 74f + swing, 32f, 28f, 28f, -45f - swing * 4f)
            Onyx -> pair(c, 14f - 2f * lift, 34f, 26f, 32f)
            Tide -> {
                craft.stamp(c, 20f, 38f, 33f, 33f)
                craft.stamp(c, 9f, 15f + swing, 11f, 11f)
            }
            Wisteria -> craft.stamp(c, 28f + swing, 28f, 55f, 54f, -2f * swing)
            Ginkgo -> craft.stamp(c, 21f, 31f, 40f, 44f, 7f + swing * 4f)
            Orbit -> craft.stamp(c, 72f, 27f + swing, 44f, 32f)
            Nebula -> craft.stamp(c, 68f, 26f, 53f, 27f, -19f + 10f * swing)
            Plum -> {
                craft.stamp(c, 19f, 27f, 34f, 32f, 17f * swing)
                craft.stamp(c, 12f, 48f, 17f, 16f)
                craft.stamp(c, 34f, 11f, 17f, 15f)
            }
            Surge -> craft.stamp(c, 23f, 33f + swing, 43f, 46f)
            Manta -> craft.stamp(c, 22f, 31f - swing, 44f, 38f)
            Peacock -> craft.stamp(c, 22f, 29f, 44f, 51f, swing * 3f)
            Fan -> craft.stamp(c, 21f, 33f, 37f, 48f - 13f * lift, -8f)
            Magnolia -> craft.stamp(c, 21f, 31f, 41f, 39f, swing * 5f)
            Speedway -> craft.stamp(c, 18f + 5f * lift, 32f, 32f, 35f, 180f)
            Delft -> craft.stamp(c, 20f, 33f, 36f, 36f, 8f * swing)
            Koi -> craft.stamp(c, 21f + swing, 29f, 38f, 47f, -4f * swing)
            Vinyl -> craft.stamp(c, 21f, 32f, 40f, 40f, 360f * smooth(t))
            SilverArc -> pair(c, 15f, 34f - 4f * lift, 27f, 32f)
            Crane -> pair(c, 16f, 32f, 31f, 35f, 14f * lift)
            Filament -> pair(c, 14f, 33f, 24f, 27f + 6f * wave(3f * t))
            Celadon -> pair(c, 16f, 35f, 28f, 29f, 18f - 13f * lift)
            Gravity -> craft.stamp(c, 22f, 32f, 44f, 34f, 10f * swing)
            Whale -> craft.stamp(c, 22f, 33f - 6f * lift, 46f, 29f, -12f * swing)
            Alpine -> craft.stamp(c, 21f, 32f, 46f, 24f)
            Phoenix -> craft.stamp(c, 19f, 30f - 4f * lift, 48f, 34f + 4f * swing)
            Transit -> craft.stamp(c, 17f, 29f, 32f, 40f)
            Grove -> craft.stamp(c, 21f, 31f, 43f, 26f)
            Metropolis -> craft.stamp(c, 20f, 28f, 38f, 35f)
            Shatter -> craft.stamp(c, 20f, 33f, 43f, 28f)
            Hanabi -> craft.stamp(c, 18f, 22f, 40f + 2f * swing, 31f + swing)
            Dragons -> pair(c, 13f, 31f, 28f, 26f, 4f * swing)
        }
        if (t > 0f && t < 1f) {
            val a = envelope(t)
            when (sky) {
                Transit -> {
                    val x = 6f + t * 42f
                    c.drawLine(x, 45f, x + 8f, 45f, wire)
                    c.drawCircle(x + 9f, 45f, 3f * a, bead)
                }
                Hanabi -> for (i in 0..8) {
                    val r = 17f * lift
                    c.drawCircle(20f + r * cosine(i / 9f), 21f + r * wave(i / 9f), 2f * a, bead)
                }
                Grove, Metropolis -> for (i in 0..3) {
                    val y = if (sky == Grove) 24f + 14f * wave(t + i * .22f) else 28f + i % 2 * 9f
                    c.drawCircle(9f + 7f * i, y, (1.6f + wave(t + i * .23f)) * a, bead)
                }
                Alpine -> c.drawCircle(22f, 20f - 11f * lift, 5f * a, bead)
                Shatter -> for (i in 0..2) c.drawCircle(8f + 8f * i, 38f - 23f * lift, a * 2f, bead)
                else -> Unit
            }
        }
        if (craft.gemwork) c.drawCircle(15f, 23f, 1.7f + swing * .6f, bead)
    }
}
