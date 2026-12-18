package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.PlateOutline
import kotlin.math.*
import kotlin.random.Random

/** All distances are in the same 960 x 540 glass plane as the falling particles.
 * A gap in the silhouette lets particles fall through. No bitmap readback. */
internal class WeatherSurface(
    bounds: Rect, screen: IntSize, private val track: RimTrack?, outline: PlateOutline,
    private val rail: LiveRail? = null,
) {
    private val frame = Rect(bounds.left * 960 / screen.width, bounds.top * 540 / screen.height,
        bounds.right * 960 / screen.width, bounds.bottom * 540 / screen.height)
    val left = frame.left
    val span = frame.width
    private val scene = outline.artwork.scene
    private val seat = frame.bottom - span * (1f - outline.artwork.bottom) / outline.artwork.frameAspect
    private val whale = outline == PlateOutline.Whale
    val thin = rail != null || scene
    val live = rail != null

    fun y(x: Float, bottom: Boolean = false): Float {
        if (rail != null) return rail.heightAt(frame, x, bottom)
        val t = track ?: return Float.NaN
        val u = (x - left) / span
        if (u !in 0f..1f) return Float.NaN
        // On open landscapes the horizontal waterline bears the load. Leave
        // airborne spray and moving ornaments clear of stationary deposits.
        if (scene && (u in t.opening.left..t.opening.right || (whale && u in .035f.. .30f))) {
            return if (bottom) max(seat, frame.top + frame.height * t.y(u, true)) else seat
        }
        val edge = if (bottom) t.lip else t.roof
        val at = u * edge.lastIndex
        val i = at.toInt()
        val next = edge[min(i + 1, edge.lastIndex)]
        val v = edge[i] + (next - edge[i]) * (at - i)
        return frame.top + frame.height * v
    }

    fun slope(x: Float, bottom: Boolean = false): Float {
        val dy = y(x + 3f, bottom) - y(x - 3f, bottom)
        return if (dy.isFinite()) dy / 6f else 0f
    }
}

/** A stream can land once per pass. Both renderers share this clock and the
 * same contact coordinates. No second frame callback or full-size buffer. */
internal class RimPrecipitation(
    val surface: WeatherSurface, power: Float, rain: RainGlass?, flakes: Int,
) {
    private val powder = if (rain == null) SnowPack(surface, power) else null
    private val drops = rain?.let { Runoff(surface, power, it) }
    private val last = FloatArray(rain?.streamCount ?: flakes) { Float.NaN }
    private val caught = BooleanArray(last.size)
    private var previous = -1L
    private var opacity = 0f
    private var dt = 0f

    fun advance(time: Long, opacity: Float) {
        this.opacity = opacity
        dt = if (previous < 0) 0f else ((time - previous) * 1e-9f).coerceIn(0f, .08f)
        previous = time
        powder?.advance(dt)
        drops?.advance(dt)
    }

    fun reset(index: Int) {
        caught[index] = false
        last[index] = Float.NaN
    }

    fun intercept(index: Int, x: Float, y: Float, r: Float, lean: Float): Boolean {
        val before = last[index]
        last[index] = y
        if (y < before - 30f) caught[index] = false
        if (caught[index]) return true
        val edge = surface.y(x)
        if (!edge.isFinite()) return false
        val hit = edge - (powder?.depth(x) ?: 0f)
        if (y + r < hit || !before.isFinite() || before - r > hit || before > y) return false
        caught[index] = true
        if (powder != null) powder.settle(x, r, lean)
        else drops?.land(x, r, lean, ((y - before) / max(.005f, dt)).coerceIn(0f, 430f))
        return true
    }

    fun draw(canvas: Canvas) {
        powder?.draw(canvas, opacity)
        drops?.draw(canvas, opacity)
    }
}

/** Surface tension pins small drops. Volume, not radius, is conserved on
 * coalescence. An overloaded bead drains to the lower lip before detaching. */
private class Runoff(private val rim: WeatherSurface, private val power: Float, private val rain: RainGlass) {
    private class Drop {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var radius = 0f
        var age = 0f
        var state = State.Free
        var impact = 0f
        var pinned = 0f
    }

    private enum class State { Free, Rest, Drain, Hang, Fall, Spray }
    private val beads = Array(48) { Drop() }
    private val spray = Array(24) { Drop() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val random = Random(5513)
    private val threshold = if (rim.thin) 3.55f else 5.1f
    private var jet = 0
    // The TV's Skia GL backend keeps a mask for every distinct tiny stroked
    // curve. Render the curved highlights once, never submit a changing path
    // to the hardware canvas as the water grows and pinches off.
    private val caustics = BeadLight()
    private val ripple = FloatArray(20 * 4)

    fun land(x: Float, r: Float, lean: Float, speed: Float) {
        val y = rim.y(x)
        val d = beads.firstOrNull { it.state == State.Free } ?: beads.minByOrNull { it.radius } ?: return
        d.x = x
        d.y = y
        d.vx = lean * min(speed * .28f, 40f)
        d.vy = 0f
        d.radius = r
        d.age = 0f
        d.state = State.Rest
        // A slow runnel spreads quietly. Only a fast impact breaks the surface.
        val energy = (speed * r / 660f).coerceAtMost(1f)
        d.impact = energy
        d.pinned = 1.15f + random.nextFloat() * 2.6f
        if (energy < .13f) return
        repeat(2 + (energy * 5).toInt()) {
            val s = spray[jet]
            jet = (jet + 1) % spray.size
            s.x = x
            s.y = y
            s.vx = ((it % 2) * 2 - 1) * (13f + random.nextFloat() * 78f) * sqrt(energy)
            s.vy = -(26f + random.nextFloat() * 82f) * sqrt(energy)
            s.radius = (.46f + random.nextFloat() * .98f) * sqrt(energy)
            s.age = 0f
            s.state = State.Spray
        }
    }

    private fun Drop.detach() {
        if (state == State.Hang) y += radius * 1.78f
        state = State.Fall
        age = 0f
        vy = 12f
        vx *= .22f
    }

    fun advance(dt: Float) {
        for (d in spray) if (d.state == State.Spray) {
            d.age += dt
            d.x += dt * d.vx
            d.vy += 375f * dt
            d.y += dt * d.vy
            if (d.age > .61f || d.y > rim.y(d.x) + 1f) d.state = State.Free
        }
        for (i in beads.indices) {
            val d = beads[i]
            if (d.state == State.Free) continue
            d.age += dt
            when (d.state) {
                State.Rest, State.Hang -> {
                    val hanging = d.state == State.Hang
                    val slope = rim.slope(d.x, hanging)
                    val grip = min(1f, d.radius / threshold)
                    val force = (abs(slope) - .32f * (1f - grip)).coerceIn(0f, 1f)
                    d.vx += (sign(slope) * force * 210f * grip - d.vx * 6.2f) * dt
                    d.x += d.vx * dt
                    val y = rim.y(d.x, hanging)
                    if (!y.isFinite() || abs(y - d.y) > 12f) {
                        d.detach()
                        continue
                    }
                    d.y = y
                    // Pinned droplets collect mist slowly. A collision instead
                    // changes the volume immediately and can unpin the meniscus.
                    d.radius += dt * (.036f + power * .12f)
                    for (j in 0 until i) {
                        val b = beads[j]
                        if (b.state != d.state || abs(b.x - d.x) > b.radius + d.radius ||
                            abs(b.y - d.y) > b.radius + d.radius) continue
                        val a = d.radius * d.radius * d.radius
                        val v = b.radius * b.radius * b.radius
                        val fraction = v / (a + v)
                        d.x += (b.x - d.x) * fraction
                        d.vx += (b.vx - d.vx) * fraction
                        d.radius = min(8.2f, (a + v).pow(1f / 3f))
                        b.state = State.Free
                    }
                    if (d.radius >= threshold && d.age > (if (hanging) .96f else d.pinned * threshold / d.radius)) {
                        when {
                            hanging -> d.detach()
                            else -> {
                                d.state = State.Drain
                                d.age = 0f
                                d.vy = 13f
                            }
                        }
                    }
                }
                State.Drain -> {
                    d.vy = min(135f, d.vy + 185f * dt)
                    d.y += d.vy * dt
                    d.x += d.vx * dt
                    d.vx *= 1f - 4f * dt
                    val floor = rim.y(d.x, true)
                    if (!floor.isFinite()) d.detach()
                    else if (d.y >= floor) {
                        d.y = floor
                        d.state = State.Hang
                        d.age = 0f
                    }
                }
                State.Fall -> {
                    d.vy += 520f * dt
                    d.x += d.vx * dt
                    d.y += d.vy * dt
                    if (d.y > 558f || d.age > 2f) d.state = State.Free
                }
                else -> Unit
            }
        }
    }

    fun draw(c: Canvas, opacity: Float) {
        for (d in beads) {
            if (d.state == State.Free) continue
            val x = d.x
            val r = d.radius
            val hanging = d.state == State.Hang
            val rest = d.state == State.Rest
            val stretch = if (hanging) smooth(d.age * 1.1f) * min(1f, r / threshold) else 0f
            val h = when (d.state) {
                State.Hang -> 1f + stretch * .86f
                State.Rest -> .79f - (.18f + d.impact * .28f) * (1f - smooth(d.age * 5.4f)) +
                    .11f * d.impact * wave(d.age * 6f) * (1 - smooth(d.age * 2.1f))
                State.Drain -> 1.25f
                else -> 1.06f + .45f * (1f - smooth(d.age * 6f))
            }
            val y = d.y + r * when {
                hanging -> .47f + stretch * 1.31f
                rest -> -.66f * sqrt(h)
                else -> 0f
            }
            if (rest || hanging) {
                paint.color = 0xFF041635.toInt()
                paint.alpha = (opacity * 98).toInt()
                c.drawOval(x - r, d.y - .3f, x + r, d.y + r * .5f, paint)
                if (hanging) {
                    caustics.bridge(c, x, d.y, y, r, stretch, opacity)
                } else if (d.age < .64f) {
                    wetEdge(c, d, opacity)
                }
            }
            rain.bead(c, x, y, r / sqrt(h), h, opacity, if (hanging) 2 else 0)
            paint.color = 0xFFF3FBFF.toInt()
            if (rest || hanging) {
                caustics.glint(c, x, y, r, h, opacity)
            }
            paint.alpha = (opacity * 207).toInt()
            c.drawCircle(x - r * .31f, y - r * .37f * sqrt(h), min(r * .17f, .85f), paint)
        }
        for (d in spray) if (d.state == State.Spray) {
            paint.color = 0xFFE4F5FF.toInt()
            paint.alpha = (opacity * 192f * (1f - smooth(d.age * 1.8f))).toInt()
            c.drawCircle(d.x, d.y, d.radius, paint)
        }
    }

    private fun wetEdge(c: Canvas, d: Drop, opacity: Float) {
        val t = d.age / .64f
        val w = d.radius * (1f + (2.8f + d.impact * 2.6f) * (1f - (1f - t) * (1f - t)))
        paint.color = 0xFFE5F7FF.toInt()
        paint.strokeWidth = .6f + .81f * (1f - t)
        paint.alpha = (opacity * 217f * (1f - t) * (1f - t)).toInt()
        var count = 0
        for (side in -1..1 step 2) {
            var lastX = d.x
            var lastY = d.y
            for (i in 1..10) {
                val x = d.x + side * w * i * .1f
                val edge = rim.y(x)
                if (!edge.isFinite() || abs(edge - d.y) > w) break
                val height = if (i == 8) 2.7f * d.impact * (1 - smooth(t * 3.1f)) else 0f
                ripple[count++] = lastX
                ripple[count++] = lastY
                lastX = x
                lastY = edge - height
                ripple[count++] = lastX
                ripple[count++] = lastY
            }
        }
        if (count != 0) c.drawLines(ripple, 0, count, paint)
    }
}

/** Optical highlights are independent of the refracted wallpaper and the
 * volume simulation. A single 192 KiB atlas bounds their lifetime and size. */
private class BeadLight {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val src = android.graphics.Rect()
    private val dst = RectF()
    private val atlas = Bitmap.createBitmap(256, 192, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        val path = Path()
        for (i in 0..47) {
            val x = i % 8 * 32f + 16f
            val top = i / 8 * 32f
            if (i < 16) {
                val y = top + 16f
                p.style = Paint.Style.STROKE
                p.strokeWidth = 7.32f / (1.25f + i * .47f)
                p.color = 0xB2F3FBFF.toInt()
                canvas.drawArc(x - 12f, y - 12f, x + 12f, y + 12f, 198f, 96f, false, p)
                p.alpha = 133
                canvas.drawArc(x - 9.96f, y - 8.64f, x + 9.96f, y + 8.64f, 34f, 86f, false, p)
            } else {
                val t = (i - 16) / 31f
                val w = 14f * (.93f - .35f * t)
                val neck = 14f * (.59f - .53f * t)
                val y = top + 2f
                val end = y + 14f * (.47f + t * 1.31f)
                val mid = y + (end - y) * .41f
                path.rewind()
                path.moveTo(x - w, y)
                path.quadTo(x + neck * .2f, y, x - neck, mid)
                path.quadTo(x - neck, end - 5.6f, x - 10.36f, end)
                path.lineTo(x + 10.36f, end)
                path.quadTo(x + neck, end - 5.6f, x + neck, mid)
                path.quadTo(x - neck * .2f, y, x + w, y)
                path.close()
                p.style = Paint.Style.FILL
                p.color = 0x525C789B
                canvas.drawPath(path, p)
                p.color = 0xB5E5F7FF.toInt()
                p.style = Paint.Style.STROKE
                p.strokeWidth = 1.52f
                canvas.drawPath(path, p)
            }
        }
    }

    private fun draw(c: Canvas, i: Int, opacity: Float) {
        val x = i % 8 * 32
        val y = i / 8 * 32
        src.set(x, y, x + 32, y + 32)
        paint.alpha = (opacity * 255).toInt().coerceIn(0, 255)
        c.drawBitmap(atlas, src, dst, paint)
    }

    fun glint(c: Canvas, x: Float, y: Float, r: Float, h: Float, a: Float) {
        val stretch = sqrt(h)
        val dx = (16f / 12f) * r / stretch
        val dy = dx * h
        dst.set(x - dx, y - dy, x + dx, y + dy)
        draw(c, ((r - 1.25f) / .47f).roundToInt().coerceIn(0, 15), a)
    }

    fun bridge(c: Canvas, x: Float, top: Float, y: Float, r: Float, t: Float, a: Float) {
        val index = (31 * t).roundToInt().coerceIn(0, 31)
        val sx = r / 14f
        val sy = (y - top) / (14f * (.47f + 1.31f * index / 31f))
        dst.set(x - 16 * sx, top - 2 * sy, x + 16 * sx, top + 30 * sy)
        draw(c, 16 + index, a)
    }
}
