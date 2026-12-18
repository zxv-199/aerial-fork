package app.orchard.tv.ui.home

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.SkyMotion
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockDisplay
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.settings.WeatherMode
import app.orchard.tv.weather.Weather
import app.orchard.tv.weather.WeatherNow
import java.time.LocalDateTime
import java.time.ZoneId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun shortDate(now: LocalDateTime): String {
    val locale = Locale.getDefault()
    val local = stringResource(R.string.sky_date_pattern)
    return remember(now.toLocalDate(), locale, local) {
        val pattern = if (locale.language == "zh") local else DateFormat.getBestDateTimePattern(locale, "MMMdEEE")
        SimpleDateFormat(pattern, locale).format(Date(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
    }
}

/** Fill the live text outlines, including CJK, minus and degree signs. The white lip
 * keeps the smaller date legible across the darker faces of the cut glass. */
@Composable
private fun FacetLabel(text: String, theme: SkyStyle?, size: TextUnit, dark: Boolean, number: Boolean = false) {
    val resources = LocalContext.current.resources
    val px = with(LocalDensity.current) { size.toPx() }
    val craft = remember(theme, resources) {
        theme?.takeUnless { it == SkyStyle.Moon }?.let { SkyCraft(resources, it) }
    }
    val grain = remember(craft, px) { craft?.pattern(px)?.shader?.let { ShaderBrush(it) } }
    val brush = remember(resources, theme, px) {
        if (theme == SkyStyle.Moon) {
            val prism = prism(resources, R.drawable.moon_prism)
            ShaderBrush(BitmapShader(prism, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
                setLocalMatrix(Matrix().apply {
                    setScale(px / 60f, px / 60f)
                    postRotate(-22f)
                })
            })
        } else if (theme == SkyStyle.Ruby) Brush.verticalGradient(
            .05f to Color(0xFF8C0025), .24f to Color(0xFFFF537B), .36f to Color(0xFFFFD1DD),
            .47f to Color(0xFFF31348), .61f to Color(0xFF9B002B), .81f to Color(0xFFFF6184),
            .94f to Color(0xFFFFC2CC), 1f to Color(0xFFAE072F), endY = px)
        else if (craft != null) ShaderBrush(craft.base(px))
        else Brush.verticalGradient(listOf(Color.White, Color(0xFFE8F1FF), Color.White))
    }
    val style = remember(size, number, dark, brush) {
        TextStyle(brush = brush, fontSize = size, fontWeight = when {
            theme == SkyStyle.Ruby -> FontWeight.Bold
            number -> FontWeight.Normal
            else -> FontWeight.Medium
        },
            shadow = Shadow(Color(0xFF08122B).copy(if (dark) .95f else .7f), Offset(0f, px * .035f), px * .1f))
    }
    Box {
        if (dark || theme != null) BasicText(text, style = TextStyle(fontSize = size,
            fontWeight = style.fontWeight, color = if (theme == SkyStyle.Ruby) Color(0xFF54031A)
                else Color(0xFF0C1636).copy(if (dark) .8f else .52f),
            drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = (px * .054f).coerceAtLeast(1.4f))),
            maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        BasicText(text, style = style, maxLines = 1)
        if (grain != null) BasicText(text, style = TextStyle(brush = grain,
            alpha = if (theme == SkyStyle.Ruby) .27f else if (number) .62f else .4f, fontSize = size, fontWeight = style.fontWeight),
            maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        if (theme != null) BasicText(text, style = TextStyle(fontSize = size,
            fontWeight = style.fontWeight, color = Color.White.copy(when {
                theme == SkyStyle.Ruby -> .10f
                theme == SkyStyle.Moon -> .37f
                theme == SkyStyle.Onyx || theme == SkyStyle.Vinyl -> .62f
                number -> .22f
                else -> .43f
            })), maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { })
    }
}

@Composable
internal fun SkyReadout(
    display: ClockDisplay, now: LocalDateTime, em: TextUnit, dark: Boolean, active: () -> Boolean,
    modifier: Modifier = Modifier, reading: WeatherNow? = null, place: String? = Weather.place,
) {
    val theme = SkyStyle.of(display.style)
    val weather = reading.takeIf { display.showWeather }
    if (weather == null && !display.date) return
    val unit = with(LocalDensity.current) { em.toDp() }
    val weatherTheme = SkyStyle.of(display.weatherStyle)
    val compact = em < 62.sp
    Column(modifier.width(unit * 2.84f).padding(top = unit * .06f), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fitClock(), horizontalArrangement = Arrangement.spacedBy(unit * .082f),
            verticalAlignment = Alignment.CenterVertically) {
            if (display.date) {
                FacetLabel(shortDate(now), theme, em * (if (compact) .203f else .163f), dark)
                if (weather != null) Spacer(Modifier.padding(start = unit * .041f)
                    .size((unit * .008f).coerceAtLeast(.65.dp), unit * .19f)
                    .background(Color(theme?.light ?: 0xFFE4F3FF).copy(.85f)))
            }
            if (weather != null) {
                WeatherIcon(weather, now.minute, unit * .396f, active, style = display.weatherStyle,
                    afterClock = if (theme != null && em >= 32.sp && AerialSettings.clockMotion == SkyMotion.Minute)
                        theme.accentMs + 120 else 0)
                if (display.weather != WeatherMode.Icon) {
                    FacetLabel(stringResource(R.string.weather_degrees, weather.celsius), weatherTheme,
                        em * .26f, dark, number = true)
                }
            }
        }
        if (weather != null && display.weather == WeatherMode.Detail) {
            val at = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val fraction = weather.positionInDay()
            val age = Weather.hoursOld(weather, at)?.let { stringResource(R.string.weather_hours_ago, it) }
            val caption = listOfNotNull(place?.trim()?.takeIf { it.isNotEmpty() }?.take(12),
                stringResource(conditionName(weather.kind)), age).joinToString(" · ")
            val detail = weatherTheme ?: theme
            val label = em * if (compact) .192f else .154f
            val length = (1.36f - .088f * (caption.length - 7).coerceAtLeast(0)).coerceAtLeast(.57f)
            Row(Modifier.padding(top = unit * .035f).fitClock(),
                verticalAlignment = Alignment.CenterVertically) {
                FacetLabel(caption, detail, label, dark)
                if (fraction != null) {
                    Spacer(Modifier.width(unit * .14f))
                    FacetLabel(stringResource(R.string.weather_degrees, weather.low!!), detail, label * 1.15f, dark, true)
                    TemperatureRail(detail, fraction, Modifier.padding(horizontal = unit * .023f)
                        .size(unit * length, unit * .23f))
                    FacetLabel(stringResource(R.string.weather_degrees, weather.high!!), detail, label * 1.15f, dark, true)
                } else if (weather.low != null && weather.low == weather.high) {
                    Spacer(Modifier.width(unit * .12f))
                    FacetLabel(stringResource(R.string.weather_degrees, weather.low), detail, label, dark, true)
                }
            }
        }
    }
}
