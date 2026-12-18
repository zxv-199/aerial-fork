package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.settings.SkyStyle.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun envelope(t: Float) = smooth(t * 7f) * smooth((1f - t) * 7f)
internal fun wave(turns: Float) = sin(turns * 2 * PI).toFloat()
internal fun cosine(turns: Float) = cos(turns * 2 * PI).toFloat()

/** Reuse the actual contours of the face, including disconnected wires. */
internal class LightTrack(path: Path) {
    private val contours = buildList {
        val source = PathMeasure(path, false)
        do {
            val part = Path()
            if (source.getSegment(0f, source.length, part, true)) add(PathMeasure(part, false))
        } while (source.nextContour())
    }
    private val point = FloatArray(2)
    val x get() = point[0]
    val y get() = point[1]

    fun at(i: Int, t: Float) {
        val measure = contours[i]
        measure.getPosTan(measure.length * t.coerceIn(0f, 1f), point, null)
    }
}

/** All geometry is in a 284 x 76 frame. No bitmaps, path construction or
 * composition work on each beat. */
internal open class DialLight(val sky: SkyStyle) {
    private val flare = PathParser.createPathFromPathData("M0 -1Q.07 -.09 .8 0Q.07 .09 0 1Q-.07 .09 -.8 0Q-.07 -.09 0 -1Z")
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1.6f, sky.light.toInt(), sky.body.toInt() and 0xFFFFFF, Shader.TileMode.CLAMP)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    fun Canvas.spark(x: Float, y: Float, size: Float, alpha: Float = 1f) {
        if (size < .04f || alpha <= 0f) return
        withSave {
            translate(x, y)
            scale(size, size)
            halo.alpha = (160 * alpha).toInt().coerceIn(0, 255)
            drawCircle(0f, 0f, 1.6f, halo)
            paint.style = Paint.Style.FILL
            paint.color = -1
            paint.alpha = (255 * alpha).toInt().coerceIn(0, 255)
            drawPath(flare, paint)
        }
    }

    fun ink(color: Long, intensity: Float, width: Float = 0f): Paint {
        paint.color = color.toInt()
        paint.alpha = (255 * intensity).toInt().coerceIn(0, 255)
        if (width > 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width
        } else paint.style = Paint.Style.FILL
        return paint
    }

    /** Rotating label and specular bands, with a separate, stationary pivot. */
    fun Canvas.vinyl(x: Float, y: Float, radius: Float, t: Float) = withSave {
        translate(x, y)
        scale(radius, radius)
        drawCircle(0f, 0f, 1f, ink(0xFFB97E55, 1f))
        drawCircle(0f, 0f, .96f, ink(0xFF111521, 1f))
        for (j in 0..6) drawCircle(0f, 0f, .42f + .076f * j, ink(0xFF777685, .45f, .018f))
        withSave {
            rotate(360f * t)
            for (i in 0..1) {
                rotate(180f)
                drawArc(-.66f, -.66f, .66f, .66f, 12f, 28f, false, ink(0xFFDBE5FF, .12f, .51f))
                drawArc(-.66f, -.66f, .66f, .66f, 22f, 8f, false, ink(sky.light, .13f, .51f))
            }
            drawCircle(0f, 0f, .354f, ink(0xFFC3391F, 1f))
            drawCircle(0f, 0f, .354f, ink(sky.light, .9f, .027f))
            drawArc(-.235f, -.235f, .235f, .235f, 202f, 111f, false, ink(sky.light, .88f, .037f))
            drawLine(-.092f, .2f, .092f, .2f, ink(sky.light, .92f, .03f))
        }
        drawCircle(0f, 0f, .065f, ink(0xFF260E14, 1f))
        rotate(4f * wave(t) + .7f * wave(8 * t), .68f, -.69f)
        drawLine(.68f, -.69f, .56f, .04f, ink(sky.edge, 1f, .095f))
        drawLine(.68f, -.69f, .56f, .04f, ink(sky.light, .86f, .041f))
        drawLine(.56f, .04f, .27f, .33f, ink(sky.body, 1f, .08f))
        drawLine(.41f, .19f, .27f, .33f, ink(sky.light, 1f, .13f))
        drawCircle(.68f, -.69f, .07f, ink(sky.body, 1f))
    }

    fun Canvas.trace(line: LightTrack, t: Float, contour: Int = 0, reverse: Boolean = false, size: Float = 5f) {
        for (i in 10 downTo 0) {
            val pos = t * 1.06f - .006f * i
            if (pos <= 0f || pos >= 1f) continue
            line.at(contour, if (reverse) 1f - pos else pos)
            val a = envelope(pos) * (1f - i / 11f)
            drawCircle(line.x, line.y, 1.6f - i * .1f, ink(sky.body, a * .8f))
            if (i == 0) spark(line.x, line.y, size, a)
        }
    }
}

/** The resting wings and the flying wings are the same two crystal inlays.
 * A short climb and a gliding approach bracket one clockwise lap. */
internal class InlayMotion(sky: SkyStyle, wire: Path?, private val layer: (Canvas, Int) -> Unit) : DialLight(sky) {
    private val track = LightTrack(wire ?: PathParser.createPathFromPathData(
        "M142 38 C155 34 157 1 177 1 C224 1 280 -5 280 38 " +
        "C280 77 220 74 170 74 S4 86 4 38 C4 -3 52 1 92 1 " +
        "C129 1 153 1 177 1 C192 1 177 18 161 25 S142 31 142 38"
    ))

    fun draw(c: Canvas, t: Float, start: Int) = with(c) {
        val a = envelope(t)
        when (sky) {
            Butterfly -> if (t < .79f) {
                flight(c, t / .79f, start)
            } else {
                // Fold twice after landing, keeping the wing roots on the same jewel.
                val rest = (t - .79f) / .21f
                val fold = (.5f - .5f * cosine(2f * rest)) * .23f
                withSave {
                    scale(1f - fold, 1f, 142f, 38f)
                    for (i in 0..3) layer(c, start + i)
                }
            }
            Chain -> {
                // The two stones roll in opposite directions on their own strand.
                for (i in 0..1) {
                    val f = if (i == 0) t else 1f - t
                    val roll = wave(f * 2) * a
                    val y = 19.5f + i * 37f
                    withSave {
                        rotate(14f * roll, 142f, y)
                        scale(1f - .4f * roll * roll, 1f, 142f, y)
                        layer(c, start + i)
                    }
                    trace(track, t, i, i == 1, 6f)
                    spark(142f + 11f * roll, y, 8f, a * (1f - roll * roll))
                }
                for (i in 2..4) layer(c, start + i)
            }
            Crane -> {
                val open = smooth(t * 4f) * smooth((1f - t) * 4f)
                for (i in 0..1) {
                    val dir = if (i == 0) -1 else 1
                    withSave {
                        translate(dir * open * 4f, -open * 2f)
                        rotate(-dir * 15f * open, 142f, 40f)
                        layer(c, start + i)
                    }
                    trace(track, t, i)
                }
                withSave { translate(0f, open * 4f); layer(c, start + 2) }
                val y = 35f + t * 18f
                drawLine(131f, y, 153f, y, ink(0xFFFF414B, .8f * a, 1.3f))
                spark(142f, y, 6f, a)
            }
            Veil -> {
                for (i in 0..2) layer(c, start + i)
                for (i in 0..2) trace(track, t * 1.25f - i * .12f, size = 7f - 1.6f * i)
                for (i in 0..12) {
                    val f = t - i * .009f
                    if (f > 0f) {
                        track.at(0, f)
                        drawCircle(track.x, track.y + 3f * wave(4 * f), 1.8f, ink(sky.edge, (13 - i) * a / 22f))
                    }
                }
            }
            else -> error("Unknown inlay")
        }
    }

    private fun flight(c: Canvas, t: Float, start: Int) = with(c) {
        // Constant speed on the long sides with a short take-off and braking period.
        val f = when {
            t < .16f -> t * t / .32f
            t > .84f -> .84f - (1f - t) * (1f - t) / .32f
            else -> t - .08f
        } / .84f
        val lift = smooth(f * 16f) * smooth((1f - f) * 13f)
        val air = envelope(t)
        val beat = (.5f - .5f * cosine(18f * t + .3f * wave(2f * t))) * air
        val spread = 1f - .56f * beat
        if (lift > 0f) {
            for (i in 0..1) {
                val y = 27f + i * 22f
                drawCircle(142f, y, 3.1f, ink(sky.edge, lift))
                spark(142f, y, 4.6f, lift)
            }
            for (j in 1..9) {
                val p = f - j * .006f
                if (p < 0f) break
                track.at(0, p)
                spark(track.x, track.y + wave(12f * p) * 1.6f, 2.5f - .18f * j, lift * (1f - j * .1f))
            }
        }
        track.at(0, f)
        val bank = cosine(f + .05f) * lift
        val size = 1f - .49f * lift + .025f * air * wave(t * 4f)
        withSave {
            translate(track.x, track.y + lift * (1.5f * wave(6f * f) - beat))
            rotate(40f * bank + 8f * air * wave(5f * t))
            scale(size, size)
            translate(-142f, -38f)
            spark(142f, 38f, 17f, lift * .5f)
            for (i in 0..1) {
                val side = if (i == 0) -1f else 1f
                withSave {
                    translate(142f, 38f)
                    skew(0f, side * beat * .22f)
                    scale(spread * (1f + side * .13f * bank), 1f - beat * .07f)
                    translate(-142f, -38f)
                    layer(c, start + i)
                }
            }
            drawLine(142f, 32f, 142f, 47f, ink(sky.light, air, 2.2f))
            layer(c, start + 2)
            withSave {
                translate(20f * (1f - spread), beat * 5f)
                layer(c, start + 3)
            }
        }
    }
}
