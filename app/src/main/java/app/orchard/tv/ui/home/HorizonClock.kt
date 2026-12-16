package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.orchard.tv.wallpaper.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.ContentScale
import app.orchard.tv.wallpaper.ClockGround
import app.orchard.tv.wallpaper.NightHours
import app.orchard.tv.wallpaper.SaverOptions
import app.orchard.tv.wallpaper.Wallpapers
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.weather.Weather
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The same horizon sits behind the gallery header and the full-size clock. */
internal enum class Sky(val zenith: Long, val sky: Long, val light: Long, val land: Long) {
    Dawn(0xFF271F52, 0xFF9B6290, 0xFFFFBD91, 0xFF422F62),
    Day(0xFF052852, 0xFF146A9C, 0xFF95EBEA, 0xFF114474),
    Dusk(0xFF161B4A, 0xFF79486E, 0xFFFF9976, 0xFF342750),
    Night(0xFF050F27, 0xFF17386B, 0xFF71CDD8, 0xFF10244E);

    companion object {
        fun at(hour: Int) = when (hour) {
            in 5..7 -> Dawn
            in 8..16 -> Day
            in 17..19 -> Dusk
            else -> Night
        }
    }
}

internal class HorizonArt(private val w: Float, private val h: Float, private val sky: Sky, minute: Int = 0) {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    // Move the brightest part of the picture with the clock tick, without an idle frame loop.
    private val x = w * (.77f + .092f * sin(minute * .013f))
    private val y = h * (when (sky) {
        Sky.Day -> .31f
        Sky.Night -> .36f
        else -> .51f
    } + .052f * sin(minute * .021f))
    private val r = min(h * .132f, w * .061f)
    private val background = LinearGradient(0f, 0f, 0f, h * .83f,
        intArrayOf(sky.zenith.toInt(), sky.sky.toInt(), sky.light.toInt()),
        floatArrayOf(0f, .64f, 1f), Shader.TileMode.CLAMP)
    private val halo = RadialGradient(x, y, r * 3.4f,
        intArrayOf(0x9CFFFFEC.toInt(), sky.light.toInt() and 0x55FFFFFF, sky.light.toInt() and 0x00FFFFFF),
        floatArrayOf(0f, .39f, 1f), Shader.TileMode.CLAMP)
    private val disc = LinearGradient(x, y - r, x, y + r, 0xFFFFFBEA.toInt(), sky.light.toInt(), Shader.TileMode.CLAMP)
    private val ridges = List(4) { i ->
        val base = h * (.64f + .089f * i)
        val path = Path().apply {
            // Vary the peaks and let the ranges cross, leaving a valley below the light.
            moveTo(0f, base - h * .054f * i)
            val valley = w * (.46f + .057f * i)
            val low = base + h * .074f
            cubicTo(w * (.12f + .03f * i), base - h * (.22f - .035f * i),
                valley - w * .19f, low, valley, low)
            cubicTo(valley + w * .18f, low, w * .89f, base - h * (.22f - .035f * i),
                w, base - h * (.09f + .025f * i))
            lineTo(w, h); lineTo(0f, h); close()
        }
        val shade = LinearGradient(0f, base - h * .1f, 0f, h, sky.land.toInt(), 0xFF050F20.toInt(), Shader.TileMode.CLAMP)
        path to shade
    }
    private val stars = Random(47).let { random ->
        List(if (w / h > 3) 28 else 96) { floatArrayOf(random.nextFloat() * w, random.nextFloat() * h * .54f,
            .45f + random.nextFloat() * min(h * .0023f, 2f)) }
    }

    fun draw(canvas: Canvas) = with(canvas) {
        brush.shader = background
        drawRect(0f, 0f, w, h, brush)
        brush.shader = null
        if (sky != Sky.Day) {
            brush.color = 0xA6FFF4D7.toInt()
            for (star in stars) drawCircle(star[0], star[1], star[2], brush)
        }
        brush.alpha = 255
        brush.shader = halo
        drawCircle(x, y, r * 3.4f, brush)
        brush.shader = disc
        drawCircle(x, y, r, brush)
        for ((i, ridge) in ridges.withIndex()) {
            brush.shader = ridge.second
            brush.alpha = 117 + i * 45
            drawPath(ridge.first, brush)
        }
        brush.shader = null
        brush.alpha = 255
    }
}

internal fun Modifier.horizon(now: LocalDateTime) = drawWithCache {
    val art = HorizonArt(size.width, size.height, Sky.at(now.hour), now.hour * 60 + now.minute)
    onDrawBehind { art.draw(drawContext.canvas.nativeCanvas) }
}

internal fun Modifier.saverNight(night: NightHours, hour: Int): Modifier =
    if (!night.active(hour)) this else drawWithContent {
        drawContent()
        drawRect(Color.Black.copy(alpha = .42f))
    }

@Composable
internal fun SaverClock(now: LocalDateTime, options: SaverOptions, preview: Boolean = false) {
    val background = if (options.ground == ClockGround.Horizon) Modifier.horizon(now) else Modifier.background(Color.Black)
    Box(Modifier.fillMaxSize().then(background), contentAlignment = Alignment.CenterStart) {
        if (options.ground == ClockGround.Wallpaper) {
            Wallpapers.backdrop?.let {
                Image(it, null, Modifier.fillMaxSize(), alpha = .72f, contentScale = ContentScale.Crop)
            }
            MediaTone(Wallpapers.backdrop, options.light, options.blur, ContentScale.Crop,
                frost = Wallpapers.frosted, opacity = .72f)
        } else if (options.ground == ClockGround.Horizon) {
            val minute = now.hour * 60 + now.minute
            val haze = if (options.blur > 0) produceState<ImageBitmap?>(null, minute) {
                value = withContext(Dispatchers.Default) {
                    val tile = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
                    HorizonArt(320f, 180f, Sky.at(now.hour), minute).draw(Canvas(tile))
                    Images.frost(tile).asImageBitmap()
                }
            }.value else null
            MediaTone(null, options.light, options.blur, frost = haze)
        }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            HorizonReadout(now, options, minOf(maxWidth.value / 960f, maxHeight.value / 540f), preview)
        }
    }
}

@Composable
private fun HorizonReadout(now: LocalDateTime, options: SaverOptions, scale: Float, preview: Boolean) {
    val face = options.face
    val zoom = options.scale / 100f
    val drift = if (preview || !options.drift) androidx.compose.ui.unit.DpOffset.Zero else saverDrift(now)
    val instant = remember(now) { now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    Column(
        Modifier.padding(start = 88.dp * scale, end = 40.dp * scale, top = 24.dp * scale, bottom = 24.dp * scale).fitClock().graphicsLayer {
            translationX = drift.x.toPx()
            translationY = drift.y.toPx()
        },
    ) {
        val designer = face >= AerialSettings.CLOCK_STYLE_LIQUID
        val size = (if (designer) 155.sp else Type.Clock.fontSize) * (scale * zoom)
        val title = (Type.ClockDate.fontSize.value * scale * kotlin.math.sqrt(zoom)).coerceAtLeast(11f).sp
        val sky = app.orchard.tv.settings.SkyStyle.of(face)
        if (sky == null) BasicText(dateText(now), style = Type.ClockDate.copy(fontSize = title, color = Color.White.copy(.88f)))
        ClockDigits(timeText(now), face, Type.Clock.copy(color = Color.White, fontSize = size, fontWeight = FontWeight.W500),
            Modifier.padding(vertical = if (designer && sky == null) 16.dp * scale else 0.dp), sample = preview, saver = true)
        if (sky != null) {
            SkyReadout(AerialSettings.display.copy(style = face, weatherStyle = face, date = true),
                now, size, false, { !preview }, reading = if (preview) null else Weather.shown(instant))
            return@Column
        }
        if (!preview && AerialSettings.showWeather) Weather.shown(instant)?.let { reading ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                WeatherIcon(reading, now.minute, 32.dp, { true })
                BasicText(stringResource(R.string.weather_temperature, reading.celsius), style = Type.Title.copy(color = Color.White))
                BasicText(stringResource(conditionName(reading.kind)), style = Type.Body.copy(color = Color.White.copy(.9f)))
            }
        }
    }
}
