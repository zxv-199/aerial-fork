package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.*
import kotlin.random.Random

internal class SnowPack(private val rim: WeatherSurface, power: Float) {
    private val random = Random(359)
    private val n = ceil(rim.span / 1.1f).toInt().coerceIn(8, 960)
    private val step = rim.span / n
    private val cap = (3.3f + 9.1f * power) * if (rim.thin) .58f else 1f
    private val snow = FloatArray(n + 1)
    private val base = FloatArray(n + 1)
    private val limit = FloatArray(n + 1)
    private val grain = FloatArray(n + 1) { random.nextFloat() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val powder = PowderSurface(rim.left, step, base, snow)
    private var dirty = false
    private var redraw = 0f
    private val loose = Array(24) { Grain() }
    private var next = 0
    private var settleTime = 0f

    private class Grain {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var r = 0f
        var life = 0f
    }

    init {
        // These are retention limits only. Every column starts completely empty.
        for (i in 0..n) profile(i)
    }

    private fun profile(i: Int) {
        val x = rim.left + i * step
        val h = rim.y(x)
        base[i] = h
        if (!h.isFinite()) {
            limit[i] = 0f
            return
        }
        val slope = abs(rim.slope(x))
        val exposure = .77f + .15f * wave(x / 119f) + .126f * wave(x / 61f) +
            .032f * wave(x / 19f) + .055f * grain[i]
        val shoulder = 1f + .15f * smooth((abs(i.toFloat() / n - .5f) - .36f) / .11f)
        limit[i] = min(14f, cap * shoulder * exposure) * (1f - smooth((slope - .24f) / .68f))
    }

    private fun scatter(x: Float, y: Float, r: Float, vx: Float) {
        val g = loose[next++]
        if (next == loose.size) next = 0
        g.x = x
        g.y = y
        g.r = r
        g.vx = vx
        g.vy = -random.nextFloat() * 11f
        g.life = .32f + random.nextFloat() * .43f
    }

    fun depth(x: Float) = snow[((x - rim.left) / step).roundToInt().coerceIn(0, n)]

    fun settle(x: Float, r: Float, lean: Float) {
        val at = ((x - rim.left) / step).roundToInt().coerceIn(0, n)
        val slope = rim.slope(x)
        if (abs(slope) > .8f || limit[at] < .1f) {
            scatter(x, rim.y(x), r * .72f, sign(slope) * 18f + lean * 5f)
            return
        }
        dirty = true
        val spread = (r * 1.94f / step).roundToInt().coerceIn(1, 10)
        for (i in max(0, at - spread)..min(n, at + spread)) {
            if (limit[i] <= 0f || abs(base[i] - base[at]) > 1.6f * r + .9f) continue
            val d = abs(i - at) / (spread + .5f)
            val load = r * (.76f + .17f * grain[i]) * (1 - d * d) * (1 - .57f * d * d)
            snow[i] = min(snow[i] + load, limit[i] + 2.6f)
        }
        if (r > 1.7f) {
            repeat(3) { scatter(x, base[at] - snow[at], .3f + grain[at] * .59f, lean * 10f + (it - 1) * 17f) }
        }
    }

    fun advance(dt: Float) {
        for (g in loose) if (g.life > 0f) {
            g.life -= dt
            g.vy += dt * 113f
            g.y += g.vy * dt
            g.x += g.vx * dt
        }
        redraw += dt
        settleTime += dt
        if (settleTime < .066f && !rim.live) return
        val d = settleTime
        settleTime = 0f
        for (i in 0..n) {
            if (rim.live) {
                val old = base[i]
                profile(i)
                if (snow[i] > 0f && old != base[i]) dirty = true
            }
            val pile = snow[i]
            if (pile <= 0f) continue
            // Settle to the angle of repose. Only move existing mass to a
            // contiguous lower column, never bridge a cut-out or a jewel tip.
            val l = (i - 1).coerceAtLeast(0)
            val r = (i + 1).coerceAtMost(n)
            val j = if (base[l] - snow[l] > base[r] - snow[r]) l else r
            val adjacent = limit[j] > 0f && abs(base[j] - base[i]) < 1.4f * step
            val excess = (base[j] - snow[j]) - (base[i] - pile) - .57f * step
            if (adjacent && excess > .05f && snow[j] < limit[j] && pile > .06f) {
                val drift = minOf(excess * .25f, d * 3f, pile, limit[j] - snow[j])
                snow[i] -= drift
                snow[j] += drift
                dirty = true
                continue
            }
            val target = limit[i]
            if (pile > target) {
                dirty = true
                // Excess slips towards the lower neighbour, or breaks off a steep lip.
                val flux = min(pile - target, (3f + abs(rim.slope(rim.left + step * i))) * d)
                snow[i] -= flux
                if (adjacent && excess > .28f) {
                    snow[j] = min(snow[j] + .83f * flux, limit[j] + 2.6f)
                } else if (pile > target + 1.2f && random.nextFloat() < d * .58f) {
                    scatter(rim.left + step * i, base[i] - pile, .72f, (j - i) * 13f)
                }
            }
        }
    }

    fun draw(c: Canvas, opacity: Float) {
        val refresh = dirty && (redraw >= .066f || rim.live)
        if (refresh) {
            dirty = false
            redraw = 0f
        }
        powder.draw(c, opacity, refresh)
        line.color = 0xFFEDF3FF.toInt()
        for (g in loose) if (g.life > 0f) {
            line.alpha = (opacity * smooth(g.life * 3f) * 223f).toInt()
            c.drawCircle(g.x, g.y, g.r, line)
        }
    }
}

/** Rasterize only the narrow, occupied top of the glass at two samples per dp.
 * Scatter is fixed in glass coordinates so individual crystals do not flicker.
 * Empty columns stay clear even beside a tall snowbank. */
private class PowderSurface(
    private val left: Float, private val step: Float, private val base: FloatArray, private val snow: FloatArray,
) {
    private val n = base.lastIndex
    private val width = ceil(n * step * 2).toInt() + 1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect = RectF()
    private var layer: Bitmap? = null
    private var pixels = IntArray(0)
    private val heights = FloatArray(n + 1)
    private val noise = FloatArray(8192).also { data ->
        val rand = Random(98432)
        for (i in data.indices) data[i] = rand.nextFloat()
    }

    private fun rebuild() {
        var low = 0f
        var high = 540f
        for (i in 0..n) {
            val depth = snow[i]
            val floor = base[i]
            heights[i] = 0f
            if (depth <= 0f || !floor.isFinite()) continue
            // A rounded, loosely packed surface follows the average of nearby
            // peaks, while the underside still hugs each facet of the frame.
            var mass = 0f
            var weight = 0f
            for (j in max(0, i - 4)..min(i + 4, n)) {
                if (!base[j].isFinite() || abs(base[j] - floor) > 2f + abs(i - j) * .55f) continue
                val w = (5 - abs(i - j)).toFloat()
                mass += w * (snow[j] + floor - base[j])
                weight += w
            }
            heights[i] = (depth * .38f + .62f * mass / weight).coerceIn(.06f, depth + 1.15f)
            high = min(high, floor - heights[i])
            low = max(low, floor)
        }
        if (low <= 0f) {
            rect.setEmpty()
            return
        }
        val top = floor(high - 4f)
        val rows = ceil((low + 6f - top) * 2f).toInt()
        var bitmap = layer
        if (bitmap == null || bitmap.height < rows) {
            val h = max(80, rows + 32)
            bitmap = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
            pixels = IntArray(width * h)
            layer = bitmap
        } else pixels.fill(0)
        for (px in 0 until width) {
            val index = (px * .5f / step).coerceAtMost(n.toFloat())
            val i = index.toInt().coerceAtMost(n - 1)
            val f = index - i
            val h = heights[i] * (1 - f) + heights[i + 1] * f
            if (h <= .07f) continue
            val bottom = base[i] + f * (base[i + 1] - base[i])
            if (!bottom.isFinite()) continue
            val density = smooth(h / 2.7f)
            val size = .29f + .71f * density
            val slope = (heights[max(0, i - 2)] - heights[min(n, i + 2)]) * .18f
            val grain = noise[px and 8191] - .5f
            val peak = bottom - h - size * (grain * 1.27f + (noise[px / 3] - .5f) * .81f)
            val pad = (.32f + density * 1.63f) * (.29f + 1.26f * noise[(px + 121) and 8191])
            val from = max(0, ((peak - top - 2.2f) * 2f).toInt())
            val to = min(rows - 1, ((bottom + pad + 2f - top) * 2f).toInt())
            for (py in from..to) {
                val y = top + py * .5f
                val u = noise[(px * 211 + (y * 2).toInt() * 67) and 8191]
                val crystal = noise[(px / 2 * 349 + y.toInt() * 97) and 8191]
                val d = y - peak
                val down = (d / (h + .52f)).coerceIn(0f, 1f)
                val flakes = (u - .5f) * 1.42f + (crystal - .5f) * .85f
                val topCover = smooth((d + .59f + size * flakes) / .98f)
                val skirt = bottom - y + pad * (.46f + flakes)
                val contact = smooth((skirt + .75f) / (1.1f + density))
                val a = topCover * contact * (.52f + .48f * smooth(h * .88f))
                if (a < .018f) {
                    // Isolated powder crystals cling just outside the silhouette.
                    if (u < .936f || density < .23f || d < -1.65f || skirt < -2.9f) continue
                    pixels[py * width + px] = ((density * (65f + 108f * crystal)).toInt() shl 24) or 0xDFEBFF
                    continue
                }
                val shade = 25f * down + 45f * down * down + 18f * (1 - contact)
                val sparkle = if (u > .951f) 34f else 0f
                val v = 244f - shade + 15f * flakes + sparkle - 18f * slope
                val red = v.toInt().coerceIn(0, 255)
                val green = (v + 5f + 4f * down).toInt().coerceIn(0, 255)
                val blue = (v + 14f + 27f * down).toInt().coerceIn(0, 255)
                val alpha = (a * (251f - 58f * down * down)).toInt().coerceIn(0, 255)
                pixels[py * width + px] = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, bitmap.height)
        rect.set(left, top, left + width * .5f, top + bitmap.height * .5f)
    }

    fun draw(canvas: Canvas, opacity: Float, refresh: Boolean) {
        if (refresh) rebuild()
        val image = layer ?: return
        if (rect.isEmpty) return
        paint.alpha = (opacity * 255f).toInt().coerceIn(0, 255)
        canvas.drawBitmap(image, null, rect, paint)
    }
}
