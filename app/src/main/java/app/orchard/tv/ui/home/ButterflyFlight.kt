package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.withSave
import kotlin.math.abs
import kotlin.random.Random

/** A short climb, a drift across the open part of the wallpaper and a
 * braking turn. Incoming and outgoing paths never retrace one another. */
internal class ButterflyFlight {
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private var seed = Random.nextFloat()
    private var previous = 0f

    fun draw(
        c: Canvas, art: SkyCraft, t: Float, x0: Float, y0: Float, scale: Float,
        x1: Float, y1: Float, ceiling: Float,
    ) {
        if (t < previous) seed = Random.nextFloat()
        previous = t
        val returning = t > .52f
        val dir = if (x1 > x0) 1f else -1f
        val leg = if (returning) 1f - t else t
        val p = ((leg - if (returning) .024f else .041f) / if (returning) .366f else .373f).coerceIn(0f, 1f)
        val hover = if (returning) .58f + .16f * seed else .31f + .19f * seed
        // Slow down on approach to a hover and recover with two quick beats.
        val first = smooth(p / (hover - .035f))
        val second = smooth((p - hover - .035f) / (.965f - hover))
        val f = .16f * smooth(p) + .84f * (first * hover + second * (1 - hover))
        val air = envelope(p)
        val side = if (returning) -1f else 1f
        val bend = side * (38f + seed * 34f)
        val drift = wave(p * 1.47f + seed) * 27f + wave(p * 3.2f + seed) * 8f
        val x = x0 + (x1 - x0) * f + dir * air * (bend * wave(.5f * f) + drift)
        val climb = minOf(82f, (y0 - ceiling) * .53f)
        val height = .67f * f + .33f * smooth((f - .14f) / .86f)
        val slope = y0 + (y1 - y0) * height
        val swoop = -climb * wave(.5f * f) + (26f * side + 14f * wave(p * 2.3f + seed)) * air
        val beating = smooth((leg - .015f) * 42f) * (1 - smooth((p - .86f) * 7.15f))
        val glide = smooth(1f - abs(p - hover) / .12f)
        val cycle = 83f * t + .52f * wave(t * 8f + seed) + .28f * wave(t * 15f)
        val beat = .5f - .5f * cosine(cycle)
        val rest = .5f - .5f * cosine(t * 4.2f + seed)
        val spread = 1f - beating * (.06f + .72f * beat * (1f - .7f * glide)) -
            (1 - beating) * (.14f + .35f * rest) * smooth(f * 10f)
        val perspective = smooth(f * 4f)
        val size = scale + (.71f - scale) * perspective + air * (.1f + .10f * wave(f + seed))
        val y = (slope + swoop - air * beat * 2.7f - 6f * air * wave(5f * p + seed))
            .coerceAtLeast(ceiling + 25f * size)
        val bank = dir * air * (side * 34f + 26f * wave(p * 1.83f + seed))
        val tilt = bank - dir * 13f * smooth((f - .85f) / .15f) + air * wave(5f * p) * 7f
        c.withSave {
            translate(x.coerceIn(23f, 977f), y)
            rotate(tilt)
            scale(size, size)
            for (wing in -1..1 step 2) withSave {
                val lead = 1f + wing * bank * .003f
                skew(0f, wing * (.16f * (1f - spread) + .06f * wave(cycle) * beating))
                scale(-wing * spread * lead, 1f - beating * beat * .09f)
                art.stamp(this, -11.5f, 0f, 25f, 50f)
            }
            body.color = 0xFFF1D4FF.toInt()
            body.strokeWidth = 1.75f
            drawLine(0f, -6f, 0f, 9f, body)
            body.strokeWidth = .58f
            drawLine(0f, -6f, -3.5f, -12f, body)
            drawLine(0f, -6f, 3.5f, -12f, body)
            body.color = 0xFFFFFFFF.toInt()
            drawCircle(0f, -6f, 1.35f, body)
        }
    }
}
