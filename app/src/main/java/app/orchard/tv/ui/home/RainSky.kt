package app.orchard.tv.ui.home

import android.graphics.*
import androidx.core.graphics.withSave
import kotlin.math.*
import kotlin.random.Random

/** Weather in the distance and the wet pane use different scales. More
 * drops may be sliding on the glass even when individual streaks are short. */
internal enum class RainLevel(
    val density: Float, val velocity: Float, val tracks: Int, val slide: Float,
    val mist: Int, val impacts: Int, val quietGain: Float, val stormGain: Float,
) {
    Drizzle(.19f, .49f, 26, .68f, 205, 9, .098f, .13f),
    Steady(.35f, .61f, 38, .74f, 297, 16, .125f, .165f),
    Shower(.54f, .73f, 53, .81f, 401, 23, .155f, .205f),
    Heavy(.74f, .84f, 68, .89f, 515, 32, .185f, .25f);

    companion object {
        fun at(power: Float) = entries[(power * 4f).roundToInt().coerceIn(1, 4) - 1]
    }
}

/** Separate exposure and wind at three distances behind the wet glass.
 * Each depth plane is submitted in two batches, irrespective of density. */
internal class RainSky(power: Float, storm: Boolean) {
    private val level = RainLevel.at(power)
    private val density = level.density * if (storm) 1.18f else 1f
    private val random = Random(70532)
    private val shade = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, 530f,
            if (storm) 0x88101A38.toInt() else 0x41112A48, 0x091B3659, Shader.TileMode.CLAMP)
    }
    private val streaks = RainStreaks()
    private val layers = arrayOf(
        Sheet(209, 1390, 9f, .52f, 51), Sheet(123, 869, 16f, .74f, 72), Sheet(46, 553, 25f, 1.04f, 88)
    )

    private inner class Sheet(count: Int, period: Int, length: Float, width: Float, val alpha: Int) {
        private val n = (count * density).toInt()
        private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE1F1FF.toInt()
            strokeWidth = width
        }
        private val periodMs = IntArray(n) { (period * (.84f + .34f * random.nextFloat()) / level.velocity).toInt() }
        private val start = IntArray(n) { random.nextInt(periodMs[it]) }
        private val origin = FloatArray(n) { random.nextFloat() }
        private val extent = FloatArray(n) { length * (.38f + .62f * level.velocity) * (.58f + .78f * random.nextFloat()) }
        private val drift = FloatArray(n) { .035f * random.nextFloat() }
        private val tails = FloatArray(n * 4)
        private val heads = FloatArray(n * 4)

        fun draw(c: Canvas, ms: Long, opacity: Float, wind: Float, unit: Float) {
            val batch = c.canBatchRain()
            val tail = ((alpha * opacity * .45f).toInt() shl 24) or 0xE1F1FF
            val head = ((alpha * opacity).toInt() shl 24) or 0xE1F1FF
            for (i in 0 until n) {
                val time = ms + start[i]
                val period = periodMs[i]
                val u = time % period / period.toFloat()
                val v = (origin[i] + (time / period % 1597) * .381966f) % 1f
                val y = 586f * u - 4f
                val lean = wind + drift[i]
                val x = 1050f * v - 4f - y * lean
                val len = extent[i]
                if (batch && (y < 0f || y - len > 540f || x > 962f || x + len * lean < -2f)) continue
                if (batch) {
                    val mx = x + len * .38f * lean
                    val my = y - len * .38f
                    streaks.add(c, x + len * lean, y - len, mx, my, pen.strokeWidth, tail, unit)
                    streaks.add(c, mx, my, x, y, pen.strokeWidth, head, unit)
                    continue
                }
                val j = i * 4
                tails[j] = x + len * lean
                tails[j + 1] = y - len
                tails[j + 2] = x + len * .38f * lean
                tails[j + 3] = y - len * .38f
                heads[j] = tails[j + 2]
                heads[j + 1] = tails[j + 3]
                heads[j + 2] = x
                heads[j + 3] = y
            }
            if (batch) return
            pen.alpha = (alpha * opacity * .45f).toInt()
            c.drawLines(tails, pen)
            pen.alpha = (alpha * opacity).toInt()
            c.drawLines(heads, pen)
        }
    }

    fun draw(c: Canvas, ms: Long, opacity: Float, storm: StormSky?, unit: Float) {
        shade.alpha = (opacity * 255f).toInt()
        c.drawRect(0f, 0f, 960f, 540f, shade)
        val gust = .039f + .018f * wave(ms % 8700L / 8700f) + .008f * wave(ms % 3640L / 3640f)
        storm?.draw(c, ms, opacity)
        for (plane in layers) plane.draw(c, ms, opacity, if (storm == null) gust else gust * 1.35f, unit)
        streaks.flush(c)
    }
}

/** A single discharge lights the cloud first. The wavefront arrives later.
 * No queue of overdue thunder when the desktop misses frames. */
internal class StormSky(private val power: Float) {
    private val random = Random(92714)
    private var strike = 2800L
    private var heard = false
    private var next = 0L
    private var delay = 0L
    private var x = 0f
    var volume = 0f
        private set
    var pitch = 1f
        private set
    private val channel = Path()
    private val branches = Path()
    private val tip = Path()
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val glow = Paint().apply {
        shader = RadialGradient(0f, 0f, 1f, intArrayOf(0xFFF6F5FF.toInt(), 0xAFB7C6FF.toInt(),
            0x4289A9FF, 0x007F9BFF), floatArrayOf(0f, .21f, .57f, 1f), Shader.TileMode.CLAMP)
    }
    init { prepare() }

    private fun prepare() {
        heard = false
        next = strike + 15700L - (power * 7400f).toLong() + random.nextInt(8400)
        val distance = 340 + random.nextInt(552)
        delay = distance * 1000L / 343
        volume = RainLevel.at(power).stormGain * .56f * (1.18f - distance * .00052f)
        pitch = .9f + .16f * random.nextFloat()
        x = 185f + random.nextFloat() * 590f
        channel.rewind()
        branches.rewind()
        tip.rewind()
        val height = 179f + random.nextFloat() * 137f
        val lean = (random.nextFloat() - .5f) * .89f
        var px = x
        var py = -12f
        channel.moveTo(px, py)
        var sky = channel
        for (i in 0..14) {
            if (i == 12) {
                sky = tip
                sky.moveTo(px, py)
            }
            val nx = px + (random.nextFloat() - .5f) * 40f + lean * 15f
            val ny = (i + 1) * height / 15f
            fork(sky, px, py, nx, ny, 3)
            if (i < 12 && random.nextFloat() < .63f) {
                val side = if (random.nextBoolean()) -1f else 1f
                val spread = (19f + random.nextFloat() * 92f) * side
                branches.moveTo(px, py)
                val bx = px + spread * .4f
                val by = py + random.nextFloat() * 35f
                fork(branches, px, py, bx, by, 3)
                fork(branches, bx, by, px + spread, by + 12f + random.nextFloat() * 66f, 4)
                if (i % 2 == 0) {
                    branches.moveTo(bx, by)
                    fork(branches, bx, by, bx + spread * .12f, by + 42f, 3)
                }
            }
            px = nx
            py = ny
        }
    }

    private fun fork(p: Path, ax: Float, ay: Float, bx: Float, by: Float, level: Int) {
        if (level == 0) { p.lineTo(bx, by); return }
        val jitter = (random.nextFloat() - .5f) * .63f
        val mx = .5f * (ax + bx) + jitter * (by - ay)
        val my = .5f * (ay + by) - jitter * (bx - ax)
        fork(p, ax, ay, mx, my, level - 1)
        fork(p, mx, my, bx, by, level - 1)
    }

    fun tick(ms: Long): Boolean {
        if (ms >= next) {
            strike = if (ms - next < 160L) next else ms + 1800L
            prepare()
        }
        val lag = ms - strike - delay
        if (heard || lag < 0L) return false
        heard = true
        return lag < 320L
    }

    private fun trace(c: Canvas, path: Path, width: Float, alpha: Float, color: Int) {
        stroke.strokeWidth = width
        stroke.color = color
        stroke.alpha = (255 * alpha).toInt().coerceIn(0, 255)
        c.drawPath(path, stroke)
    }

    fun draw(c: Canvas, ms: Long, opacity: Float) {
        val age = (ms - strike).toFloat()
        if (age !in -140f..970f) return
        val light = opacity * smooth((age + 140f) / 193f) * exp(-max(0f, age - 53f) / 217f)
        c.withSave {
            translate(x, 5f)
            scale(509f, 393f)
            glow.alpha = (162f * light).toInt()
            drawCircle(0f, 0f, 1f, glow)
        }
        if (age !in 0f..520f) return
        val a = opacity * smooth(age / 40f) * exp(-max(0f, age - 100f) / 129f)
        val blue = 0xFF808BFF.toInt()
        trace(c, channel, 18f, a * .083f, blue)
        trace(c, channel, 8f, a * .24f, blue)
        trace(c, channel, 3.4f, a * .64f, 0xFFB7CCFF.toInt())
        trace(c, branches, 1.8f, a * .33f, blue)
        trace(c, branches, .61f, a * .85f, -1)
        trace(c, channel, 1.39f, a, -1)
        trace(c, tip, .74f, a * .82f, -1)
    }
}
