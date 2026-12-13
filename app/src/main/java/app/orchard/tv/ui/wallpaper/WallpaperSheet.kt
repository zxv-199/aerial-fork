package app.orchard.tv.ui.wallpaper

import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.BuildConfig
import app.orchard.tv.WallpaperFocus
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.update.Updates
import app.orchard.tv.guard.HomeGuardService
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.CcPage
import app.orchard.tv.ui.control.DashboardButton
import app.orchard.tv.ui.control.sizeControl
import app.orchard.tv.ui.home.appliedLook
import app.orchard.tv.ui.theme.PanelTone
import app.orchard.tv.ui.control.LookPlatePreview
import app.orchard.tv.ui.control.controlAccent
import app.orchard.tv.ui.control.controlInk
import app.orchard.tv.ui.control.controlSurface
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.settings.ClockHours
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.settings.UiSounds
import app.orchard.tv.settings.Effects
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.components.LocalControlsFocusable
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.dismissOnTap
import app.orchard.tv.ui.components.glassPill
import app.orchard.tv.ui.components.smoothBackground
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.components.smoothCut
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.PhoneServer
import app.orchard.tv.wallpaper.AerialFormats
import app.orchard.tv.wallpaper.AerialQuality
import app.orchard.tv.wallpaper.AerialSet
import app.orchard.tv.wallpaper.AerialStream
import app.orchard.tv.wallpaper.ScreensaverMode
import app.orchard.tv.wallpaper.ScreensaverVideos
import app.orchard.tv.system.SystemScreensaver
import app.orchard.tv.wallpaper.Wallpaper
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.weather.Weather
import app.orchard.tv.weather.WeatherKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Wallpaper and screensaver, chosen on the TV. A sheet rises from the bottom and leaves the top of
 * the screen showing Home, so a new wallpaper can be seen the moment it is chosen. A QR code on the
 * right opens the same settings on a phone, where sending photos is easy.
 */
@Composable
fun WallpaperSheet(
    onStudio: () -> Unit,
    iconMax: Int,
    shelfMax: Int,
    onSize: (CcPage) -> Unit,
    visible: Boolean,
    focusTarget: WallpaperFocus = WallpaperFocus.Default,
    onDismiss: () -> Unit,
    hiddenCount: Int,
    onHiddenApps: () -> Unit,
    onHomeLock: (on: Boolean) -> Unit,
    onStartScreensaver: () -> Unit,
    onPin: (on: Boolean) -> Unit,
    /** Kids and Elders mode's setup (behind the PIN). */
    onKids: () -> Unit,
    /** Whether Aerial is the home screen or guarded, for the About group. */
    homeStatus: HomeStatus,
    /** Control Center's update page, for a new version. */
    onUpdate: () -> Unit,
    /** Draw the closed sheet once, nearly clear, so that its first opening is not its first draw (HomeScreen). */
    warm: Boolean = false,
) {
    val context = LocalContext.current
    val hiddenAppsFocus = remember { FocusRequester() }
    val localFocus = remember { FocusRequester() }
    var localOpen by remember { mutableStateOf(false) }
    val saverLocal = remember { FocusRequester() }
    val saverOnline = remember { FocusRequester() }
    var importFiles by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    var forSaver by remember { mutableStateOf(false) }
    val pickSaver = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) importFiles = uris
    }
    // The picture or film asked to be removed, while the question stands.
    var removing by remember { mutableStateOf<Wallpaper?>(null) }
    val wallpaperReturn = remember { FocusRequester() }
    val modal = localOpen || importFiles != null || removing != null
    var phoneUrl by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    // "From this TV": the set's own picker, the one that answers a request for a file (on this
    // TV, AnExplorer's Documents screen), instead of a browser of Aerial's own. What comes back is
    // a URI; the picture or film is read from it once and put where the phone page puts them.
    val pickScope = rememberCoroutineScope()
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pickScope.launch {
            val result = withContext(Dispatchers.IO) { importPicked(context, uri) }
            Toast.makeText(context, result.text, if (result.ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
        }
    }

    // The phone page listens all along (PhoneServer.listen); the address is read again each time,
    // as the TV's may have changed.
    // The phone page's server is ready before the sheet is first opened. Starting it on the
    // opening frame put a 200 ms main-thread spike under the entrance (owner, 2026-12-07).
    LaunchedEffect(Unit) {
        val url = withContext(Dispatchers.IO) { PhoneServer.start(context) }
        phoneUrl = url
        qr = url?.let { withContext(Dispatchers.Default) { PhoneServer.qr(it).asImageBitmap() } }
    }

    // The sheet is composed once and kept composed, closed, off the bottom of the screen,
    // instead of being composed afresh on the opening frame. That first composition was the
    // opening hitch: about 220 ms of main-thread work, against 4 ms once the same tree had been
    // built before. Drawn for a few frames at 1% first, so its glyphs and shaders reach the GPU
    // before the owner ever opens it.
    var warm by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        repeat(4) { withFrameNanos { } }
        warm = false
    }
    val panelUp = visible || warm
    val panelSlide by animateFloatAsState(
        targetValue = if (panelUp) 0f else 1f,
        animationSpec = when {
            visible -> tween(200, easing = Motion.Drawer)
            warm -> snap()
            else -> tween(200, easing = Motion.EaseOut)
        },
        label = "wallpaper-sheet-slide",
    )
    val settled = visible && !warm && panelSlide < 0.001f

    // Hidden apps return to this sheet; wait until its entrance has settled before requesting focus.
    LaunchedEffect(visible, focusTarget, settled) {
        if (!visible || !settled || focusTarget != WallpaperFocus.HiddenApps) return@LaunchedEffect
        withFrameNanos { }
        runCatching { hiddenAppsFocus.requestFocus() }
    }

    AnimatedVisibility(visible = visible, enter = fadeIn(tween(220, easing = Motion.EaseOut)), exit = fadeOut(tween(180, easing = Motion.EaseOut)), modifier = Modifier.fillMaxSize()) {
        // A tap above the sheet closes it, back to Control Center as Back does. Home keeps the
        // same backdrop veil across Control Center and Personalize: no second black layer fades
        // in while the old one fades out, so the wallpaper never flashes during the hand-off.
        Box(Modifier.fillMaxSize().dismissOnTap(onDismiss))
    }

    // Keep the first page warm while the panel is offscreen.
    val sheet: @Composable () -> Unit = {
        val railFocuses = remember { SheetSection.entries.associateWith { FocusRequester() } }
        val firstControls = remember { SheetSection.entries.associateWith { FocusRequester() } }
        val shelfSizeFocus = remember { FocusRequester() }
        val updateFocus = remember { FocusRequester() }
        val studioFocus = remember { FocusRequester() }
        var systemTab by remember { mutableStateOf(SystemTab.Info) }
        // Whether the page's settings have the focus, so Back knows which side it is leaving.
        var pageHasFocus by remember { mutableStateOf(false) }
        var section by remember { mutableStateOf(SheetSection.Appearance) }
        val design = Editions.current
        val custom = design.custom
        CompositionLocalProvider(LocalRailFocus provides { railFocuses[section] }) {
            val scope = rememberCoroutineScope()
            // Focus moves across the rail faster than a page can be built. Wait for it to
            // rest before turning the page, so crossing three items builds one page, not three.
            val pendingPick = remember { arrayOfNulls<Job>(1) }
            // Re-enabling focus after a modal can briefly put focus on the first rail item.
            // Hold the current section until its subcomposition has attached the return target.
            var returnFocus by remember { mutableStateOf<FocusRequester?>(null) }
            LaunchedEffect(visible, modal) {
                if (!visible) {
                    returnFocus = null
                    importFiles = null
                    removing = null
                } else if (modal) {
                    pendingPick[0]?.cancel()
                    returnFocus = when {
                        removing != null -> wallpaperReturn
                        !forSaver -> localFocus
                        importFiles?.isEmpty() == true -> saverOnline
                        else -> saverLocal
                    }
                } else returnFocus?.let { target ->
                    repeat(2) { withFrameNanos { } }
                    if (!runCatching { target.requestFocus() }.getOrDefault(false)) {
                        railFocuses[section]?.requestFocus()
                    }
                    returnFocus = null
                }
            }
            val pickSection: (SheetSection) -> Unit = pick@{ page ->
                if (modal || returnFocus != null) return@pick
                pendingPick[0]?.cancel()
                pendingPick[0] = scope.launch {
                    delay(140)
                    if (section != page) section = page
                }
            }
            LaunchedEffect(visible, focusTarget, design) {
                pendingPick[0]?.cancel()
                if (!visible) {
                    if (custom) section = SheetSection.Appearance
                    return@LaunchedEffect
                }
                section = when (focusTarget) {
                    WallpaperFocus.HiddenApps, WallpaperFocus.Update -> SheetSection.System
                    WallpaperFocus.Saver -> SheetSection.Saver
                    WallpaperFocus.IconSize, WallpaperFocus.ShelfSize -> SheetSection.Home
                    WallpaperFocus.Default, WallpaperFocus.Studio -> SheetSection.Appearance
                }
                if (focusTarget == WallpaperFocus.HiddenApps) {
                    systemTab = SystemTab.Family
                } else {
                    if (focusTarget == WallpaperFocus.Update) systemTab = SystemTab.Info
                    repeat(2) { withFrameNanos { } }
                    val target = when (focusTarget) {
                        WallpaperFocus.ShelfSize -> shelfSizeFocus
                        WallpaperFocus.Update -> updateFocus
                        WallpaperFocus.Studio -> if (custom) studioFocus else firstControls.getValue(section)
                        else -> firstControls.getValue(section)
                    }
                    if (!modal) target.requestFocus()
                }
            }
            fun enter(page: SheetSection) {
                if (modal || returnFocus != null) return
                pendingPick[0]?.cancel()
                if (section == page) {
                    firstControls.getValue(page).requestFocus()
                    return
                }
                section = page
                pendingPick[0] = scope.launch {
                    // Wait for the selected page's controls to be placed.
                    repeat(2) { withFrameNanos { } }
                    if (section == page && !modal) firstControls.getValue(page).requestFocus()
                }
            }
            fun pineDirectory() {
                val previous = section
                section = SheetSection.Appearance
                pendingPick[0]?.cancel()
                pendingPick[0] = scope.launch {
                    repeat(2) { withFrameNanos { } }
                    if (section == SheetSection.Appearance && !modal) railFocuses.getValue(previous).requestFocus()
                }
            }
            // Leave the controls before leaving Personalize, even on the Interface overview.
            // Pine replaces its directory with the page, so restore the directory first.
            BackHandler(enabled = visible && !modal) {
                pendingPick[0]?.cancel()
                val first = SheetSection.entries.first()
                when {
                    design == Edition.Pine && section != first -> pineDirectory()
                    pageHasFocus -> railFocuses.getValue(section).requestFocus()
                    !custom && section != first -> {
                        // Turn the page first, then let the rail take the focus once it has been
                        // laid out for that page: the two never show a frame apart.
                        section = first
                        scope.launch {
                            withFrameNanos { }
                            railFocuses[first]?.let { runCatching { it.requestFocus() } }
                        }
                    }
                    else -> onDismiss()
                }
            }
            val settings: @Composable () -> Unit = {
            RetainedSectionHost(current = section, modifier = Modifier.fillMaxSize()) { page, active ->
                // Fit the gallery, its six single-line rows and their contextual note in 492 dp.
                CompositionLocalProvider(
                    LocalControlsFocusable provides (visible && active && !modal),
                    LocalSettingHeight provides when {
                        // Four rows fit the horizontal panel. Keep room for the sound hint.
                        design == Edition.Coast && page == SheetSection.Motion -> 39.dp
                        design == Edition.Coast && page == SheetSection.Status -> 48.dp
                        custom -> 44.dp
                        page == SheetSection.Saver -> 43.dp
                        else -> 51.dp
                    },
                ) {
                val pageFirst = firstControls.getValue(page)
                val pageScroll = remember { ScrollState(0) }
                LaunchedEffect(active) { if (active) pageScroll.scrollTo(0) }
                Column(
                    Modifier.fillMaxSize().settingsScrollIndicator(pageScroll)
                        .verticalScroll(pageScroll).latestBringIntoView(pageScroll),
                ) {
                if (page == SheetSection.Wallpaper) {
                if (!custom) {
                    Spacer(Modifier.height(22.dp))
                    SectionTitle(R.string.wp_wallpaper, R.string.wp_wallpaper_hint)
                }
                WallpaperRows(pageFirst, wallpaperReturn, onRemoveAsk = { removing = it })
                // The TV's own folders, for a picture or a film kept on the set or a stick: chosen
                // on the TV, where the remote already is (the phone page stays the other way in).
                Group { note ->
                    SettingRow(R.string.wp_local_in, stringResource(R.string.wp_local_in_hint), note, first = true) {
                        ActionChip(
                            stringResource(R.string.wp_local_in_action),
                            Glyph.ChevronRight,
                            {
                                // The set's own picker first; Aerial's folders only where nothing
                                // answers the intent (a TV with no documents screen at all).
                                val shown = runCatching {
                                    pickFile.launch(arrayOf("image/*", "video/*"))
                                }.isSuccess
                                if (!shown) {
                                    forSaver = false
                                    localOpen = true
                                }
                            },
                            focusRequester = localFocus,
                        )
                    }
                }
                // What moves behind the tiles, and how often: the owner's film, the photo rotation,
                // and the frame rate the film is decoded at.
                Group { note ->
                    Choices(
                        R.string.st_backdrop, null, note,
                        listOf(false to R.string.st_backdrop_frosted, true to R.string.st_backdrop_clear),
                        AerialSettings.sharpBackdrop, AerialSettings::chooseSharpBackdrop, first = true,
                        hintOf = {
                            stringResource(
                                if (it) R.string.st_backdrop_clear_hint else R.string.st_backdrop_frosted_hint,
                            )
                        },
                    )
                }
                GroupTitle(R.string.wp_rotate)
                Group { note ->
                    // Only for the owner's videos: whether keys stop them. The aerial films always move.
                    if (Wallpapers.isVideo()) Choices(
                        R.string.st_play, stringResource(R.string.st_play_hint), note,
                        listOf(false to R.string.st_play_still, true to R.string.st_play_always),
                        AerialSettings.wallpaperAlwaysMoves, AerialSettings::chooseWallpaperAlwaysMoves,
                        first = true,
                    )
                    // Only for "My Photos, in turn": how often the next photo comes (issue #1314).
                    if (Wallpapers.selectedId == Wallpapers.ROTATE_PHOTOS) Choices(
                        R.string.st_photo_every, stringResource(R.string.st_photo_every_hint), note,
                        AerialSettings.PHOTO_MINUTES.map { m ->
                            m to when {
                                m >= AerialSettings.DAY_MINUTES -> stringResource(R.string.st_photo_every_day)
                                m >= 60 -> stringResource(R.string.kids_h, m / 60)
                                else -> stringResource(R.string.kids_m, m)
                            }
                        },
                        AerialSettings.photoMinutes, { AerialSettings.choosePhotoMinutes(it); Wallpapers.rotateIfDue() },
                        first = !Wallpapers.isVideo(),
                    )
                    Choices(
                        R.string.st_frame, stringResource(R.string.st_frame_hint), note,
                        listOf(
                            AerialSettings.FRAME_30 to R.string.st_frame_30,
                            AerialSettings.FRAME_60 to R.string.st_frame_60,
                        ),
                        AerialSettings.filmFrame, AerialSettings::chooseFilmFrame,
                        compact = true, perLine = 2,
                        first = !Wallpapers.isVideo() && Wallpapers.selectedId != Wallpapers.ROTATE_PHOTOS,
                    )
                }
                }
                if (page == SheetSection.Saver) {
                SaverGallery(
                    pageFirst, railFocuses[page], saverLocal, saverOnline,
                    browse = {
                        forSaver = true
                        if (runCatching { pickSaver.launch(arrayOf("image/*", "video/*")) }.isFailure) localOpen = true
                    },
                    fromLink = { forSaver = true; importFiles = emptyList() },
                    start = onStartScreensaver,
                )
                Group { note ->
                    var focusedMode by remember { mutableStateOf<ScreensaverMode?>(null) }
                    val mode = focusedMode ?: Wallpapers.screensaver
                    SettingRow(
                        R.string.ss_kind,
                        when {
                            mode == ScreensaverMode.Videos -> stringResource(R.string.sg_auto)
                            mode == ScreensaverMode.System -> stringResource(R.string.ss_system_hint)
                            mode == ScreensaverMode.Sleep -> stringResource(R.string.ss_sleep_hint)
                            mode == Wallpapers.screensaver && Wallpapers.screensaverFollows -> stringResource(R.string.sg_follow_hint)
                            else -> null
                        },
                        note, first = true,
                    ) {
                        ScreensaverChoice(onFocusMode = { focusedMode = it })
                    }
                    if (Wallpapers.screensaver == ScreensaverMode.Clock) Choices(
                        R.string.sg_clock_bg, null, note,
                        listOf(true to R.string.sg_horizon, false to R.string.wp_wallpaper),
                        AerialSettings.horizonClock, AerialSettings::chooseHorizonClock,
                    )
                    if (Wallpapers.screensaver == ScreensaverMode.Photos) Choices(
                        R.string.sg_interval, null, note,
                        AerialSettings.slideSeconds.map { it to stringResource(R.string.sg_seconds, it) },
                        AerialSettings.slideDuration, AerialSettings::chooseSlideDuration, compact = true,
                    )
                    val qualities = remember { AerialFormats.supported(context) }
                    if (Wallpapers.screensaver == ScreensaverMode.Aerial && qualities.size > 1) {
                        val keeps = stringResource(
                            R.string.ss_aerial_keeps,
                            remember { android.text.format.Formatter.formatShortFileSize(context, AerialStream.keepLimit(context)) },
                            AerialSet.MAX,
                        )
                        Choices(
                            R.string.ss_quality, keeps, note,
                            listOf(AerialQuality.Auto to R.string.ss_quality_auto, AerialQuality.Hd to R.string.ss_quality_hd) +
                                listOf(AerialQuality.Uhd to R.string.ss_quality_uhd, AerialQuality.DolbyVision to R.string.ss_quality_dv)
                                    .filter { it.first in qualities },
                            AerialSettings.aerialQuality, AerialSettings::chooseAerialQuality,
                        )
                    }
                    if (Wallpapers.screensaver == ScreensaverMode.Aerial || Wallpapers.screensaver == ScreensaverMode.Photos) Choices(
                        R.string.ss_show_time, stringResource(R.string.ss_show_time_hint), note,
                        listOf(true to R.string.st_on, false to R.string.st_off),
                        AerialSettings.screensaverClock, AerialSettings::chooseScreensaverClock,
                    )
                    if (Wallpapers.screensaver == ScreensaverMode.Aerial || Wallpapers.screensaver == ScreensaverMode.Photos) Choices(
                        R.string.ss_show_caption, stringResource(R.string.ss_show_caption_hint), note,
                        listOf(true to R.string.st_on, false to R.string.st_off),
                        AerialSettings.screensaverCaption, AerialSettings::chooseScreensaverCaption,
                    )
                    if (Wallpapers.screensaver == ScreensaverMode.System) SettingRow(R.string.ss_delay, null, note) {
                        val delay = remember { SystemScreensaver.firmwareDelayMs(context) }
                        BasicText(
                            when {
                                delay == null -> stringResource(R.string.ss_delay_system)
                                delay == 0L -> stringResource(R.string.ss_delay_system_off)
                                else -> stringResource(R.string.ss_delay_system_minutes, ((delay + 30_000) / 60_000).coerceAtLeast(1).toInt())
                            },
                            style = Type.Body.copy(color = Palette.SecondaryLabel),
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    } else Choices(
                        R.string.ss_delay, null, note,
                        AerialSettings.screensaverChoices.map {
                            it to if (it == AerialSettings.NEVER) stringResource(R.string.ss_never) else stringResource(R.string.ss_minutes, it)
                        },
                        AerialSettings.screensaverMinutes, AerialSettings::chooseScreensaverMinutes,
                    )
                    Choices(
                        R.string.sg_follow, stringResource(R.string.sg_follow_hint), note,
                        listOf(true to R.string.st_on, false to R.string.st_off),
                        Wallpapers.screensaverFollows,
                        { follow -> Wallpapers.chooseScreensaver(if (follow) null else Wallpapers.screensaver) },
                    )
                }

                }
                if (page == SheetSection.Appearance) {
                    Spacer(Modifier.height(19.dp))
                    SectionTitle(R.string.atelier_title)
                    StudioEntry(pageFirst, onStudio)
                    Spacer(Modifier.height(15.dp))
                    Group { note ->
                        val timed = SofaSettings.timedSkin
                        Choices(
                            R.string.look_panels, stringResource(R.string.look_day_hint), note,
                            listOf(AerialSettings.SURFACE_DARK to R.string.look_night,
                                AerialSettings.SURFACE_LIGHT to R.string.look_light, null to R.string.look_auto),
                            if (timed) null else AerialSettings.surfaceStyle,
                            { skin ->
                                if (skin != null) AerialSettings.chooseSurfaceStyle(skin)
                                SofaSettings.chooseTimedSkin(skin == null)
                            },
                            first = true,
                        )
                        PanelTintRow(note)
                        Choices(
                            R.string.st_panel_style, stringResource(R.string.st_panel_style_hint), note,
                            listOf(
                                AerialSettings.PANEL_CLEAR to R.string.st_panel_clear,
                                AerialSettings.PANEL_BALANCED to R.string.st_panel_balanced,
                                AerialSettings.PANEL_SOLID to R.string.st_panel_solid,
                                AerialSettings.PANEL_OPAQUE to R.string.st_panel_opaque,
                            ),
                            AerialSettings.panelStyle, AerialSettings::choosePanelStyle, compact = true,
                        )
                    }
                }
                if (page == SheetSection.Home) {
                if (!custom) {
                    Spacer(Modifier.height(22.dp))
                    SectionTitle(R.string.atelier_layout)
                }
                val rail = LocalRailFocus.current
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(CcPage.IconSize, CcPage.ShelfSize).forEach { target ->
                        val control = sizeControl(target, iconMax, shelfMax)
                        val first = target == CcPage.IconSize
                        DashboardButton(
                            stringResource(when {
                                !design.side -> control.label
                                first -> R.string.sofa_icon_size
                                else -> R.string.sofa_shelf_size
                            }), control.glyph,
                            Modifier.weight(1f).height(54.dp).focusProperties {
                                if (first) left = rail?.invoke() ?: FocusRequester.Cancel
                            },
                            requester = if (first) pageFirst else shelfSizeFocus,
                            value = stringResource(R.string.cc_scale_value, control.current()),
                        ) { onSize(target) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Group { note ->
                    Choices(
                        R.string.st_peek, stringResource(R.string.st_peek_hint), note,
                        listOf(true to R.string.st_peek_show, false to R.string.st_peek_hide),
                        AerialSettings.peekNextRow, AerialSettings::choosePeekNextRow, first = true,
                    )
                    Choices(
                        R.string.st_columns, stringResource(R.string.st_columns_hint), note,
                        AerialSettings.HOME_COLUMNS.map { it to it.toString() },
                        AerialSettings.homeColumns, AerialSettings::chooseHomeColumns,
                    )
                    Choices(
                        R.string.st_names, stringResource(R.string.st_names_hint), note,
                        listOf(
                            AerialSettings.APP_NAMES_NONE to R.string.st_names_none,
                            AerialSettings.APP_NAMES_FOCUSED to R.string.st_names_focused,
                            AerialSettings.APP_NAMES_ALL to R.string.st_names_all,
                        ),
                        AerialSettings.appNameMode, AerialSettings::chooseAppNameMode,
                        perLine = 3,
                    )
                }
                }
                if (page == SheetSection.Motion) {
                if (!custom) {
                    Spacer(Modifier.height(22.dp))
                    SectionTitle(R.string.atelier_motion)
                }
                Group { note ->
                    Choices(
                        R.string.st_sounds, null, note,
                        listOf(UiSounds.Tv to R.string.st_sounds_tv, UiSounds.Aerial to R.string.st_sounds_aerial, UiSounds.Off to R.string.st_off),
                        AerialSettings.uiSounds, { AerialSettings.chooseUiSounds(it); Sounds.prepare() }, first = true, focusRequester = pageFirst,
                        hintOf = {
                            when (it) {
                                UiSounds.Tv -> stringResource(R.string.st_sounds_tv_hint)
                                UiSounds.Aerial -> stringResource(R.string.st_sounds_hint)
                                UiSounds.Off -> null
                            }
                        },
                    )
                    Choices(
                        R.string.st_home_lock, stringResource(R.string.st_home_lock_hint), note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        AerialSettings.homeLocked, onHomeLock,
                    )
                    Choices(
                        R.string.ss_back, stringResource(R.string.ss_back_choice_hint), note,
                        listOf(
                            AerialSettings.BACK_STARTS_SCREENSAVER to R.string.ss_back_on,
                            AerialSettings.BACK_DOES_NOTHING to R.string.ss_back_off,
                            AerialSettings.BACK_FIRST_APP to R.string.ss_back_first,
                        ),
                        AerialSettings.backChoice, AerialSettings::chooseBackChoice,
                    )
                    Choices(
                        R.string.st_effects, null, note,
                        listOf(Effects.Auto to R.string.st_effects_auto, Effects.Full to R.string.st_effects_full, Effects.Lite to R.string.st_effects_lite),
                        AerialSettings.effects, AerialSettings::chooseEffects,
                        hintOf = {
                            // One line of explanation per tier, not one long sentence for the row:
                            // the note held two lines and the old text ran past them.
                            stringResource(
                                when {
                                    it == Effects.Full -> R.string.st_effects_full_hint
                                    it == Effects.Lite -> R.string.st_effects_lite_hint
                                    AerialSettings.lowEnd -> R.string.st_effects_auto_lite_hint
                                    else -> R.string.st_effects_auto_hint
                                },
                            )
                        },
                    )
                }
                }
                if (page == SheetSection.Status) {
                if (!custom) {
                    Spacer(Modifier.height(22.dp))
                    SectionTitle(R.string.st_status_and_clock)
                }
                Group { note ->
                    Choices(
                        R.string.st_status_bar, stringResource(R.string.st_status_bar_hint), note,
                        listOf(false to R.string.st_status_bar_on, true to R.string.st_status_bar_hide),
                        AerialSettings.pillOnFocusOnly, AerialSettings::choosePillOnFocusOnly, first = true, focusRequester = pageFirst,
                    )
                    Choices(
                        R.string.st_status_detailed, stringResource(R.string.sofa_detail_hint), note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        AerialSettings.statusDetailed, AerialSettings::chooseStatusDetailed,
                    )
                    Choices(
                        R.string.sofa_speed, null, note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        SofaSettings.showRate, SofaSettings::chooseRate,
                    )
                    if (android.os.Build.VERSION.SDK_INT >= 31) Choices(
                        R.string.sofa_battery, stringResource(R.string.sofa_battery_hint), note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        SofaSettings.showAccessories, SofaSettings::chooseAccessories,
                    )
                    Choices(
                        R.string.sofa_idle, stringResource(R.string.sofa_idle_hint), note,
                        SofaSettings.idleSeconds.map { it to if (it == 0) stringResource(R.string.st_off)
                            else stringResource(R.string.sofa_seconds, it) },
                        SofaSettings.idle, SofaSettings::chooseIdle, compact = true, perLine = 5,
                    )
                    Choices(
                        R.string.st_clock, stringResource(R.string.st_clock_hint), note,
                        listOf(
                            AerialSettings.CLOCK_LEFT to R.string.st_clock_left,
                            AerialSettings.CLOCK_RIGHT to R.string.st_clock_right,
                            AerialSettings.CLOCK_OFF to R.string.st_clock_off,
                        ),
                        AerialSettings.clockSide, AerialSettings::chooseClockSide,
                    )
                    Choices(
                        R.string.st_clock_size, stringResource(R.string.st_clock_size_hint), note,
                        listOf(false to R.string.st_clock_small, true to R.string.st_clock_large),
                        AerialSettings.largeClock, AerialSettings::chooseLargeClock,
                    )
                    // Only the big clock has room for a look of its own: the small one is a line.
                    if (AerialSettings.largeClock) Choices(
                        R.string.st_clock_style, stringResource(R.string.st_clock_style_hint), note,
                        listOf(
                            AerialSettings.CLOCK_STYLE_CLASSIC to R.string.st_clock_style_classic,
                            AerialSettings.CLOCK_STYLE_GLASS to R.string.st_clock_style_glass,
                            AerialSettings.CLOCK_STYLE_MINIMAL to R.string.st_clock_style_minimal,
                            AerialSettings.CLOCK_STYLE_NEON to R.string.st_clock_style_neon,
                        ),
                        AerialSettings.clockStyle, AerialSettings::chooseClockStyle,
                        compact = true, perLine = 4,
                    )
                    Choices(
                        R.string.st_clock_hours, stringResource(R.string.st_clock_hours_hint), note,
                        listOf(ClockHours.System to R.string.st_clock_hours_system, ClockHours.H24 to R.string.st_clock_hours_24, ClockHours.H12 to R.string.st_clock_hours_12),
                        AerialSettings.clockHours, AerialSettings::chooseClockHours,
                    )
                }
                // The weather sits with the clock it shows beside (the owner, 2026-12-03), not on
                // Home Screen where a page of layout put it a screen away from the line it lives on.
                GroupTitle(R.string.wp_weather)
                Group(stringResource(if (Weather.chosen) R.string.wp_weather_chosen else R.string.wp_weather_guessed)) { note ->
                    Choices(
                        R.string.wp_weather_show, null, note,
                        listOf(true to R.string.st_on, false to R.string.st_off),
                        AerialSettings.showWeather, AerialSettings::chooseShowWeather, first = true,
                    )
                    SettingRow(R.string.wp_weather_city, null, note) { WeatherValue() }
                }

                }
                if (page == SheetSection.System) {
                    if (!custom) Spacer(Modifier.height(22.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SystemTab.entries.forEach { tab ->
                            Chip(
                                stringResource(tab.title), systemTab == tab,
                                focusRequester = if (tab == systemTab) pageFirst else null,
                                rowStart = tab == SystemTab.Info, rowEnd = tab == SystemTab.Phone,
                            ) { systemTab = tab }
                        }
                    }
                }
                if (page == SheetSection.System && systemTab == SystemTab.Family) {
                // The PIN, the modes that keep others out, and the apps taken off Home: what the
                // family, rather than the owner, decides.
                Spacer(Modifier.height(if (custom) 8.dp else 22.dp))
                if (!custom) SectionTitle(R.string.st_section_family)
                Group(stringResource(R.string.st_pin_hint)) { note ->
                    SettingRow(R.string.st_pin, null, note, first = true) {
                        // No scroll of its own here: About sits below now, and a scroll to the
                        // bottom after the focus's own made the sheet jump on every Up (#1606).
                        PinChoice(onPin)
                    }
                    SettingRow(R.string.st_kids, stringResource(R.string.st_kids_hint), note) {
                        ActionChip(
                            when {
                                !Restricted.enabled -> stringResource(R.string.st_off)
                                Restricted.kind == RestrictedKind.Kids -> stringResource(R.string.kids_kind_kids)
                                else -> stringResource(R.string.kids_kind_elders)
                            },
                            Glyph.ChevronRight,
                            onKids,
                        )
                    }
                    SettingRow(R.string.st_hidden_apps, stringResource(R.string.st_hidden_apps_hint), note) {
                        ActionChip(
                            if (hiddenCount == 0) stringResource(R.string.st_hidden_none) else stringResource(R.string.st_hidden_count, hiddenCount),
                            Glyph.ChevronRight,
                            onHiddenApps,
                            focusRequester = hiddenAppsFocus,
                        )
                    }
                }
                }
                if (page == SheetSection.System && systemTab == SystemTab.Info) {
                // About Aerial, last (issue #1606): Control Center shows only a new version.
                Spacer(Modifier.height(if (custom) 8.dp else 22.dp))
                if (!custom) SectionTitle(R.string.st_section_system)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 20.dp)) {
                    Image(
                        painterResource(R.drawable.ic_brand_tile), contentDescription = null,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    Spacer(Modifier.width(18.dp))
                    Column {
                        BasicText(stringResource(R.string.app_name), style = Type.LargeTitle)
                        Spacer(Modifier.height(5.dp))
                        BasicText(stringResource(R.string.cc_about_version, Updates.current), style = Type.Callout)
                    }
                }
                Group(BuildConfig.FLAVOR) { note ->
                    val latest = Updates.available
                    SettingRow(R.string.cc_about_update, null, note, first = true) {
                        // Now the last row that takes focus: bring the note under it into view too.
                        Box(Modifier.onFocusChanged { if (it.hasFocus) scope.launch { pageScroll.animateScrollTo(pageScroll.maxValue) } }) {
                            ActionChip(
                                latest?.let { stringResource(R.string.cc_update_to, it) } ?: stringResource(R.string.cc_about_latest),
                                Glyph.ChevronRight,
                                focusRequester = updateFocus,
                                // Nothing newer known: look again now.
                                onClick = { if (latest != null) onUpdate() else Updates.checkIfStale(force = true) },
                            )
                        }
                    }
                    val (dot, label) = when (homeStatus) {
                        HomeStatus.Default -> Palette.Green to R.string.cc_home_default
                        HomeStatus.Guarded -> Palette.Green to R.string.cc_home_guarded
                        HomeStatus.NotDefault -> Palette.Orange to R.string.cc_home_not_default
                    }
                    // Not a control: shown as a row of the group, without focus.
                    Box(Modifier.padding(start = 18.dp).fillMaxWidth().height(1.dp).background(Palette.Hairline))
                    Row(Modifier.fillMaxWidth().height(58.dp).padding(start = 18.dp, end = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(stringResource(label), style = Type.Body, modifier = Modifier.weight(1f), maxLines = 1)
                        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
                    }
                }
                }
                // The phone page answers what the remote cannot: pictures, icons, the weather's
                // city. A page of its own, at the end of the rail.
                if (page == SheetSection.System && systemTab == SystemTab.Phone) {
                Spacer(Modifier.height(if (custom) 8.dp else 22.dp))
                if (!custom) SectionTitle(R.string.st_section_phone)
                Spacer(Modifier.height(4.dp))
                PhonePage(phoneUrl, qr)
                }
                // The gallery already reserves space below its last row for the contextual note.
                if (page != SheetSection.Saver) Spacer(Modifier.height(if (custom) 8.dp else 24.dp))
                }
                }
            }
            }
            val trackPage = Modifier.onFocusChanged { pageHasFocus = it.hasFocus }.focusGroup()
            if (custom) {
                EditionAppearance(section, railFocuses, firstControls.getValue(section), trackPage,
                    studioFocus, onStudio, onDismiss, ::enter, ::pineDirectory, settings)
            } else {
                Row(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp)
                    .consumeTaps().controlSurface()) {
                    SheetRail(section, pickSection, railFocuses, ::enter)
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.Hairline))
                    Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 20.dp).then(trackPage)) {
                        settings()
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        // Composed once, kept composed (see panelFade above). Home draws under it until settled.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = if (visible || !warm) 1f else 0.01f
                translationY = panelSlide * size.height
            },
        ) {
            CompositionLocalProvider(LocalControlsFocusable provides (visible && !modal)) {
                sheet()
            }
        }
        // Above the sheet, its own full screen: Back comes back to the sheet.
        if (localOpen) LocalImportScreen(onDismiss = { localOpen = false }, saver = forSaver)
        if (visible) importFiles?.let { files ->
            SaverImportPanel(files, phoneUrl) { importFiles = null }
        }
        removing?.let { wp ->
            RemoveWallpaperDialog(
                wp = wp,
                onCancel = { removing = null },
                onRemove = {
                    removing = null
                    when (wp.kind) {
                        WallpaperKind.Photo -> Wallpapers.deletePhoto(wp.id)
                        WallpaperKind.Video -> {
                            val id = wp.id.removePrefix(Wallpapers.VIDEO_PREFIX)
                            if (ScreensaverVideos.delete(context, id)) Wallpapers.videosChanged()
                        }
                        else -> Unit
                    }
                },
            )
        }
    }
}

/**
 * Every wallpaper in one row, in the order most people want them: the moving aerial, Bing's photo
 * of the day, the owner's own photos, then a few of the built-in pictures and "Follow App". Past
 * daily photos and the rest of the built-ins are left out unless one of them is the current
 * choice. The focused card's note is under the row, as under a group of settings.
 */
@Composable
private fun WallpaperRows(first: FocusRequester, returnFocus: FocusRequester, onRemoveAsk: (Wallpaper) -> Unit) {
    val items = Wallpapers.items
    val selected = Wallpapers.selectedId
    val dailyTitle = stringResource(R.string.wp_daily_latest)
    val rotateTitle = stringResource(R.string.wp_photos_rotate)
    val videosTitle = stringResource(R.string.wp_videos_rotate)
    val covers = Editions.current.covers
    val list = remember(items, selected, dailyTitle, rotateTitle, videosTitle, covers) {
        buildList {
            val featured = covers.mapNotNull { cover -> items.firstOrNull { it.id == cover.id } }
            addAll(featured)
            addAll(items.filter { it.kind == WallpaperKind.Live })
            // Each video on its own, and with two or more one card that plays them in turn (#762).
            val videos = items.filter { it.kind == WallpaperKind.Video && it.id != Wallpapers.VIDEOS }
            if (videos.size > 1 || selected == Wallpapers.VIDEOS) add(Wallpaper(Wallpapers.VIDEOS, WallpaperKind.Video, videosTitle))
            addAll(videos)
            if (items.any { it.kind == WallpaperKind.Daily }) add(Wallpaper(Wallpapers.LATEST_DAILY, WallpaperKind.Daily, dailyTitle))
            addAll(items.filter { it.kind == WallpaperKind.Daily && it.id == selected })
            val photos = items.filter { it.kind == WallpaperKind.Photo }
            // With two or more, one card takes turns through all of them, one a day (#27).
            if (photos.size > 1) add(Wallpaper(Wallpapers.ROTATE_PHOTOS, WallpaperKind.Photo, rotateTitle))
            addAll(photos)
            addAll(items.filter { it.kind == WallpaperKind.Builtin && it !in featured && (it.id in Wallpapers.FEATURED_BUILTINS || it.id == selected) })
            addAll(items.filter { it.kind == WallpaperKind.Auto })
            // The inputs' pictures last: a choice for a home with a set-top box, not the usual one.
            addAll(items.filter { it.kind == WallpaperKind.Source })
        }
    }
    // The aggregate "in turn" card can disappear at the same time as a deleted item.
    // Prefer the original card on cancel, then a surviving neighbour by id, never by stale index.
    var candidates by remember { mutableStateOf(emptyList<String>()) }
    val restoreId = remember(list, candidates) {
        candidates.firstOrNull { id -> list.any { it.id == id } }
    }
    var note by remember { mutableStateOf<String?>(null) }
    // Held OK on something that cannot go says so under the row, instead of doing nothing.
    var message by remember { mutableStateOf<String?>(null) }
    val builtinNote = stringResource(R.string.wp_remove_builtin)
    // A row clips to its bounds, and the focused card grows by 8%: room on the left for that,
    // with the row moved back by as much so the cards still line up with the titles.
    // The first card leaves composition when scrolled away. Keep the page entry on the
    // row and restore the last card by key, falling back to a placed card after removal.
    LazyRow(
        modifier = Modifier.focusRequester(first).focusRestorer().offset(x = (-10).dp).drawWithContent {
            // Keep the cards out of the phone column on old GPUs (#557), independently of the
            // scroll layer's clip. Leave vertical room for the focused card's 8% zoom.
            val focusRoom = 16.dp.toPx()
            clipRect(top = -focusRoom, bottom = size.height + focusRoom) {
                this@drawWithContent.drawContent()
            }
        },
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 24.dp, top = 6.dp, bottom = 4.dp),
    ) {
        items(list, key = { it.id }) { wp ->
            val hint = wallpaperNote(wp)
            // A picture or a film of the owner's can be taken away; the built-ins, Bing's photo and
            // the films that came with Aerial stay.
            val removable = when (wp.kind) {
                WallpaperKind.Photo -> wp.id != Wallpapers.ROTATE_PHOTOS
                WallpaperKind.Video -> wp.id != Wallpapers.VIDEOS
                else -> false
            }
            WallpaperCard(
                wp,
                firstInRow = wp.id == list.first().id,
                returnFocus = returnFocus.takeIf { wp.id == restoreId },
                onFocused = {
                    note = hint
                    message = null
                },
                onLongPress = {
                    if (removable) {
                        val at = list.indexOf(wp)
                        candidates = listOfNotNull(wp.id, list.getOrNull(at + 1)?.id, list.getOrNull(at - 1)?.id,
                            list.getOrNull(at - 2)?.id, list.first().id)
                        onRemoveAsk(wp)
                    } else message = builtinNote
                },
            )
        }
    }
    Box(Modifier.height(if (Editions.current.custom) 30.dp else 42.dp).padding(start = 4.dp, top = 5.dp)) {
        (message ?: note)?.let { BasicText(it, style = Type.Callout.copy(color = Palette.SecondaryLabel), maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

/** What a wallpaper card is, for the note under the row; null where its picture says it all. */
@Composable
private fun wallpaperNote(wp: Wallpaper): String? = when {
    wp.kind == WallpaperKind.Live -> stringResource(R.string.wp_live)
    wp.id == Wallpapers.VIDEOS -> stringResource(R.string.wp_videos_note)
    wp.kind == WallpaperKind.Video -> stringResource(R.string.wp_video_note)
    wp.kind == WallpaperKind.Source -> stringResource(R.string.wp_source_note)
    wp.id == Wallpapers.LATEST_DAILY -> stringResource(R.string.wp_daily_note)
    wp.id == Wallpapers.ROTATE_PHOTOS -> stringResource(R.string.wp_photos_rotate_note)
    wp.kind == WallpaperKind.Photo -> stringResource(R.string.wp_photo_note)
    wp.kind == WallpaperKind.Auto -> stringResource(R.string.wp_auto_note)
    wp.kind == WallpaperKind.Daily -> wp.caption
    else -> null
}

private val CardCorner = 12.dp

@Composable
private fun WallpaperCard(
    wp: Wallpaper,
    firstInRow: Boolean,
    returnFocus: FocusRequester?,
    onFocused: () -> Unit,
    /** Held OK asks to remove it; null where the card cannot go (see [WallpaperRows]). */
    onLongPress: (() -> Unit)? = null,
) {
    val selected = Wallpapers.selectedId == wp.id
    val accent = controlAccent()
    // A moving wallpaper's card is made again when the frame it stopped on changes, also while the
    // sheet is open: the film stopped as the sheet opened is decoded seconds later (Xiaomi MiTV-MFTR0).
    val picture = if (wp.kind == WallpaperKind.Live || wp.kind == WallpaperKind.Video) Wallpapers.pictureVersion else 0
    // The picture is cut to the card's continuous outline once, at the size it is drawn, so the
    // card is one image draw and nothing is clipped (see SmoothCorners.kt).
    val density = LocalDensity.current
    val compact = Editions.current.custom
    val width = if (compact) 140.dp else 168.dp
    val height = if (compact) 79.dp else 94.dp
    val cardW = with(density) { width.roundToPx() }
    val cardH = with(density) { height.roundToPx() }
    val corner = with(density) { CardCorner.toPx() }
    // Only aggregate cards can change picture when a different library item is added.
    val library = when (wp.id) {
        Wallpapers.LATEST_DAILY, Wallpapers.ROTATE_PHOTOS, Wallpapers.VIDEOS -> Wallpapers.items
        else -> null
    }
    val thumb by produceState<ImageBitmap?>(null, wp, library, picture, cardW, cardH) {
        value = withContext(Dispatchers.Default) {
            Wallpapers.thumbnail(wp.id)?.let { smoothCut(it, cardW, cardH, corner).asImageBitmap() }
        }
    }
    // A held OK opens the question while the key is still down. Waiting for the lift made the hold
    // feel dead, and on some remotes the release landed on whichever dialog button had just focused.
    var heldFrom by remember { mutableStateOf(0L) }
    var longFired by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }
    val holdScope = rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<Job?>(null) }
    fun fireLongPress() {
        if (!hasFocus || heldFrom == 0L || longFired) return
        longFired = true
        Sounds.select()
        onLongPress?.invoke()
    }
    val railLeft = LocalRailFocus.current
    Pressable(
        onClick = { Wallpapers.select(wp.id) },
        focusedScale = 1.08f,
        // The first card is the row's left edge: Left from it is the rail, not a page picked by
        // whatever item happens to sit nearest to the card's height.
        modifier = Modifier.then(if (returnFocus != null) Modifier.focusRequester(returnFocus) else Modifier).focusProperties {
            if (firstInRow) left = railLeft?.invoke() ?: FocusRequester.Cancel
        },
        // A finger held on the card asks as a held OK does (phone or touch screen on the TV).
        onLongPress = onLongPress,
        onKey = { e ->
            if (onLongPress == null) false
            // Old remotes rarely report a held OK as held: their Menu key asks the same question.
            else if (e.nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_MENU) {
                if (e.type == KeyEventType.KeyUp) {
                    Sounds.select()
                    onLongPress()
                }
                true
            } else if (!e.isSelect()) false
            else when (e.type) {
                KeyEventType.KeyDown -> {
                    if (e.nativeKeyEvent.repeatCount == 0) {
                        heldFrom = SystemClock.uptimeMillis()
                        longFired = false
                        holdJob?.cancel()
                        // Remotes that do not auto-repeat still open the question on the hold itself.
                        holdJob = holdScope.launch {
                            delay(500)
                            fireLongPress()
                        }
                    } else if (!longFired && heldFrom > 0 &&
                        SystemClock.uptimeMillis() - heldFrom >= 450
                    ) {
                        holdJob?.cancel()
                        fireLongPress()
                    }
                    // Once the hold fired, consume every repeat so it cannot select the wallpaper.
                    longFired
                }
                KeyEventType.KeyUp -> {
                    holdJob?.cancel()
                    heldFrom = 0
                    val held = longFired
                    longFired = false
                    // The lift belonging to a completed hold is not a fresh OK on the dialog.
                    held
                }
                else -> false
            }
        },
    ) { state ->
        LaunchedEffect(state.focused) {
            hasFocus = state.focused
            if (!state.focused) {
                holdJob?.cancel()
                heldFrom = 0
            }
            if (state.focused) onFocused()
        }
        Column(Modifier.width(width)) {
            Box(
                Modifier
                    .size(width, height)
                    .smoothBackground(if (thumb == null) Palette.Card.copy(alpha = 0.62f) else Color.Transparent, CardCorner)
                    .then(
                        if (state.focused && Palette.accentIsRainbow) {
                            Modifier.smoothBorder(5.dp, Palette.Rainbow, CardCorner)
                        } else {
                            Modifier.smoothBorder(
                                when {
                                    state.focused -> 5.dp
                                    selected -> 3.dp
                                    else -> 1.dp
                                },
                                when {
                                    // A broad near-white focus ring cannot be confused with the chosen
                                    // wallpaper's thinner accent ring. Light panels use their dark accent.
                                    state.focused -> accent
                                    selected -> accent.copy(alpha = 0.65f)
                                    else -> Palette.Hairline
                                },
                                CardCorner,
                            )
                        },
                    ),
            ) {
                thumb?.let {
                    Canvas(Modifier.fillMaxSize()) {
                        drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
                    }
                }
                if (selected) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(accent),
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(Glyph.Check, controlInk(accent), 13.dp) }
                }
                // The aerial wallpaper moves; its card shows the last frame it stopped on.
                if (wp.kind == WallpaperKind.Live || wp.kind == WallpaperKind.Video) {
                    GlyphIcon(Glyph.Play, Color.White, 22.dp, Modifier.align(Alignment.BottomStart).padding(7.dp))
                }
                // An input's picture cannot be copied for a card: its mark over the dark picture.
                if (wp.kind == WallpaperKind.Source) {
                    GlyphIcon(Glyph.Hdmi, Color.White, 34.dp, Modifier.align(Alignment.Center))
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                wp.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Type.Caption.copy(
                    color = if (state.focused) accent else Palette.SecondaryLabel,
                    fontWeight = if (state.focused) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
        }
    }
}

/** Draw outside the content so the indicator never covers a row or intercepts D-pad events. */
@Composable
private fun Modifier.settingsScrollIndicator(scroll: ScrollState): Modifier {
    val ink = Palette.Label
    return drawWithContent {
        drawContent()
        val range = scroll.maxValue
        if (range <= 0 || range == Int.MAX_VALUE) return@drawWithContent
        val width = 2.dp.toPx()
        val x = size.width + 5.dp.toPx()
        val track = size.height - width
        val thumb = (track * size.height / (size.height + range)).coerceAtLeast(14.dp.toPx())
        val start = width / 2 + (track - thumb) * scroll.value / range
        drawLine(ink.copy(.10f), Offset(x, width / 2), Offset(x, track + width / 2), width, StrokeCap.Round)
        drawLine(ink.copy(.52f), Offset(x, start), Offset(x, start + thumb), width, StrokeCap.Round)
    }
}

/** The pages of this sheet, in the order the rail down the left lists them. */
internal enum class SheetSection(val title: Int, val glyph: Glyph) {
    Appearance(R.string.atelier_title, Glyph.Switches),
    Wallpaper(R.string.wp_wallpaper, Glyph.Photo),
    Saver(R.string.sg_gallery, Glyph.Moon),
    Home(R.string.atelier_layout, Glyph.Home),
    Status(R.string.st_status_and_clock, Glyph.Calendar),
    Motion(R.string.atelier_motion, Glyph.Play),
    System(R.string.atelier_system, Glyph.Gear),
}

private enum class SystemTab(val title: Int) {
    Info(R.string.st_section_system), Family(R.string.st_section_family), Phone(R.string.st_section_phone),
}

/** The rail's item for the page on show: Left from a row's first chip lands on it, so the rail is
 * always one press away from the settings it heads (the sheet used to cancel that Left outright). */
private val LocalRailFocus = compositionLocalOf<(() -> FocusRequester?)?> { null }
private val LocalSettingHeight = compositionLocalOf { 51.dp }

/** The highlighted category can differ from the page still visible during D-pad navigation. */
internal fun Modifier.enterSectionOnArrow(horizontalTabs: Boolean, enter: () -> Unit): Modifier {
    val direction = if (horizontalTabs) NativeKeyEvent.KEYCODE_DPAD_DOWN else NativeKeyEvent.KEYCODE_DPAD_RIGHT
    return onPreviewKeyEvent { event ->
        if (event.nativeKeyEvent.keyCode != direction) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) enter()
        true
    }
}

/** One navigation rail for both panel colours. A right press enters the current page. */
@Composable
private fun SheetRail(
    section: SheetSection,
    onPick: (SheetSection) -> Unit,
    railFocuses: Map<SheetSection, FocusRequester>,
    enter: (SheetSection) -> Unit,
) {
    val accent = controlAccent()
    var railActive by remember { mutableStateOf(false) }
    Column(
        Modifier.width(198.dp).fillMaxHeight()
            .onFocusChanged { railActive = it.hasFocus }
            .padding(horizontal = 13.dp, vertical = 18.dp),
    ) {
        BasicText(stringResource(R.string.wp_title), Modifier.padding(start = 12.dp),
            style = Type.LargeTitle.copy(fontSize = 23.sp), maxLines = 1)
        Spacer(Modifier.height(17.dp))
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SheetSection.entries.forEach { page ->
                val item = railFocuses.getValue(page)
                val selected = section == page
                Pressable(
                    onClick = { enter(page) },
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                        .onFocusChanged { if (it.isFocused) onPick(page) }
                        .enterSectionOnArrow(horizontalTabs = false) { enter(page) }
                        .focusProperties { left = FocusRequester.Cancel },
                    focusRequester = item, focusedScale = 1.025f,
                ) { state ->
                    val fg = when {
                        state.focused -> controlInk(accent)
                        selected && !railActive -> accent
                        else -> Palette.Label
                    }
                    val bg = when {
                        state.focused -> accent
                        selected && !railActive -> accent.copy(alpha = .14f)
                        else -> Color.Transparent
                    }
                    Row(Modifier.fillMaxSize().background(bg, RoundedCornerShape(13.dp)).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        GlyphIcon(page.glyph, fg, 18.dp)
                        Spacer(Modifier.width(10.dp))
                        BasicText(stringResource(page.title), Modifier.weight(1f), style = Type.Body.copy(color = fg),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (state.focused) GlyphIcon(Glyph.ChevronRight, fg, 13.dp)
                    }
                }
            }
        }
    }
}

/** The summary is a single focus target. The studio owns all editors and its preview session. */
@Composable
private fun StudioEntry(first: FocusRequester, onStudio: () -> Unit) {
    val look = appliedLook()
    val rail = LocalRailFocus.current
    val tint = controlAccent()
    Pressable(
        onClick = onStudio, focusRequester = first, focusedScale = 1f,
        modifier = Modifier.fillMaxWidth().height(112.dp).focusProperties {
            left = rail?.invoke() ?: FocusRequester.Cancel
            right = FocusRequester.Cancel
        },
    ) { state ->
        val focused = state.focused
        val ink = Palette.Label
        val button = if (focused) controlInk(tint) else tint
        val wash = Brush.horizontalGradient(listOf(tint.copy(if (focused) .21f else .09f), ink.copy(.035f)))
        Row(
            Modifier.fillMaxSize()
                .background(wash, RoundedCornerShape(16.dp))
                .smoothBorder(if (focused) 2.dp else 1.dp, if (focused) tint else Palette.Hairline, 16.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.background(if (focused) tint else tint.copy(.14f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(stringResource(R.string.sofa_studio), style = Type.Body.copy(color = button))
                    Spacer(Modifier.width(6.dp))
                    GlyphIcon(Glyph.ChevronRight, button, 14.dp)
                }
                BasicText(listOf(look.outline.label, look.material.label, look.focusStyle.label)
                    .map { stringResource(it) }.joinToString("  ·  "),
                    style = Type.Callout.copy(color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(stringResource(R.string.look_studio_hint), style = Type.Caption.copy(color = ink.copy(.8f)),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            LookPlatePreview(look.outline, look.material, Modifier.width(286.dp).height(84.dp), sample = look)
        }
    }
}

@Composable
private fun PanelTintRow(note: (String?) -> Unit) {
    val rail = LocalRailFocus.current
    val chosen = PanelTone.fromId(AerialSettings.accentTheme)
    val selected = remember { FocusRequester() }
    var hover by remember { mutableStateOf<PanelTone?>(null) }
    val hint = stringResource((hover ?: chosen).label) + "  ·  " + stringResource(R.string.atelier_hint)
    SettingRow(R.string.look_tint, hint, note) {
        Row(Modifier.focusProperties { onEnter = { selected.requestFocus() } }.focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            PanelTone.entries.forEachIndexed { i, tone ->
                val brush = remember(tone) {
                    if (tone == PanelTone.Rainbow) Brush.linearGradient(Palette.Rainbow)
                    else Brush.linearGradient(listOf(tone.bright, tone.bright, tone.deep))
                }
                Pressable(
                    onClick = { AerialSettings.chooseAccentTheme(tone.id) },
                    focusRequester = if (chosen == tone) selected else null,
                    modifier = Modifier.size(34.dp).onFocusChanged {
                        if (it.isFocused) hover = tone else if (hover == tone) hover = null
                    }.focusProperties {
                        if (i == 0) left = rail?.invoke() ?: FocusRequester.Cancel
                        if (i == PanelTone.entries.lastIndex) right = FocusRequester.Cancel
                    },
                    label = stringResource(tone.label),
                ) { state ->
                    Box(Modifier.fillMaxSize()
                        .smoothBorder(2.dp, if (state.focused) Palette.Label else Color.Transparent, 11.dp),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(26.dp).background(brush, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center) {
                            if (chosen == tone) GlyphIcon(Glyph.Check, Color(0xFF092039), 16.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: Int, subtitle: Int? = null) {
    BasicText(
        stringResource(title),
        style = Type.LargeTitle.copy(fontSize = 22.sp),
        modifier = Modifier.padding(start = 0.dp),
    )
    if (subtitle != null) {
        Spacer(Modifier.height(5.dp))
        BasicText(
            stringResource(subtitle),
            style = Type.Callout.copy(color = Palette.SecondaryLabel),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Spacer(Modifier.height(12.dp))
}

/**
 * A heading over one card inside a section, as tvOS Settings separates the cards of one page: the
 * section says what the page is about, this says what this card holds. The first card of a section
 * takes none — it follows the section title directly.
 */
@Composable
private fun GroupTitle(title: Int) {
    Spacer(Modifier.height(20.dp))
    BasicText(
        stringResource(title),
        style = Type.Callout.copy(color = Palette.SecondaryLabel),
        modifier = Modifier.padding(start = 18.dp),
    )
    Spacer(Modifier.height(8.dp))
}

/**
 * A card of setting rows, as in tvOS Settings, with one note under it: the focused row's, or
 * [note] when the row has none or focus is elsewhere. The note keeps two lines of room so the
 * sheet does not shift as focus moves.
 */
@Composable
private fun Group(note: String? = null, rows: @Composable ColumnScope.(note: (String?) -> Unit) -> Unit) {
    var focusedNote by remember { mutableStateOf<String?>(null) }
    var inside by remember { mutableStateOf(false) }
    var height by remember { mutableStateOf(0f) }
    // A focused row asks the sheet to show it from its top down to the group's note: the
    // screensaver's group sits at the sheet's bottom, and showing the row alone (on TV, Compose
    // keeps a focused row about a third down) left the quality's note below the screen. One
    // request, so the sheet scrolls once; a second scroll after the focus's own made the sheet
    // jump back and forth on every press (TCL MT5879).
    val withNote = remember {
        @OptIn(ExperimentalFoundationApi::class)
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect) =
                Rect(localRect.left, localRect.top, localRect.right, maxOf(localRect.bottom, height))
            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
        }
    }
    @OptIn(ExperimentalFoundationApi::class)
    Column(if (Editions.current.custom) Modifier.fillMaxWidth()
        else Modifier.fillMaxWidth().onSizeChanged { height = it.height.toFloat() }.bringIntoViewResponder(withNote)) {
        Column(
            Modifier
                .fillMaxWidth()
                // A touch more lift than before and a softer corner: with cards now separated by
                // their own headings, the card itself can read as one piece of glass.
                .smoothBackground(Palette.Label.copy(alpha = if (Palette.lightPanels) .055f else .08f), 14.dp)
                .smoothBorder(1.dp, Palette.Hairline, 14.dp)
                .onFocusChanged { inside = it.hasFocus },
        ) { rows { focusedNote = it } }
        Box(Modifier.height(38.dp).padding(start = 16.dp, top = 7.dp)) {
            (if (inside) focusedNote ?: note else note)?.let {
                BasicText(it, style = Type.Caption.copy(color = Palette.Label.copy(.78f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * One row: the setting's name on the left, its control on the right, a hairline above all but the first.
 * The note follows [hint] while the row has focus: a hint that describes one option changes as
 * focus moves along the chips or a chip is chosen (issue #1782: it stayed the one from when the
 * row took focus).
 */
@Composable
private fun SettingRow(
    label: Int,
    hint: String?,
    note: (String?) -> Unit,
    first: Boolean = false,
    height: Dp = LocalSettingHeight.current,
    control: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = controlAccent()
    val themed = Editions.current.custom
    LaunchedEffect(focused, hint) { if (focused) note(hint) }
    if (!first) Box(Modifier.padding(start = 18.dp).fillMaxWidth().height(1.dp).background(Palette.Hairline))
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .padding(start = if (themed) 11.dp else 18.dp, end = 10.dp)
            .onFocusChanged {
                // At once as well, so the row above's note does not show for a frame under this row.
                if (it.hasFocus && !focused) note(hint)
                focused = it.hasFocus
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val title = stringResource(label)
        BasicText(
            title,
            style = Type.Body.copy(color = if (focused) accent else Palette.Label,
                fontSize = if (themed) 14.sp else Type.Body.fontSize,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal),
            modifier = if (themed) Modifier.width(when {
                !Editions.current.side -> 172.dp
                title.length <= 4 -> 70.dp
                else -> 110.dp
            }) else Modifier.weight(1f),
            maxLines = if (themed) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
        if (themed) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) { control() }
        } else control()
    }
}

/**
 * A row of chips for one of a few values. With [hintOf], the note is the focused chip's (the
 * chosen one's before a chip has focus), not one for the row.
 */
@Composable
private fun <T> Choices(
    label: Int,
    hint: String?,
    note: (String?) -> Unit,
    options: List<Pair<T, Any>>,
    current: T,
    choose: (T) -> Unit,
    first: Boolean = false,
    hintOf: (@Composable (T) -> String?)? = null,
    focusRequester: FocusRequester? = null,
    /** Narrower chips, for a row that offers more than three values. */
    compact: Boolean = false,
    /** Chips per line; more than one line when the row offers many values. */
    perLine: Int = 0,
) {
    var focusedValue by remember { mutableStateOf<T?>(null) }
    val rowHint = if (hintOf != null) hintOf(focusedValue ?: current) else hint
    val lines = if (perLine > 0) options.chunked(perLine) else listOf(options)
    SettingRow(
        label, rowHint, note, first,
        height = if (lines.size > 1) 44.dp * lines.size + 8.dp * (lines.size - 1) + 18.dp else LocalSettingHeight.current,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var seen = 0
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (Editions.current.side) 4.dp else 10.dp)) {
                    line.forEachIndexed { inLine, (value, text) ->
                        val index = seen + inLine
                        Chip(
                            if (text is Int) stringResource(text) else text.toString(),
                            on = current == value,
                            onFocused = if (hintOf != null) ({ focusedValue = value }) else null,
                            rowStart = inLine == 0,
                            focusRequester = if (index == 0) focusRequester else null,
                            rowEnd = inLine == line.lastIndex,
                            compact = compact,
                        ) { choose(value) }
                    }
                }
                seen += line.size
            }
        }
    }
}

/** Parental PIN on or off; either way goes through the PIN pad (issue #10). */
@Composable
private fun PinChoice(onPin: (on: Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false to R.string.st_pin_off, true to R.string.st_pin_on).forEachIndexed { index, (on, label) ->
            Chip(
                stringResource(label), on = AerialSettings.pinSet == on,
                rowStart = index == 0, rowEnd = index == 1,
            ) {
                if (AerialSettings.pinSet != on) onPin(on)
            }
        }
    }
}

/** Where the weather is for and what it is now. The city is set on the phone page. */
@Composable
private fun WeatherValue() {
    val w = Weather.now
    val place = Weather.place
    val kind = w?.let {
        stringResource(
            when (it.kind) {
                WeatherKind.Clear -> R.string.wx_clear
                WeatherKind.PartlyCloudy -> R.string.wx_partly_cloudy
                WeatherKind.Cloudy -> R.string.wx_cloudy
                WeatherKind.Fog -> R.string.wx_fog
                WeatherKind.Rain -> R.string.wx_rain
                WeatherKind.Snow -> R.string.wx_snow
                WeatherKind.Thunder -> R.string.wx_thunder
            },
        )
    }
    BasicText(
        if (w != null) listOfNotNull(place, stringResource(R.string.weather_temperature, w.celsius) + " $kind").joinToString(" · ") else stringResource(R.string.wp_weather_none),
        style = Type.Body.copy(color = Palette.SecondaryLabel),
        modifier = Modifier.padding(end = 8.dp),
    )
}

/** A pill to pick one of a few options: a check on the chosen one, white when focused. */
@Composable
private fun Chip(
    label: String,
    on: Boolean,
    onFocused: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    compact: Boolean = false,
    rowStart: Boolean = false,
    rowEnd: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val rail = LocalRailFocus.current
    Pressable(
        onClick = onClick, focusRequester = focusRequester, focusedScale = 1.06f,
        // Left is not cancelled on a row's first chip: the rail is where it should go.
        modifier = modifier.focusProperties {
            if (rowStart) left = rail?.invoke() ?: FocusRequester.Cancel
            if (rowEnd) right = FocusRequester.Cancel
        },
    ) { state ->
        if (onFocused != null) LaunchedEffect(state.focused) { if (state.focused) onFocused() }
        val accent = controlAccent()
        val fg = when {
            state.focused -> controlInk(accent)
            on -> accent
            else -> Palette.Label
        }
        val bg = when {
            state.focused -> accent
            on -> accent.copy(alpha = .15f)
            else -> Color.Transparent
        }
        Row(
            Modifier.background(bg, RoundedCornerShape(if (Editions.current.custom) 20.dp else 11.dp)).height(36.dp)
                .padding(horizontal = when {
                    Editions.current.side && compact -> 5.dp
                    Editions.current.side -> 7.dp
                    Editions.current.custom -> 9.dp
                    compact -> 12.dp
                    else -> 15.dp
                }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (on) GlyphIcon(Glyph.Check, fg, 13.dp)
            BasicText(label, maxLines = 1, softWrap = false,
                style = Type.Body.copy(color = fg, fontSize = if (Editions.current.custom) 14.sp else Type.Body.fontSize,
                    fontWeight = if (state.focused) FontWeight.SemiBold else FontWeight.Normal))
        }
    }
}

/**
 * Asked before a wallpaper of the owner's is deleted, over the sheet. Cancel sits first and holds
 * the focus: the remote's Back and a stray OK both leave the picture where it is.
 */
@Composable
private fun RemoveWallpaperDialog(wp: Wallpaper, onCancel: () -> Unit, onRemove: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    val removeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Two frames: the card's hold has finished and the dialog's focusables are attached.
        withFrameNanos { }
        withFrameNanos { }
        runCatching { cancelFocus.requestFocus() }
    }
    BackHandler(onBack = onCancel)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).consumeTaps(),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(520.dp).smoothBackground(Palette.Glass, 18.dp).padding(28.dp)) {
            BasicText(stringResource(R.string.wp_remove_title), style = Type.Headline)
            Spacer(Modifier.height(10.dp))
            BasicText(
                wp.title,
                style = Type.Body.copy(color = Palette.SecondaryLabel),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            BasicText(stringResource(R.string.wp_remove_hint), style = Type.Caption.copy(color = Palette.TertiaryLabel), maxLines = 2)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogChip(
                    stringResource(R.string.wp_cancel), danger = false, rowStart = true,
                    focusRequester = cancelFocus, rightFocus = removeFocus, onClick = onCancel,
                )
                DialogChip(
                    stringResource(R.string.wp_remove), danger = true, rowEnd = true,
                    focusRequester = removeFocus, leftFocus = cancelFocus, onClick = onRemove,
                )
            }
        }
    }
}

/** One answer of the question above: red for the one that deletes. */
@Composable
private fun DialogChip(
    label: String,
    danger: Boolean,
    rowStart: Boolean = false,
    rowEnd: Boolean = false,
    focusRequester: FocusRequester? = null,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onClick: () -> Unit,
) {
    Pressable(
        onClick = onClick,
        focusRequester = focusRequester,
        focusedScale = 1.05f,
        modifier = Modifier.focusProperties {
            if (rowStart) left = FocusRequester.Cancel
            if (rowEnd) right = FocusRequester.Cancel
            // The two answers are an explicit loop-free pair; Up/Down must not fall through to
            // the still-focusable wallpaper sheet behind this modal question.
            if (leftFocus != null) left = leftFocus
            if (rightFocus != null) right = rightFocus
            up = FocusRequester.Cancel
            down = FocusRequester.Cancel
        },
    ) { state ->
        val focus by animateFloatAsState(if (state.focused) 1f else 0f, tween(140, easing = Motion.EaseOut), label = "dialog-focus")
        val fg = when {
            state.focused -> if (danger) Color.White else Palette.OnFocus
            danger -> Palette.Red
            else -> Palette.Label
        }
        Row(
            Modifier.glassPill(focus = focus, tint = if (danger) Palette.Red else Color.White).height(40.dp).padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { BasicText(label, style = Type.Body.copy(color = fg)) }
    }
}

/** A pill that does something rather than choosing a value: white when focused, a glyph after its label. */
@Composable
private fun ActionChip(label: String, glyph: Glyph, onClick: () -> Unit, focusRequester: FocusRequester? = null) {
    val rail = LocalRailFocus.current
    Pressable(
        onClick = onClick, focusRequester = focusRequester, focusedScale = 1.06f,
        modifier = Modifier.focusProperties {
            // A row whose only control is this pill: Left reaches the rail from it.
            left = rail?.invoke() ?: FocusRequester.Cancel
            right = FocusRequester.Cancel
        },
    ) { state ->
        val accent = controlAccent()
        val fg = if (state.focused) controlInk(accent) else Palette.Label
        Row(
            Modifier.background(if (state.focused) accent else Palette.Label.copy(.08f), RoundedCornerShape(11.dp))
                .height(36.dp)
                .padding(start = 20.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText(label, style = Type.Body.copy(color = fg))
            GlyphIcon(glyph, fg, 18.dp)
        }
    }
}

@Composable
private fun ScreensaverChoice(onFocusMode: (ScreensaverMode) -> Unit) {
    // Standby only where the guard can put the TV to sleep (issue #1436), or still chosen.
    val sleep = remember { HomeGuardService.canSleep } || Wallpapers.screensaver == ScreensaverMode.Sleep
    val modes = ScreensaverMode.entries.filter { sleep || it != ScreensaverMode.Sleep }
    Row(horizontalArrangement = Arrangement.spacedBy(if (Editions.current.side) 3.dp else 8.dp)) {
        modes.forEachIndexed { index, mode ->
            Chip(
                stringResource(mode.title), on = Wallpapers.screensaver == mode, compact = true,
                onFocused = { onFocusMode(mode) },
                rowStart = index == 0, rowEnd = index == modes.lastIndex,
            ) { Wallpapers.chooseScreensaver(mode) }
        }
    }
}

/**
 * The code that opens the same settings on a phone, on a page of its own: it is found where every
 * other page is, and it never stands in the way of the settings beside it.
 */
@Composable
private fun PhonePage(url: String?, qr: ImageBitmap?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(if (Editions.current.custom) 144.dp else 212.dp).smoothBackground(Color.White, 20.dp).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (qr != null) {
                Image(qr, contentDescription = null, contentScale = ContentScale.Fit, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize())
            } else {
                GlyphIcon(Glyph.Offline, Color.Black.copy(alpha = 0.35f), 40.dp)
            }
        }
        Spacer(Modifier.width(if (Editions.current.custom) 14.dp else 30.dp))
        Column(Modifier.weight(1f)) {
            BasicText(
                stringResource(if (url != null) R.string.wp_phone_title else R.string.wp_phone_offline),
                style = Type.Headline.copy(fontSize = 18.sp),
            )
            if (url != null) {
                Spacer(Modifier.height(10.dp))
                BasicText(
                    stringResource(R.string.wp_phone_body),
                    style = Type.Caption.copy(color = Palette.SecondaryLabel, lineHeight = 20.sp),
                    maxLines = 4,
                )
                Spacer(Modifier.height(14.dp))
                // The whole address, token and all, to type into a computer's browser.
                BasicText(url.removePrefix("http://"), style = Type.Body.copy(fontSize = 15.sp), maxLines = 2)
            }
        }
    }
}

/**
 * Control Center's Clean drops every retained personalization page except the one on screen.
 * [epoch] is read by [RetainedSectionHost]; a bump starts a fresh cache, so the other pages are
 * disposed while the current page stays composed and the next opening does not go blank.
 */
object PersonalizationCache {
    var epoch by mutableStateOf(0)
        private set

    fun clear() {
        epoch++
    }
}

/** Current page plus the two most recently visited ones; older pages are composed again on demand. */
private const val RETAINED_PAGES = 3

private class RetainedPages(private val max: Int = RETAINED_PAGES) {
    private val order = LinkedHashSet<SheetSection>()

    /** Marks [page] as the most recently used and returns the pages still worth keeping. */
    fun touch(page: SheetSection): List<SheetSection> {
        order.remove(page)
        order.add(page)
        while (order.size > max) order.remove(order.first())
        return order.toList()
    }
}

/**
 * One page at a time, with the most recent pages kept composed.
 *
 * The old sheet put the six pages in one scrolling Column behind six `if (section == ...)`
 * branches: turning the rail towards another page tore the old page down and composed the new
 * one from scratch, then did it again on the way back. Here the current page and the two most
 * recently visited ones keep their own subcomposition (and their own scroll position); only the
 * current page is measured and placed. A fourth page evicts the least recently used one.
 */
@Composable
private fun RetainedSectionHost(
    current: SheetSection,
    modifier: Modifier = Modifier,
    content: @Composable (SheetSection, Boolean) -> Unit,
) {
    val epoch = PersonalizationCache.epoch
    // A clean keeps only the current page.
    val retained = remember(epoch) { RetainedPages() }
    val pages = retained.touch(current)
    SubcomposeLayout(modifier) { constraints ->
        var currentPlaceable: Placeable? = null
        pages.forEach { page ->
            val placeable = subcompose(page) { content(page, page == current) }.first()
            // Keep the hidden pages composed, but do not measure or place them: their layout
            // costs nothing until they are current again.
            if (page == current) currentPlaceable = placeable.measure(constraints)
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            currentPlaceable?.place(0, 0)
        }
    }
}
