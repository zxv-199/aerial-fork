package app.orchard.tv.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockHours
import app.orchard.tv.settings.ClockDisplay
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.settings.WeatherMode
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.system.DiagLog
import app.orchard.tv.system.NetKind
import app.orchard.tv.system.NetworkStatus
import app.orchard.tv.ui.components.ImageBlend
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.diagLayer
import app.orchard.tv.ui.components.frozen
import app.orchard.tv.ui.components.rememberImageBlend
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.components.underAlpha
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Images
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.weather.Weather
import app.orchard.tv.weather.WeatherKind
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/** Tick on the minute and refresh immediately after waking or a system clock correction. */
@Composable
fun rememberNow(): State<LocalDateTime> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now = remember { mutableStateOf(LocalDateTime.now()) }
    DisposableEffect(context, lifecycle) {
        fun refresh() { now.value = LocalDateTime.now() }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        var registered = false
        fun stop() {
            if (registered) {
                context.unregisterReceiver(receiver)
                registered = false
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    registered = true
                    refresh()
                }
                Lifecycle.Event.ON_RESUME -> refresh()
                Lifecycle.Event.ON_STOP -> stop()
                else -> Unit
            }
        }
        // A minute-long coroutine delay survives standby with its old value on Hisense VIDAA.
        // Adding the observer also dispatches ON_START/ON_RESUME if already in the foreground.
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
        }
    }
    return now
}

/**
 * The time, 24- or 12-hour as chosen in Personalize ([ClockHours]). 12-hour time has no AM/PM, as on
 * tvOS and the iPhone's lock screen: the screensaver's clock takes over from Home's, and the two
 * must read the same.
 */
@Composable
fun timeText(now: LocalDateTime, hours: ClockHours = AerialSettings.clockHours): String {
    val twelve = twelveHour(LocalContext.current, hours)
    return now.format(DateTimeFormatter.ofPattern(if (twelve) "h:mm" else "H:mm"))
}

/** Whether to show 12-hour time: as chosen, or as the TV is set (24-hour where it says nothing). */
fun twelveHour(context: Context, hours: ClockHours): Boolean = when (hours) {
    ClockHours.H24 -> false
    ClockHours.H12 -> true
    ClockHours.System -> runCatching { android.provider.Settings.System.getString(context.contentResolver, android.provider.Settings.System.TIME_12_24) }.getOrNull() == "12"
}

@Composable
fun dateText(now: LocalDateTime): String {
    val locale = Locale.getDefault()
    // zh's best pattern runs the weekday into the date ("M月d日EEEE"); a space keeps them apart.
    val pattern = remember(locale) {
        DateFormat.getBestDateTimePattern(locale, "MMMMdEEEE")
            .replace(Regex("(?<=[^\\s,，'])EEEE"), " EEEE")
            .replace(Regex("EEEE(?=[^\\s,，'])"), "EEEE ")
    }
    // Android's SimpleDateFormat (ICU), not java.time: through desugaring, java.time gave the month
    // its stand-alone form, "23 октябрь" in Russian where a date needs "23 октября".
    val millis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return SimpleDateFormat(pattern, locale).format(Date(millis))
}

/**
 * The home background, in two states as on tvOS 26. Focus in the top row: the picture itself, with
 * a plate of Liquid Glass under the row ([plate], in px at scroll 0). Focus down in the grid: the
 * whole screen turns to the plate's glass, the picture frosted and milky, not darkened (issue
 * #727: a darkened picture read as another background), so the plate spreads into it.
 *
 * Everything follows [scroll] (the grid's scroll, [collapse] being where the grid has fully come
 * in), so the change is exactly as fast as the movement that causes it. Nothing is blurred live:
 * the plate shows the part of a frosted copy baked small ahead of time (Images.frost) that lies
 * under it, stretched over the screen through a shader; the grid draws that same small glass
 * stretched. At rest a frame is one full-screen draw (plus the plate in the top row); both
 * pictures are drawn only through the middle of the scroll, since each frame that draws both costs
 * a second full-screen fill (Xiaomi MiTV-MFTR0: 90th percentile 20 -> 30 ms when the crossfade
 * ran end to end). Not the sharp picture dimmed by a colour filter instead: stretching the
 * full-size picture each frame made scrolling slower (MFTR0: median 40 -> 65 ms).
 */
@Composable
internal fun HomeBackground(
    backdrop: ImageBitmap?,
    frosted: ImageBitmap?,
    plate: Rect?,
    referencePlate: Rect? = plate,
    expandedPlate: Rect? = plate,
    plateProgress: () -> Float = { 1f },
    scroll: () -> Float,
    collapse: Float,
    /** How far the aerial wallpaper's film shows through (LiveWallpaper): picture and plate give way to it. */
    cover: () -> Float = { 0f },
    /**
     * Shade what shows through as a picture is shaded: an input's picture, which cannot be shaded
     * ahead. A film is not shaded, moving or stopped, nor is its picture (Wallpapers): shaded, the
     * aerials looked grey, and the screensaver carrying the film on was shaded twice (the owner,
     * Xiaomi MiTV-MFTR0).
     */
    shadeMoving: Boolean = false,
    /**
     * How far the film is stopped (0 to 1) with its glass ready ([frosted]) but its frame not yet
     * the picture, which takes a moment more where the frame is decoded again (Xiaomi
     * MiTV-MFTR0). Meanwhile the plate stands over the paused film, so the top row is back on
     * its glass with the rest of Home, the same plate it keeps once the picture is in.
     */
    filmStopped: () -> Float = { 0f },
    /** How far Home has given way to the screensaver carrying its wallpaper on: the plate goes. */
    toSaver: () -> Float = { 0f },
    /**
     * The glass for a moving film (Wallpapers.filmFrost, or [frosted] until it has one): the plate
     * stays over the film on it. Null where the film has none (an input's picture): the plate is
     * the smoke and the lit edge alone.
     */
    filmGlass: ImageBitmap? = null,
    /** The wallpaper's picture unshaded, shown [saverReveal] of the way and [saverPush] into its draw-in. */
    saverImage: ImageBitmap? = null,
    saverReveal: () -> Float = { 0f },
    saverPush: () -> Float = { 0f },
    /** The chosen wallpaper: a new [frosted] of the same one waits for the top row (see Pictures). */
    wallpaper: String? = null,
    /**
     * The film is the aerial wallpaper's, whose glass for where it stopped is ready once
     * [filmStopped]: until then the grid shows [filmGlass], the glass it had while it moved.
     */
    glassAwaitsStop: Boolean = false,
    /** The grid's own glass, where it is not the picture's ([frosted]): the aerial film's (Wallpapers.clipGlass). */
    gridGlass: ImageBitmap? = null,
    panelFrost: ImageBlend<ImageBitmap>,
    panelDepth: () -> Float,
    plateClearance: PlateClearance,
    rimFocus: RimFocus,
    animateWallpaper: Boolean,
    ambientWallpaper: Boolean,
    retainWallpaper: Boolean,
    minute: Int,
    foreground: () -> Float,
) {
    val shade = remember { Images.homeShade.asImageBitmap() }
    Box(Modifier.fillMaxSize()) {
        // Over an input's picture, under the pictures: the shading a picture has.
        if (shadeMoving) Canvas(Modifier.fillMaxSize().diagLayer("shade")) {
            val stopped = maxOf(filmStopped(), cover())
            // Deep in the grid its glass covers everything.
            if (stopped < 0.01f || cover() < 0.01f || scroll() > collapse * 0.7f) return@Canvas
            drawImage(shade, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low, alpha = stopped)
        }
        Box(Modifier.fillMaxSize().diagLayer("picture")) {
            Pictures(backdrop, gridGlass ?: frosted, filmGlass.takeIf { glassAwaitsStop }, wallpaper, scroll, collapse, cover, filmStopped, toSaver)
        }
        // Re-use the backdrop mip already produced for the dock. No full-size blur buffer.
        val blur = AerialSettings.wallpaperBlur
        val light = AerialSettings.wallpaperLight
        if (blur > 0) PanelBackdrop(panelFrost, { blur / 100f * (1f - toSaver()) }, { 0f }, shadeFrost = false)
        if (light < 100) Canvas(Modifier.fillMaxSize()) {
            drawRect(Color.Black, alpha = (1f - light / 100f) * (1f - toSaver()))
        }
        val weather = if (retainWallpaper) {
            rememberAtmosphere(minute, when {
                shadeMoving || Wallpapers.moves() -> null
                blur > 35 -> frosted
                else -> backdrop ?: Wallpapers.windowBackdrop
            }, light, animateWallpaper, ambientWallpaper)
        } else null
        // Precipitation shares one glass plane with the dock, underneath the app row.
        val linked = plate != null && weather?.precipitation == true && AerialSettings.themeLink
        if (weather?.sky != null) DistantRain(weather)
        if (weather != null && !linked) WallpaperAtmosphere(weather)
        if (saverImage != null) {
            val tone = Wallpapers.saverOptions
            val soft = softLayer(saverImage, tone.blur > 0)
            Canvas(Modifier.fillMaxSize()) {
                val a = saverReveal()
                if (a > 0.01f) {
                    val push = saverPush()
                    drawDrawingIn(saverImage, push, a)
                    if (soft != null) drawDrawingIn(soft, push, a * tone.blur / 100f)
                    if (tone.light < 100) drawRect(Color.Black, alpha = a * (100 - tone.light) / 100f)
                }
            }
        }
        // Only the background softens. Text, focused icons and the dock stay sharp.
        PanelBackdrop(panelFrost, panelDepth, { 0f })
        if (plate != null) {
            Box(Modifier.fillMaxSize().diagLayer("plate").graphicsLayer { alpha = foreground() }) {
                val look = LocalAssignedLook.current
                val material = look.material
                // Use the cached frost for incident light even over video. A still frame
                // must never cover the moving scene as an opaque or frosted fill.
                val moving = (wallpaper == Wallpapers.selectedId && Wallpapers.moves()) || shadeMoving
                val sample = when {
                    moving -> gridGlass ?: filmGlass ?: frosted
                    material.frost > 0f -> frosted
                    else -> frosted ?: backdrop
                }
                ArtworkPlate(
                    look.outline, material,
                    plate, referencePlate ?: plate, expandedPlate ?: plate, plateClearance, sample, moving,
                    plateProgress, scroll, collapse, toSaver, rimFocus, weather.takeIf { linked },
                )
            }
        }
        if (weather != null && linked) WallpaperAtmosphere(weather, foreground)
    }
}

/**
 * The sharp picture and the grid's glass. A new wallpaper fades in over the old, which stays whole
 * beneath it: crossfaded, the screen dimmed half-way through.
 *
 * The glass the grid shows stays while it shows (issue #727): a new [frosted] of the same
 * [wallpaper] (the aerial film stopped somewhere new: the exact frame's glass a few seconds after
 * it stopped) waits until the glass is out of sight, on the top row, where the plate takes it over
 * with its own fade. A film that has just stopped shows [filmGlass], the glass it had moving, until
 * the glass of where it stopped is in, which is mostly that same frame's (LiveWallpaper): holding
 * the grid's glass back meanwhile showed the film sharp as the grid came in, then frosted.
 */
@Composable
private fun Pictures(
    backdrop: ImageBitmap?,
    frosted: ImageBitmap?,
    filmGlass: ImageBitmap?,
    wallpaper: String?,
    scroll: () -> Float,
    collapse: Float,
    cover: () -> Float,
    filmStopped: () -> Float,
    toSaver: () -> Float,
) {
    // The grid's glass goes as the film carries on into the screensaver, as the apps do: the
    // screensaver over it is see-through, and the film showed frosted under it.
    // "Wallpaper: sharp" (AerialSettings.sharpBackdrop) keeps the picture itself in the grid: no
    // milky glass at all, only the plated top row stays glass.
    val gridGlass by remember(scroll, collapse, toSaver) {
        derivedStateOf {
            if (AerialSettings.sharpBackdrop) 0f
            else (((scroll() / collapse).coerceIn(0f, 1f) - 0.3f) / 0.4f).coerceIn(0f, 1f) * (1f - toSaver())
        }
    }
    fun moving(): Boolean = filmGlass != null && cover() > 0.01f && filmStopped() < 0.99f
    var held by remember { mutableStateOf(frosted to wallpaper) }
    LaunchedEffect(frosted, wallpaper) {
        if (wallpaper == held.second) snapshotFlow { gridGlass < 0.01f || moving() }.first { it }
        held = frosted to wallpaper
    }
    // Draw the incoming image over a solid base, without an AnimatedContent layer per keypress.
    val pictures = rememberImageBlend(backdrop)
    val bmp = pictures.current
    val own = remember(bmp, frosted == null) { bmp?.takeIf { frosted == null }?.let(::plateTinted) }
    Canvas(Modifier.fillMaxSize()) {
        val film = cover()
        if (film > .99f) return@Canvas
        if (bmp == null) {
            val windowShowsIt = !Wallpapers.moves() && Wallpapers.windowBackdrop != null
            if (film < .01f && !windowShowsIt) drawRect(
                Brush.verticalGradient(listOf(Color(0xFF2C3036), Color(0xFF20242A), Color(0xFF171A1F))),
            )
            return@Canvas
        }
        val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
        val g = gridGlass
        if (g < .99f) {
            val t = pictures.progress
            val opacity = 1f - film
            val under = pictures.previous
            if (under != null && t < 1f) {
                drawImage(under, dstSize = full, filterQuality = FilterQuality.Low, alpha = underAlpha(opacity, t))
            }
            drawImage(bmp, dstSize = full, filterQuality = FilterQuality.Low, alpha = opacity * t)
        }
        if (own != null && g > .01f) drawImage(own, dstSize = full, filterQuality = FilterQuality.Low, alpha = g)
    }
    // The glass of the chosen wallpaper: a new wallpaper fades in, a new glass of the same one is
    // put in only where it does not show.
    val glass = remember(held.first) { held.first?.let(::plateTinted) }
    val glassBlend = rememberImageBlend(glass)
    val moved = remember(filmGlass) { filmGlass?.let(::plateTinted) }
    Canvas(Modifier.fillMaxSize()) {
        val g = gridGlass
        if (g < .01f) return@Canvas
        val currentFilm = moved?.takeIf { moving() }
        val src = currentFilm ?: glassBlend.current ?: return@Canvas
        val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
        val t = if (currentFilm == null) glassBlend.progress else 1f
        val under = glassBlend.previous
        if (under != null && t < 1f) {
            drawImage(under, dstSize = full, filterQuality = FilterQuality.Low, alpha = underAlpha(g, t))
        }
        drawImage(src, dstSize = full, filterQuality = FilterQuality.Low, alpha = g * t)
    }
}

/** Clearance between the app tiles and their plate. */
val PlatePadH = 26.dp
val PlatePadV = 20.dp

/** Panels' background (PanelBackdrop): the frosted picture under this much black. */
private const val GRID_SHADE = 0.55f

/** The plate's tint: the frosted picture a little darker, lifted with white, so it reads as milky glass. */
private val PlateTint = floatArrayOf(
    0.8f, 0f, 0f, 0f, 30f,
    0f, 0.8f, 0f, 0f, 30f,
    0f, 0f, 0.8f, 0f, 30f,
    0f, 0f, 0f, 1f, 0f,
)

/** The glass picture with the plate's tint applied ahead of time, so the plate is one plain draw. */
private fun plateTinted(src: ImageBitmap): ImageBitmap {
    val out = src.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, true)
    val paint = android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(PlateTint) }
    android.graphics.Canvas(out).drawBitmap(src.asAndroidBitmap(), 0f, 0f, paint)
    return out.frozen().asImageBitmap()
}

/**
 * What Home shows behind panels. Folders and Hidden Apps open on Home frosted, as on tvOS: the
 * grid's frosted background fading over it [frost] of the way, one full-screen draw of a small
 * picture (in "Follow App" mode, which has none, a dark veil). Control Center keeps Home sharp
 * under a dark [veil], its own panel the glass (1.41 frosted all of Home behind it too, which
 * owners took for everything gone blurry).
 */
@Composable
internal fun PanelBackdrop(
    blend: ImageBlend<ImageBitmap>, frost: () -> Float, veil: () -> Float,
    warm: Boolean = false, shadeFrost: Boolean = true,
) {
    // Fold the veil into the frost. The filter is keyed by an 8-bit alpha, matching
    // Android's black overlay. No extra bitmap per wallpaper or per cross-fade.
    val shades = remember { arrayOfNulls<ColorFilter>(256) }
    Canvas(Modifier.fillMaxSize()) {
        val shown = blend.current
        val f = frost().takeIf { it >= .01f } ?: 0f
        val v = (veil().takeIf { it >= .01f } ?: 0f) * .45f
        if (f == 0f && v == 0f) {
            // Compile the scaled bitmap lighting path before the first panel frame.
            if (warm && shown != null) drawImage(
                shown, dstSize = IntSize(2, 2), alpha = .01f,
                filterQuality = FilterQuality.Low, colorFilter = frostFilter(140),
            )
            return@Canvas
        }
        if (shown == null || f == 0f) {
            if (shadeFrost) drawRect(Color.Black, alpha = overlayAlpha(GRID_SHADE * f, v))
            return@Canvas
        }
        val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
        fun drawFrost(image: ImageBitmap, amount: Float, dim: Float) {
            val alpha = overlayAlpha(amount, dim)
            if (alpha <= 0f) return
            val filter = if (shadeFrost) {
                val shade = (255 * frostShade(amount, dim)).roundToInt().coerceIn(0, 255)
                shades[shade] ?: frostFilter(shade).also { shades[shade] = it }
            } else null
            drawImage(image, dstSize = full, filterQuality = FilterQuality.Low, alpha = alpha, colorFilter = filter)
        }
        val under = blend.previous
        val t = blend.progress
        if (under != null && t < 1f) {
            drawFrost(under, underAlpha(f, t), 0f)
            drawFrost(shown, f * t, v)
        } else drawFrost(shown, f, v)
    }
}

// Android can apply the paint alpha before its color filter. A SrcOver black
// filter would then increase opacity and hide Home. Multiply RGB only.
internal fun frostFilter(shade: Int): ColorFilter {
    val channel = 255 - shade
    return ColorFilter.lighting(Color(channel, channel, channel), Color.Black)
}

internal fun overlayAlpha(frost: Float, veil: Float) = frost * (1f - veil) + veil

/** Match a darkened wallpaper followed by a separate black veil, in one texture pass. */
internal fun frostShade(frost: Float, veil: Float): Float {
    val alpha = overlayAlpha(frost, veil)
    return if (alpha == 0f) 0f else overlayAlpha(GRID_SHADE * frost, veil) / alpha
}

/** The glass clock's card in pixels: fixed for a density, so the draw lambda allocates nothing. */
private class GlassCard(
    val corner: Float,
    val padX: Float,
    val padY: Float,
    val growW: Float,
    val growH: Float,
    val stroke: Stroke,
)

/**
 * The large clock, as on the lock screen: the date (in Chinese, with the lunar one) over the time
 * in heavy digits, and under it the weather, the city it is for (issue #59) and today's high and
 * low. Left or right, the three lines share one edge, the tiles' edge. Each line's box is its
 * capitals' height ([capBox]), so the gaps between them are the gaps a reader sees. A soft shadow
 * keeps them readable on bright photos. The clock screensaver shows the same.
 */
@Composable
internal fun ShelfClock(
    display: ClockDisplay = AerialSettings.display,
    now: LocalDateTime,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    darkInk: Boolean = false,
    weatherActive: () -> Boolean = { false },
    /** How far the time has moved to the screensaver's place ([toSaverClock]); the date and weather go. */
    toSaver: () -> Float = { 0f },
    /** The screensaver is up over Home, carrying this clock: it wanders as the screensaver's does. */
    saving: Boolean = false,
    /** The screensaver is carrying Home's wallpaper on: the date and weather go before the time moves. */
    away: Boolean = false,
    scene: ThemeScene? = null,
    /** False with the clock's position set to Off: the date and time go, the weather stays. */
    showTime: Boolean = true,
) {
    val drift = heldDrift(saving, now)
    val style = display.style
    val sky = SkyStyle.of(style)
    // Neon keeps the digits white-hot and puts the colour in the halo: a sign, not a filter.
    val dark = darkInk && !saving && !away && style != AerialSettings.CLOCK_STYLE_GLASS
    val ink = if (dark) Color(0xff0a172b) else Color.White.copy(alpha = .98f)
    val halo = remember(dark) {
        Shadow(if (dark) Color.White.copy(.58f) else Color.Black.copy(.55f), Offset(0f, 2f), blurRadius = 20f)
    }
    // Held per style: the clock recomposes every second, and a new Shadow or TextStyle each time is
    // churn the renderer pays for on the biggest text on screen.
    val fontSize = (if (sky != null && !display.large) 49.sp else Type.Clock.fontSize) * (display.scale / 100f)
    val smallScale = kotlin.math.sqrt(display.scale / 100f)
    val timeStyle = remember(style, ink, halo, fontSize) {
        Type.Clock.copy(fontSize = fontSize, color = ink, shadow = if (style == AerialSettings.CLOCK_STYLE_MINIMAL) null else halo)
    }
    val subInk = ink
    val subShadow = if (style == AerialSettings.CLOCK_STYLE_MINIMAL) null else halo
    val second = SpanStyle(fontWeight = FontWeight.W500)
    // Gone in the first 400 ms, while the time has barely set off (its 2 s ease-in-out). Fading
    // along its progress (1.52), they were still there as the time rose through the date, and over
    // a moving film, at 8-10 frames a second on Xiaomi MiTV-MFTR0, they read as cut away in steps.
    // Back on Home they return once the time is nearly in place (CLOCK_BACK_MS), as they went.
    val reduced = LocalReducedMotion.current
    val asideGone by animateFloatAsState(
        if (away) 1f else 0f,
        if (reduced) snap() else if (away) tween(400, easing = Motion.EaseOut) else tween(400, delayMillis = CLOCK_BACK_MS * 7 / 10, easing = Motion.EaseOut),
        label = "clock-aside",
    )
    val aside = Modifier.graphicsLayer {
        alpha = 1f - asideGone
        // No offscreen buffer: it would be the line's capBox, and while the line faded the Chinese,
        // the icon and the shadow above and below it were cut off, the whole line springing open
        // as the fade ended (the owner, Xiaomi MiTV-MFTR0).
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    val glass = style == AerialSettings.CLOCK_STYLE_GLASS && (showTime || display.showWeather)
    // The glass card's geometry in pixels, worked out once per density rather than on every frame
    // of the film playing under it. The drawing itself is unchanged.
    val density = LocalDensity.current
    val card = remember(density) {
        with(density) {
            GlassCard(26.dp.toPx(), 22.dp.toPx(), 16.dp.toPx(), 44.dp.toPx(), 32.dp.toPx(), Stroke(1.dp.toPx()))
        }
    }
    Column(
        modifier.graphicsLayer {
            alpha = if (saving || away) 1f else display.opacity / 100f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.then(
            if (glass) {
                Modifier.drawBehind {
                    val at = Offset(-card.padX, -card.padY)
                    val box = Size(size.width + card.growW, size.height + card.growH)
                    val corner = CornerRadius(card.corner)
                    drawRoundRect(Brush.verticalGradient(listOf(
                        if (darkInk) Color(0x9c203949) else Color(0x58273c49),
                        if (darkInk) Color(0xcf091725) else Color(0x8a041225),
                    )), at, box, corner)
                    drawRoundRect(Color.White.copy(alpha = 0.36f), at, box, corner, style = card.stroke)
                }
            } else {
                Modifier
            },
        ),
        horizontalAlignment = when {
            display.centered -> Alignment.CenterHorizontally
            alignEnd -> Alignment.End
            else -> Alignment.Start
        },
    ) {
        // On a TV set to Chinese, the Chinese calendar's date follows, as on the iPhone's lock screen.
        // The date line changes with the day, not with the second: held, so a tick of the clock
        // does not build it and its lunar text again.
        val day = now.toLocalDate()
        val lunar = remember(day) { if (Locale.getDefault().language == "zh") Lunar.text(day) else null }
        val dateLabel = dateText(now)
        val dateLine = remember(day, lunar, dateLabel) {
            buildAnnotatedString {
                append(dateLabel)
                if (lunar != null) withStyle(second) { append("  $lunar") }
            }
        }
        val dateStyle = remember(subInk, subShadow, smallScale) { Type.ClockDate.copy(fontSize = Type.ClockDate.fontSize * smallScale, color = subInk, shadow = subShadow) }
        if (showTime) {
            if (display.date && sky == null) BasicText(
                dateLine,
                style = dateStyle,
                modifier = aside.capBox(dateStyle.fontSize), maxLines = 1,
            )
            val context = LocalContext.current
            val softDigits = remember { DiagLog.softClock(context) }
            val timeLayout = remember { mutableStateOf<TextLayoutResult?>(null) }
            // The time reads the same within a minute: held with its modifier and its layout hook,
            // so a tick that only moves the seconds leaves the biggest text on screen alone
            // instead of measuring and drawing it again. The saver's progress is read inside the
            // lambda, so one held reference follows the animation.
            val saverProgress = remember { toSaver }
            val customDial = style >= AerialSettings.CLOCK_STYLE_LIQUID
            val timeModifier = remember(softDigits, drift, saverProgress, display.date, customDial, fontSize, sky) {
                Modifier.padding(top = if (display.date && sky == null) 16.dp else 0.dp)
                    .toSaverClock(saverProgress, fontSize, 0.dp, drift)
                    .then(if (customDial) Modifier else Modifier.capBox(fontSize))
                    .then(if (!customDial && softDigits) Modifier.softwareText({ timeLayout.value }, saverProgress) else Modifier)
            }
            val onTimeLayout = remember {
                { layout: TextLayoutResult -> timeLayout.value = layout }
            }
            ClockDigits(timeText(now, display.hours), style, timeStyle, timeModifier,
                sample = saving || away, active = weatherActive, onLayout = onTimeLayout, scene = scene)
        }
        val atMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (sky != null && showTime) {
            SkyReadout(display, now, fontSize, dark, weatherActive, aside, Weather.shown(atMs))
            return@Column
        }
        Weather.shown(atMs)?.takeIf { display.showWeather }?.let { w ->
            val place = Weather.place?.takeIf { it.length <= 12 }
            val range = if (w.high != null && w.low != null) stringResource(R.string.weather_high_low, w.high, w.low) else null
            val age = Weather.hoursOld(w, atMs)?.let { stringResource(R.string.weather_hours_ago, it) }
            val condition = stringResource(conditionName(w.kind))
            // The same three lines as before, built when the weather changes rather than on each
            // tick of the clock.
            val detail = remember(w, place, condition, range, age) {
                listOfNotNull(place, condition, range, age).joinToString(" · ")
            }
            val temperature = stringResource(R.string.weather_temperature, w.celsius)
            val weatherLine = remember(temperature, detail, display.weather) {
                buildAnnotatedString {
                    append(temperature)
                    if (display.weather == WeatherMode.Detail) withStyle(second) { append("  $detail") }
                }
            }
            val detailStyle = remember(subInk, subShadow, smallScale) { Type.ClockDetail.copy(fontSize = Type.ClockDetail.fontSize * smallScale, color = subInk, shadow = subShadow) }
            Row(aside.padding(top = 18.dp).capBox(detailStyle.fontSize), verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(w, now.minute, 28.dp * smallScale, weatherActive, Modifier.padding(end = 7.dp), display.weatherStyle)
                if (display.weather != WeatherMode.Icon) BasicText(weatherLine, style = detailStyle, maxLines = 1)
            }
        }
    }
}

/**
 * How far the clock has wandered with the screensaver ([saverDrift]), held once it ends: the time
 * goes back from where it was, the wander shrinking with the rest of the way ([toSaverClock]).
 * Dropped at once on waking, the time jumped up to 24 dp in the first frame of its way back.
 */
@Composable
private fun heldDrift(saving: Boolean, now: LocalDateTime): DpOffset {
    var held by remember { mutableStateOf(DpOffset.Zero) }
    if (saving) held = saverDrift(now)
    return held
}

/** Inter's cap top below the top of a line of natural height, as a share of the font size. */
private const val CAP_TOP = 0.242f

/** Inter's cap height (and its digits' height), as a share of the font size. */
private const val CAP_HEIGHT = 0.727f

/**
 * Carries Home's time to where the screensaver shows it, top right and at its size, as [progress]
 * goes from 0 to 1: when the screensaver carries on the aerial wallpaper's film, Home's clock
 * becomes the screensaver's rather than one fading out and another in. [fontSize] is the time's
 * size on Home and [capTop] where its digits' cap top lies in this element's box.
 */
private fun Modifier.toSaverClock(progress: () -> Float, fontSize: TextUnit, capTop: Dp, drift: DpOffset = DpOffset.Zero): Modifier = composed {
    // Where Home lays the time out, read before this element's own transform.
    var placed by remember { mutableStateOf<Pair<Rect, Float>?>(null) }
    onGloballyPositioned { placed = it.boundsInRoot() to it.findRootCoordinates().size.width.toFloat() }
        .graphicsLayer {
            val p = progress()
            val (box, rootW) = placed ?: return@graphicsLayer
            if (p <= 0f) return@graphicsLayer
            val s = SaverClockStyle.fontSize.toPx() / fontSize.toPx()
            val k = 1f + (s - 1f) * p
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = k
            scaleY = k
            val targetCapTop = SaverClockTop.toPx() + SaverClockStyle.fontSize.toPx() * CAP_TOP
            val targetLeft = if (AerialSettings.clockRight) rootW - SaverClockSide.toPx() - box.width * s else SaverClockSide.toPx()
            translationX = p * (targetLeft - box.left + drift.x.toPx())
            translationY = p * (targetCapTop - s * capTop.toPx() - box.top + drift.y.toPx())
            // The screensaver shows no time: Home's goes as the screensaver comes.
            if (!AerialSettings.screensaverClock) alpha = 1f - p
            // Its shadow lies outside the capBox: an offscreen buffer would cut it as it fades.
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
}

/**
 * Draws a line of text from a picture made on the CPU, while [moving] is 0: the GPU's own way with
 * glyphs this large left the big clock's slopes and curves jagged on ZTE W152D (Amlogic S905L4,
 * Mali-450, OpenGL ES 2), where drawing Home in software (soft_layer) made them smooth (issue
 * #1658). Only where [DiagLog.softClock] says so. While the time moves to the screensaver's place,
 * scaled down, the text is drawn as usual: a picture shrunk to a third would shimmer.
 */
private fun Modifier.softwareText(layout: () -> TextLayoutResult?, moving: () -> Float) = drawWithCache {
    val text = layout()
    val shadow = text?.layoutInput?.style?.shadow
    // Room for the shadow, which lies outside the text's box.
    val pad = shadow?.let { ceil(it.blurRadius + maxOf(abs(it.offset.x), abs(it.offset.y))).toInt() + 2 } ?: 0
    val w = text?.let { ceil(it.size.width.toFloat()).toInt() + 2 * pad } ?: 0
    val h = text?.let { ceil(it.size.height.toFloat()).toInt() + 2 * pad } ?: 0
    val picture = if (text != null && w > 0 && h > 0) {
        val bitmap = ImageBitmap(w, h)
        CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(bitmap), Size(w.toFloat(), h.toFloat())) {
            translate(pad.toFloat(), pad.toFloat()) { drawText(text) }
        }
        bitmap
    } else null
    onDrawWithContent {
        if (picture == null || moving() > 0f) drawContent()
        else drawImage(picture, Offset(-pad.toFloat(), -pad.toFloat()))
    }
}

/**
 * Lays a line of text out as just its capitals' height, from their top to the baseline, drawn where
 * it was: so a line's box is the ink a reader sees, and lines line up by their tops and baselines.
 * Descenders and accents hang outside the box.
 */
private fun Modifier.capBox(fontSize: TextUnit) = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val baseline = p[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: p.height
    val top = (baseline - fontSize.toPx() * CAP_HEIGHT).roundToInt().coerceAtLeast(0)
    layout(p.width, baseline - top) { p.place(0, -top) }
}

internal fun conditionName(kind: WeatherKind): Int = when (kind) {
    WeatherKind.Clear -> R.string.weather_clear
    WeatherKind.PartlyCloudy -> R.string.weather_partly_cloudy
    WeatherKind.Cloudy -> R.string.weather_cloudy
    WeatherKind.Fog -> R.string.weather_fog
    WeatherKind.Rain -> R.string.weather_rain
    WeatherKind.Snow -> R.string.weather_snow
    WeatherKind.Thunder -> R.string.weather_thunder
}

/**
 * The small clock: the time and the weather in one quiet line in the top left, level with the status
 * pill, so the wallpaper keeps the rest of the screen. A soft shadow keeps it readable on photos.
 * The date and the weather use a gentler scale than the digits.
 */
@Composable
internal fun CornerClock(
    display: ClockDisplay,
    now: LocalDateTime,
    darkInk: Boolean,
    weatherActive: () -> Boolean,
    modifier: Modifier = Modifier,
    toSaver: () -> Float = { 0f },
    saving: Boolean = false,
    /** False with the clock's position set to Off: the weather stays, the time goes. */
    showTime: Boolean = true,
    scene: ThemeScene? = null,
) {
    if (showTime && SkyStyle.of(display.style) != null) {
        ShelfClock(display, now, modifier, display.right, darkInk, weatherActive, toSaver, saving, away = saving, scene = scene)
        return
    }
    val digitSize = Type.Title.fontSize * (display.scale / 100f)
    val smallScale = kotlin.math.sqrt(display.scale / 100f)
    val drift = heldDrift(saving, now)
    val dark = darkInk && !saving && display.style != AerialSettings.CLOCK_STYLE_GLASS
    val dim = if (dark) Color(0xff0a172b) else Color.White.copy(alpha = .96f)
    val shadow = remember(dark) {
        Shadow((if (dark) Color.White else Color.Black).copy(.7f), Offset(0f, 1f), blurRadius = 6f)
    }
    Row(
        modifier.requiredHeight(38.dp * smallScale).graphicsLayer {
            alpha = if (saving) 1f else display.opacity / 100f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }.then(if (display.style == AerialSettings.CLOCK_STYLE_GLASS && !saving)
            Modifier.background(Color.Black.copy(.42f), RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(.38f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp)
            else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showTime) {
            ClockDigits(
                timeText(now, display.hours), display.style, base = Type.SmallClock.copy(fontSize = digitSize, color = dim, shadow = shadow),
                active = weatherActive, modifier = Modifier.toSaverClock(toSaver, digitSize, digitSize.value.dp * CAP_TOP, drift),
            )
            if (display.date) BasicText(dateText(now), style = Type.Callout.copy(fontSize = Type.Callout.fontSize * smallScale, color = dim.copy(.89f), shadow = shadow), maxLines = 1)
        }
        if (display.showWeather && !saving) {
            ClockWeather(display, now, weatherActive, smallScale, dim, shadow)
        }
    }
}

@Composable
private fun ClockWeather(
    display: ClockDisplay, now: LocalDateTime, weatherActive: () -> Boolean,
    smallScale: Float, dim: Color, shadow: Shadow,
) {
    Weather.shown(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())?.let { w ->
        WeatherIcon(w, now.minute, 22.dp * smallScale, weatherActive, style = display.weatherStyle)
        if (display.weather != WeatherMode.Icon) {
            val temperature = stringResource(R.string.weather_temperature, w.celsius)
            val label = if (display.weather == WeatherMode.Detail)
                listOfNotNull(Weather.place?.take(12), stringResource(conditionName(w.kind)), temperature).joinToString(" · ")
            else temperature
            BasicText(label, style = Type.Callout.copy(fontSize = Type.Callout.fontSize * smallScale, color = dim, shadow = shadow), maxLines = 1)
        }
    }
}

/** The hairline inside a capsule: 1 dp wide, a short vertical stroke, never a full divider. */
@Composable
fun GlassDivider(color: Color) {
    Box(Modifier.width(1.dp).height(16.dp).drawBehind { drawRect(color.copy(alpha = 0.35f)) })
}

/** "VPN" in a thin frame beside the network glyph while a VPN is up, as iOS's status bar has it (issue #809). */
@Composable
fun VpnBadge(color: Color, modifier: Modifier = Modifier, fontSize: TextUnit = 10.sp) {
    BasicText(
        stringResource(R.string.net_vpn),
        style = Type.Caption.copy(color = color, fontSize = fontSize, fontWeight = FontWeight.W700, letterSpacing = 0.04.em),
        modifier = modifier
            .smoothBorder(1.2.dp, color, 4.dp)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/**
 * Top right: network and, once the shelf clock has scrolled away, the time. Focusable: it is
 * where Up from the top row leads, and it opens Control Center.
 */
@Composable
internal fun StatusPill(
    display: ClockDisplay,
    editing: Boolean,
    now: LocalDateTime,
    frost: ImageBitmap?,
    network: NetworkStatus,
    showTime: () -> Boolean,
    weatherActive: () -> Boolean,
    enabled: Boolean,
    active: Boolean,
    previewing: Boolean,
    focusRequester: FocusRequester,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalAssignedLook.current.status
    val tint = Palette.Accent
    val minimal = style == SofaSettings.MINIMAL
    val offline = network.kind == NetKind.Offline
    val reduced = LocalReducedMotion.current
    Pressable(
        onClick = onClick, enabled = enabled, focusRequester = focusRequester,
        focusedScale = 1.035f, modifier = modifier, label = stringResource(R.string.cc_title),
    ) { state ->
        LaunchedEffect(state.focused) { onFocused(state.focused) }
        val visible = active && (state.focused || !display.autoHide || editing || previewing || offline)
        val focus = state.focused
        val bright = visible && minimal && brightCorner(frost, right = true)
        val light = style == SofaSettings.ICE || style == SofaSettings.AUTO && Palette.lightPanels
        val darkText = when {
            focus -> tint.luminance() > .32f
            minimal -> bright
            else -> light
        }
        val fg = if (darkText) Color(0xFF0A1B2E) else Color(0xFFF4FAFF)
        val glass = when {
            style == SofaSettings.AUTO -> Palette.Panel
            light -> Color(0xFFF0F7FD)
            else -> Color(0xFF061428)
        }
        val fill = if (focus) tint else glass.copy(alpha = (AerialSettings.panelAlpha + .1f).coerceAtMost(1f))
        val edge = if (style == SofaSettings.AUTO) tint else Color.White
        val clear = minimal && !focus
        val shape = remember { RoundedCornerShape(18.dp) }
        val shine = remember(fill, edge, focus) {
            Brush.linearGradient(listOf(lerp(fill, edge, if (focus) .04f else .2f), fill))
        }
        Row(
            modifier = Modifier
                .graphicsLayer { alpha = if (visible) 1f else 0f }
                .clip(shape)
                // A capsule has circular ends. Draw its stroke directly as its width animates,
                // so each intermediate width no longer allocates and uploads a new mask.
                .then(if (clear) Modifier else Modifier.background(shine).border(
                    1.dp, edge.copy(alpha = if (focus) .8f else .34f), shape,
                ))
                .height(32.dp)
                .then(if (reduced) Modifier else Modifier.animateContentSize(tween(165, easing = Motion.EaseOut)))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (visible) {
                val atMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                Weather.shown(atMs)?.takeIf { display.pillInfo && display.showWeather && !display.on && !display.large }?.let { w ->
                    WeatherIcon(w, now.minute, 21.dp, weatherActive, style = display.weatherStyle)
                    if (display.weather != WeatherMode.Icon) BasicText(
                        stringResource(R.string.weather_temperature, w.celsius), style = Type.Callout.copy(color = fg),
                    )
                    if (display.weather == WeatherMode.Detail)
                        BasicText(stringResource(conditionName(w.kind)), style = Type.Callout.copy(color = fg))
                }
                val glyph = when (network.kind) {
                    NetKind.Wifi -> Glyph.Wifi
                    NetKind.Ethernet -> Glyph.Ethernet
                    NetKind.Offline -> Glyph.Offline
                }
                GlyphIcon(glyph, if (offline && !focus) Palette.Red else fg, 16.dp, level = network.level)
                if (offline) BasicText(stringResource(R.string.net_offline), style = Type.Callout.copy(color = fg))
                if (network.vpn) VpnBadge(fg)
                if (!previewing) StatusDetails(fg, display)
                rememberBattery()?.let { BatteryBadge(it, fg) }
                if (display.pillInfo && showTime()) BasicText(timeText(now, display.hours), style = Type.Headline.copy(color = fg,
                    shadow = if (clear) Shadow(if (bright) Color.White else Color.Black, blurRadius = 5f) else null))
                GlassDivider(fg)
            }
            // Keep a stable focus target even when using focus-only mode.
            GlyphIcon(Glyph.Switches, fg, 16.dp)
            if (focus) BasicText(stringResource(R.string.cc_title), style = Type.Headline.copy(color = fg))
        }
    }
}

/** The battery, where the device runs on one (issue #1426: GOOVIS D4 headset). */
data class Battery(val percent: Int)

/**
 * The battery's level while Home shows, from the system's battery broadcast (sent on each change
 * of a percent or of the plug), or null: no battery, or plugged in. Only a device running on its
 * battery shows it. Boxes and TVs on mains power claim one all the same: a MECOOL KM9PRO box
 * (S905L3AB, Android 9, issue #1671) answers "present, USB, charging, 42%" for good, an e900v22c
 * box (#1681) and a no-name TV (#1673) showed a level too, and a tablet made into a box (#1673)
 * sits plugged in at 85%. A TV with none answers "level 100, plugged in" (Xiaomi MiTV-MFTR0) with present=false.
 * Android 4.4 boxes and TVs with no battery and no plug answer "present, level 0, status unknown"
 * (SHARP LCD-xxBEL7A-C #1708, CM201-2 box #1701, both on Lite): a real battery always reports
 * charging, discharging or full, and one at 0% has already turned the device off.
 */
@Composable
private fun rememberBattery(): Battery? {
    val context = LocalContext.current
    var battery by remember { mutableStateOf<Battery?>(null) }
    DisposableEffect(Unit) {
        fun read(i: android.content.Intent?) {
            if (i == null || !i.getBooleanExtra(android.os.BatteryManager.EXTRA_PRESENT, false)) { battery = null; return }
            val scale = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val percent = (i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) * 100 / scale)
            val plugged = i.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0
            val unknown = i.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, 0) ==
                android.os.BatteryManager.BATTERY_STATUS_UNKNOWN
            battery = if (percent <= 0 || plugged || unknown) null else Battery(percent)
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, i: android.content.Intent) = read(i)
        }
        read(runCatching { context.registerReceiver(receiver, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) }.getOrNull())
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return battery
}

/** A battery outline filled to its level, and the percent; red at 20% and under. */
@Composable
private fun BatteryBadge(battery: Battery, fg: Color) {
    val fill = if (battery.percent <= 20) Palette.Red else fg
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText("${battery.percent}%", style = Type.Callout.copy(color = fg))
        Canvas(Modifier.size(22.dp, 11.dp)) {
            val stroke = 1.2.dp.toPx()
            val body = Size(size.width - 2.5.dp.toPx(), size.height)
            drawRoundRect(fg.copy(alpha = 0.55f), size = body, cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(stroke))
            drawRoundRect(
                fg.copy(alpha = 0.55f), topLeft = Offset(body.width + 0.8.dp.toPx(), size.height * 0.32f),
                size = Size(1.7.dp.toPx(), size.height * 0.36f), cornerRadius = CornerRadius(1.dp.toPx()),
            )
            val inset = stroke + 1.dp.toPx()
            drawRoundRect(
                fill, topLeft = Offset(inset, inset),
                size = Size((body.width - 2 * inset) * battery.percent.coerceIn(0, 100) / 100f, body.height - 2 * inset),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
        }
    }
}

/** Measure the complete clock block before shrinking it to the space above the shelf or editor. */
internal fun Modifier.fitClock() = layout { child, bounds ->
    val content = child.measure(Constraints())
    val ratio = minOf(1f, bounds.maxWidth.toFloat() / content.width.coerceAtLeast(1),
        bounds.maxHeight.toFloat() / content.height.coerceAtLeast(1))
    layout(bounds.constrainWidth((content.width * ratio).toInt()), bounds.constrainHeight((content.height * ratio).toInt())) {
        if (ratio == 1f) content.place(0, 0) else content.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = ratio
            scaleY = ratio
        }
    }
}
