package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.graphics.withSave
import app.orchard.tv.settings.SkyStyle.*
import kotlin.math.abs
import kotlin.random.Random

/** Coordinates are in thousandths of the fitted frame width, with zero at
 * its lower edge. This also accounts for the name band and asymmetric art. */
internal class SceneActor(
    val scene: ThemeScene, image: ImageBitmap, private val rail: RimTrack,
    private val frame: Rect, shelf: Rect,
) : DialLight(scene.art.sky) {
    private val unit = frame.width / 1000f
    private val height = frame.height / unit
    private val art = sky.outline.artwork
    private val water = -(1f - art.bottom) * 1000f / art.frameAspect
    private val lower = -height * (1f - rail.opening.bottom)
    private val upper = -height * (1f - rail.opening.top)
    private val marks = FloatArray(scene.slots.size) {
        (shelf.left + scene.slots[it] * shelf.width - frame.left) / unit
    }
    private val bitmap = image.asAndroidBitmap()
    private val filter = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val full = RectF(0f, -height, 1000f, 0f)
    private val pendulum = lower * .64f
    // Atlas landmarks are relative to the source image, not to the app seat.
    private val sea = -70f
    private val head = -32.5f
    private val patch = when (sky) {
        Ruby -> RectF(486f, pendulum, 514f, 0f)
        Whale -> RectF(0f, -height, 304f, sea)
        Transit -> RectF(546f, head - 7.5f, 921f, head + 8f)
        else -> null
    }
    private val gap = Path().apply {
        patch?.let {
            if (sky == Whale) {
                moveTo(0f, sea); lineTo(208f, sea); lineTo(248f, sea)
                lineTo(269f, -112f); lineTo(302f, -122f); lineTo(302f, -height); lineTo(0f, -height); close()
            } else addRect(it, Path.Direction.CW)
        }
    }

    // Trace the rostrum, pectoral fin and fluke above the foam, leaving the
    // breaking wave at the surface even at the top of the leap.
    private val whaleBody = if (sky != Whale) null else Path().apply {
        moveTo(38f, 96f)
        cubicTo(51f, 76f, 84f, 57f, 144f, 83f)
        cubicTo(198f, 71f, 223f, 16f, 281f, 25f)
        cubicTo(308f, 36f, 246f, 97f, 224f, 116f)
        cubicTo(237f, 123f, 251f, 154f, 247f, 180f)
        cubicTo(236f, 171f, 204f, 151f, 205f, 126f)
        cubicTo(155f, 156f, 115f, 170f, 90f, 188f)
        quadTo(79f, 190f, 74f, 173f)
        quadTo(96f, 125f, 131f, 104f)
        quadTo(90f, 94f, 38f, 96f)
        close()
        offset(0f, -1000f / art.frameAspect)
    }

    /** Keep the still shelf in a separate display list. Sample its original
     * pixels for moving parts, so changing the finish never leaves a twin. */
    @Suppress("DEPRECATION")
    fun drawBase(c: Canvas, draw: () -> Unit) {
        if (patch == null) return draw()
        c.withSave {
            translate(frame.left, frame.bottom)
            scale(unit, unit)
            clipPath(gap, Region.Op.DIFFERENCE)
            scale(1f / unit, 1f / unit)
            translate(-frame.left, -frame.bottom)
            draw()
        }
    }

    private fun Canvas.original() = withSave {
        clipPath(gap)
        drawBitmap(bitmap, null, full, filter)
    }

    private fun rim(x: Float, bottom: Boolean = true) = (rail.y(x / 1000f, bottom) - 1f) * height

    fun paint(c: Canvas) = c.withSave {
        translate(frame.left, frame.bottom)
        scale(unit, unit)
        val t = scene.phase.value
        if (t <= 0f || t >= 1f) {
            if (patch != null) original()
            return@withSave
        }
        when (sky) {
            Butterfly -> if (t * scene.laps < 1f) visit(t * scene.laps)
            Ruby -> necklace(t)
            Moon -> orbit(t)
            Whale -> breach(t)
            Transit -> express(t)
            Grove -> forest(t)
            Hanabi -> festival(t)
            Dragons -> breath(t)
            Koi -> pond(t)
            Vinyl -> groove(t)
            else -> Unit
        }
    }

    private val clockX get() = (scene.face.center.x - frame.left) / unit
    private val clockY get() = (scene.face.center.y - frame.bottom) / unit
    private val clockScale get() = minOf(scene.face.width / 284f, scene.face.height / 76f) / unit

    private val flight = if (sky == Butterfly) ButterflyFlight() else null

    private fun Canvas.visit(t: Float) {
        if (scene.face.isEmpty) return
        val end = if (clockX < 500f) 954f else 46f
        flight?.draw(this, scene.art, t, clockX, clockY, clockScale, end, rim(end, false) - 11f, -frame.bottom / unit)
    }

    private fun Canvas.necklace(t: Float) {
        val swing = 15f * wave(t * 1.7f) * envelope(t) * (1f - .6f * t)
        withSave {
            rotate(swing, 500f, pendulum)
            original()
            spark(495f, pendulum * .5f, 8f, abs(swing) / 15f)
        }
        for (side in -1..1 step 2) {
            for (i in 0..14) {
                val k = i / 14f
                val x = 500f + side * 412f * k
                val a = envelope((t - k * .43f - .06f) * 4f)
                if (a > 0f) spark(x, rim(x), if (i % 3 == 0) 9f else 5f, a)
                val b = envelope((t - (1 - k) * .34f - .46f) * 5f)
                if (b > 0f) spark(x, rim(x, false), 7f, b)
            }
            val u = (t - .03f) * 2.3f
            if (u in 0f..1f) spark(500f + side * 257f * u, lower * (.72f - .32f * 4f * u * (1f - u)), 8f, envelope(u))
        }
    }

    private fun Canvas.orbit(t: Float) {
        if (scene.face.isEmpty) return
        for (i in 0..1) {
            val f = t * 1.16f - i * .09f
            if (f !in 0f..1f) continue
            val u = if (i == 0) f else 1f - f
            val x = (clockX + (u - .5f) * scene.face.width / unit).coerceIn(62f, 938f)
            val y = rim(x, i == 1)
            for (j in 0..4) {
                val at = x + (if (i == 0) -j else j) * 9f
                spark(at, if (j == 0) y else rim(at, i == 1), if (j == 0) 11f else 5f - j, envelope(f))
            }
            for (j in 1..3) {
                val anchor = j * 250f
                spark(anchor, rim(anchor, i == 1), 15f, envelope(f) * smooth(1f - abs(x - anchor) / 60f))
            }
        }
    }

    private fun Canvas.rings(x: Float, y: Float, t: Float, radius: Float, rgb: Long) {
        for (i in 0..2) {
            val p = t * 1.45f - i * .22f
            if (p !in 0f..1f) continue
            val a = smooth(p * 12f) * (1 - p)
            val r = radius * (1 - (1 - p) * (1 - p))
            val h = r * .16f
            drawOval(x - r, y - h, x + r, y + h, ink(rgb, .8f * a, 2.2f - p))
            drawArc(x - r, y - h, x + r, y + h, 40f, 102f, false, ink(sky.light, a, 1.2f))
        }
    }

    @Suppress("DEPRECATION")
    private fun clipOutSilhouette(c: Canvas, p: Path) { c.clipPath(p, Region.Op.DIFFERENCE) }

    private fun Canvas.breach(t: Float) {
        val lift = smooth((t - .08f) / .305f)
        val dive = smooth((t - .35f) / .295f)
        val land = smooth((t - .64f) / .34f)
        val air = lift * (1 - land)
        val spray = smooth((t - .5f) / .11f) * (1 - smooth((t - .68f) / .25f))
        val release = smooth((t - .08f) / .14f) * (1 - smooth((t - .84f) / .14f))
        withSave {
            clipPath(gap)
            // Fade the suspended droplets separately from the animal.
            clipOutSilhouette(this, requireNotNull(whaleBody))
            filter.alpha = (255 * (1 - release)).toInt().coerceIn(0, 255)
            drawBitmap(bitmap, null, full, filter)
            filter.alpha = 255
        }
        withSave {
            clipRect(-40f, -frame.bottom / unit, 410f, sea)
            translate(78f * air, -52f * lift + 248f * dive - 196f * land)
            rotate(-6f * air + 50f * dive * (1f - land), 135f, -118f)
            clipPath(requireNotNull(whaleBody))
            drawBitmap(bitmap, null, full, filter)
        }
        val foam = smooth(release * 2f)
        if (foam > 0f) {
            for (j in 0..54) {
                val p = (t * 4 + j * .61803f) % 1f
                val x = 18f + j * 4.1f
                val y = sea - 2f + wave(j * .056f + p) * (2f + 4f * spray)
                drawLine(x - 6f, y + 1f, x + 4f, y, ink(sky.body, foam * .68f, 1.85f))
                drawCircle(x, y - 4 * p * (1 - p) * (3f + 12f * wave(j * .36f) + 24f * spray),
                    .5f + 1.1f * (1 - p), ink(sky.light, envelope(p) * foam))
            }
        }
        // The wave is independent of the head, with delayed ballistic spray.
        for (i in 0..23) {
            val p = (t - .48f - (i % 5) * .009f) * 3.9f
            if (p !in 0f..1f) continue
            val vx = 113f * wave(i * .382f)
            val x = 150f + vx * p
            val h = 16f + (i * 23 % 58)
            val y = sea - h * 4f * p * (1f - p)
            drawLine(x, y, x - vx * .019f, y + h * .075f * (1f - 2f * p), ink(sky.light, envelope(p), 1.2f + i % 3))
        }
        rings(165f, water + 12f, (t - .5f) * 2f, 147f, sky.body)
        rings(111f, water + 13f, t * 3.3f, 96f, sky.light)
    }

    private fun Canvas.express(t: Float) {
        val p = smooth(t / .51f)
        val exit = 921f
        withSave {
            clipPath(gap)
            // The empty track immediately ahead of the train supplies its wake.
            scale(1.22f, 1f, 546f, head)
            translate(0f, .9f)
            translate(346f, 0f)
            drawBitmap(bitmap, null, full, filter)
        }
        withSave {
            clipRect(546f, head - 7.5f, exit, head + 8f)
            val dx = if (t < .54f) 377f * p else -377f * (1 - smooth((t - .56f) / .44f))
            filter.alpha = (255 * smooth((377f - abs(dx)) / 120f)).toInt()
            translate(dx, 0f)
            original()
            filter.alpha = 255
        }
        val pulse = envelope((t - .14f) * 2.1f)
        spark(exit, head, 25f, pulse)
        drawOval(exit - 21f, head - 42f, exit + 27f, head + 6f, ink(sky.light, pulse * .68f, 2f))
        if (!scene.face.isEmpty) spark(clockX - 130f * clockScale, clockY + 24f * clockScale, 14f, envelope((t - .46f) * 6f))
    }

    private fun Canvas.forest(t: Float) {
        if (scene.face.isEmpty) return
        for (i in 0..22) {
            val seed = i * .618034f
            val f = t + seed
            val a = .5f - .5f * cosine(f)
            val origin = if (i % 3 != 0) 102f else 933f
            val x = origin + (clockX - origin) * a + 42f * wave(f * 3f + seed) + 21f * wave(seed + t * 7)
            val y = water - 17f + (clockY - water + 17f) * a + 29f * cosine(f * 4) + 12f * wave(t * 11 + seed)
            val intensity = .48f + .31f * wave(f * 5f) + .19f * wave(t * 13 + seed)
            val r = 1.3f + (i % 4) * .41f
            val color = if (i % 3 == 0) 0xFFFFE86A else 0xFF81FFC7
            drawCircle(x, y, r * 3.3f, ink(color, .1f * intensity))
            drawCircle(x, y, r * 1.8f, ink(color, .35f * intensity))
            drawCircle(x, y, r, ink(color, intensity))
            drawCircle(x, y, r * .6f, ink(sky.light, intensity))
        }
    }

    private val colors = longArrayOf(0xFFFFB466, 0xFFFF7E8E, 0xFFFFE8A1, 0xFF9FE6FF)
    private var lastBurst = -1f
    private var show = Random.nextInt(16)

    private fun Canvas.festival(t: Float) {
        if (t < lastBurst) show = (show + Random.nextInt(1, 4)) % 16
        lastBurst = t
        for (i in 0..3) {
            val p = (t - i * .212f) / .36f
            if (p !in 0f..1f) continue
            val type = (i + show) % 4
            val color = colors[(show / 2 + i) % 4]
            val base = 210f + 179f * i + wave(show * .33f + i * .37f) * 58f
            val reach = 210f + ((show + 31 * i) % 9) * 9f
            val y = water - reach
            if (p < .24f) {
                val u = p / .24f
                val tip = water - reach * u * (2 - u)
                drawLine(base, tip, base, tip + 30f * (1 - u), ink(color, .9f, 1.4f))
                spark(base, tip, 6f, smooth(p * 30f))
                drawLine(base, water, base, water + 12f * u, ink(color, .75f, 2f))
                continue
            }
            val u = (p - .24f) / .76f
            val a = (1 - u * u) * smooth((1 - u) * 4)
            spark(base, y, 22f, 1 - smooth(u * 4))
            for (j in 0..35) {
                val v = j / 36f
                // Ring, chrysanthemum, heart and falling willow.
                val reachX = when (type) {
                    1 -> if (j % 2 == 0) 74f else 43f
                    3 -> 45f + (j * 31 % 38)
                    else -> 66f
                }
                val r = reachX * u * (2f - u)
                val dx = if (type == 2) r * wave(v) * wave(v) * wave(v) else r * cosine(v)
                val dy = when (type) {
                    2 -> -r * (.81f * cosine(v) - .31f * cosine(v * 2) - .125f * cosine(v * 3) - .06f * cosine(v * 4))
                    3 -> -r * (.4f + abs(wave(v)))
                    else -> r * wave(v)
                }
                val px = base + dx
                val drop = if (type == 3) 142f else 31f
                val py = y + dy + drop * u * u
                val glow = a * (.7f + .3f * wave(u * 5 + j))
                drawLine(px - dx * .16f, py - dy * .16f - drop * u * u * .24f, px, py, ink(color, glow, 1.4f))
                drawCircle(px, py, 1.3f, ink(sky.light, a))
                val reflection = water + (water - py) * .063f + wave(v * 6 + 8 * u) * 1.9f
                val k = px + 5f * wave(5 * v + t * 18)
                drawLine(k - 3f, reflection, k + 3f, reflection, ink(color, .58f * glow, 1.1f))
            }
        }
    }

    private fun Canvas.breath(t: Float) {
        val focus = envelope((t - .52f) / .43f)
        for (side in -1..1 step 2) {
            val color = if (side < 0) sky.body else 0xFF50CCFF
            val u = (t - .08f) / .54f
            spark(500f + side * 333f, water - 38f, 12f, envelope(t * 1.8f))
            for (i in 0..3) {
                for (k in 0..36) {
                    val f = u - k * .014f - i * .035f
                    if (f !in 0f..1f) continue
                    val x = 500f + side * 333f * (1 - f)
                    val lift = 4f * f * (1 - f)
                    val y = water - 38f + 65f * smooth(f * 3.3f) + lift * (5f + i * 1.9f) * wave(2 * f + i * .25f - t)
                    val power = (1f - k / 37f) * smooth(f * 12f)
                    drawCircle(x, y, 6f * power, ink(color, power * .35f))
                    drawCircle(x, y, 2.4f * power, ink(if (i == 0) sky.light else color, power))
                }
            }
            for (j in 0..12) {
                val p = (t - .59f - .005f * j) * 3.1f
                if (p !in 0f..1f) continue
                val x = 500f + side * p * (50f + j * 8f)
                val y = water + 27f - 4f * p * (1f - p) * (8 + j * 2)
                drawLine(x, y, x - side * 5f, y + 2f * (1 - 2 * p), ink(color, envelope(p), 2f))
            }
        }
        val y = water + 30f
        drawLine(500f - focus * 85f, y, 500f + focus * 85f, y, ink(sky.light, .78f * focus, 1.4f))
        spark(500f, y, 32f * focus, focus)
    }

    private fun Canvas.pond(t: Float) {
        val x = 84f + 832f * t
        val lift = envelope(t)
        val y = lower * .58f + 3.8f * wave(3f * t)
        for (at in marks) {
            val f = (x - at + 16f) / 133f
            if (f in 0f..1f) rings(at, lower * .58f, f, 51f, 0xFFAAFFF9)
        }
        for (j in 0..6) {
            val f = (t * 12f + j / 7f) % 1f
            drawCircle(x - 14f - 43f * f, y + wave(3f * t + j * .5f) * 7f, 1.2f + 1.3f * f,
                ink(0xFFADFFFC, lift * (1 - f), .9f))
        }
        withSave {
            translate(x, y)
            scale(lift, lift * .79f)
            rotate(-75f + 6f * wave(10f * t))
            // Keep the head still while the tail pushes the fish forward.
            skew(.21f * wave(17f * t), 0f)
            scene.art.stamp(this, 0f, 0f, 29f, 32f)
        }
    }

    private fun Canvas.groove(t: Float) {
        for (side in -1..1 step 2) {
            val center = 500f + side * 439f
            val y = (lower + upper) / 2f
            val radius = 58f
            withSave {
                translate(center, y)
                scale(-side.toFloat(), (this@SceneActor.height - 25f) / 116f)
                vinyl(0f, 0f, radius, t)
            }
        }
        for (i in 0..95) {
            val x = 130f + i * 7.8f
            val beat = .5f + .5f * cosine(16f * t - i * .038f)
            val amplitude = 2f + beat * (6f + 5f * wave(i * .08f + t * 5))
            drawLine(x, lower * .37f, x, lower * .37f - amplitude, ink(sky.light, .77f * envelope(t), 1.6f))
        }
    }
}
