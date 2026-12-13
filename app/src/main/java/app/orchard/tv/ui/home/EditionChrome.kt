package app.orchard.tv.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.weather.Weather
import java.time.LocalDateTime

@Composable
internal fun EditionClock(design: Edition, now: LocalDateTime, weatherActive: () -> Boolean) {
    if (!AerialSettings.clockOn) return
    val left = design == Edition.Coast || design == Edition.Ocean
    val coast = design == Edition.Coast
    val ink = if (design.light) Color(0xff1a1c21) else Color.White
    val shown = LookStudioState.preview?.wallpaperId ?: Wallpapers.selectedId
    val customPhoto = shown != design.covers.firstOrNull()?.id
    Box(Modifier.fillMaxSize().padding(horizontal = if (coast) 65.dp else 30.dp, vertical = if (coast) 20.dp else 16.dp),
        contentAlignment = if (left) Alignment.TopStart else Alignment.TopEnd) {
        Column(Modifier.then(if (customPhoto) Modifier.background(
            (if (design.light) Color.White else Color.Black).copy(.65f), RoundedCornerShape(16.dp)
        ).padding(horizontal = 12.dp, vertical = 4.dp) else Modifier)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(timeText(now).padStart(5, '0'), style = Type.Title.copy(fontSize = if (coast) 59.sp else 19.sp,
                    fontWeight = if (coast) FontWeight.Light else FontWeight.Medium, color = ink))
                if (design == Edition.Ocean) ClockWeather(now, weatherActive, ink)
            }
            if (coast) Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(dateText(now), style = Type.Headline.copy(color = ink))
                ClockWeather(now, weatherActive, ink)
            }
        }
    }
}

@Composable
private fun ClockWeather(now: LocalDateTime, active: () -> Boolean, ink: Color) {
    if (!AerialSettings.showWeather) return
    val weather = Weather.shown(System.currentTimeMillis()) ?: return
    WeatherIcon(weather, now.minute, 20.dp, active, Modifier.padding(start = 12.dp, end = 5.dp))
    BasicText(stringResource(R.string.weather_temperature, weather.celsius), style = Type.Headline.copy(color = ink))
}

@Composable
internal fun EditionDock(style: Edition, shelf: Rect, scroll: () -> Float, collapse: Float, saver: () -> Float) {
    val glass = style.light
    val light = if (style == Edition.Silk) Color(0xffff3d29) else Color(0xff20caff)
    val edge = remember(style) {
        Brush.horizontalGradient(listOf(Color.Transparent, light, Color.White, light, Color.Transparent))
    }
    Canvas(Modifier.fillMaxSize()) {
        val opacity = (1f - scroll() / (.52f * collapse)).coerceIn(0f, 1f) * (1f - saver())
        if (opacity <= 0f) return@Canvas
        if (glass) {
            val jade = style == Edition.Pine
            val corner = CornerRadius((if (jade) 16.dp else 27.dp).toPx())
            val tint = if (jade) Color(0xffdce6cd) else Color(0xffe1fcff)
            drawRoundRect(tint.copy(if (jade) .61f else .28f), shelf.topLeft, shelf.size, corner, alpha = opacity)
            drawRoundRect(Color.White.copy(.8f), shelf.topLeft, shelf.size, corner, alpha = opacity,
                style = Stroke(1.dp.toPx()))
        } else {
            val center = Offset(shelf.center.x, shelf.bottom - 5.dp.toPx())
            val radius = shelf.width * .47f
            scale(1f, .047f, center) {
                drawCircle(Brush.radialGradient(listOf(light.copy(.45f), Color.Transparent), center, radius),
                    radius, center, opacity)
            }
            drawLine(edge, Offset(shelf.left, center.y), Offset(shelf.right, center.y), 1.2.dp.toPx(), alpha = opacity)
            drawCircle(Color.White, 1.6.dp.toPx(), center, opacity)
        }
    }
}
