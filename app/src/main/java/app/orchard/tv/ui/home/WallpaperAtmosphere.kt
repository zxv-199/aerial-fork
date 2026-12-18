package app.orchard.tv.ui.home

import android.graphics.Canvas
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.system.Sounds
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.core.graphics.withSave
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Atmosphere
import app.orchard.tv.settings.Atmosphere.*
import app.orchard.tv.weather.Weather as Forecast
import kotlin.math.abs
import kotlin.random.Random

@Composable
internal fun rememberAtmosphere(
    minute: Int, backdrop: ImageBitmap?, light: Int, drawing: Boolean, onShelf: Boolean,
): AtmospherePainter? {
    val choice = AerialSettings.atmosphere
    if (choice == Off) return null
    val now = if (choice == Weather) {
        val at = remember(minute) { System.currentTimeMillis() }
        Forecast.shown(at)
    } else null
    val kind = choice.resolve(now?.kind, now?.day == true)
    if (kind == Off) return null
    val level = AerialSettings.atmospherePower
    val sample = backdrop.takeIf { kind == Storm || kind == Rain }
    // A quick jump to the next row must not rebuild shaders, the droplet atlas
    // and all contact data on the return key. No ticks or audio while hidden.
    var warm by remember(kind, level) { mutableStateOf(false) }
    LaunchedEffect(onShelf, kind, level) {
        if (!onShelf) delay(1800)
        warm = onShelf
    }
    if (!onShelf && !warm) return null
    val painter = remember(kind, level, sample, light) { AtmospherePainter(kind, level, sample, light) }
    if (!onShelf) return null
    // The rain loop belongs to the desktop, independent of the backdrop
    // bitmap, the moving dock and which side of it draws the glass.
    val current by rememberUpdatedState(painter)
    val context = LocalContext.current.applicationContext
    LaunchedEffect(kind, level) {
        val epoch = withFrameNanos { it }
        val resumed = current.ticks.longValue
        var sound: RainSound? = null
        var nextCheck = 400L
        try {
            while (true) withFrameNanos { frame ->
                val active = current
                val ns = frame - epoch
                active.ticks.longValue = resumed + ns
                val intensity = active.rainLevel ?: return@withFrameNanos
                val ms = ns / 1_000_000L
                if (ms >= nextCheck) {
                    nextCheck = ms + 750L
                    if (Sounds.allowsAmbient()) {
                        if (sound == null) sound = RainSound(context, intensity, kind == Storm, ms)
                    } else {
                        sound?.close()
                        sound = null
                    }
                }
                val strike = active.storm?.takeIf { it.tick((resumed + ns) / 1_000_000L) }
                sound?.tick(ms, strike)
            }
        } finally {
            sound?.close()
        }
    }
    return if (drawing) painter else null
}

@Composable
internal fun DistantRain(painter: AtmospherePainter) {
    Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
        painter.drawSky(drawContext.canvas.nativeCanvas, size.width, size.height)
    })
}

@Composable
internal fun WallpaperAtmosphere(painter: AtmospherePainter, visible: () -> Float = { 0f }) {
    val ticks = painter.ticks
    Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
        val ns = ticks.longValue
        painter.render(drawContext.canvas.nativeCanvas, size.width, size.height, ns, visible(), skyBehind = true)
    })
}

/** Keep a distant layer of pinpoints at every setting. The in-focus flakes
 * grow faster with intensity than the nearby, already defocused flakes. */
internal fun snowRadius(near: Float, focus: Float, power: Float): Float {
    val base = .65f + near * 2.4f + 6.7f * focus * focus
    val inFocus = smooth(near * 20f) * (1 - focus * .69f)
    return base * (1f + (.08f + .92f * power) * inFocus + .08f * power)
}

internal class AtmospherePainter(private val mode: Atmosphere, level: Int, image: ImageBitmap?, light: Int = 100) {
    private val power = level / 100f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fog = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, -1, 0x00E1FAFF, Shader.TileMode.CLAMP)
    }
    val ticks = mutableLongStateOf(0L)
    val storm = if (mode == Storm) StormSky(power) else null
    val rainLevel = if (mode == Rain || mode == Storm) RainLevel.at(power) else null
    val sky = rainLevel?.let { RainSky(power, storm != null) }
    private val rain = if (sky != null) RainGlass(power, image?.asAndroidBitmap(), light) else null
    val precipitation get() = rain != null || mode == Snow
    var surface: WeatherSurface? = null
    private var contact: RimPrecipitation? = null
    private val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(-1f, 0f, 1f, 0f,
            intArrayOf(0x00E0FAFF, 0x55F0FEFF, 0xCFFFFEE8.toInt(), 0x35DBF8FF, 0x00E4FCFF),
            floatArrayOf(0f, .28f, .4f, .66f, 1f), Shader.TileMode.CLAMP)
    }
    private val seed = Random(4187)
    private val count = ((.24f + .76f * power) * when (mode) {
        Breeze -> 24
        Stars -> 84
        Snow -> 320
        Rays -> 6
        else -> 0
    }).toInt().coerceAtLeast(1)
    private val start = FloatArray(count) { seed.nextFloat() }
    private val offset = FloatArray(count) { seed.nextFloat() }
    private val depth = FloatArray(count) { seed.nextFloat() }
    private val snow = if (mode == Snow) Array(4) { i ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            // A soft circle of confusion in front, a sharp scattering core in focus.
            shader = RadialGradient(0f, 0f, 1f, intArrayOf(0xFFFAFCFF.toInt(), 0xDAF1F6FF.toInt(),
                0x64E8F5FF, 0x00E8F5FF), floatArrayOf(0f, .12f + .11f * i, .58f + .08f * i, 1f), Shader.TileMode.CLAMP)
        }
    } else null
    private val petals = if (mode == Breeze) Array(2) { i ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(-.87f, .32f, .77f, -.65f,
                if (i == 0) intArrayOf(0xDB864419.toInt(), 0xFFE6AD4D.toInt(), 0xFFD7D16A.toInt())
                else intArrayOf(0xFFC26077.toInt(), 0xFFFFB6C5.toInt(), 0xFFFFF3E7.toInt()), null,
                Shader.TileMode.CLAMP)
        }
    } else null
    private val petal = Path().apply {
        moveTo(-1f, 0f)
        cubicTo(-.35f, -1.1f, .73f, -.81f, 1f, -.18f)
        lineTo(.7f, 0f); lineTo(1f, .08f)
        cubicTo(.52f, .67f, -.2f, .77f, -1f, 0f)
    }
    private val leaf = Path().apply {
        moveTo(-1.2f, .3f); quadTo(-.42f, -.96f, 1.23f, -.42f)
        quadTo(.43f, .58f, -1.2f, .3f)
    }
    private val cone = Path().apply { moveTo(-.3f, 0f); lineTo(.3f, 0f); lineTo(1f, 1f); lineTo(-1f, 1f); close() }
    private var alpha = 0f

    private fun ink(color: Long, a: Float, stroke: Float = 0f): Paint {
        paint.style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = stroke
        paint.color = color.toInt()
        paint.alpha = (a * alpha).toInt().coerceIn(0, 255)
        return paint
    }
    private fun Canvas.diffuse(x: Float, y: Float, r: Float, a: Float) = withSave {
        translate(x, y); scale(r, r)
        fog.alpha = (alpha * a).toInt().coerceIn(0, 255)
        drawCircle(0f, 0f, 1f, fog)
    }

    private fun opacity(ns: Long) = (.51f + .49f * power) * smooth(ns / 650000000f)

    fun drawSky(c: Canvas, w: Float, h: Float) = c.withSave {
        val ns = ticks.longValue
        scale(w / 960f, h / 540f)
        sky?.draw(this, ns / 1_000_000L, opacity(ns), storm, 960f / w)
    }

    fun render(c: Canvas, w: Float, h: Float, elapsed: Long, visibility: Float = 1f, skyBehind: Boolean = false) = c.withSave {
        scale(w / 960f, h / 540f)
        alpha = 255f * opacity(elapsed)
        val rim = surface?.takeIf { visibility > .01f }
        if (contact?.surface !== rim) {
            contact = rim?.let { RimPrecipitation(it, power, rain, count) }
        }
        val edge = contact
        edge?.advance(elapsed, visibility * smooth(elapsed / 650000000f))
        if (rain != null) {
            if (!skyBehind) sky?.draw(this, elapsed / 1_000_000L, alpha / 255f, storm, 960f / w)
            rain.draw(this, elapsed, alpha / 255f, edge, 960f / w)
            edge?.draw(this)
            return@withSave
        }
        // Keep phase precision after many hours of uptime.
        val seconds = (elapsed / 1_000_000_000.0)
        val gust = 90f * wave((seconds / 23.0 % 1).toFloat()) + 31f * wave((seconds / 9.7 % 1).toFloat())
        val gustShift = 14f * cosine((seconds / 6.7 % 1).toFloat())
        val t = (elapsed % 120000000000L) / 120000000000f
        for (i in 0 until count) {
            val u = start[i]
            val d = depth[i]
            val k = offset[i]
            when (mode) {
                Breeze -> {
                    val f = (k + t * (6 + i % 6)) % 1f
                    val x = ((u + .44f * f) % 1f) * 1240f - 140f + 28f * wave(f * 3 + u) + gust * .74f
                    val y = 605f * f - 28f + 15f * wave(f * 5 + k)
                    withSave {
                        translate(x, y)
                        rotate(375f * f + 52f * wave(4 * f) + 360 * k)
                        val r = 2.5f + 5.6f * d
                        scale(r, r * (.18f + .82f * abs(cosine(f * 3 + u))))
                        val autumn = i % 3 == 0
                        val color = requireNotNull(petals)[if (autumn) 0 else 1]
                        color.alpha = (alpha * (.53f + d * .43f)).toInt()
                        drawPath(if (autumn) leaf else petal, color)
                        drawLine(-.85f, .05f, .52f, -.13f, ink(0xFFFFFAEB, .44f, .09f))
                    }
                }
                Stars -> {
                    val f = (t * (2 + i % 4) + k) % 1f
                    val a = (.56f + .4f * wave(u + t * (18 + i % 14))) * envelope(f)
                    val x = u * 960f + 29f * wave(f + k) + .12f * gust * d
                    val y = 545f * (1 - f) + 16f * wave(f * 3 + u)
                    val r = .38f + 1.5f * d * d
                    diffuse(x, y, r * 5f, a * .5f)
                    drawCircle(x, y, r, ink(if (i % 3 == 0) 0xFFFFDE99 else 0xFFDDFAFF, a))
                    if (a > .79f && d > .85f) {
                        drawLine(x, y - r * 3, x, y + r * 3, ink(0xFFFFFFFF, (a - .74f) * 3, .65f))
                        drawLine(x - r * 2, y, x + r * 2, y, paint)
                    }
                }
                Snow -> {
                    // Sparse, out-of-focus foreground. Depth changes both the wind
                    // parallax and the apparent terminal velocity of each flake.
                    val near = d * d * d
                    val cycle = seconds * (.031 + .127 * near + .018 * u) + k
                    val turns = cycle.toInt()
                    val f = (cycle - turns).toFloat()
                    val cross = ((u + (turns % 1597) * .381966f) % 1f)
                    val swirl = f * (2f + 3.4f * k) + u
                    val x = cross * 1320f - 180f + (.22f + near) * (gust + 24f * f + gustShift * (k + .24f)) +
                        (3.5f + near * 15f) * wave(swirl) + 1.9f * wave(swirl * 2.3f)
                    val y = f * 608f - 34f + (2f + near * 7f) * cosine(swirl * .74f)
                    val focus = smooth((near - .68f) / .31f)
                    val flutter = .5f + .5f * cosine(swirl * 3f)
                    val r = snowRadius(near, focus, power)
                    if (edge != null && near < .81f &&
                        edge.intercept(i, x, y, r * .73f, u - .5f)) continue
                    if (x < -18f || x > 978f) continue
                    val a = (.36f + .51f * d) * (.7f + .3f * flutter) * (1 - .61f * focus)
                    if (r < 1.05f) drawCircle(x, y, r, ink(0xFFEDF6FF, a))
                    else withSave {
                        translate(x, y)
                        rotate(60 * wave(swirl * 1.6f) + gustShift)
                        scale(r * (.75f + .25f * flutter), r * (1.22f - focus * .26f))
                        val p = requireNotNull(snow)[(3f * (1 - focus)).toInt()]
                        p.alpha = (alpha * a).toInt()
                        drawCircle(0f, 0f, 1f, p)
                        if (focus < .23f && r > 1.9f) {
                            p.alpha = (alpha * a * .57f).toInt()
                            drawCircle(.43f, .22f, .57f, p)
                            drawCircle(-.38f, -.34f, .49f, p)
                        }
                    }
                }
                Rays -> withSave {
                    val a = .5f + .5f * wave(4 * t + k)
                    translate(500f + (u - .5f) * 664f + 44 * wave(t * 3), -50f)
                    rotate(16f + 9f * wave(t * 3 + d))
                    scale(35f + 164f * d, 730f)
                    glint.alpha = (.19f * (.48f + .52f * a) * alpha).toInt()
                    drawPath(cone, glint)
                }
                else -> Unit
            }
        }
        edge?.draw(this)
    }
}
