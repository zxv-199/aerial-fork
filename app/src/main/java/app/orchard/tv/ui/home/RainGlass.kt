package app.orchard.tv.ui.home

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

internal fun glassExposure(light: Int): ColorFilter? {
    if (light >= 100) return null
    return ColorMatrixColorFilter(ColorMatrix().apply {
        val f = light.coerceAtLeast(0) * .01f
        setScale(f, f, f, 1f)
    })
}

/** Condensation on a window. Contact angle, gravity, capillary pinning and
 * coalescence govern the moving drops. Only the largest ones sample the photo. */
internal class RainGlass(power: Float, image: Bitmap?, light: Int) {
    private val random = Random(9443)
    private val sheen = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val lens = image?.let {
        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            colorFilter = glassExposure(light)
        }
    }
    private val sx = 960f / (image?.width ?: 1)
    private val sy = 540f / (image?.height ?: 1)
    // The shoulders of the residual film refract the scene in opposite
    // directions. These share the wallpaper bitmap; video uses highlights only.
    private fun filmLens(image: Bitmap?, shift: Float) = image?.let {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(sx, sy); postTranslate(shift, 2f) })
            }
            colorFilter = lens?.colorFilter
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val concave = filmLens(image, -7.5f)
    private val convex = filmLens(image, 5.5f)
    private val matrix = Matrix()
    private val box = RectF()
    private val wet = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val atlas = Bitmap.createBitmap(192, 64, Bitmap.Config.ARGB_8888).also { target ->
        for (i in 0..2) target.setPixels(material(i), 0, 64, i * 64, 0, 64, 64)
    }
    private val source = Rect()
    private val sprites = RainSprites(atlas)
    private val glints = RainStreaks()
    private val refraction = image?.let { RainStreaks(it, light) }
    private var batching = false
    private var pixel = .5f

    // Lighting from a broad sky, a narrow highlight and a lower caustic.
    // Generated once at desktop entry. Transparent centres retain the scene.
    private fun material(index: Int): IntArray {
        val pixels = IntArray(64 * 64)
        for (j in 0..63) for (i in 0..63) {
            val y = (j - 31.5f) / 27f
            val x = (i - 31.5f) / 27f + .045f * y * y * (index - 1)
            val u = x * (1f - .105f * index * y)
            val r = sqrt(u * u + y * y)
            val z = sqrt(max(0f, 1f - r * r))
            val rim = exp(-((r - .9f) * (r - .9f)) * 53)
            val caustic = exp(-((r - .76f) * (r - .76f)) * 42) * max(y, 0f)
            val spec = max(0f, -.31f * u - .48f * y + .82f * z).pow(120)
            val source = max(0f, -.18f * u - .79f * y + .58f * z).pow(15)
            val reflection = .38f * source + 1.1f * spec + .77f * caustic + .12f * z * max(y, 0f)
            val dark = rim * (.47f - .27f * y) + .14f * max(-y, 0f)
            val coverage = smooth((1f - r) * 17f)
            val tone = (reflection - dark) * coverage - .21f * smooth(y) * exp(-70f * (r - 1f) * (r - 1f))
            val tint = if (tone > 0f) 0xFFF7FCFF.toInt() else 0xFF011127.toInt()
            pixels[j * 64 + i] = (tint and 0xFFFFFF) or ((abs(tone) * 255).toInt().coerceAtMost(255) shl 24)
        }
        return pixels
    }

    /** A wet strip is anchored at its nucleation site. Its length increases
     * with distance travelled; it never moves down behind the head. */
    private class Trail(r: Random, level: RainLevel) {
        val anchor = r.nextFloat()
        val offset = r.nextFloat()
        val altitude = r.nextFloat()
        val radius = 2.15f + r.nextFloat().pow(2) * 4.3f
        val delay = 1.08f + r.nextFloat() * 3.56f
        val lean = (r.nextFloat() - .5f) * .017f
        val speed = (155f + radius * 48f) * level.slide
        val duration = ((delay + 590f / speed + 2.15f) * 1000).toInt()
        // A tiny change in contact angle leaves a few fixed satellite beads.
        val marks = FloatArray(8) { 11f + it * 65f + r.nextFloat() * 55f }
        // A fixed, slightly irregular path down the pane. The head and the
        // residual film visit the same points, even as the film breaks up.
        val adhesion = FloatArray(30) { r.nextFloat() }
        val drift = FloatArray(30) { (r.nextFloat() - .5f) * 1.27f }
        val transit = FloatArray(30) { i ->
            val distance = i * STEP / speed
            var time = distance
            repeat(6) { time = distance + .21f * (1f - exp(-time / .21f)) }
            time
        }

        fun offsetAt(distance: Float): Float {
            val f = (distance / STEP).coerceIn(0f, 28.99f)
            val i = f.toInt()
            return lean * distance + drift[i] + (drift[i + 1] - drift[i]) * (f - i)
        }
        var hitTime = 0f
        var stop = 0f
        var cycle = -1
    }

    private companion object { const val STEP = 22f }

    private val level = RainLevel.at(power)
    private val tracks = Array(level.tracks) { Trail(random, level) }
    private val beads = FloatArray(level.mist * 4) { random.nextFloat() }
    private val showers = FloatArray(level.impacts * 3) { random.nextFloat() }

    fun bead(c: Canvas, x: Float, y: Float, radius: Float, elongation: Float, alpha: Float, type: Int) {
        if (radius < .35f || alpha < .01f) return
        val h = radius * elongation
        if (lens != null && radius > 2.4f) {
            // A convex water dome resolves a wider inverted patch of the distant scene.
            val z = -.22f - .035f * type
            matrix.setScale(z * sx, z * sy / elongation)
            matrix.postTranslate(x * (1 - z), y * (1 - z / elongation) + .18f * h)
            lens.shader.setLocalMatrix(matrix)
            lens.alpha = (alpha * 203f).toInt().coerceIn(0, 255)
            c.drawOval(x - .89f * radius, y - .92f * h, x + .89f * radius, y + .92f * h, lens)
        }
        if (batching) {
            sprites.add(c, x, y, radius * 1.18f, h * 1.18f, (alpha * 255).toInt().coerceIn(0, 255), type)
            return
        }
        box.set(x - radius * 1.18f, y - h * 1.18f, x + radius * 1.18f, y + h * 1.18f)
        sheen.alpha = (alpha * 255).toInt().coerceIn(0, 255)
        source.set(type * 64, 0, (type + 1) * 64, 64)
        c.drawBitmap(atlas, source, box, sheen)
    }

    val streamCount get() = tracks.size + showers.size / 3

    fun draw(c: Canvas, elapsed: Long, opacity: Float, edge: RimPrecipitation? = null, unit: Float = .5f) {
        batching = c.canBatchRain()
        pixel = unit
        val ms = elapsed / 1000000L
        // Fine spray clings in place. It gradually condenses and is replaced in patches.
        for (i in beads.indices step 4) {
            val lifetime = 11000 + (beads[i + 3] * 24000).toInt()
            val cycle = (ms + (beads[i + 2] * lifetime).toLong())
            val u = (cycle % lifetime).toFloat() / lifetime
            val n = (cycle / lifetime % 997).toInt()
            val x = 960f * ((beads[i] + .382f * n) % 1f)
            val y = 540f * ((beads[i + 1] + .237f * n) % 1f)
            val r = (.66f + 1.86f * beads[i + 3].pow(4)) * (.74f + .26f * u)
            bead(c, x, y, r, 1f + .17f * beads[i], opacity * envelope(u), i % 3)
        }
        if (batching) sprites.flush(c)
        // Short exposure streaks beyond the glass. Their impact makes fine spray,
        // while the larger foreground droplets stick to the surface.
        for (i in showers.indices step 3) {
            val period = ((1080 + 1730 * showers[i]) / level.velocity).toInt()
            val cycle = ms + (showers[i + 1] * period).toLong()
            val travel = (cycle % period) * .001f
            val speed = (610f + 415f * showers[i + 2]) * level.velocity
            val y = travel * speed - 25f
            if (y > 588f) continue
            val x = 992f * ((showers[i + 2] + (cycle / period % 997) * .381966f) % 1f) - 10f - y * .036f
            val r = .46f + showers[i] * .48f
            if (edge != null && edge.intercept(tracks.size + i / 3, x, y, r, -.18f)) continue
            val length = speed * .013f
            wet.strokeWidth = r * .77f
            wet.color = 0xFFE1EFFF.toInt()
            wet.alpha = (opacity * 59 * r).toInt()
            c.drawLine(x + .036f * length, y - length, x, y, wet)
        }
        for ((index, drop) in tracks.withIndex()) {
            val cycle = ms + (drop.offset * drop.duration).toLong()
            val n = (cycle / drop.duration % 997).toInt()
            val age = (cycle % drop.duration) * .001f
            val t = max(0f, age - drop.delay)
            val a = opacity * smooth(age / .78f)
            val x0 = ((drop.anchor + n * .381966f) % 1f) * 960f
            val y0 = ((drop.altitude + n * .187f) % 1f) * 359f - 14f
            val gather = smooth((age - drop.delay + .27f) / .27f)
            // Gravity opposed by viscous drag. The capillary threshold is crossed
            // when a smaller neighbour merges. Heavier drops slide faster.
            val velocity = 1f - exp(-t / .21f)
            val travel = drop.speed * (t - .21f * velocity)
            val r = drop.radius * (.46f + .34f * smooth(age / drop.delay) + .20f * gather)
            if (drop.cycle != n) {
                drop.cycle = n
                drop.stop = 0f
                edge?.reset(index)
            }
            if (drop.stop == 0f) {
                val x = x0 + drop.offsetAt(travel)
                val y = y0 + travel
                if (gather < 1f) {
                    val gap = 1f - gather
                    bead(c, x + 1.1f * r * gap, y - r * 1.73f * gap, r * .62f, 1f, a * gap, 0)
                }
                if (edge != null && edge.intercept(index, x, y, r, drop.lean * 12f)) {
                    drop.hitTime = t
                    drop.stop = max(1f, edge.surface.y(x) - y0)
                } else if (y > 556f) {
                    drop.hitTime = t
                    drop.stop = travel
                }
            }
            val dist = if (drop.stop > 0f) drop.stop else travel
            if (dist > 1f) {
                // The film thins where the drop passed first. Each highlight
                // and satellite has a fixed world position, including after impact.
                val fade = if (drop.stop > 0f) 1f - smooth((t - drop.hitTime) / 1.83f) else 1f
                if (fade <= 0f) continue
                film(c, x0, y0, dist, r, drop, t, a * fade)
            }
            if (drop.stop == 0f) {
                val h = 1f + .29f * velocity + .09f * gather
                bead(c, x0 + drop.offsetAt(travel), y0 + travel, r / sqrt(h), h, a, if (t > 0f) 2 else 1)
            }
        }
        if (batching) {
            refraction?.flush(c)
            glints.flush(c)
            sprites.flush(c)
            batching = false
        }
    }

    private fun film(c: Canvas, x: Float, y: Float, distance: Float, r: Float, drop: Trail, t: Float, a: Float) {
        // Contact lines retract at a different rate on each patch of glass.
        // Old water pinches off into small stationary beads instead of leaving
        // a bright line of constant width attached to the travelling drop.
        val length = min(distance, 556f - y)
        val maxWidth = r * .57f
        var left = x + drop.offsetAt(0f)
        var pos = 0f
        var last = 0f
        for (i in 0..25) {
            if (pos >= length) break
            val end = min(length, pos + STEP)
            val right = x + drop.offsetAt(end)
            val life = drop.adhesion[i]
            val elapsed = max(0f, t - drop.transit[i])
            val film = (1f - smooth(elapsed / (.56f + 1.64f * life))) * (.43f + .57f * life)
            val width = maxWidth * (.24f + .76f * film)
            if (film > .024f) {
                val mid = (left + right) * .5f
                val h = (pos + end) * .5f
                val old = if (i == 0) width * .4f else last
                val strength = a * film
                if (batching) {
                    val y1 = y + pos
                    val y2 = y + end
                    val ym = y + h
                    val xm = mid - (old + width) * .41f
                    refraction?.add(c, left - old * .4f, y1, right - width * .4f, y2, width,
                        ((strength * 169).toInt() shl 24) or 0xFFFFFF, pixel, -7.5f)
                    refraction?.add(c, left + old * .46f, y1, right + width * .46f, y2, width * .82f,
                        ((strength * 159).toInt() shl 24) or 0xFFFFFF, pixel, 5.5f)
                    glints.add(c, left + old * .75f, y1, right + width * .75f, y2, max(.47f, width * .32f),
                        ((strength * 75).toInt() shl 24) or 0x061025, pixel)
                    glints.add(c, left - old * .83f, y1, xm, ym, .51f,
                        ((strength * 103).toInt() shl 24) or 0xE1F4FF, pixel)
                    glints.add(c, xm, ym, right - width * .83f, y2, .51f,
                        ((strength * 56).toInt() shl 24) or 0xE1F4FF, pixel)
                } else {
                    if (concave != null && convex != null) {
                        concave.alpha = (strength * 169f).toInt()
                        convex.alpha = (strength * 159f).toInt()
                        concave.strokeWidth = width
                        convex.strokeWidth = width * .82f
                        c.drawLine(left - old * .4f, y + pos, right - width * .4f, y + end, concave)
                        c.drawLine(left + old * .46f, y + pos, right + width * .46f, y + end, convex)
                    }
                    wet.strokeWidth = max(.47f, width * .32f)
                    wet.color = 0xFF061025.toInt()
                    wet.alpha = (strength * 75f).toInt()
                    c.drawLine(left + old * .75f, y + pos, right + width * .75f, y + end, wet)
                    wet.color = 0xFFE1F4FF.toInt()
                    wet.strokeWidth = .51f
                    wet.alpha = (strength * 103f).toInt()
                    c.drawLine(left - old * .83f, y + pos, mid - (old + width) * .41f, y + h, wet)
                    wet.alpha = (strength * 56f).toInt()
                    c.drawLine(mid - (old + width) * .41f, y + h, right - width * .83f, y + end, wet)
                }
            }
            last = width
            left = right
            pos = end
        }
        for (i in drop.marks.indices) {
            val at = drop.marks[i]
            if (at >= length - r) break
            val moisture = drop.adhesion[(at / STEP).toInt()]
            val age = t - at / drop.speed
            bead(c, x + drop.offsetAt(at) + (i % 2 - .5f) * maxWidth, y + at,
                r * (.113f + .161f * moisture), 1.13f, a * .9f * (1f - smooth((age - 1.3f) / 2.4f)), 0)
        }
    }
}
