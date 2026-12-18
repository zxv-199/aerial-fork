package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Path
import androidx.core.graphics.withSave
import app.orchard.tv.settings.SkyStyle.*
import kotlin.math.abs

/** One short scene for each dial. All positions are in dial space so changes
 * of desktop scale, time format and screen density cannot move the hands. */
internal class CollectionMotion(
    private val craft: SkyCraft, wire: Path, private val ornament: (Canvas) -> Unit,
) : DialLight(craft.sky) {
    private val line by lazy(LazyThreadSafetyMode.NONE) { LightTrack(wire) }

    fun draw(c: Canvas, t: Float) = with(c) {
        val a = envelope(t)
        val sway = wave(t) * a
        val rise = .5f - .5f * cosine(t)
        when (sky) {
            Frost -> {
                craft.stamp(c, 142f, 37f, 48f, 52f, 120f * rise)
                for (i in 0..1) {
                    val u = if (i == 0) 1f - t else t
                    val h = 49f * a * (.5f - .5f * cosine(u * .75f))
                    craft.stamp(c, 59f + i * 164f + sway * 8f, if (i == 0) 62f - h else 14f + h,
                        17f, 19f, 360f * smooth(u))
                }
            }
            Lantern -> {
                withSave { rotate(11f * a * wave(1.7f * t) * (1f - .7f * t), 142f, 6f); ornament(c) }
                for (i in 0..5) {
                    val f = (t + i / 6f) % 1f
                    spark(142f + 16f * wave(i * .43f + f * .45f), 68f - f * 59f, 3f, envelope(f) * a)
                }
            }
            Aurora -> {
                withSave { rotate(-14f * sway, 142f, 38f); ornament(c) }
                for (i in 0..32) {
                    val f = i / 32f
                    line.at(0, f)
                    val y = line.y
                    val end = y - (11f + 6f * wave(f * 1.6f - t)) * a
                    drawLine(line.x, y, line.x + 3f, end, ink(if (i % 3 == 0) sky.edge else sky.body,
                        a * (.15f + .14f * wave(f - t)), 7f))
                }
                trace(line, t, 1)
            }
            Wings -> {
                val beat = (.5f - .5f * cosine(t * 3)) * a
                for (i in 0..1) withSave {
                    if (i == 1) scale(-1f, 1f, 142f, 38f)
                    rotate(27f * beat, 142f, 38f)
                    craft.stamp(c, 130f, 38f, 24f, 29f + 4f * beat)
                }
                spark(142f, 38f, 5f + 3f * beat)
                trace(line, t, 0)
                trace(line, t, 1, true)
            }
            Bamboo, Ginkgo, Plum, Magnolia -> blossom(c, t)
            Crown -> {
                craft.stamp(c, 142f, 25f - 6f * rise, 56f, 33f)
                craft.stamp(c, 142f, 52f + 4f * rise, 35f, 22f, 180f)
                for (i in 0..6) {
                    val f = t * 3f - abs(i - 3) * .49f
                    spark(115f + 9f * i, 12f + 2f * abs(i - 3), 6f, envelope(f))
                }
            }
            Sapphire -> {
                ornament(c)
                for (i in 0..3) trace(line, t, i, (i == 1 || i == 3))
                drawLine(122f, 13f + 49f * t, 162f, 13f + 49f * t, ink(sky.light, .77f * a, 1.1f))
            }
            Rose -> {
                withSave { scale(1f - .72f * sway * sway, 1f, 142f, 42f); ornament(c) }
                trace(line, t)
                trace(line, t, 1, true)
            }
            Ruby -> {
                // The stone pivots where its cord meets the setting. The chain stays fixed.
                val swing = 19f * wave(t * 1.7f) * a * (1f - .6f * t)
                withSave {
                    rotate(swing, 142f, 23f)
                    craft.stamp(c, 142f, 43f, 24f, 39f)
                    spark(142f - 8f * sway, 48f, 6f, a)
                }
                spark(142f, 24f, 6f)
                for (i in 0..6) for (side in -1..1 step 2) {
                    val x = 142f + side * (73f - i * 10)
                    val y = 15f + i * 2
                    drawCircle(x, y, 1.3f, ink(0xFFFFFFFF, 1f))
                    spark(x, y, 4f, envelope(t * 3f - i * .3f))
                }
            }
            Aqua -> {
                ornament(c)
                val drop = smooth((t - .14f) * 3f)
                spark(142f, 53f + 14f * drop, 4f, envelope((t - .1f) * 2.7f))
                ripples(142f, 67f, (t - .4f) * 1.7f)
            }
            Onyx -> {
                for (i in 0..1) withSave {
                    if (i == 1) scale(-1f, 1f, 142f, 38f)
                    craft.stamp(c, 130f - rise * 6f, 38f - 5f * rise, 24f, 49f)
                }
                trace(line, t)
                trace(line, t, 1, true)
                spark(142f, 38f, 6f + rise * 3f)
            }
            Tide -> {
                ornament(c)
                for (i in 0..2) {
                    val f = t * 1.5f - i * .24f
                    if (f !in 0f..1f) continue
                    line.at(0, f)
                    val r = 3.4f * envelope(f)
                    drawCircle(line.x, line.y, r, ink(sky.light, .87f))
                    spark(line.x - r * .4f, line.y - r * .5f, r)
                }
            }
            Wisteria -> {
                withSave { rotate(8f * sway, 143f, 3f); craft.stamp(c, 143f, 32f, 60f, 65f) }
                craft.stamp(c, 13f, 12f, 23f, 25f, -13f * sway)
                for (i in 0..4) {
                    val f = (t * 1.5f - i * .12f)
                    if (f in 0f..1f) {
                        val x = 123f + 9f * i + wave(f + i * .3f) * 5f
                        drawOval(x, 17f + 52f * f, x + 2.4f, 22f + 52f * f, ink(sky.body, envelope(f)))
                    }
                }
            }
            Orbit -> {
                ornament(c)
                trace(line, t, size = 7f)
                trace(line, t, 1, true)
            }
            Nebula -> {
                withSave { rotate(18f * sway, 142f, 38f); ornament(c) }
                for (i in 0..15) {
                    val u = i * .243f + t * 1.22f
                    val r = (i + 2f) * (1f + rise)
                    spark(142f + r * cosine(u), 38f + r * wave(u) * .6f, 2.6f, a)
                }
            }
            Surge -> {
                withSave { translate(sway * 4f, -7f * rise); rotate(9f * sway, 142f, 64f); ornament(c) }
                spray(145f, 62f, t, 1)
                trace(line, t, 1)
            }
            Manta -> {
                withSave {
                    translate(9f * sway, 6f * a * wave(2f * t))
                    scale(1f - .22f * a * wave(2f * t), 1f, 142f, 38f)
                    rotate(13f * sway, 142f, 38f)
                    ornament(c)
                }
                trace(line, t, size = 3f)
            }
            Peacock, Fan -> {
                // Open the fan from its rivet. Each rib catches light in turn.
                val pivot = if (sky == Fan) 50f else 64f
                val fold = (if (t < .32f) smooth(t / .32f) else smooth((.84f - t) / .52f))
                withSave {
                    scale(1f - .65f * fold, 1f, 142f, pivot)
                    ornament(c)
                    for (i in -4..4) {
                        val r = if (sky == Fan) 28f else 46f
                        val u = i * .027f
                        spark(142f + r * wave(u), pivot - r * cosine(u), 3.8f, envelope(3f * t - 1.2f - i * .18f))
                    }
                }
                if (sky == Peacock) trace(line, t)
            }
            Speedway -> {
                ornament(c)
                for (i in 0..3) trace(line, t * 1.8f - .22f * i, i, i % 2 == 1, 6f)
            }
            Delft -> {
                withSave { rotate(-12f * sway, 142f, 38f); ornament(c) }
                for (i in 0..3) {
                    val dir = if (i % 2 == 0) 1f else -1f
                    val x = 142f - dir * 28f
                    val y = if (i < 2) 68f else 8f
                    for (k in 1..7) {
                        val f = (t * 1.8f - k * .1f)
                        val r = envelope(f) * 3.5f
                        drawCircle(x - dir * k * 14f, y, r, ink(sky.body, .85f, .9f))
                        drawCircle(x - dir * k * 14f, y, r * .45f, ink(sky.light, .92f))
                    }
                }
            }
            Koi -> {
                val x = 142f + 10f * sway
                val y = 39f - 8f * rise
                craft.stamp(c, x, y, 44f - 6f * rise, 53f, 30f * sway + 7f * wave(4f * t) * a)
                drawCircle(149f, 68f, 2f, ink(sky.light, .8f, .65f))
                ripples(149f, 68f, t)
                for (i in 0..2) {
                    val f = (t + i / 3f) % 1f
                    drawCircle(124f + 4f * wave(f) + i * 3f, 59f - f * 48f, 1f + f * 2f,
                        ink(sky.light, a * envelope(f), .85f))
                }
            }
            Vinyl -> {
                vinyl(142f, 38f, 22f, t)
                trace(line, t)
                trace(line, t, 1)
            }
            SilverArc -> {
                withSave { translate(0f, -5f * rise); ornament(c) }
                trace(line, t, size = 7f)
                spark(142f, 24f - rise * 12f, 8f, rise)
            }
            Filament -> {
                withSave { scale(1f, 1f + a * wave(3f * t) * .22f, 142f, 38f); ornament(c) }
                trace(line, t * 2f)
                trace(line, t * 2f - 1f, 1)
            }
            Celadon -> {
                withSave { scale(1f - .32f * sway * sway, 1f, 142f, 58f); ornament(c) }
                ripples(142f, 63f, t)
                trace(line, t, size = 3f)
            }
            Gravity, Whale, Alpine, Phoenix, Transit, Grove, Metropolis, Shatter, Hanabi, Dragons -> horizon(c, t)
            Veil, Chain, Butterfly, Crane, Moon -> error("Inlaid dial")
        }
    }

    private fun blossom(c: Canvas, t: Float) = with(c) {
        val breeze = wave(t) * envelope(t)
        val plum = sky == Plum
        val f = smooth(t)
        val bloom = envelope(t)
        val angle = when (sky) {
            Bamboo -> breeze * 17f
            Ginkgo -> -breeze * 13f
            Magnolia -> 8f * breeze
            else -> 16f * breeze
        }
        withSave {
            rotate(angle, 142f, if (plum) 37f else 58f)
            craft.stamp(c, 142f, 37f, 42f + if (sky == Magnolia) 7f * bloom else 0f, 46f)
        }
        if (plum) craft.stamp(c, 162f, 32f, 16f + bloom * 5f, 16f + bloom * 5f)
        val x = if (plum) 116f else 166f
        val y = if (plum) 19f else 55f
        if (sky == Ginkgo || plum) {
            // The bud reappears on the branch as the falling leaf fades.
            val scale = smooth((t - .66f) * 3f) + smooth((.34f - t) * 3f)
            val flutter = 1f - .53f * abs(wave(2f * t))
            val r = 1f - smooth((t - .65f) * 3f)
            craft.stamp(c, x, y, 22f * scale, 23f * scale, 26f)
            if (r > 0f && scale < 1f) {
                val drift = if (plum) -67f else 71f
                val fall = if (plum) 46f * f else -21f * breeze + 12f * f
                val m = r * smooth(t * 4f)
                craft.stamp(c, x + drift * f + 5f * breeze, y + fall, 22f * m * flutter, 23f * m, 26f + 165f * f)
            }
        } else {
            craft.stamp(c, x, y, 22f, 23f, 26f - 26f * breeze)
            trace(line, t, reverse = sky == Bamboo, size = 4f)
        }
    }

    private fun Canvas.ripples(x: Float, y: Float, t: Float) {
        for (i in 0..2) {
            val f = (1.6f * t - i * .3f)
            if (f <= 0f || f >= 1f) continue
            val r = 35f * f
            drawOval(x - r, y - r * .17f, x + r, y + r * .17f, ink(sky.light, envelope(f) * (1f - f), 1f))
        }
    }

    private fun Canvas.spray(x: Float, y: Float, t: Float, side: Int) {
        for (i in 0..8) {
            val f = 1.4f * t - .05f * i
            if (f !in 0f..1f) continue
            val h = 18f + (i * 13 % 19)
            val dx = (8f + 5f * i) * f * side
            val dy = 4f * h * f * (1f - f)
            spark(x + dx, y - dy, 3.2f, envelope(f))
        }
    }

    private fun horizon(c: Canvas, t: Float) = with(c) {
        val a = envelope(t)
        val rise = .5f - .5f * cosine(t)
        when (sky) {
            Gravity -> {
                ornament(c)
                for (i in 0..11) {
                    val u = i * .29f + t * (1f + rise * .65f)
                    val r = (51f - 40f * rise) * (1f + i / 20f)
                    spark(142f + r * cosine(u), 39f + r * wave(u) * .33f, 3f, a)
                }
                drawOval(112f, 31f, 172f, 49f, ink(sky.light, .83f * rise, 1.1f))
            }
            Whale -> {
                val f = smooth(t)
                val leap = 4f * f * (1f - f)
                withSave {
                    translate(-11f * wave(t), -15f * leap)
                    rotate(-25f * wave(t), 142f, 37f)
                    ornament(c)
                }
                spray(131f, 62f, t * 1.65f, -1)
                spray(153f, 62f, (t - .38f) * 1.6f, 1)
                ripples(142f, 65f, (t - .48f) * 1.9f)
            }
            Alpine -> {
                val y = 41f - 29f * rise
                drawCircle(143f, y, 8f, ink(sky.body, a))
                spark(143f, y, 11f, a)
                ornament(c)
                trace(line, t, 0, true)
                trace(line, t, 1)
            }
            Phoenix -> {
                val wing = rise * (.7f + .3f * cosine(t * 4))
                withSave { translate(0f, -9f * rise); scale(1f + wing * .16f, 1f, 142f, 38f); ornament(c) }
                for (side in -1..1 step 2) for (i in 0..8) {
                    val f = t * 1.5f - .06f * i
                    if (f !in 0f..1f) continue
                    val x = 142f + side * (17 + i * 5) * f
                    val y = 69f - f * (44 - i * 2) + 3f * wave(f * 2)
                    drawLine(x, y, x - side * 3f, y + 6f, ink(sky.body, envelope(f), 1.3f))
                    spark(x, y, 2.8f, envelope(f))
                }
            }
            Transit -> {
                val x = t * 348f - 12f
                for (i in 0..3) {
                    val at = x - i * 14f
                    val fade = envelope(at / 284f)
                    if (fade <= 0f) continue
                    val y = 62f - 9f * smooth((at - 112f) / 23f) * smooth((169f - at) / 22f)
                    drawRoundRect(at - 6f, y - 2.5f, at + 6f, y + 2.5f, 2f, 2f, ink(sky.edge, fade))
                    drawLine(at - 5f, y + 1.5f, at + 5f, y + 1.5f, ink(sky.body, fade, 1.2f))
                    for (j in -1..1) drawCircle(at + j * 3f, y - .9f, .94f, ink(sky.light, fade))
                    if (i == 0) spark(at + 6f, y, 5f, fade)
                }
                ornament(c)
                spark(142f, 48f, 11f, envelope((t - .35f) * 4f))
            }
            Grove -> {
                ornament(c)
                for (i in 0..11) {
                    val f = t + i * .17f
                    val x = 16f + i * 22f + 9f * wave(f)
                    val y = 61f - 21f * rise + 8f * cosine(2f * f)
                    spark(x, y, 4.5f, a * (.58f + .42f * cosine(2f * f)))
                }
            }
            Metropolis -> {
                ornament(c)
                for (i in 0..22) {
                    if (i in 10..12) continue
                    val x = 10f + i * 12f
                    val h = 5f + (i * 17 % 19)
                    val f = envelope(2f * t - i / 22f)
                    drawLine(x, 65f, x, 65f - h * f, ink(sky.edge, .44f * f, 6f))
                    for (j in 1..4) if (4f * j < h * f) {
                        drawLine(x - .8f, 65f - j * 4, x + .8f, 65f - j * 4, ink(sky.light, f, 1f))
                    }
                }
                trace(line, t)
                trace(line, t, 1)
            }
            Shatter -> {
                ornament(c)
                for (side in -1..1 step 2) for (i in 0..6) {
                    val x = 142f + side * (24f + rise * (23f + 12f * i))
                    val y = 39f + (i * 13 % 41 - 20) * rise
                    drawLine(x, y, x - side * 8f, y + 3f, ink(sky.body, a, 1.6f))
                    spark(x, y, 3.8f, a)
                }
            }
            Hanabi -> {
                ornament(c)
                for (i in 0..2) {
                    val f = t * 2.1f - i * .55f
                    if (f !in 0f..1f) continue
                    val x = if (i == 0) 61f else if (i == 1) 222f else 142f
                    if (f < .26f) {
                        spark(x, 65f - f * 143f, 4f, smooth(f * 18f))
                        continue
                    }
                    val u = (f - .26f) / .74f
                    for (j in 0..19) {
                        val angle = j / 20f
                        val r = (if (j % 2 == 0) 26f else 18f) * u * (2f - u)
                        val dx = r * cosine(angle)
                        val dy = r * wave(angle)
                        val y = 28f + 15f * u * u
                        drawLine(x + dx * .7f, y + dy * .7f, x + dx, y + dy,
                            ink(if (j % 2 == 0) sky.body else sky.light, 1f - u, 1.1f))
                        spark(x + dx, y + dy, 2f, 1f - u)
                    }
                }
            }
            Dragons -> {
                ornament(c)
                for (side in -1..1 step 2) for (i in 0..14) {
                    val f = t * 1.6f - i * .023f
                    if (f !in 0f..1f) continue
                    val x = 142f + side * (135f - 119f * f)
                    val y = 60f - f * 24f + side * wave(1.7f * f) * 9f
                    drawCircle(x, y, 3.7f - i * .18f,
                        ink(if (side == 1) sky.edge else sky.body, envelope(f) * (1f - i / 16f)))
                    if (i == 0) spark(x, y, 6f, envelope(f))
                }
                spark(142f, 38f, 14f, envelope((t - .56f) * 2.4f))
            }
            else -> error("Not a horizon scene")
        }
    }
}
