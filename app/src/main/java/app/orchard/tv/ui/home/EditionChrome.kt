package app.orchard.tv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.ui.control.LocalPanelFrost
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.weather.Weather
import java.time.LocalDateTime

@Composable
internal fun EditionClock(design: Edition, now: LocalDateTime, weatherActive: () -> Boolean) {
    if (!AerialSettings.clockOn) return
    val left = design == Edition.Coast || design == Edition.Ocean
    val coast = design == Edition.Coast
    val image = LocalPanelFrost.current?.current
    val area = when {
        coast -> Rect(.07f, .04f, .31f, .23f)
        left -> Rect(.035f, .03f, .2f, .09f)
        else -> Rect(.83f, .03f, .96f, .09f)
    }
    val dark = darkInkFor(image, area, design.light)
    val ink = if (dark) Color(0xff101a2a) else Color.White
    val shown = LookStudioState.preview?.wallpaperId ?: Wallpapers.selectedId
    val customPhoto = shown != design.covers.firstOrNull()?.id
    Box(Modifier.fillMaxSize().padding(horizontal = if (coast) 65.dp else 30.dp, vertical = if (coast) 20.dp else 16.dp),
        contentAlignment = if (left) Alignment.TopStart else Alignment.TopEnd) {
        Column(Modifier.then(if (customPhoto) Modifier.background(
            (if (dark) Color.White else Color.Black).copy(if (image == null || Wallpapers.moves()) .62f else .36f), RoundedCornerShape(16.dp)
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
    Box(Modifier.padding(start = 12.dp, end = 5.dp)) {
        WeatherIcon(weather, now.minute, 20.dp, active)
    }
    BasicText(stringResource(R.string.weather_temperature, weather.celsius), style = Type.Headline.copy(color = ink))
}
