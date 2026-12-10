package app.orchard.tv.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import android.graphics.PorterDuff
import android.graphics.Matrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import app.orchard.tv.system.DiagLog
import kotlin.math.abs
import kotlin.math.ceil
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.components.glassPill
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.TextUnit
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
import app.orchard.tv.wallpaper.Images
import app.orchard.tv.system.NetKind
import app.orchard.tv.system.Memory
import app.orchard.tv.system.NetworkStatus
import app.orchard.tv.ui.components.Dissolve
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.frozen
import app.orchard.tv.ui.components.glassEdge
import app.orchard.tv.ui.components.rememberFrostSwap
import app.orchard.tv.ui.components.smoothMask
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.components.diagLayer
import app.orchard.tv.weather.Weather
import app.orchard.tv.weather.WeatherKind
import app.orchard.tv.weather.WeatherNow
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
fun timeText(now: LocalDateTime): String {
    val twelve = twelveHour(LocalContext.current, AerialSettings.clockHours)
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
fun HomeBackground(
    backdrop: ImageBitmap?,
    frosted: ImageBitmap?,
    plate: Rect?,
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
    /** How far Home is lifted on its shelf, apart from [scroll]: the plate goes up with the row, nothing fades. */
    lift: () -> Float = { 0f },
    /** The chosen wallpaper: a new [frosted] of the same one waits for the top row (see Pictures). */
    wallpaper: String? = null,
    /**
     * The film is the aerial wallpaper's, whose glass for where it stopped is ready once
     * [filmStopped]: until then the grid shows [filmGlass], the glass it had while it moved.
     */
    glassAwaitsStop: Boolean = false,
    /** The grid's own glass, where it is not the picture's ([frosted]): the aerial film's (Wallpapers.clipGlass). */
    gridGlass: ImageBitmap? = null,
    /** The plate is clear glass: the picture itself, a light tint and the lit edge (the owner, 2026-12-02). */
    crystal: Boolean = false,
    /**
     * The plate is a pane of this colour rather than glass (the owner, 2026-12-02: "Plate style"):
     * white, near-black, or one of the two half-way, the wallpaper still showing through. Null is
     * the frosted glass of the wallpaper.
     */
    plateTint: Int? = null,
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
        if (saverImage != null) Canvas(Modifier.fillMaxSize()) {
            val a = saverReveal()
            if (a > 0.01f) drawDrawingIn(saverImage, saverPush(), a)
        }
        Box(Modifier.fillMaxSize().diagLayer("plate")) {
            // Where the film's frames cannot be had (Wallpapers.filmGlassless), the plate is the one
            // over a still picture, of the picture's glass, over the film moving or stopped: the
            // picture is the frame decoded where the film was let go, and the film goes on from it
            // (LiveWallpaper.goOnFromPicture; owner, TCL MT5879, issue #1238).
            // Its glass follows the film where frames of it are decoded in the app while it moves
            // ([filmGlass], every 15 s), so it is not the colours of a shot long gone.
            val still = Wallpapers.filmGlassless && Wallpapers.moves() && (frosted ?: backdrop) != null
            // Crystal does not follow the film's frames: its glass is taken from the film every few
            // seconds, and a brighter one, lifted by the tint, read as the plate flashing white
            // (the owner, 2026-12-02). Crystal is the cool white film and the lit edge alone now,
            // so the wallpaper goes on through it untouched and nothing in the plate ever changes.
            val film = filmGlass.takeUnless { Wallpapers.filmGlassless || crystal || plateTint != null }
            Plate(
                if (still && !crystal && plateTint == null) filmGlass ?: frosted ?: backdrop
                else if (crystal || plateTint != null) null
                else frosted ?: backdrop,
                film, film != null, Wallpapers.filmGlassless, plate, scroll, collapse, cover, filmStopped, toSaver, lift, still,
                crystal,
                plateTint,
                expanded = expandedPlate,
                progress = plateProgress,
            )
        }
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
    Dissolve(
        targetState = backdrop,
        durationMs = 450,
        easing = Motion.EaseOut,
        modifier = Modifier.fillMaxSize(),
        label = "ambient",
        // The first picture is the one the window already shows: it goes up whole, not faded in
        // over the slate, which read as the screen going black for a moment (the owner, 2026-12-04).
        fadeFromNothing = false,
    ) { bmp ->
        // In "Follow App" mode there is no frosted copy: the app's light is small and soft
        // already, so it makes the glass itself, changing with it.
        val own = remember(bmp, frosted == null) { bmp?.takeIf { frosted == null }?.let(::plateTinted) }
        Canvas(Modifier.fillMaxSize()) {
            val film = cover()
            // The film alone through the window: nothing of Compose's full-screen — on the top row,
            // and in the grid too where the wallpaper keeps moving there ("Background: clear").
            if (film > 0.99f) return@Canvas
            // No picture to stand in for it: leave the window empty rather than fill it black. A
            // black fill covered the film itself whenever the stand-in was missing and the film not
            // yet counted in, and the owner's screen went black (2026-12-02). Empty, the film shows
            // through as soon as it has frames.
            // With no film under it either (Home still loading its tiles, the pictures not read
            // yet), a soft slate stands in: the screen reads as air, not as a set that failed to
            // come on (the owner, 2026-12-03: "why is it black again?").
            if (bmp == null) {
                // The window shows the wallpaper's own small copy under Home
                // (Wallpapers.windowBackdrop): left empty, that shows through, soft at first and
                // sharp once the picture is in — never slate, never black. A moving wallpaper keeps
                // it off (a film's surface needs the hole), so the slate stands in there.
                val windowShowsIt = !Wallpapers.moves() && Wallpapers.windowBackdrop != null
                if (film < 0.01f && !windowShowsIt) drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF2C3036), Color(0xFF20242A), Color(0xFF171A1F)),
                    ),
                )
                return@Canvas
            }
            val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
            // The sharp picture and the grid's glass cross only through the middle of the
            // scroll; each end is one full-screen draw.
            val g = gridGlass
            if (g < 0.99f && film < 0.99f) drawImage(bmp, dstSize = full, filterQuality = FilterQuality.Low, alpha = 1f - film)
            if (own != null && g > 0.01f) drawImage(own, dstSize = full, filterQuality = FilterQuality.Low, alpha = g)
        }
    }
    // The glass of the chosen wallpaper: a new wallpaper fades in, a new glass of the same one is
    // put in only where it does not show.
    AnimatedContent(
        targetState = held,
        contentKey = { it.second },
        transitionSpec = {
            (fadeIn(tween(450, easing = Motion.EaseOut)) togetherWith ExitTransition.KeepUntilTransitionsFinished).using(null)
        },
        modifier = Modifier.fillMaxSize(),
        label = "glass",
    ) { (frost, _) ->
        val glass = remember(frost) { frost?.let(::plateTinted) }
        val moved = remember(filmGlass) { filmGlass?.let(::plateTinted) }
        Canvas(Modifier.fillMaxSize()) {
            val g = gridGlass
            if (g < 0.01f) return@Canvas
            val src = (if (moving()) moved else null) ?: glass ?: return@Canvas
            drawImage(src, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low, alpha = g)
        }
    }
}

/**
 * The plate under the top row, one layer over whatever is behind it: the picture, or the film
 * once stopped. It gives way only to a moving film, so the swap from the paused film to its
 * picture leaves it as it is. A new glass fades in over the old one, which stays whole beneath
 * it: two plates fading against each other let what is behind show through halfway.
 *
 * Under it, while a film moves, the film's plate ([film]): a film under the window cannot be
 * blurred, so a small key frame of it, frosted, a few seconds old (LiveWallpaper), lies
 * [FILM_FROST] of the way over the film, and a smoke tint and the lit edge over both. The film
 * shows through moving, so the frame's lag reads as the glass's softness. With no [film] (an
 * input's picture) only the smoke and the edge. Drawn only as the plate
 * moves or a new frame fades in, every [GLASS_EVERY_MS]: the film plays with Compose all but still.
 */
@Composable
private fun Plate(glass: ImageBitmap?, film: ImageBitmap?, filmPlate: Boolean, deepSmoke: Boolean, bakeRect: Rect?, scroll: () -> Float, collapse: Float, cover: () -> Float, filmStopped: () -> Float, toSaver: () -> Float, lift: () -> Float, stillOverFilm: Boolean = false, crystal: Boolean = false, tint: Int? = null, expanded: Rect?, progress: () -> Float) {
    var shown by remember { mutableStateOf(glass) }
    var under by remember { mutableStateOf<ImageBitmap?>(null) }
    val swap = remember { Animatable(1f) }
    val rest by remember(scroll, collapse) {
        derivedStateOf { 1f - smooth(((scroll() / collapse).coerceIn(0f, 1f) / 0.55f).coerceIn(0f, 1f)) }
    }
    fun visibility(): Float {
        // [stillOverFilm]: the still plate over the film too, moving or not.
        return rest * (if (stillOverFilm) 1f else 1f - cover() * (1f - filmStopped())) * (1f - toSaver())
    }
    LaunchedEffect(glass) {
        if (glass === shown) return@LaunchedEffect
        // Not on screen (a moving film, or the grid): the new glass simply takes over. Faded in
        // over the old one, a plate appearing for a stopped film would flash the last film's colours.
        if (visibility() < 0.05f) {
            shown = glass
            under = null
            swap.snapTo(1f)
            return@LaunchedEffect
        }
        under = shown.takeIf { swap.value > 0.5f } ?: under
        shown = glass
        swap.snapTo(0f)
        swap.animateTo(1f, tween(450, easing = Motion.EaseOut))
        under = null
    }
    // Each glass and each new frame is baked off the main thread. Baked while drawing, the film's
    // frames held up a frame every few seconds (Xiaomi MiTV-MFTR0: frames of 50-70 ms), and the
    // glass of a film that had just stopped took the main thread for about 37 ms of a menu's
    // opening. A glass not baked yet is not drawn; until then the one before it stays.
    val density = LocalDensity.current
    var screen by remember { mutableStateOf(Size.Zero) }
    val plateBorder = AerialSettings.plateBorder
    val corner = if (plateBorder == AerialSettings.PLATE_BORDER_CRYSTAL_WINGS) 9.dp else PlateCorner
    // The glass is baked for one rect (the bar at rest) and stretched over the bar wherever it
    // goes. Baked for the bar itself, a bar that moved with every frame was a new plate-wide
    // bitmap on every frame of the scroll, and on the TV that read as a stutter; the same glass
    // stretched by a few percent under a fading pane is not a difference the eye can find.
    suspend fun baked(glass: ImageBitmap?): ImageBitmap? {
        // A film's plate is never the still glass (below): nothing to bake.
        val r = bakeRect ?: return null
        if (glass == null || screen == Size.Zero || filmPlate) return null
        val size = screen
        return withContext(Dispatchers.Default) {
            bakePlate(
                plateTinted(glass, crystal), size, r,
                with(density) { corner.toPx() },
                with(density) { (if (crystal) 1.9.dp else 1.2.dp).toPx() },
            )
        }
    }
    val top by produceState<ImageBitmap?>(null, shown, bakeRect, screen, crystal, corner) { value = baked(shown) }
    val bottom by produceState<ImageBitmap?>(null, under, bakeRect, screen, crystal, corner) { value = baked(under) }
    var filmTop by remember { mutableStateOf<ImageBitmap?>(null) }
    var filmBottom by remember { mutableStateOf<ImageBitmap?>(null) }
    var smoke by remember { mutableStateOf<ImageBitmap?>(null) }
    val filmSwap = remember { Animatable(1f) }
    LaunchedEffect(bakeRect, screen, deepSmoke, crystal, corner) {
        val r = bakeRect ?: return@LaunchedEffect
        if (screen == Size.Zero) return@LaunchedEffect
        // Crystal over a moving film: a white wash light enough to leave the film's colour, not the
        // smoke that darkens it and not the frosted frame that hides it.
        val fill = when {
            crystal -> CRYSTAL_SMOKE
            deepSmoke -> FILM_SMOKE_ALONE
            else -> FILM_SMOKE
        }
        smoke = withContext(Dispatchers.Default) { bakePlate(smokeGlass(fill), screen, r, with(density) { corner.toPx() }, with(density) { 1.2.dp.toPx() }) }
    }
    LaunchedEffect(film, bakeRect, screen, corner) {
        val r = bakeRect
        if (film == null || r == null || screen == Size.Zero) {
            filmTop = null
            filmBottom = null
            return@LaunchedEffect
        }
        val baked = withContext(Dispatchers.Default) { bakePlate(plateTinted(film), screen, r, with(density) { corner.toPx() }, 0f, edge = false) }
        // Not on screen: the new frame simply takes over.
        if (filmTop == null || cover() < 0.01f) {
            filmTop = baked
            filmBottom = null
            filmSwap.snapTo(1f)
            return@LaunchedEffect
        }
        filmBottom = filmTop.takeIf { filmSwap.value > 0.5f } ?: filmBottom
        filmTop = baked
        filmSwap.snapTo(0f)
        filmSwap.animateTo(1f, tween(FILM_SWAP_MS, easing = Motion.EaseOut))
        filmBottom = null
    }
    val frostPaint = remember { androidx.compose.ui.graphics.Paint() }
    // The pane's tint, its sheen and its outline sit still with the plate; baked into one picture
    // they are one image a frame instead of five shader passes over the plate. Six shaders on this
    // TV's GPU measured 18 ms of a 26 ms frame (tools/perf.py with skip_layers=plate); the plate
    // itself is one draw either way, so nothing about it changes but the cost.
    val plateStyle = AerialSettings.plateStyle
    val wings = if (plateBorder == AerialSettings.PLATE_BORDER_CRYSTAL_WINGS) rememberCrystalWingFrame() else null
    // Full keeps the two shaders a frame; Lite bakes them (AerialSettings.plateBaked). The picture
    // is the same one either way, so the switch changes only the cost.
    val baked = AerialSettings.plateBaked
    val chrome by produceState<Chrome?>(null, bakeRect, crystal, tint, plateStyle, plateBorder, baked) {
        val at = bakeRect
        value = if (!baked || at == null || at.width < 1f || at.height < 1f) null else withContext(Dispatchers.Default) {
            bakeChrome(at, crystal, tint, plateBorder, plateStyle, density, with(density) { corner.toPx() })
        }
    }

    Canvas(Modifier.fillMaxSize().onSizeChanged { screen = Size(it.width.toFloat(), it.height.toFloat()) }) {
        val shelf = bakeRect ?: return@Canvas
        val grid = expanded ?: shelf
        if (rest == 0f) return@Canvas
        val k = if (shelf == grid) 0f else progress()
        val plate = when {
            k <= 0f -> shelf
            k >= 1f -> grid
            else -> androidx.compose.ui.geometry.lerp(shelf, grid, k)
        }
        // A film's plate stays the film's, moving or stopped: switched to the still glass as the
        // film stopped (a menu, Control Center, the grid), it turned from see-through to frosted
        // all over, another colour (the owner, Xiaomi MiTV-MFTR0).
        // The film's plate, while the film shows and the plate over a picture does not hide it.
        // With no frame to frost (an input's picture, which cannot be copied) it is the smoke and
        // the lit edge alone, so the top row keeps a plate over anything.
        val base = rest * (1f - toSaver())
        // A "Plate style" pane (white, black or one of the half-way ones) is not a picture of the
        // wallpaper: it stands over a film as the film's own plate does, and keeps to [base] rather
        // than [visibility], which hides a picture's plate under the film (the owner, 2026-12-02:
        // white went see-through on a video).
        val alpha = when {
            tint != null -> base
            filmPlate -> 0f
            else -> visibility()
        }
        val frame = filmTop
        val edge = smoke
        if (tint == null && !stillOverFilm && edge != null && (filmPlate || crystal || cover() > 0.01f) && alpha < 0.99f && base > 0.01f) {
            val p = (scroll() / collapse).coerceIn(0f, 1f)
            val r = plate.translate(0f, -scroll() - lift()).inflate(PlateSwell.toPx() * smooth((p / 0.55f).coerceIn(0f, 1f)))
            val t = filmSwap.value
            val under = filmBottom
            // The old frame whole under the new, both in one layer laid over the film at FILM_FROST.
            if (frame != null && t < 1f && under != null) {
                frostPaint.alpha = FILM_FROST * base
                drawContext.canvas.saveLayer(r, frostPaint)
                drawBaked(under, r, 1f)
                drawBaked(frame, r, t)
                drawContext.canvas.restore()
            } else if (frame != null) {
                drawBaked(frame, r, (if (crystal) CRYSTAL_FILM_FROST else FILM_FROST) * base)
            }
            drawBaked(edge, r, base)
        }

        // The plate rides with its row and dissolves into the frosted background: it fades
        // over the first half of the scroll, swelling a little as if lifting off, and settles
        // back the same way when focus returns to the top row. Kept small on purpose: the
        // whole screen shrinking back into the plate read as too much.
        if (base < 0.01f || (alpha < 0.01f && wings == null)) return@Canvas
        val grow = PlateSwell.toPx() * (1f - rest)
        val r = plate.translate(0f, -scroll() - lift()).inflate(grow)
        // A moving film can supply the whole pane. Its physical frame still follows the shelf.
        if (alpha < 0.01f) {
            wings?.draw(this, r, base)
            return@Canvas
        }
        val sculpted = sculptedPlate(AerialSettings.plateBorder, r)
        // A pane of glass rather than a picture: a soft shadow under it on the wallpaper, so the
        // row sits above Home instead of lying in it. Sculpted plates cast their own silhouette.
        if (crystal || tint != null) {
            if (sculpted != null) {
                translate(top = 6.dp.toPx()) {
                    sculpted.forEach { layer ->
                        drawPath(layer.path, Color.Black.copy(alpha = 0.16f * alpha * layer.opacity))
                    }
                }
            } else {
                val radius = corner.toPx()
                val drop = CrystalDrop.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0f),
                        0.30f to Color.Black.copy(alpha = 0.28f * alpha),
                        1f to Color.Black.copy(alpha = 0f),
                        startY = r.bottom,
                        endY = r.bottom + drop,
                    ),
                    topLeft = Offset(r.left + radius * 0.7f, r.bottom),
                    size = Size(r.width - radius * 1.4f, drop),
                    cornerRadius = CornerRadius(radius * 0.5f),
                )
            }
        }
        val t = swap.value
        val below = bottom.takeIf { under != null }
        if (t < 1f) below?.let { drawBaked(it, r, alpha) }
        top?.let { drawBaked(it, r, if (below != null) alpha * t else alpha) }
        // Everything below this line is baked (chrome); until the bake lands, the same draws are
        // made by hand, so a plate that appears before its picture is never missing its tint.
        val chromeImage = chrome
        if (chromeImage != null) {
            chromeImage.draw(this, r, alpha)
        } else {
            // The pane's fill and its sheen, one picture wherever it has landed (plateChrome).
            plateChrome(r, alpha, crystal, tint, plateStyle, plateBorder, corner.toPx(), sculpted)
        }

        // A separate light outline: it rides and fades with the plate and costs only vector draws.
        if (wings != null) {
            wings.draw(this, r, base)
            return@Canvas
        }
        val border = AerialSettings.plateBorder
        if (border != AerialSettings.PLATE_BORDER_NONE && r.width > 12f && r.height > 12f) {
            val corner = PlateCorner.toPx()
            fun line(insetDp: Float, widthDp: Float, brush: Brush, strength: Float) {
                val inset = insetDp.dp.toPx()
                if (sculpted != null) {
                    sculpted.forEach { layer ->
                        drawPath(
                            layer.path, brush,
                            alpha = alpha * strength * layer.opacity,
                            style = Stroke(widthDp.dp.toPx()),
                        )
                    }
                } else {
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(r.left + inset, r.top + inset),
                        size = Size(r.width - inset * 2f, r.height - inset * 2f),
                        cornerRadius = CornerRadius((corner - inset).coerceAtLeast(1f)),
                        alpha = alpha * strength,
                        style = Stroke(widthDp.dp.toPx()),
                    )
                }
            }
            when (border) {
                AerialSettings.PLATE_BORDER_ICE -> {
                    line(0.8f, 1.4f, Brush.horizontalGradient(listOf(Color(0xFFE8FBFF), Color(0xFF9FDBFF), Color(0xFFFFFFFF))), 0.78f)
                    line(4.2f, 0.7f, Brush.horizontalGradient(listOf(Color.White, Color(0xFFBFEAFF), Color.White)), 0.30f)
                }
                AerialSettings.PLATE_BORDER_AURORA -> {
                    val aurora = Brush.linearGradient(
                        listOf(Color(0xFF63F3E5), Color(0xFF66AFFF), Color(0xFFC495FF), Color(0xFFFF9DCB)),
                        start = Offset(r.left, r.top), end = Offset(r.right, r.bottom),
                    )
                    line(0f, 5f, aurora, 0.10f)
                    line(1f, 1.8f, aurora, 0.88f)
                }
                AerialSettings.PLATE_BORDER_METAL -> {
                    val metal = Brush.linearGradient(
                        listOf(Color(0xFF7B8794), Color(0xFFF8FCFF), Color(0xFF87939E), Color(0xFFFFFFFF), Color(0xFF77838E)),
                        start = Offset(r.left, r.top), end = Offset(r.right, r.bottom),
                    )
                    line(0f, 4f, metal, 0.10f)
                    line(1f, 1.6f, metal, 0.78f)
                }
                AerialSettings.PLATE_BORDER_GOLD -> {
                    val gold = Brush.horizontalGradient(listOf(Color(0xFFB98336), Color(0xFFFFE3A1), Color(0xFFD7A858), Color(0xFFFFF0C5)))
                    line(0f, 5f, gold, 0.11f)
                    line(1f, 1.6f, gold, 0.86f)
                }
                AerialSettings.PLATE_BORDER_ORBIT -> {
                    line(1f, 0.9f, Brush.horizontalGradient(listOf(Color(0xFF8FE8FF), Color.White, Color(0xFFD4AEFF))), 0.42f)
                    val points = listOf(
                        Triple(r.center.x, r.top + 1.dp.toPx(), Color(0xFF8FE8FF)),
                        Triple(r.right - 1.dp.toPx(), r.center.y, Color(0xFFD4AEFF)),
                        Triple(r.center.x, r.bottom - 1.dp.toPx(), Color.White),
                    )
                    points.forEach { (x, y, colour) ->
                        drawCircle(colour, 7.dp.toPx(), Offset(x, y), alpha = 0.10f * alpha)
                        drawCircle(colour, 3.6.dp.toPx(), Offset(x, y), alpha = 0.24f * alpha)
                        drawCircle(colour, 1.8.dp.toPx(), Offset(x, y), alpha = 0.94f * alpha)
                    }
                }
            }
        }
    }
}

/** A plate baked at its resting place, drawn stretched to [at]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBaked(image: ImageBitmap, at: Rect, alpha: Float) = drawImage(
    image,
    dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
    dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
    alpha = alpha,
    filterQuality = FilterQuality.Low,
)

/**
 * The pane's fill and its sheen, the two full-plate shader passes the plate used to make inline.
 * Kept as one function so [bakeChrome] bakes exactly what the hand-drawn fallback draws.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.plateChrome(
    r: Rect,
    alpha: Float,
    crystal: Boolean,
    tint: Int?,
    plateStyle: Int,
    border: Int,
    radius: Float,
    sculpted: List<SculptedLayer>?,
) {
    val pane = tint?.let { Color(it) }
    val spectrum = if (tint != null) plateGradientOf(plateStyle) else null
    if (spectrum != null) {
        val material = Brush.linearGradient(
            spectrum,
            start = Offset(r.left, r.top), end = Offset(r.right, r.bottom),
        )
        if (sculpted != null) {
            sculpted.forEach { layer ->
                drawPath(layer.path, material, alpha = alpha * layer.opacity)
            }
        } else {
            drawRoundRect(
                brush = material,
                topLeft = Offset(r.left, r.top),
                size = Size(r.width, r.height),
                cornerRadius = CornerRadius(radius),
                alpha = alpha,
            )
        }
    } else if (pane != null) {
        if (sculpted != null) {
            sculpted.forEach { layer ->
                drawPath(
                    layer.path,
                    pane.copy(alpha = pane.alpha * alpha * layer.opacity),
                )
            }
        } else {
            drawRoundRect(
                color = pane.copy(alpha = pane.alpha * alpha),
                topLeft = Offset(r.left, r.top),
                size = Size(r.width, r.height),
                cornerRadius = CornerRadius(radius),
            )
        }
    }
    if (crystal || pane != null) {
        val lightness = spectrum?.let { colours -> colours.map { it.luminance() }.average().toFloat() }
            ?: pane?.luminance() ?: 1f
        val sheen = if (lightness < 0.4f) 0.09f else 0.18f
        val light = Brush.verticalGradient(
            0f to Color.White.copy(alpha = sheen * alpha),
            0.55f to Color.White.copy(alpha = sheen * 0.17f * alpha),
            1f to Color.White.copy(alpha = 0f),
            startY = r.top,
            endY = r.bottom,
        )
        if (sculpted != null) {
            sculpted.filter { it.sheen }.forEach { layer ->
                drawPath(layer.path, light, alpha = layer.opacity)
            }
            sculptedPlateAccents(border, r, sculpted, alpha)
        } else {
            drawRoundRect(
                brush = light,
                topLeft = Offset(r.left, r.top),
                size = Size(r.width, r.height),
                cornerRadius = CornerRadius(radius),
            )
        }
    }
}

/**
 * [plateChrome] baked at the plate's resting rect. The pane and its sheen do not move with the
 * plate, only ride and fade with it, so one picture a frame draws them and the GPU stops running
 * two full-plate shaders per frame (18 ms of a 26 ms frame on the TV, skip_layers=plate).
 *
 * A sculpted plate reaches past its rect — wings, petals, clouds and sparks — so the bake is grown
 * to the sculpture's own bounds (and a stroke's slack), not to a guessed margin: a fixed 0.22h cut
 * the 0.25h tails of some styles (the owner, 0.68: "两边都缺东西").
 */
private class Chrome(val image: ImageBitmap, val pad: Float) {
    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, at: Rect, alpha: Float) = with(scope) {
        val grown = at.inflate(pad)
        drawImage(
            image,
            dstOffset = IntOffset(grown.left.roundToInt(), grown.top.roundToInt()),
            dstSize = IntSize(grown.width.roundToInt(), grown.height.roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.Low,
        )
    }
}

private fun bakeChrome(plate: Rect, crystal: Boolean, tint: Int?, border: Int, plateStyle: Int, density: Density, radius: Float): Chrome? {
    val w = plate.width.roundToInt().coerceAtLeast(1)
    val h = plate.height.roundToInt().coerceAtLeast(1)
    val flat = Rect(0f, 0f, w.toFloat(), h.toFloat())
    val shapes = sculptedPlate(border, flat)
    // Nothing to bake: the glass plate's fill and sheen are drawn by the film's own glass.
    if (tint == null && !crystal && shapes == null) return null
    val slack = with(density) { 8.dp.toPx() }
    var pad = slack
    if (shapes != null) {
        var left = flat.left
        var top = flat.top
        var right = flat.right
        var bottom = flat.bottom
        shapes.forEach {
            val b = it.path.getBounds()
            left = minOf(left, b.left)
            top = minOf(top, b.top)
            right = maxOf(right, b.right)
            bottom = maxOf(bottom, b.bottom)
        }
        pad = maxOf(pad, flat.left - left, flat.top - top, right - flat.right, bottom - flat.bottom) + slack
    }
    val size = pad.roundToInt()
    val out = ImageBitmap(w + size * 2, h + size * 2)
    val inside = Rect(pad, pad, pad + w.toFloat(), pad + h.toFloat())
    val sculpted = if (shapes == null) null else sculptedPlate(border, inside)
    val full = Size((w + size * 2).toFloat(), (h + size * 2).toFloat())
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out), full) {
        plateChrome(inside, 1f, crystal, tint, plateStyle, border, radius, sculpted)
    }
    return Chrome(out, pad)
}

/** One independently shaped piece of a sculpted plate; opacity separates foreground from underlays. */
private data class SculptedLayer(val path: Path, val opacity: Float = 1f, val sheen: Boolean = true)

private fun roundedPlate(r: Rect, radius: Float) = Path().apply {
    addRoundRect(RoundRect(r.left, r.top, r.right, r.bottom, CornerRadius(radius)))
}

/**
 * Thirteen sculpted alternatives to the classic rounded plate: architectural frames, organic petals,
 * tides and firefly leaves. Every design has a complete cabin over the original app rectangle;
 * decoration extends outwards from that cabin.
 */
private fun sculptedPlate(style: Int, r: Rect): List<SculptedLayer>? {
    val w = r.width
    val h = r.height
    if (w <= 0f || h <= 0f) return null
    fun path(build: Path.() -> Unit) = Path().apply(build)
    return when (style) {
        AerialSettings.PLATE_BORDER_CANOPY -> {
            val dx = h * 0.045f
            val top = r.top - h * 0.12f
            val bottom = r.bottom + h * 0.075f
            val shell = path {
                moveTo(r.left - dx, r.center.y)
                cubicTo(r.left - dx, top + h * 0.025f, r.left + w * 0.08f, top, r.left + w * 0.24f, top)
                lineTo(r.right - w * 0.24f, top)
                cubicTo(r.right - w * 0.08f, top, r.right + dx, top + h * 0.025f, r.right + dx, r.center.y)
                lineTo(r.right + dx, bottom - h * 0.055f)
                cubicTo(r.right + dx, bottom, r.right - w * 0.06f, bottom, r.right - w * 0.12f, bottom)
                lineTo(r.left + w * 0.12f, bottom)
                cubicTo(r.left + w * 0.06f, bottom, r.left - dx, bottom, r.left - dx, bottom - h * 0.055f)
                close()
            }
            listOf(
                SculptedLayer(shell, opacity = 0.52f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.018f), h * 0.22f), opacity = 0.86f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.07f, r.bottom - h * 0.025f, r.right - w * 0.07f, r.bottom + h * 0.105f), h * 0.05f), opacity = 0.48f, sheen = false),
            )
        }
        AerialSettings.PLATE_BORDER_PHOTON -> {
            val wing = h * 0.19f
            val leftWing = path {
                moveTo(r.left + h * 0.055f, r.top + h * 0.08f)
                lineTo(r.left - wing * 0.45f, r.top - h * 0.065f)
                lineTo(r.left - wing, r.center.y)
                lineTo(r.left - wing * 0.35f, r.bottom + h * 0.075f)
                lineTo(r.left + h * 0.055f, r.bottom - h * 0.08f)
                close()
            }
            val rightWing = path {
                moveTo(r.right - h * 0.055f, r.top + h * 0.08f)
                lineTo(r.right + wing * 0.45f, r.top - h * 0.065f)
                lineTo(r.right + wing, r.center.y)
                lineTo(r.right + wing * 0.35f, r.bottom + h * 0.075f)
                lineTo(r.right - h * 0.055f, r.bottom - h * 0.08f)
                close()
            }
            listOf(
                SculptedLayer(leftWing, opacity = 0.56f),
                SculptedLayer(rightWing, opacity = 0.56f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.022f), h * 0.19f), opacity = 0.88f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.31f, r.top - h * 0.09f, r.right - w * 0.31f, r.top - h * 0.035f), h * 0.025f), opacity = 0.64f, sheen = false),
            )
        }
        AerialSettings.PLATE_BORDER_CROWN -> {
            val dx = h * 0.09f
            val top = r.top - h * 0.11f
            val crown = path {
                moveTo(r.left - dx, r.top + h * 0.08f)
                lineTo(r.left + w * 0.08f, top + h * 0.045f)
                lineTo(r.left + w * 0.20f, top - h * 0.025f)
                lineTo(r.left + w * 0.32f, top + h * 0.045f)
                lineTo(r.center.x, top - h * 0.055f)
                lineTo(r.right - w * 0.32f, top + h * 0.045f)
                lineTo(r.right - w * 0.20f, top - h * 0.025f)
                lineTo(r.right - w * 0.08f, top + h * 0.045f)
                lineTo(r.right + dx, r.top + h * 0.08f)
                lineTo(r.right + dx * 0.65f, r.bottom + h * 0.055f)
                lineTo(r.left - dx * 0.65f, r.bottom + h * 0.055f)
                close()
            }
            val jewelLeft = path {
                moveTo(r.left - h * 0.15f, r.center.y); lineTo(r.left - h * 0.055f, r.top + h * 0.12f)
                lineTo(r.left + h * 0.015f, r.center.y); lineTo(r.left - h * 0.055f, r.bottom - h * 0.12f); close()
            }
            val jewelRight = path {
                moveTo(r.right + h * 0.15f, r.center.y); lineTo(r.right + h * 0.055f, r.top + h * 0.12f)
                lineTo(r.right - h * 0.015f, r.center.y); lineTo(r.right + h * 0.055f, r.bottom - h * 0.12f); close()
            }
            listOf(
                SculptedLayer(crown, opacity = 0.48f),
                SculptedLayer(jewelLeft, opacity = 0.55f), SculptedLayer(jewelRight, opacity = 0.55f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.018f), h * 0.16f), opacity = 0.86f),
            )
        }
        AerialSettings.PLATE_BORDER_MIRAGE -> {
            val back = roundedPlate(Rect(r.left + w * 0.035f, r.top - h * 0.085f, r.right - w * 0.035f, r.bottom - h * 0.055f), h * 0.24f)
            val front = roundedPlate(Rect(r.left - w * 0.018f, r.top + h * 0.10f, r.right + w * 0.018f, r.bottom + h * 0.065f), h * 0.22f)
            val leftCloud = path { addOval(Rect(r.left - h * 0.15f, r.top + h * 0.20f, r.left + h * 0.075f, r.bottom - h * 0.14f)) }
            val rightCloud = path { addOval(Rect(r.right - h * 0.075f, r.top + h * 0.14f, r.right + h * 0.15f, r.bottom - h * 0.20f)) }
            val shadow = path { addOval(Rect(r.left + w * 0.19f, r.bottom + h * 0.055f, r.right - w * 0.19f, r.bottom + h * 0.15f)) }
            listOf(
                SculptedLayer(back, opacity = 0.38f, sheen = false),
                SculptedLayer(leftCloud, opacity = 0.35f), SculptedLayer(rightCloud, opacity = 0.35f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.018f), h * 0.23f), opacity = 0.84f),
                SculptedLayer(front, opacity = 0.43f), SculptedLayer(shadow, opacity = 0.16f, sheen = false),
            )
        }
        AerialSettings.PLATE_BORDER_RIPPLE -> {
            val leftEcho = path { addOval(Rect(r.left - h * 0.15f, r.top + h * 0.08f, r.left + h * 0.11f, r.bottom - h * 0.08f)) }
            val rightEcho = path { addOval(Rect(r.right - h * 0.11f, r.top + h * 0.08f, r.right + h * 0.15f, r.bottom - h * 0.08f)) }
            listOf(
                SculptedLayer(roundedPlate(r.inflate(h * 0.135f), h * 0.29f), opacity = 0.18f, sheen = false),
                SculptedLayer(roundedPlate(r.inflate(h * 0.085f), h * 0.26f), opacity = 0.25f, sheen = false),
                SculptedLayer(leftEcho, opacity = 0.22f, sheen = false), SculptedLayer(rightEcho, opacity = 0.22f, sheen = false),
                SculptedLayer(roundedPlate(r.inflate(h * 0.025f), h * 0.21f), opacity = 0.86f),
            )
        }
        AerialSettings.PLATE_BORDER_ORIGAMI -> {
            val cut = h * 0.16f
            val o = Rect(r.left - cut, r.top - h * 0.085f, r.right + cut, r.bottom + h * 0.085f)
            val shell = path {
                moveTo(o.left + cut, o.top); lineTo(o.right - cut * 1.4f, o.top)
                lineTo(o.right, o.top + cut * 0.72f); lineTo(o.right - cut * 0.28f, o.center.y)
                lineTo(o.right, o.bottom - cut * 0.72f); lineTo(o.right - cut, o.bottom)
                lineTo(o.left + cut * 1.4f, o.bottom); lineTo(o.left, o.bottom - cut * 0.72f)
                lineTo(o.left + cut * 0.28f, o.center.y); lineTo(o.left, o.top + cut * 0.72f); close()
            }
            val leftFold = path {
                moveTo(o.left + cut, o.top); lineTo(o.left + cut * 1.8f, o.top + cut * 0.40f)
                lineTo(o.left + cut * 0.35f, o.bottom); lineTo(o.left, o.bottom - cut * 0.72f); close()
            }
            val rightFold = path {
                moveTo(o.right - cut * 1.4f, o.top); lineTo(o.right, o.top + cut * 0.72f)
                lineTo(o.right - cut * 0.28f, o.center.y); lineTo(o.right - cut * 1.25f, o.bottom); close()
            }
            listOf(
                SculptedLayer(shell, opacity = 0.50f), SculptedLayer(leftFold, opacity = 0.32f),
                SculptedLayer(rightFold, opacity = 0.32f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.015f), h * 0.13f), opacity = 0.86f),
            )
        }
        AerialSettings.PLATE_BORDER_HALO -> {
            val orbit = path { addOval(Rect(r.left - h * 0.16f, r.top - h * 0.14f, r.right + h * 0.16f, r.bottom + h * 0.14f)) }
            val upperOrbit = path { addOval(Rect(r.left + w * 0.07f, r.top - h * 0.105f, r.right - w * 0.07f, r.bottom + h * 0.025f)) }
            val leftNode = path { addOval(Rect(r.left - h * 0.13f, r.center.y - h * 0.10f, r.left + h * 0.07f, r.center.y + h * 0.10f)) }
            val rightNode = path { addOval(Rect(r.right - h * 0.07f, r.center.y - h * 0.10f, r.right + h * 0.13f, r.center.y + h * 0.10f)) }
            listOf(
                SculptedLayer(orbit, opacity = 0.18f, sheen = false),
                SculptedLayer(upperOrbit, opacity = 0.20f, sheen = false),
                SculptedLayer(leftNode, opacity = 0.45f), SculptedLayer(rightNode, opacity = 0.45f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.022f), h * 0.23f), opacity = 0.87f),
            )
        }
        AerialSettings.PLATE_BORDER_LOTUS -> {
            val leftPetal = path {
                moveTo(r.left + h * 0.055f, r.center.y)
                cubicTo(r.left - h * 0.18f, r.top + h * 0.04f, r.left - h * 0.19f, r.top - h * 0.07f, r.left - h * 0.025f, r.top - h * 0.055f)
                cubicTo(r.left + h * 0.11f, r.top + h * 0.08f, r.left + h * 0.11f, r.bottom - h * 0.08f, r.left - h * 0.025f, r.bottom + h * 0.055f)
                cubicTo(r.left - h * 0.19f, r.bottom + h * 0.07f, r.left - h * 0.18f, r.bottom - h * 0.04f, r.left + h * 0.055f, r.center.y)
                close()
            }
            val rightPetal = path {
                moveTo(r.right - h * 0.055f, r.center.y)
                cubicTo(r.right + h * 0.18f, r.top + h * 0.04f, r.right + h * 0.19f, r.top - h * 0.07f, r.right + h * 0.025f, r.top - h * 0.055f)
                cubicTo(r.right - h * 0.11f, r.top + h * 0.08f, r.right - h * 0.11f, r.bottom - h * 0.08f, r.right + h * 0.025f, r.bottom + h * 0.055f)
                cubicTo(r.right + h * 0.19f, r.bottom + h * 0.07f, r.right + h * 0.18f, r.bottom - h * 0.04f, r.right - h * 0.055f, r.center.y)
                close()
            }
            val crownPetal = path {
                moveTo(r.center.x - w * 0.10f, r.top + h * 0.025f)
                cubicTo(r.center.x - w * 0.07f, r.top - h * 0.13f, r.center.x + w * 0.07f, r.top - h * 0.13f, r.center.x + w * 0.10f, r.top + h * 0.025f)
                close()
            }
            listOf(
                SculptedLayer(leftPetal, opacity = 0.44f), SculptedLayer(rightPetal, opacity = 0.44f),
                SculptedLayer(crownPetal, opacity = 0.36f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.022f), h * 0.26f), opacity = 0.86f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.12f, r.bottom - h * 0.035f, r.right - w * 0.12f, r.bottom + h * 0.065f), h * 0.045f), opacity = 0.32f, sheen = false),
            )
        }
        AerialSettings.PLATE_BORDER_PRISM -> {
            val dx = h * 0.13f
            val dy = h * 0.09f
            val o = Rect(r.left - dx, r.top - dy, r.right + dx, r.bottom + dy)
            val shell = path {
                moveTo(o.left + dx, o.top); lineTo(o.left + w * 0.28f, o.top - dy * 0.35f)
                lineTo(o.left + w * 0.34f, o.top); lineTo(o.right - w * 0.34f, o.top)
                lineTo(o.right - w * 0.28f, o.top - dy * 0.35f); lineTo(o.right - dx, o.top)
                lineTo(o.right, o.center.y); lineTo(o.right - dx, o.bottom)
                lineTo(o.right - w * 0.30f, o.bottom + dy * 0.30f); lineTo(o.right - w * 0.36f, o.bottom)
                lineTo(o.left + w * 0.36f, o.bottom); lineTo(o.left + w * 0.30f, o.bottom + dy * 0.30f)
                lineTo(o.left + dx, o.bottom); lineTo(o.left, o.center.y); close()
            }
            val leftShard = path {
                moveTo(o.left, o.center.y); lineTo(o.left + dx * 1.3f, o.top + dy)
                lineTo(o.left + dx * 1.8f, o.center.y); lineTo(o.left + dx * 1.3f, o.bottom - dy); close()
            }
            val rightShard = path {
                moveTo(o.right, o.center.y); lineTo(o.right - dx * 1.3f, o.top + dy)
                lineTo(o.right - dx * 1.8f, o.center.y); lineTo(o.right - dx * 1.3f, o.bottom - dy); close()
            }
            listOf(
                SculptedLayer(shell, opacity = 0.44f), SculptedLayer(leftShard, opacity = 0.36f),
                SculptedLayer(rightShard, opacity = 0.36f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.016f), h * 0.12f), opacity = 0.87f),
            )
        }
        AerialSettings.PLATE_BORDER_AURA -> {
            val topRibbon = path {
                moveTo(r.left - h * 0.055f, r.top + h * 0.055f)
                cubicTo(r.left + w * 0.14f, r.top - h * 0.15f, r.left + w * 0.30f, r.top - h * 0.035f, r.center.x, r.top - h * 0.095f)
                cubicTo(r.right - w * 0.30f, r.top - h * 0.15f, r.right - w * 0.14f, r.top - h * 0.025f, r.right + h * 0.055f, r.top - h * 0.075f)
                lineTo(r.right + h * 0.025f, r.top + h * 0.09f)
                cubicTo(r.right - w * 0.22f, r.top + h * 0.035f, r.left + w * 0.22f, r.top + h * 0.10f, r.left - h * 0.025f, r.top + h * 0.13f)
                close()
            }
            val bottomRibbon = path {
                moveTo(r.left - h * 0.04f, r.bottom - h * 0.045f)
                cubicTo(r.left + w * 0.20f, r.bottom + h * 0.10f, r.left + w * 0.35f, r.bottom - h * 0.01f, r.center.x, r.bottom + h * 0.085f)
                cubicTo(r.right - w * 0.30f, r.bottom + h * 0.13f, r.right - w * 0.12f, r.bottom - h * 0.025f, r.right + h * 0.04f, r.bottom + h * 0.065f)
                lineTo(r.right + h * 0.02f, r.bottom + h * 0.14f)
                cubicTo(r.right - w * 0.25f, r.bottom + h * 0.07f, r.left + w * 0.25f, r.bottom + h * 0.18f, r.left - h * 0.02f, r.bottom + h * 0.07f)
                close()
            }
            listOf(
                SculptedLayer(topRibbon, opacity = 0.48f), SculptedLayer(bottomRibbon, opacity = 0.42f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.018f), h * 0.22f), opacity = 0.86f),
            )
        }
        AerialSettings.PLATE_BORDER_NEXUS -> {
            val shoulder = h * 0.14f
            val leftArmor = path {
                moveTo(r.left + h * 0.05f, r.top - h * 0.035f); lineTo(r.left - shoulder, r.top + h * 0.10f)
                lineTo(r.left - shoulder * 0.75f, r.bottom - h * 0.04f); lineTo(r.left - shoulder * 0.20f, r.bottom + h * 0.10f)
                lineTo(r.left + h * 0.07f, r.bottom - h * 0.08f); close()
            }
            val rightArmor = path {
                moveTo(r.right - h * 0.05f, r.top - h * 0.035f); lineTo(r.right + shoulder, r.top + h * 0.10f)
                lineTo(r.right + shoulder * 0.75f, r.bottom - h * 0.04f); lineTo(r.right + shoulder * 0.20f, r.bottom + h * 0.10f)
                lineTo(r.right - h * 0.07f, r.bottom - h * 0.08f); close()
            }
            listOf(
                SculptedLayer(leftArmor, opacity = 0.55f), SculptedLayer(rightArmor, opacity = 0.55f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.02f), h * 0.15f), opacity = 0.88f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.04f, r.bottom - h * 0.025f, r.right - w * 0.04f, r.bottom + h * 0.12f), h * 0.045f), opacity = 0.54f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.36f, r.top - h * 0.105f, r.right - w * 0.36f, r.top - h * 0.035f), h * 0.025f), opacity = 0.64f, sheen = false),
            )
        }
        AerialSettings.PLATE_BORDER_TIDE -> {
            val upper = path {
                moveTo(r.left - h * 0.055f, r.top + h * 0.22f)
                cubicTo(r.left + w * 0.07f, r.top - h * 0.14f, r.left + w * 0.25f, r.top - h * 0.04f, r.left + w * 0.36f, r.top - h * 0.10f)
                cubicTo(r.center.x - w * 0.06f, r.top - h * 0.19f, r.center.x + w * 0.12f, r.top - h * 0.03f, r.right - w * 0.16f, r.top - h * 0.09f)
                cubicTo(r.right + h * 0.09f, r.top - h * 0.13f, r.right + h * 0.09f, r.top + h * 0.17f, r.right + h * 0.045f, r.top + h * 0.25f)
                cubicTo(r.right - w * 0.25f, r.top + h * 0.03f, r.left + w * 0.25f, r.top + h * 0.14f, r.left - h * 0.055f, r.top + h * 0.22f)
                close()
            }
            val lower = path {
                moveTo(r.left - h * 0.04f, r.bottom - h * 0.18f)
                cubicTo(r.left + w * 0.18f, r.bottom + h * 0.13f, r.left + w * 0.35f, r.bottom + h * 0.01f, r.center.x, r.bottom + h * 0.12f)
                cubicTo(r.right - w * 0.28f, r.bottom + h * 0.23f, r.right - w * 0.12f, r.bottom + h * 0.02f, r.right + h * 0.055f, r.bottom + h * 0.13f)
                lineTo(r.right + h * 0.035f, r.bottom + h * 0.22f)
                cubicTo(r.right - w * 0.30f, r.bottom + h * 0.09f, r.left + w * 0.25f, r.bottom + h * 0.25f, r.left - h * 0.04f, r.bottom + h * 0.10f)
                close()
            }
            listOf(
                SculptedLayer(upper, opacity = 0.55f), SculptedLayer(lower, opacity = 0.50f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.02f), h * 0.24f), opacity = 0.92f),
            )
        }
        AerialSettings.PLATE_BORDER_FIREFLY -> {
            val cx = r.center.x
            val leftLeaves = path {
                moveTo(cx - w * 0.04f, r.bottom + h * 0.04f)
                cubicTo(r.left + w * 0.20f, r.bottom + h * 0.17f, r.left - h * 0.09f, r.bottom - h * 0.02f, r.left - h * 0.055f, r.center.y)
                cubicTo(r.left - h * 0.12f, r.top + h * 0.23f, r.left + w * 0.08f, r.top - h * 0.11f, r.left + w * 0.22f, r.top - h * 0.055f)
                cubicTo(r.left + w * 0.31f, r.top + h * 0.12f, r.left + w * 0.17f, r.center.y, cx - w * 0.04f, r.bottom + h * 0.04f)
                close()
            }
            val rightLeaves = path {
                moveTo(cx + w * 0.04f, r.bottom + h * 0.04f)
                cubicTo(r.right - w * 0.20f, r.bottom + h * 0.17f, r.right + h * 0.09f, r.bottom - h * 0.02f, r.right + h * 0.055f, r.center.y)
                cubicTo(r.right + h * 0.12f, r.top + h * 0.23f, r.right - w * 0.08f, r.top - h * 0.11f, r.right - w * 0.22f, r.top - h * 0.055f)
                cubicTo(r.right - w * 0.31f, r.top + h * 0.12f, r.right - w * 0.17f, r.center.y, cx + w * 0.04f, r.bottom + h * 0.04f)
                close()
            }
            listOf(
                SculptedLayer(leftLeaves, opacity = 0.52f), SculptedLayer(rightLeaves, opacity = 0.52f),
                SculptedLayer(roundedPlate(r.inflate(h * 0.02f), h * 0.25f), opacity = 0.92f),
                SculptedLayer(roundedPlate(Rect(cx - w * 0.10f, r.top - h * 0.08f, cx + w * 0.10f, r.top + h * 0.005f), h * 0.04f), opacity = 0.54f),
                SculptedLayer(roundedPlate(Rect(r.left + w * 0.34f, r.bottom + h * 0.035f, r.right - w * 0.34f, r.bottom + h * 0.13f), h * 0.04f), opacity = 0.42f),
            )
        }
        else -> null
    }
}

/** Small construction details make the new silhouettes read as designed objects rather than polygons. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.sculptedPlateAccents(
    style: Int, r: Rect, layers: List<SculptedLayer>, alpha: Float,
) {
    val w = r.width
    val h = r.height
    val line = 1.1.dp.toPx()
    when (style) {
        AerialSettings.PLATE_BORDER_CANOPY -> {
            drawPath(layers[0].path, Brush.verticalGradient(listOf(Color.White, Color(0xFF9DE7FF))), alpha = 0.48f * alpha, style = Stroke(line))
            drawLine(Color.White.copy(alpha = 0.52f * alpha), Offset(r.left + w * 0.17f, r.bottom + h * 0.065f), Offset(r.right - w * 0.17f, r.bottom + h * 0.065f), line * 1.2f)
        }
        AerialSettings.PLATE_BORDER_PHOTON -> {
            val cyan = Color(0xFF8FEAFF)
            drawLine(cyan.copy(alpha = 0.62f * alpha), Offset(r.left - h * 0.13f, r.center.y), Offset(r.left + h * 0.035f, r.top + h * 0.10f), line * 1.3f)
            drawLine(cyan.copy(alpha = 0.62f * alpha), Offset(r.right + h * 0.13f, r.center.y), Offset(r.right - h * 0.035f, r.top + h * 0.10f), line * 1.3f)
            drawLine(Color.White.copy(alpha = 0.74f * alpha), Offset(r.left + w * 0.36f, r.top - h * 0.062f), Offset(r.right - w * 0.36f, r.top - h * 0.062f), line)
        }
        AerialSettings.PLATE_BORDER_CROWN -> {
            drawPath(layers[0].path, Brush.horizontalGradient(listOf(Color(0xFFFFE8B0), Color.White, Color(0xFFD9B7FF))), alpha = 0.50f * alpha, style = Stroke(line))
            for (x in listOf(r.left + w * 0.20f, r.center.x, r.right - w * 0.20f)) {
                drawCircle(Color.White.copy(alpha = 0.14f * alpha), 4.5.dp.toPx(), Offset(x, r.top - h * 0.07f))
                drawCircle(Color.White.copy(alpha = 0.88f * alpha), 1.25.dp.toPx(), Offset(x, r.top - h * 0.07f))
            }
        }
        AerialSettings.PLATE_BORDER_MIRAGE -> {
            drawPath(layers[0].path, Color.White.copy(alpha = 0.28f * alpha), style = Stroke(line))
            drawPath(layers[4].path, Color(0xFFD4F4FF).copy(alpha = 0.28f * alpha), style = Stroke(line))
            for (fraction in listOf(0.38f, 0.50f, 0.62f)) {
                drawCircle(Color.White.copy(alpha = 0.64f * alpha), 1.2.dp.toPx(), Offset(r.left + w * fraction, r.bottom + h * 0.115f))
            }
        }
        AerialSettings.PLATE_BORDER_RIPPLE -> {
            drawPath(layers[0].path, Color(0xFF9EDCFF).copy(alpha = 0.26f * alpha), style = Stroke(line))
            drawPath(layers[1].path, Color.White.copy(alpha = 0.30f * alpha), style = Stroke(line))
            drawPath(layers[4].path, Brush.horizontalGradient(listOf(Color(0xFF8FE8FF), Color.White, Color(0xFFD4AEFF))), alpha = 0.54f * alpha, style = Stroke(line))
        }
        AerialSettings.PLATE_BORDER_ORIGAMI -> {
            drawPath(layers[0].path, Brush.horizontalGradient(listOf(Color(0xFFFFD79A), Color.White, Color(0xFF9EDFFF))), alpha = 0.46f * alpha, style = Stroke(line))
            drawLine(Color.White.copy(alpha = 0.26f * alpha), Offset(r.left - h * 0.05f, r.top + h * 0.04f), Offset(r.left + h * 0.07f, r.bottom - h * 0.02f), line)
            drawLine(Color.White.copy(alpha = 0.26f * alpha), Offset(r.right + h * 0.05f, r.top + h * 0.04f), Offset(r.right - h * 0.07f, r.bottom - h * 0.02f), line)
        }
        AerialSettings.PLATE_BORDER_HALO -> {
            val spectral = Brush.horizontalGradient(listOf(Color(0xFF77E7FF), Color.White, Color(0xFFC39AFF), Color(0xFFFFB6DC)))
            drawPath(layers[0].path, spectral, alpha = 0.42f * alpha, style = Stroke(line * 1.2f))
            drawPath(layers[1].path, Color.White.copy(alpha = 0.22f * alpha), style = Stroke(line))
            for (x in listOf(r.left - h * 0.03f, r.right + h * 0.03f)) {
                drawCircle(Color(0xFFA5ECFF).copy(alpha = 0.12f * alpha), 7.dp.toPx(), Offset(x, r.center.y))
                drawCircle(Color.White.copy(alpha = 0.88f * alpha), 1.5.dp.toPx(), Offset(x, r.center.y))
            }
        }
        AerialSettings.PLATE_BORDER_LOTUS -> {
            val petalLight = Brush.verticalGradient(listOf(Color.White, Color(0xFFFFC6EA), Color(0xFF9EEAFF)))
            drawPath(layers[0].path, petalLight, alpha = 0.45f * alpha, style = Stroke(line))
            drawPath(layers[1].path, petalLight, alpha = 0.45f * alpha, style = Stroke(line))
            drawPath(layers[2].path, Color.White.copy(alpha = 0.38f * alpha), style = Stroke(line))
        }
        AerialSettings.PLATE_BORDER_PRISM -> {
            val prism = Brush.linearGradient(
                listOf(Color(0xFF8FE8FF), Color.White, Color(0xFFFFD2F2), Color(0xFFC0A8FF)),
                start = Offset(r.left, r.top), end = Offset(r.right, r.bottom),
            )
            drawPath(layers[0].path, prism, alpha = 0.54f * alpha, style = Stroke(line))
            for (fraction in listOf(0.28f, 0.50f, 0.72f)) {
                val x = r.left + w * fraction
                drawLine(Color.White.copy(alpha = 0.36f * alpha), Offset(x - h * 0.035f, r.top - h * 0.075f), Offset(x + h * 0.035f, r.top + h * 0.015f), line)
            }
        }
        AerialSettings.PLATE_BORDER_AURA -> {
            val aurora = Brush.horizontalGradient(listOf(Color(0xFF63F3E5), Color(0xFF66AFFF), Color(0xFFC495FF), Color(0xFFFF9DCB)))
            drawPath(layers[0].path, aurora, alpha = 0.62f * alpha, style = Stroke(line * 1.4f))
            drawPath(layers[1].path, aurora, alpha = 0.48f * alpha, style = Stroke(line * 1.2f))
        }
        AerialSettings.PLATE_BORDER_NEXUS -> {
            val cyan = Color(0xFF78E9FF)
            drawLine(cyan.copy(alpha = 0.60f * alpha), Offset(r.left - h * 0.09f, r.top + h * 0.13f), Offset(r.left - h * 0.055f, r.bottom - h * 0.06f), line * 1.4f)
            drawLine(cyan.copy(alpha = 0.60f * alpha), Offset(r.right + h * 0.09f, r.top + h * 0.13f), Offset(r.right + h * 0.055f, r.bottom - h * 0.06f), line * 1.4f)
            drawLine(Color.White.copy(alpha = 0.72f * alpha), Offset(r.left + w * 0.40f, r.top - h * 0.070f), Offset(r.right - w * 0.40f, r.top - h * 0.070f), line)
            for (x in listOf(r.left + w * 0.08f, r.right - w * 0.08f)) {
                drawCircle(cyan.copy(alpha = 0.12f * alpha), 6.dp.toPx(), Offset(x, r.bottom + h * 0.055f))
                drawCircle(Color.White.copy(alpha = 0.82f * alpha), 1.3.dp.toPx(), Offset(x, r.bottom + h * 0.055f))
            }
        }
        AerialSettings.PLATE_BORDER_TIDE -> {
            val tideLight = Brush.horizontalGradient(listOf(Color(0xFF6DE6FF), Color(0xFF79B8FF), Color.White, Color(0xFFE2A4FF)))
            drawPath(layers[0].path, tideLight, alpha = 0.62f * alpha, style = Stroke(line * 1.35f))
            drawPath(layers[1].path, tideLight, alpha = 0.54f * alpha, style = Stroke(line * 1.2f))
            for (fraction in listOf(0.18f, 0.50f, 0.82f)) {
                drawCircle(Color.White.copy(alpha = 0.64f * alpha), 1.25.dp.toPx(), Offset(r.left + w * fraction, r.bottom + h * 0.115f))
            }
        }
        AerialSettings.PLATE_BORDER_FIREFLY -> {
            val leafLight = Brush.horizontalGradient(listOf(Color(0xFF8FFFCB), Color(0xFFB9F5FF), Color.White, Color(0xFFD0B0FF)))
            drawPath(layers[0].path, leafLight, alpha = 0.52f * alpha, style = Stroke(line * 1.2f))
            drawPath(layers[1].path, leafLight, alpha = 0.52f * alpha, style = Stroke(line * 1.2f))
            val lights = listOf(
                Offset(r.left - h * 0.025f, r.top + h * 0.13f), Offset(r.left + w * 0.14f, r.top - h * 0.07f),
                Offset(r.right + h * 0.025f, r.top + h * 0.13f), Offset(r.right - w * 0.14f, r.top - h * 0.07f),
                Offset(r.left + w * 0.10f, r.bottom + h * 0.10f), Offset(r.right - w * 0.10f, r.bottom + h * 0.10f),
            )
            lights.forEachIndexed { index, point ->
                val glow = if (index % 2 == 0) Color(0xFFB9FFE1) else Color(0xFFD7C2FF)
                drawCircle(glow.copy(alpha = 0.14f * alpha), 5.dp.toPx(), point)
                drawCircle(Color.White.copy(alpha = 0.88f * alpha), 1.35.dp.toPx(), point)
            }
        }
    }
}

private fun smooth(x: Float) = x * x * (3f - 2f * x)

/**
 * The "Plate style" choice as the pane's colour, alpha included; null is the plate of glass, which
 * takes the wallpaper's own colours. The two opaque ones (white, black) cover the wallpaper; the
 * two half-way ones (frost, smoke) let it through, softened (the owner, 2026-12-02).
 */
internal fun plateTintOf(style: Int): Int? = when (style) {
    AerialSettings.PLATE_STYLE_FROST -> android.graphics.Color.argb(115, 244, 247, 251)
    AerialSettings.PLATE_STYLE_SMOKE -> android.graphics.Color.argb(128, 12, 14, 18)
    // A transparent tint is the non-null marker that tells Plate to use its pane path over films;
    // the actual coloured material is the gradient below, not a flat colour.
    AerialSettings.PLATE_STYLE_AURORA, AerialSettings.PLATE_STYLE_CANDY,
    AerialSettings.PLATE_STYLE_SUNSET, AerialSettings.PLATE_STYLE_GLACIER,
    AerialSettings.PLATE_STYLE_GALAXY, AerialSettings.PLATE_STYLE_RAINBOW,
    AerialSettings.PLATE_STYLE_EMERALD, AerialSettings.PLATE_STYLE_ROSE,
    AerialSettings.PLATE_STYLE_OBSIDIAN, AerialSettings.PLATE_STYLE_OCEAN,
    AerialSettings.PLATE_STYLE_PEACH, AerialSettings.PLATE_STYLE_NEON,
    AerialSettings.PLATE_STYLE_VIOLET, AerialSettings.PLATE_STYLE_ROSE_NEON,
    AerialSettings.PLATE_STYLE_BUTTERFLY, AerialSettings.PLATE_STYLE_WISTERIA,
    AerialSettings.PLATE_STYLE_MIDNIGHT, AerialSettings.PLATE_STYLE_AURORA_FIRE -> 0
    else -> null
}

/** Real translucent diagonal colour washes for the prismatic plate materials added in 0.58. */
internal fun plateGradientOf(style: Int): List<Color>? = when (style) {
    AerialSettings.PLATE_STYLE_AURORA -> listOf(Color(0x8842E8CB), Color(0x884EB7FF), Color(0x888B7CFF), Color(0x88D16EFF))
    AerialSettings.PLATE_STYLE_CANDY -> listOf(Color(0x80FF8FBE), Color(0x80FFCF8A), Color(0x80FFF4A6), Color(0x8070E8D2))
    AerialSettings.PLATE_STYLE_SUNSET -> listOf(Color(0x99FF6F91), Color(0x99FF8A5C), Color(0x99B66DFF))
    AerialSettings.PLATE_STYLE_GLACIER -> listOf(Color(0x806DEBFF), Color(0x807B9DFF), Color(0x80B3F4FF))
    AerialSettings.PLATE_STYLE_GALAXY -> listOf(Color(0x99614FE8), Color(0x99A855F7), Color(0x99EC64C0))
    AerialSettings.PLATE_STYLE_RAINBOW -> listOf(
        Color(0x70FF5D70), Color(0x70FF9E58), Color(0x70FFF178), Color(0x704CFFA8),
        Color(0x7042CFFF), Color(0x708B5CFF), Color(0x70FF4FD8),
    )
    AerialSettings.PLATE_STYLE_EMERALD -> listOf(Color(0x9038E0A2), Color(0x9026B8B2), Color(0x90E4C86B))
    AerialSettings.PLATE_STYLE_ROSE -> listOf(Color(0x85FF9FCB), Color(0x85D8A1FF), Color(0x859CB8FF))
    AerialSettings.PLATE_STYLE_OBSIDIAN -> listOf(Color(0xB0141620), Color(0xB05D4428), Color(0xB0D9A653))
    AerialSettings.PLATE_STYLE_OCEAN -> listOf(Color(0x99204FA8), Color(0x99158FCB), Color(0x9956E0E4))
    AerialSettings.PLATE_STYLE_PEACH -> listOf(Color(0x88FFAC8E), Color(0x88FF8FB5), Color(0x88C4A1FF))
    AerialSettings.PLATE_STYLE_NEON -> listOf(Color(0xA03520C8), Color(0xA07735EF), Color(0xA0FF3BC8))
    AerialSettings.PLATE_STYLE_VIOLET -> listOf(Color(0xB07832C7), Color(0xB0914DFF), Color(0xA05CCFF2), Color(0xB03B218C))
    AerialSettings.PLATE_STYLE_ROSE_NEON -> listOf(Color(0xB0D71C86), Color(0xB0FF4EB8), Color(0xA0FF92D7), Color(0xB07E2BBF))
    AerialSettings.PLATE_STYLE_BUTTERFLY -> listOf(Color(0xA834D9EB), Color(0xA86482FF), Color(0xA8B96BFF), Color(0xA8FF75C9))
    AerialSettings.PLATE_STYLE_WISTERIA -> listOf(Color(0xB4E7E8FF), Color(0xB4C9B7FF), Color(0xA09B8BE8), Color(0xA4C8E5FF))
    AerialSettings.PLATE_STYLE_MIDNIGHT -> listOf(Color(0xC40A1642), Color(0xBC163D91), Color(0xB04B35B8), Color(0xBC281657))
    AerialSettings.PLATE_STYLE_AURORA_FIRE -> listOf(Color(0xB4FF7D71), Color(0xB4FFAA8E), Color(0xA8F16CC7), Color(0xA86A67E8))
    else -> null
}

/** The film plate's tint over the film and its frosted frame, as one pixel the plate stretches. */
private fun smokeGlass(color: Int): ImageBitmap =
    android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888)
        .apply { eraseColor(color) }.asImageBitmap()

/** How much of the film plate is its frosted key frame; the rest is the film itself, moving. */
private const val FILM_FROST = 0.55f

/**
 * The film plate's smoke: a little black, so the tiles keep their contrast over a bright film.
 * Deeper since the film is not shaded (18% before): the shade had darkened the film under it too.
 */
private val FILM_SMOKE = android.graphics.Color.argb(72, 0, 0, 0)

/**
 * With no frosted frame under it (Wallpapers.filmGlassless): a milky white veil, not smoke. Black
 * (40%) made the plate a dark slab over the film, nothing like glass (the owner, TCL MT5879,
 * 2026-11-01). White lifts it as glass lit from within, as Tigris and CleanTV do with no blur; the
 * lit edge does the rest. The plate with a frosted frame (FILM_SMOKE) the owner keeps as it is.
 */
private val FILM_SMOKE_ALONE = android.graphics.Color.argb(38, 255, 255, 255)

/** A new key frame fades in over the last: slow, as the glass is soft, and seldom (GLASS_EVERY_MS). */
private const val FILM_SWAP_MS = 700

/** The Liquid Glass plate under the top row: how far it reaches past the tiles, and its corners. */
val PlatePadH = 26.dp
val PlatePadV = 20.dp
private val PlateCorner = 32.dp

/** Panels' background (PanelBackdrop): the frosted picture under this much black. */
private const val GRID_SHADE = 0.55f

/** How much the plate swells as it dissolves into the grid's background. */
private val PlateSwell = 14.dp

/** How far crystal's own shadow reaches below the plate: the row reads as floating over Home. */
private val CrystalDrop = 16.dp

/** The plate's tint: the frosted picture a little darker, lifted with white, so it reads as milky glass. */
private val PlateTint = floatArrayOf(
    0.8f, 0f, 0f, 0f, 30f,
    0f, 0.8f, 0f, 0f, 30f,
    0f, 0f, 0.8f, 0f, 30f,
    0f, 0f, 0f, 1f, 0f,
)

/**
 * Crystal, over the picture itself: nothing dimmed, a cool white lift of a few points so the glass
 * is felt rather than seen, and the lit edge thicker. The wallpaper under it stays the wallpaper.
 */
private val CrystalTint = floatArrayOf(
    1f, 0f, 0f, 0f, 10f,
    0f, 1f, 0f, 0f, 12f,
    0f, 0f, 1f, 0f, 16f,
    0f, 0f, 0f, 1f, 0f,
)

/** How much of the film's frame is its glass in crystal: a hint, so the film's colour comes through. */
private const val CRYSTAL_FILM_FROST = 0.18f

/** Crystal over a moving film: a white wash at a fifth, the edge doing the work. */
private val CRYSTAL_SMOKE = android.graphics.Color.argb(22, 242, 249, 255)

/** The glass picture with the plate's tint applied ahead of time, so the plate is one plain draw. */
private fun plateTinted(src: ImageBitmap, crystal: Boolean = false): ImageBitmap {
    val out = src.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, true)
    val matrix = if (crystal) CrystalTint else PlateTint
    val paint = android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(matrix) }
    android.graphics.Canvas(out).drawBitmap(src.asAndroidBitmap(), 0f, 0f, paint)
    return out.frozen().asImageBitmap()
}

/**
 * The part of [glass] (stretched over [screen]) under [plate], cut to the plate's outline, with its
 * lit edge: glass, continuous outline and lit edge baked into one picture at the plate's resting
 * place and size, stretched as it swells and riding up with its row as it fades. The GPU draws one
 * image. Composing them in shaders while drawing (1.27) came out solid white on older GPUs (Xiaomi
 * MiTV-ASTP0, Android 9, Mali-G31, issue #183; a HuiQu projector, #181) and drawn apart they cost
 * 3 ms more a frame than the plain rounded plate.
 */
private fun bakePlate(glass: ImageBitmap, screen: Size, plate: Rect, radius: Float, rim: Float, edge: Boolean = true): ImageBitmap {
    val w = plate.width.roundToInt().coerceAtLeast(1)
    val h = plate.height.roundToInt().coerceAtLeast(1)
    val out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawBitmap(
        glass.asAndroidBitmap(),
        Matrix().apply { setScale(screen.width / glass.width, screen.height / glass.height); postTranslate(-plate.left, -plate.top) },
        android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG),
    )
    canvas.drawBitmap(smoothMask(w, h, radius), 0f, 0f, android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    if (edge) canvas.drawBitmap(glassEdge(w, h, radius, rim).asAndroidBitmap(), 0f, 0f, null)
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
fun PanelBackdrop(frosted: ImageBitmap?, frost: () -> Float, veil: () -> Float) {
    val (shown, under, swap) = rememberFrostSwap(frosted)
    val dark = remember(shown) { shown?.let { darkened(it, GRID_SHADE) } }
    val darkUnder = remember(under) { under?.let { darkened(it, GRID_SHADE) } }
    Canvas(Modifier.fillMaxSize()) {
        val f = frost()
        if (f >= 0.01f) {
            val full = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val t = swap()
            if (dark == null) drawRect(Color.Black, alpha = 0.55f * f)
            else if (darkUnder != null && t < 1f) {
                drawImage(darkUnder, dstSize = full, filterQuality = FilterQuality.Low, alpha = f)
                drawImage(dark, dstSize = full, filterQuality = FilterQuality.Low, alpha = f * t)
            } else drawImage(dark, dstSize = full, filterQuality = FilterQuality.Low, alpha = f)
        }
        val v = veil()
        if (v >= 0.01f) drawRect(Color.Black, alpha = 0.45f * v)
    }
}

/** A small picture darkened ahead of time, so the grid's background costs no tint per frame. */
private fun darkened(src: ImageBitmap, alpha: Float): ImageBitmap {
    val out = src.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, true)
    android.graphics.Canvas(out).drawColor(android.graphics.Color.argb((alpha * 255).roundToInt(), 0, 0, 0))
    return out.asImageBitmap()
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
fun ShelfClock(
    now: LocalDateTime,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    /** How far the time has moved to the screensaver's place ([toSaverClock]); the date and weather go. */
    toSaver: () -> Float = { 0f },
    /** The screensaver is up over Home, carrying this clock: it wanders as the screensaver's does. */
    saving: Boolean = false,
    /** The screensaver is carrying Home's wallpaper on: the date and weather go before the time moves. */
    away: Boolean = false,
    /** False with the clock's position set to Off: the date and time go, the weather stays. */
    showTime: Boolean = true,
) {
    val drift = heldDrift(saving, now)
    // White whatever the panel skin: the wallpaper under it is the owner's, and on a dark picture
    // the skin's ink read as black type on black (the owner, 2026-12-03). The shadow, deepened a
    // little, is what keeps it legible on a bright photo. Its style may tint the digits, sit them
    // on a dark card, or drop the weight and the shadow altogether.
    val style = AerialSettings.clockStyle
    val neon = style == AerialSettings.CLOCK_STYLE_NEON
    val accent = Palette.Accent
    // Neon keeps the digits white-hot and puts the colour in the halo: a sign, not a filter.
    val ink = Color.White.copy(alpha = 0.98f)
    // Held per style: the clock recomposes every second, and a new Shadow or TextStyle each time is
    // churn the renderer pays for on the biggest text on screen.
    val shadow = remember(style, accent) {
        when (style) {
            AerialSettings.CLOCK_STYLE_MINIMAL -> null
            AerialSettings.CLOCK_STYLE_NEON -> Shadow(accent.copy(alpha = 0.95f), Offset.Zero, blurRadius = 20f)
            else -> Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), blurRadius = 20f)
        }
    }
    val timeStyle = remember(style, ink, shadow) {
        if (style == AerialSettings.CLOCK_STYLE_MINIMAL) {
            Type.Clock.copy(color = ink, shadow = null, fontWeight = FontWeight.W300)
        } else {
            Type.Clock.copy(color = ink, shadow = shadow)
        }
    }
    // The date and the weather keep to white even when the digits are tinted: three glowing lines
    // read as a sign, not a clock.
    val subInk = if (neon) Color.White.copy(alpha = 0.92f) else ink
    val subShadow = if (style == AerialSettings.CLOCK_STYLE_MINIMAL) null else remember {
        Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), blurRadius = 20f)
    }
    // The Chinese calendar's date and the weather's details in white too, only lighter in weight:
    // dimmed, they faded into an unshaded film (the owner, Xiaomi MiTV-MFTR0).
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
    val glass = style == AerialSettings.CLOCK_STYLE_GLASS
    // The glass card's geometry in pixels, worked out once per density rather than on every frame
    // of the film playing under it. The drawing itself is unchanged.
    val density = LocalDensity.current
    val card = remember(density) {
        with(density) {
            GlassCard(26.dp.toPx(), 22.dp.toPx(), 16.dp.toPx(), 44.dp.toPx(), 32.dp.toPx(), Stroke(1.dp.toPx()))
        }
    }
    Column(
        modifier.then(
            if (glass) {
                Modifier.drawBehind {
                    val at = Offset(-card.padX, -card.padY)
                    val box = Size(size.width + card.growW, size.height + card.growH)
                    val corner = CornerRadius(card.corner)
                    drawRoundRect(Color.Black.copy(alpha = 0.32f), at, box, corner)
                    drawRoundRect(Color.White.copy(alpha = 0.12f), at, box, corner, style = card.stroke)
                }
            } else {
                Modifier
            },
        ),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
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
        val dateStyle = remember(subInk, subShadow) { Type.ClockDate.copy(color = subInk, shadow = subShadow) }
        if (showTime) {
            BasicText(
                dateLine,
                style = dateStyle,
                modifier = aside.capBox(Type.ClockDate.fontSize),
            )
            val context = LocalContext.current
            val softDigits = remember { DiagLog.softClock(context) }
            val timeLayout = remember { mutableStateOf<TextLayoutResult?>(null) }
            // The time reads the same within a minute: held with its modifier and its layout hook,
            // so a tick that only moves the seconds leaves the biggest text on screen alone
            // instead of measuring and drawing it again. The saver's progress is read inside the
            // lambda, so one held reference follows the animation.
            val saverProgress = remember { toSaver }
            val timeModifier = remember(softDigits, drift, saverProgress) {
                Modifier.padding(top = 16.dp)
                    .toSaverClock(saverProgress, Type.Clock.fontSize, 0.dp, drift)
                    .capBox(Type.Clock.fontSize)
                    .then(if (softDigits) Modifier.softwareText({ timeLayout.value }, saverProgress) else Modifier)
            }
            val onTimeLayout = remember {
                { layout: TextLayoutResult -> timeLayout.value = layout }
            }
            BasicText(
                timeText(now),
                style = timeStyle,
                modifier = timeModifier,
                onTextLayout = onTimeLayout,
            )
        }
        val atMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        Weather.shown(atMs)?.takeIf { AerialSettings.showWeather }?.let { w ->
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
            val weatherLine = remember(temperature, detail) {
                buildAnnotatedString {
                    append(temperature)
                    withStyle(second) { append("  $detail") }
                }
            }
            val detailStyle = remember(subInk, subShadow) { Type.ClockDetail.copy(color = subInk, shadow = subShadow) }
            Row(aside.padding(top = 18.dp).capBox(Type.ClockDetail.fontSize), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyphFor(w), Color.White, 18.dp, Modifier.padding(end = 7.dp))
                BasicText(weatherLine, style = detailStyle)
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

private fun conditionName(kind: WeatherKind): Int = when (kind) {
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
 * No date: tried for issue #104, the owner found the line too busy (2026-11-08).
 */
@Composable
fun CornerClock(
    now: LocalDateTime,
    modifier: Modifier = Modifier,
    toSaver: () -> Float = { 0f },
    saving: Boolean = false,
    /** False with the clock's position set to Off: the weather stays, the time goes. */
    showTime: Boolean = true,
) {
    val drift = heldDrift(saving, now)
    val dim = Color.White.copy(alpha = 0.96f)
    Row(
        modifier.height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showTime) {
            BasicText(
                timeText(now), style = Type.SmallClock.copy(fontSize = Type.Title.fontSize, color = dim),
                modifier = Modifier.toSaverClock(toSaver, Type.Title.fontSize, Type.Title.fontSize.value.dp * CAP_TOP, drift),
            )
            // White too: the skin's secondary label went dark on a dark wallpaper.
            BasicText(dateText(now), style = Type.Callout.copy(color = Color.White.copy(alpha = 0.76f)))
        }
    }
}

/** The hairline inside a capsule: 1 dp wide, a short vertical stroke, never a full divider. */
@Composable
fun GlassDivider(color: Color) {
    Box(Modifier.width(1.dp).height(16.dp).drawBehind { drawRect(color.copy(alpha = 0.35f)) })
}

private fun glyphFor(w: WeatherNow): Glyph = when (w.kind) {
    WeatherKind.Clear -> if (w.day) Glyph.Sun else Glyph.Moon
    WeatherKind.PartlyCloudy -> if (w.day) Glyph.CloudSun else Glyph.Cloud
    WeatherKind.Cloudy -> Glyph.Cloud
    WeatherKind.Fog -> Glyph.CloudFog
    WeatherKind.Rain -> Glyph.CloudRain
    WeatherKind.Snow -> Glyph.CloudSnow
    WeatherKind.Thunder -> Glyph.CloudBolt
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
fun StatusPill(
    now: LocalDateTime,
    network: NetworkStatus,
    showTime: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var freeMemory by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(AerialSettings.statusDetailed) {
        if (!AerialSettings.statusDetailed) {
            freeMemory = null
            return@LaunchedEffect
        }
        while (true) {
            freeMemory = withContext(Dispatchers.IO) { (Memory.used(context) * 100f).roundToInt() }
            delay(10_000)
        }
    }
    Pressable(
        onClick = onClick,
        enabled = enabled,
        focusRequester = focusRequester,
        focusedScale = 1f,
        modifier = modifier,
        label = stringResource(R.string.cc_title),
    ) { state ->
        LaunchedEffect(state.focused) { onFocused(state.focused) }
        // A soft white wash makes the status readable over any wallpaper. Dark glyphs keep their
        // contrast on both skins; focus lifts the plate and ink a little rather than adding a ring.
        val fg = Color(0xFF20242A).copy(alpha = if (state.focused) 1f else 0.88f)
        Row(
            Modifier
                .graphicsLayer {
                    // Focus itself owns visibility: a second cached flag can lag one key event
                    // behind and leave the focused pill transparent.
                    alpha = if (AerialSettings.pillOnFocusOnly && !state.focused) 0f else 1f
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .clip(RoundedCornerShape(18.dp))
                // Borderless, lightly frosted white plate; the wallpaper still shows faintly through.
                .background(Color.White.copy(alpha = if (state.focused) 0.90f else 0.76f))
                .then(
                    if (Palette.accentIsRainbow && state.focused) {
                        Modifier.smoothBorder(1.5.dp, Palette.Rainbow, 18.dp)
                    } else Modifier,
                )
                .height(36.dp)
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            val atMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            Weather.shown(atMs)?.takeIf { AerialSettings.showWeather }?.let { w ->
                GlyphIcon(glyphFor(w), fg, 16.dp)
                BasicText(
                    stringResource(R.string.weather_temperature, w.celsius),
                    style = Type.Callout.copy(color = fg), maxLines = 1,
                )
            }
            val glyph = when (network.kind) {
                NetKind.Wifi -> Glyph.Wifi
                NetKind.Ethernet -> Glyph.Ethernet
                NetKind.Offline -> Glyph.Offline
            }
            GlyphIcon(glyph, fg, 16.dp, level = network.level)
            if (network.vpn) VpnBadge(fg)
            // Memory before the battery, as the owner's reference line reads: VPN 80% [battery] 15:58.
            if (AerialSettings.statusDetailed) freeMemory?.let { percent ->
                BasicText(
                    stringResource(R.string.status_memory, percent),
                    style = Type.Callout.copy(color = fg), maxLines = 1,
                )
            }
            rememberBattery()?.let { BatteryBadge(it, fg) }
            if (showTime) BasicText(timeText(now), style = Type.Headline.copy(color = fg))
            GlyphIcon(Glyph.Switches, fg, 16.dp)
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
