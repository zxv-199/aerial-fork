package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.withSave
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.weather.WeatherKind
import app.orchard.tv.weather.WeatherNow
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** A short performance on arrival and on the existing minute tick. No idle frame loop. */
@Composable
internal fun WeatherIcon(
    reading: WeatherNow, minute: Int, side: Dp, active: () -> Boolean, modifier: Modifier = Modifier,
    style: Int = 0,
) {
    val resources = LocalContext.current.resources
    val sky = SkyStyle.of(style)
    val art = remember(reading.kind, reading.day, sky, resources) {
        WeatherArt(reading.kind, reading.day, sky, resources)
    }
    val progress = remember { Animatable(0f) }
    val play = !LocalReducedMotion.current && !AerialSettings.lite && active()
    LaunchedEffect(art, minute, play) {
        progress.snapTo(0f)
        if (!play) return@LaunchedEffect
        delay(360)
        progress.animateTo(1f, tween(4800, easing = LinearEasing))
    }
    Spacer(modifier.size(side * art.aspect, side).graphicsLayer().drawBehind {
        drawContext.canvas.nativeCanvas.withSave {
            val scale = minOf(size.width / (64f * art.aspect), size.height / 64f)
            translate((size.width - 64f * scale * art.aspect) / 2, (size.height - 64f * scale) / 2)
            scale(scale, scale)
            art.draw(this, progress.value)
        }
    })
}

/** A 64-unit vector miniature. Paths, gradients and paints stay with this icon. */
internal class WeatherArt(
    private val kind: WeatherKind, private val day: Boolean, private val sky: SkyStyle? = null,
    resources: android.content.res.Resources? = null,
) {
    private val moonWeather = if (sky == SkyStyle.Moon && !day && resources != null &&
        (kind == WeatherKind.Clear || kind == WeatherKind.PartlyCloudy))
        MoonWeather(resources, kind == WeatherKind.Clear) else null
    private val craft = if (sky != null && resources != null && moonWeather == null) SkyCraft(resources, sky) else null
    private val frame = craft?.let(::WeatherJewels)
    val aspect = when {
        moonWeather != null && kind == WeatherKind.PartlyCloudy -> 292f / 176f
        frame != null -> 94f / 64f
        else -> 1f
    }
    private val surface = craft?.base(49f)
    private val pattern = craft?.pattern(49f)
    private val sun = sky?.let { gradient(12f, 50f, it.light, it.body, it.edge) }
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val cloud = frame?.cloud ?: Path().apply {
        moveTo(15f, 45f)
        cubicTo(-1f, 45f, -1f, 23f, 15f, 22f)
        cubicTo(20f, 4f, 46f, 6f, 48f, 25f)
        cubicTo(64f, 25f, 65f, 45f, 49f, 45f)
        close()
    }
    private val crescent = Path().apply {
        moveTo(36f, 7f)
        cubicTo(2f, 1f, -5f, 52f, 29f, 56f)
        cubicTo(42f, 58f, 54f, 50f, 57f, 38f)
        cubicTo(35f, 46f, 20f, 23f, 36f, 7f)
        close()
    }
    private val bolt = Path().apply {
        moveTo(32f, 30f); lineTo(45f, 30f); lineTo(35f, 44f)
        lineTo(44f, 44f); lineTo(23f, 62f); lineTo(28f, 49f)
        lineTo(19f, 49f); close()
    }
    private val star = Path().apply {
        moveTo(0f, -8f)
        quadTo(1f, -1f, 7f, 0f); quadTo(1f, 1f, 0f, 8f)
        quadTo(-1f, 1f, -7f, 0f); quadTo(-1f, -1f, 0f, -8f)
    }
    private fun gradient(top: Float, bottom: Float, a: Long, b: Long, c: Long) =
        LinearGradient(0f, top, 0f, bottom, intArrayOf(a.toInt(), b.toInt(), c.toInt()), null, Shader.TileMode.CLAMP)
    private val pearl = gradient(12f, 46f, 0xFFFFFFFF, 0xFFEDF8FF, 0xFF9AC9F9)
    private val dusk = gradient(12f, 46f, 0xFFDBEBFF, 0xFF94B7EE, 0xFF5578BF)
    private val storm = gradient(12f, 46f, 0xFFE7E8FF, 0xFFA89BE9, 0xFF7563C5)
    private val honey = gradient(9f, 56f, 0xFFFFFEDE, 0xFFFFE594, 0xFFFFAB46)
    private val solar = RadialGradient(26f, 23f, 27f,
        intArrayOf(0xFFFFFBC0.toInt(), 0xFFFFD955.toInt(), 0xFFFF8B20.toInt()), null, Shader.TileMode.CLAMP)
    private val glow = RadialGradient(32f, 32f, 32f, 0x86FFC027.toInt(), 0x00FFAA18, Shader.TileMode.CLAMP)

    private fun ink(color: Long, line: Float = 0f, shader: Shader? = null, alpha: Float = 1f): Paint {
        brush.shader = shader
        brush.style = if (line == 0f) Paint.Style.FILL else Paint.Style.STROKE
        brush.strokeWidth = line
        brush.color = color.toInt()
        brush.alpha = (brush.alpha * alpha.coerceIn(0f, 1f)).toInt()
        return brush
    }

    private fun Canvas.enamel(path: Path, paint: Shader) {
        withSave {
            translate(0f, 1.6f)
            drawPath(path, ink(0x480E214A, 2.7f))
        }
        drawPath(path, ink(0xFFFFFFFF, shader = if (path === bolt) paint else surface ?: paint))
        if (sky != null && path !== bolt) {
            if (pattern != null) drawPath(path, pattern)
            drawPath(path, ink(sky.edge, 2.3f))
            if (path === cloud) sparkle(15f, 22f, .63f)
        }
        drawPath(path, ink(0xBBFFFFFF, 1.2f))
    }

    private fun Canvas.skyLight(t: Float) {
        val pulse = sin(4 * PI * t).toFloat()
        if (sky == null) drawCircle(32f, 32f, 32f, ink(0xFFFFFFFF, shader = glow, alpha = if (day) .9f else .45f))
        if (day) {
            withSave {
                rotate(90f * t, 32f, 32f)
                repeat(8) {
                    drawLine(32f, 4f - pulse, 32f, 9f, ink(sky?.edge ?: 0x92A35312, 5.6f))
                    drawLine(32f, 4f - pulse, 32f, 9f, ink(sky?.light ?: 0xFFFFDE6A, 4.2f))
                    rotate(45f, 32f, 32f)
                }
            }
            drawCircle(32f, 32f, 17.8f + pulse, ink(0xFFFFFFFF, shader = surface ?: sun ?: solar))
            if (pattern != null) drawCircle(32f, 32f, 17.8f + pulse, pattern)
            drawCircle(32f, 32f, 17.8f + pulse, ink(sky?.light ?: 0xFFFFF2A3, 1.5f))
            if (sky != null) sparkle(20f, 19f, .62f)
        } else {
            withSave {
                rotate(6f * pulse, 32f, 32f)
                enamel(crescent, honey)
            }
            sparkle(45f, 16f, 1.1f + pulse * .28f)
            sparkle(54f, 28f, .54f - pulse * .14f)
        }
    }

    private fun Canvas.sparkle(x: Float, y: Float, scale: Float) = withSave {
        translate(x, y)
        scale(scale, scale)
        drawPath(star, ink(0xFFF6FDFF))
    }

    private fun Canvas.precipitation(t: Float, snow: Boolean) {
        repeat(3) { i ->
            val p = (t * (if (snow) 3f else 6f) + i * .31f + .16f) % 1f
            val fade = minOf(p, 1f - p) * 6f
            val x = 18f + i * 14f
            if (snow) withSave {
                translate(x + 2f * sin(p * 2 * PI).toFloat(), 40f + p * 19f)
                rotate(p * 90f)
                repeat(3) {
                    drawLine(0f, -4.6f, 0f, 4.6f, ink(0xFFE5FCFF, 2.1f, alpha = fade))
                    rotate(60f)
                }
            } else {
                val y = 38f + p * 14f
                val at = x + 3f - p * 5f
                drawLine(at, y, at - 3.5f, y + 8f, ink(0xFF38BCFF, 4.8f, alpha = fade))
                drawLine(at, y, at - 2f, y + 4.5f, ink(0xFFC0F8FF, 2f, alpha = fade))
            }
        }
    }

    fun draw(canvas: Canvas, progress: Float) = with(canvas) {
        val t = if (progress >= 1f) 0f else progress
        if (moonWeather != null) return@with moonWeather.draw(canvas, t)
        if (frame == null) return@with condition(t)
        frame.behind(canvas)
        withSave {
            translate(frame.offset, 4f)
            scale(.875f, .875f)
            condition(t)
        }
        frame.inlay(canvas, t)
    }

    private fun Canvas.condition(t: Float) {
        val wind = sin(2 * PI * t).toFloat()
        when (kind) {
            WeatherKind.Clear -> skyLight(t)
            WeatherKind.PartlyCloudy -> {
                withSave { translate(21f, 0f); scale(.64f, .64f); skyLight(t) }
                withSave { translate(2f + 2f * wind, 16f); scale(.9f, .9f); enamel(cloud, pearl) }
            }
            WeatherKind.Cloudy -> {
                withSave { translate(18f - 4f * wind, 2f); scale(.7f, .7f); enamel(cloud, dusk) }
                withSave { translate(3f + 3f * wind, 12f); scale(.88f, .88f); enamel(cloud, pearl) }
            }
            WeatherKind.Fog -> {
                withSave { translate(4f, -4f); scale(.9f, .9f); enamel(cloud, pearl) }
                repeat(3) { i ->
                    val x = if (i == 1) 12f - wind * 6f else 7f + wind * 5f
                    val y = 38f + i * 8f
                    drawLine(x, y, x + 40f, y, ink(0xFF7AADD6, 5f))
                    drawLine(x, y - .8f, x + 40f, y - .8f, ink(0xFFE0F7FF, 3.5f))
                }
            }
            WeatherKind.Rain, WeatherKind.Snow, WeatherKind.Thunder -> {
                withSave {
                    translate(1f + wind, -5f)
                    enamel(cloud, when (kind) {
                        WeatherKind.Thunder -> storm
                        WeatherKind.Rain -> dusk
                        else -> pearl
                    })
                }
                if (kind == WeatherKind.Thunder) {
                    val flash = Motion.Glide.transform((1f - kotlin.math.abs(t * 4f % 2f - 1f)))
                    enamel(bolt, honey)
                    drawPath(bolt, ink(0xFFFFFBDA, alpha = flash * .85f))
                    sparkle(51f, 48f, .5f + .45f * flash)
                } else precipitation(t, kind == WeatherKind.Snow)
            }
        }
    }
}
