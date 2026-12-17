package app.orchard.tv.ui.home

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.weather.WeatherNow

internal fun WeatherNow.positionInDay(): Float? {
    val from = low ?: return null
    val to = high ?: return null
    if (to <= from) return null
    return ((celsius - from).toFloat() / (to - from)).coerceIn(0f, 1f)
}

/** The end caps mark the forecast extrema. Inset them far enough to keep the
 * moving ornament inside its own bounds, including at either extreme. */
@Composable
internal fun TemperatureRail(theme: SkyStyle?, progress: Float, modifier: Modifier) {
    val resources = LocalContext.current.resources
    Spacer(modifier.drawWithCache {
        val craft = theme?.let { SkyCraft(resources, it) }
        val h = size.height
        val mid = h * .45f
        val inset = h * .42f
        val end = size.width - inset
        val span = end - inset
        val x = inset + progress * span
        val light = theme?.light?.toInt() ?: -1
        val tint = theme?.body?.toInt() ?: 0xffd2e7ff.toInt()
        val ruby = theme == SkyStyle.Ruby
        val pendant = ruby || theme == SkyStyle.Wisteria || theme == SkyStyle.Aqua
        val track = Path().apply {
            moveTo(inset, mid)
            lineTo(end, mid)
            if (craft?.flowing == true || theme == SkyStyle.Moon || theme == SkyStyle.Orbit) {
                moveTo(inset, mid)
                cubicTo(inset + .32f*span, mid-h*.31f, end - .30f*span, mid+h*.31f, end, mid)
            }
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = light
            style = Paint.Style.STROKE
            strokeWidth = (.044f*h).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
        }
        val shade = Paint(line).apply {
            color = 0x72200B30
            strokeWidth *= 2.2f
        }
        val silver = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, mid - .16f*h, 0f, mid + .16f*h,
                intArrayOf(-1, light, 0xff89869f.toInt(), -1), null, Shader.TileMode.CLAMP)
        }
        val gem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, mid-.10f*h, 0f, mid+.10f*h,
                intArrayOf(-1, if (ruby) 0xffee0040.toInt() else tint, theme?.edge?.toInt() ?: light, light),
                null, Shader.TileMode.CLAMP)
        }
        val step = if (craft?.gemwork == true) 12 else 6
        onDrawBehind {
            val canvas = drawContext.canvas.nativeCanvas
            canvas.drawPath(track, shade)
            canvas.drawPath(track, line)
            for (i in 0..step) {
                val at = inset + span * i / step
                if (kotlin.math.abs(at - x) < h * .29f) continue
                if (i == 0 || i == step) {
                    canvas.drawCircle(at, mid, h*.14f, silver)
                    canvas.drawCircle(at, mid, h*.07f, gem)
                    if (craft?.gemwork == true) for (sign in intArrayOf(-1, 1)) {
                        canvas.drawCircle(at+h*.132f*sign, mid, h*.059f, silver)
                        canvas.drawCircle(at, mid+h*.132f*sign, h*.059f, silver)
                    }
                } else if (craft?.cut == true) {
                    canvas.drawLine(at-h*.04f, mid+h*.071f, at+h*.04f, mid-h*.071f, shade)
                    canvas.drawLine(at-h*.04f, mid+h*.071f, at+h*.04f, mid-h*.071f, line)
                } else {
                    canvas.drawCircle(at, mid, h*.113f, silver)
                    canvas.drawCircle(at, mid, h*.093f, gem)
                }
            }
            when {
                craft == null -> canvas.drawCircle(x, mid, h * .19f, silver)
                pendant -> {
                    craft.stamp(canvas, x, h*.60f, h*.54f, h*.775f, if (theme == SkyStyle.Aqua) -45f else 0f)
                    canvas.drawLine(x - h*.19f, mid, x + h*.19f, mid, line)
                    canvas.drawLine(x, mid - h*.19f, x, mid + h*.08f, line)
                }
                else -> craft.stamp(canvas, x, mid, h*.76f, h*.76f)
            }
        }
    })
}
