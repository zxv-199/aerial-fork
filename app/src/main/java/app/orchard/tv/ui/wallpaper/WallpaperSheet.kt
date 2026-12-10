package app.orchard.tv.ui.wallpaper

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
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
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.update.Updates
import app.orchard.tv.guard.HomeGuardService
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockHours
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.UiSounds
import app.orchard.tv.settings.Effects
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.components.LocalControlsFocusable
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.dismissOnTap
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.glassPill
import app.orchard.tv.ui.components.liquidGlass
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
import androidx.compose.ui.geometry.Size

/**
 * Wallpaper and screensaver, chosen on the TV. A sheet rises from the bottom and leaves the top of
 * the screen showing Home, so a new wallpaper can be seen the moment it is chosen. A QR code on the
 * right opens the same settings on a phone, where sending photos is easy.
 */
@Composable
fun WallpaperSheet(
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
    /** The sheet is all the way in (true) or not: Home need not draw under it then ([SheetCovers]). */
    onSettled: (Boolean) -> Unit = {},
    /** Draw the closed sheet once, nearly clear, so that its first opening is not its first draw (HomeScreen). */
    warm: Boolean = false,
) {
    val context = LocalContext.current
    val hiddenAppsFocus = remember { FocusRequester() }
    val localFocus = remember { FocusRequester() }
    var localOpen by remember { mutableStateOf(false) }
    // The picture or film asked to be removed, while the question stands.
    var removing by remember { mutableStateOf<Wallpaper?>(null) }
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
    LaunchedEffect(settled) { onSettled(settled) }

    // Back from the TV's folders to the row that opened them.
    var localWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(localOpen) {
        if (localOpen) localWasOpen = true
        else if (localWasOpen) {
            withFrameNanos { }
            runCatching { localFocus.requestFocus() }
        }
    }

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

    // The sheet as it opens, or (takeFocus false) drawn once nearly clear for the warm-up.
    val sheet: @Composable (takeFocus: Boolean) -> Unit = { takeFocus ->
        val railFocuses = remember { mutableStateMapOf<SheetSection, FocusRequester>() }
        val pageFirst = remember { FocusRequester() }
        // Whether the page's settings have the focus, so Back knows which side it is leaving.
        var pageHasFocus by remember { mutableStateOf(false) }
        var section by remember { mutableStateOf(SheetSection.Wallpaper) }
        CompositionLocalProvider(
            LocalRailFocus provides { railFocuses[section] },
            LocalSheetFocusable provides visible,
        ) {
        Row(
            Modifier
                .fillMaxSize()
                .consumeTaps()
                .background(Palette.Ink.copy(alpha = AerialSettings.panelAlpha))
                .padding(start = 36.dp, end = 36.dp, top = 28.dp, bottom = 24.dp),
        ) {
            val scope = rememberCoroutineScope()
            // Focus moves across the rail faster than a page can be built. Wait for it to
            // rest before turning the page, so crossing three items builds one page, not three.
            val pendingPick = remember { arrayOfNulls<Job>(1) }
            val pickSection: (SheetSection) -> Unit = { page ->
                pendingPick[0]?.cancel()
                pendingPick[0] = scope.launch {
                    delay(140)
                    if (section != page) section = page
                }
            }
            // The page takes the focus once, when the sheet opens on its first page. Coming back
            // to that page from the rail must leave the rail the focus, or Back could never reach
            // the first page's item.
            var openingFocus by remember { mutableStateOf(false) }
            // Opening on the hidden apps opens the page they are kept on, not the first one.
            LaunchedEffect(visible, focusTarget) {
                pendingPick[0]?.cancel()
                if (visible) {
                    section = if (focusTarget == WallpaperFocus.HiddenApps) SheetSection.Family else SheetSection.Wallpaper
                    openingFocus = focusTarget == WallpaperFocus.Default
                }
            }
            LaunchedEffect(openingFocus) {
                if (!openingFocus) return@LaunchedEffect
                // The page asks for the focus on the first frame; clear the one-shot after it.
                withFrameNanos { }
                withFrameNanos { }
                openingFocus = false
            }
            // A heading per page down the left, that page's settings on the right: one page at a
            // time, as tvOS Settings does, in place of one long column scrolled end to end.
            // The rail scrolls on its own: the sheet is only 360dp tall, and with the title over it
            // the last page (About) came out below the bottom edge — unreachable by any pointer,
            // and a phone could not drag it into view either.
            val uiStyle = AerialSettings.uiStyle
            // Back walks out the way focus came in: the settings on the right return to the rail's
            // current page, a later page returns to the first one, and the first one closes the
            // sheet to Control Center. It never shuts a page the owner is still reading.
            BackHandler(enabled = visible) {
                pendingPick[0]?.cancel()
                val first = SheetSection.entries.first()
                when {
                    uiStyle == AerialSettings.UI_TABS -> onDismiss()
                    pageHasFocus -> railFocuses[section]?.let { runCatching { it.requestFocus() } }
                    section != first -> {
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
            val railScroll = rememberScrollState()
            if (uiStyle != AerialSettings.UI_TABS) {
                SheetRail(
                    style = uiStyle,
                    section = section,
                    onPick = pickSection,
                    railScroll = railScroll,
                    railFocuses = railFocuses,
                    pageFirst = pageFirst,
                )
                Spacer(Modifier.width(if (uiStyle == AerialSettings.UI_SIDEBAR) 26.dp else 24.dp))
            }
            Box(Modifier.weight(1f).fillMaxHeight().onFocusChanged {
                pageHasFocus = it.hasFocus
            }) {
            if (uiStyle == AerialSettings.UI_TABS) {
                SheetTabs(
                    section = section,
                    onPick = pickSection,
                    railFocuses = railFocuses,
                    pageFirst = pageFirst,
                )
            }
            RetainedSectionHost(
                current = section,
                modifier = Modifier.fillMaxWidth().fillMaxHeight()
                    .padding(top = if (uiStyle == AerialSettings.UI_TABS) 136.dp else 0.dp),
            ) { page, active ->
                CompositionLocalProvider(
                    LocalSheetFocusable provides (visible && active),
                    LocalControlsFocusable provides (visible && active),
                ) {
                val pageScroll = remember { ScrollState(0) }
                LaunchedEffect(active) { if (active) pageScroll.scrollTo(0) }
                Column(
                    Modifier.fillMaxSize()
                        .verticalScroll(pageScroll).latestBringIntoView(pageScroll),
                ) {
                if (page == SheetSection.Wallpaper) {
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.wp_wallpaper, R.string.wp_wallpaper_hint)
                WallpaperRows(takeFocus && openingFocus, onRemoveAsk = { removing = it })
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
                                if (!shown) localOpen = true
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
                GroupTitle(R.string.wp_screensaver)
                Group { note ->
                    var focusedMode by remember { mutableStateOf<ScreensaverMode?>(null) }
                    val mode = focusedMode ?: Wallpapers.screensaver
                    SettingRow(
                        R.string.ss_kind,
                        when {
                            mode == ScreensaverMode.Videos -> stringResource(R.string.ss_videos_hint)
                            mode == ScreensaverMode.System -> stringResource(R.string.ss_system_hint)
                            mode == ScreensaverMode.Sleep -> stringResource(R.string.ss_sleep_hint)
                            mode == Wallpapers.screensaver && Wallpapers.screensaverFollows -> stringResource(R.string.ss_follow_hint)
                            else -> null
                        },
                        note, first = true,
                    ) {
                        ScreensaverChoice(onStartScreensaver, onFocusMode = { focusedMode = it }, firstFocus = null)
                    }
                    val qualities = remember { AerialFormats.supported(context) }
                    if (qualities.size > 1) {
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
                }

                }
                if (page == SheetSection.Appearance) {
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.st_appearance, R.string.st_appearance_hint)
                Group { note ->
                    // The two whole looks first: each picks the page layout, the ground and the
                    // accent together. The rows below still fine-tune either of them.
                    Choices(
                        R.string.st_look_style, stringResource(R.string.st_look_style_hint), note,
                        listOf(
                            AerialSettings.LOOK_CONSOLE to R.string.st_look_console,
                            AerialSettings.LOOK_NATURAL to R.string.st_look_natural,
                        ),
                        AerialSettings.lookStyle, AerialSettings::chooseLookStyle,
                        first = true, focusRequester = pageFirst, compact = true, perLine = 2,
                    )
                    Choices(
                        R.string.st_accent_theme, stringResource(R.string.st_accent_theme_hint), note,
                        listOf(
                            AerialSettings.ACCENT_GREEN to R.string.st_accent_green,
                            AerialSettings.ACCENT_ICE to R.string.st_accent_ice,
                            AerialSettings.ACCENT_GOLD to R.string.st_accent_gold,
                            AerialSettings.ACCENT_VIOLET to R.string.st_accent_violet,
                            AerialSettings.ACCENT_RAINBOW to R.string.st_accent_rainbow,
                        ),
                        AerialSettings.accentTheme, AerialSettings::chooseAccentTheme,
                        compact = true, perLine = 5,
                        swatches = mapOf(
                            AerialSettings.ACCENT_GREEN to SolidColor(Color(0xFF48E58A)),
                            AerialSettings.ACCENT_ICE to SolidColor(Color(0xFF67CFFF)),
                            AerialSettings.ACCENT_GOLD to SolidColor(Color(0xFFFFC66E)),
                            AerialSettings.ACCENT_VIOLET to SolidColor(Color(0xFFC7A0FF)),
                            AerialSettings.ACCENT_RAINBOW to Brush.horizontalGradient(Palette.Rainbow),
                        ),
                    )
                }

                GroupTitle(R.string.st_group_interface)
                Group { note ->
                    Choices(
                        R.string.st_panel_style, stringResource(R.string.st_panel_style_hint), note,
                        listOf(
                            AerialSettings.PANEL_CLEAR to R.string.st_panel_clear,
                            AerialSettings.PANEL_BALANCED to R.string.st_panel_balanced,
                            AerialSettings.PANEL_SOLID to R.string.st_panel_solid,
                            AerialSettings.PANEL_OPAQUE to R.string.st_panel_opaque,
                        ),
                        AerialSettings.panelStyle, AerialSettings::choosePanelStyle,
                        compact = true, perLine = 4,
                    )
                    // Two page layouts: the console rail, and the light sidebar with a brand block.
                    Choices(
                        R.string.st_ui_style, stringResource(R.string.st_ui_style_hint), note,
                        listOf(
                            AerialSettings.UI_CONSOLE to R.string.st_ui_console,
                            AerialSettings.UI_SIDEBAR to R.string.st_ui_sidebar,
                        ),
                        AerialSettings.uiStyle, AerialSettings::chooseUiStyle,
                        compact = true, perLine = 2,
                    )
                    Choices(
                        R.string.st_icon_style, stringResource(R.string.st_icon_style_hint), note,
                        listOf(
                            AerialSettings.ICON_NATIVE to R.string.st_icon_native,
                            AerialSettings.ICON_ROUNDED to R.string.st_icon_rounded,
                            AerialSettings.ICON_NEON to R.string.st_icon_neon,
                            AerialSettings.ICON_PORCELAIN to R.string.st_icon_porcelain,
                            AerialSettings.ICON_CRYSTAL to R.string.st_icon_crystal,
                            AerialSettings.ICON_FLOAT to R.string.st_icon_float,
                        ),
                        AerialSettings.iconStyle, AerialSettings::chooseIconStyle,
                        compact = true, perLine = 6,
                    )
                }

                GroupTitle(R.string.st_group_focus)
                Group { note ->
                    Choices(
                        R.string.st_focus_style, null, note,
                        listOf(
                            FocusStyle.Underline to R.string.st_focus_underline,
                            FocusStyle.Particles to R.string.st_focus_particles,
                            FocusStyle.Neon to R.string.st_focus_neon,
                            FocusStyle.Aurora to R.string.st_focus_aurora,
                            FocusStyle.Pulse to R.string.st_focus_pulse,
                            FocusStyle.Corners to R.string.st_focus_corners,
                            FocusStyle.Comet to R.string.st_focus_comet,
                            FocusStyle.Ripple to R.string.st_focus_ripple,
                            FocusStyle.Prism to R.string.st_focus_prism,
                            FocusStyle.Wave to R.string.st_focus_wave,
                            FocusStyle.Nebula to R.string.st_focus_nebula,
                            FocusStyle.Halo to R.string.st_focus_halo,
                            FocusStyle.Sparkle to R.string.st_focus_sparkle,
                            FocusStyle.Voltage to R.string.st_focus_voltage,
                            FocusStyle.Bloom to R.string.st_focus_bloom,
                            FocusStyle.Spectrum to R.string.st_focus_spectrum,
                            FocusStyle.Holo to R.string.st_focus_holo,
                        ),
                        AerialSettings.focusStyle, AerialSettings::chooseFocusStyle, first = true,
                        compact = true, perLine = 4,
                        hintOf = {
                            stringResource(
                                when (it) {
                                    FocusStyle.Particles -> R.string.st_focus_particles_hint
                                    FocusStyle.Neon -> R.string.st_focus_neon_hint
                                    FocusStyle.Aurora -> R.string.st_focus_aurora_hint
                                    FocusStyle.Pulse -> R.string.st_focus_pulse_hint
                                    FocusStyle.Corners -> R.string.st_focus_corners_hint
                                    FocusStyle.Comet -> R.string.st_focus_comet_hint
                                    FocusStyle.Ripple -> R.string.st_focus_ripple_hint
                                    FocusStyle.Prism -> R.string.st_focus_prism_hint
                                    FocusStyle.Wave -> R.string.st_focus_wave_hint
                                    FocusStyle.Nebula -> R.string.st_focus_nebula_hint
                                    FocusStyle.Halo -> R.string.st_focus_halo_hint
                                    FocusStyle.Sparkle -> R.string.st_focus_sparkle_hint
                                    FocusStyle.Voltage -> R.string.st_focus_voltage_hint
                                    FocusStyle.Bloom -> R.string.st_focus_bloom_hint
                                    FocusStyle.Spectrum -> R.string.st_focus_spectrum_hint
                                    FocusStyle.Holo -> R.string.st_focus_holo_hint
                                    else -> R.string.st_focus_underline_hint
                                },
                            )
                        },
                    )
                    Choices(
                        R.string.st_focus_accent, stringResource(R.string.st_focus_accent_hint), note,
                        listOf(
                            AerialSettings.FOCUS_PASTEL to R.string.st_focus_accent_pastel,
                            AerialSettings.FOCUS_ICE to R.string.st_focus_accent_ice,
                            AerialSettings.FOCUS_NEON to R.string.st_focus_accent_neon,
                            AerialSettings.FOCUS_SUNSET to R.string.st_focus_accent_sunset,
                            AerialSettings.FOCUS_MINT to R.string.st_focus_accent_mint,
                            AerialSettings.FOCUS_VIOLET to R.string.st_focus_accent_violet,
                            AerialSettings.FOCUS_ROSE to R.string.st_focus_accent_rose,
                            AerialSettings.FOCUS_CHAMPAGNE to R.string.st_focus_accent_champagne,
                            AerialSettings.FOCUS_CYAN to R.string.st_focus_accent_cyan,
                            AerialSettings.FOCUS_MAGENTA to R.string.st_focus_accent_magenta,
                            AerialSettings.FOCUS_LIME to R.string.st_focus_accent_lime,
                            AerialSettings.FOCUS_BLUE to R.string.st_focus_accent_blue,
                            AerialSettings.FOCUS_LASER to R.string.st_focus_accent_laser,
                            AerialSettings.FOCUS_LAVA to R.string.st_focus_accent_lava,
                            AerialSettings.FOCUS_AURORA to R.string.st_focus_accent_aurora,
                            AerialSettings.FOCUS_CANDY to R.string.st_focus_accent_candy,
                            AerialSettings.FOCUS_RAINBOW to R.string.st_focus_accent_rainbow,
                            AerialSettings.FOCUS_CYBER to R.string.st_focus_accent_cyber,
                            AerialSettings.FOCUS_SAKURA to R.string.st_focus_accent_sakura,
                            AerialSettings.FOCUS_FROST to R.string.st_focus_accent_frost,
                            AerialSettings.FOCUS_GALAXY to R.string.st_focus_accent_galaxy,
                            AerialSettings.FOCUS_NEON_PINK to R.string.st_focus_accent_neon_pink,
                            AerialSettings.FOCUS_AURORA_FIRE to R.string.st_focus_accent_aurora_fire,
                        ),
                        AerialSettings.focusAccent, AerialSettings::chooseFocusAccent,
                        compact = true, perLine = 4,
                        swatches = mapOf(
                            AerialSettings.FOCUS_PASTEL to Brush.horizontalGradient(listOf(Color(0xFFFFB4D8), Color(0xFFC8B6FF), Color(0xFFA9E8DC))),
                            AerialSettings.FOCUS_ICE to SolidColor(Color(0xFFEAF6FF)),
                            AerialSettings.FOCUS_NEON to SolidColor(Color(0xFF4CFFA8)),
                            AerialSettings.FOCUS_SUNSET to SolidColor(Color(0xFFFF9E58)),
                            AerialSettings.FOCUS_MINT to SolidColor(Color(0xFF7BE8D0)),
                            AerialSettings.FOCUS_VIOLET to SolidColor(Color(0xFFB78CFF)),
                            AerialSettings.FOCUS_ROSE to SolidColor(Color(0xFFFFA3B6)),
                            AerialSettings.FOCUS_CHAMPAGNE to SolidColor(Color(0xFFFFD8A2)),
                            AerialSettings.FOCUS_CYAN to SolidColor(Color(0xFF28E7FF)),
                            AerialSettings.FOCUS_MAGENTA to SolidColor(Color(0xFFFF4FD8)),
                            AerialSettings.FOCUS_LIME to SolidColor(Color(0xFFC6FF4A)),
                            AerialSettings.FOCUS_BLUE to SolidColor(Color(0xFF5C9DFF)),
                            AerialSettings.FOCUS_LASER to SolidColor(Color(0xFF8B5CFF)),
                            AerialSettings.FOCUS_LAVA to SolidColor(Color(0xFFFF5D47)),
                            AerialSettings.FOCUS_AURORA to Brush.horizontalGradient(listOf(Color(0xFF52FFD4), Color(0xFF42CFFF), Color(0xFF7A7FFF), Color(0xFFD56CFF))),
                            AerialSettings.FOCUS_CANDY to Brush.horizontalGradient(listOf(Color(0xFFFF70B7), Color(0xFFFFBA6B), Color(0xFFFFF178), Color(0xFF70FFD1))),
                            AerialSettings.FOCUS_RAINBOW to Brush.horizontalGradient(listOf(Color(0xFFFF5D70), Color(0xFFFF9E58), Color(0xFFFFF178), Color(0xFF4CFFA8), Color(0xFF42CFFF), Color(0xFF8B5CFF), Color(0xFFFF4FD8))),
                            AerialSettings.FOCUS_CYBER to Brush.horizontalGradient(listOf(Color(0xFF00F5FF), Color(0xFF6E5CFF), Color(0xFFFF3DDC))),
                            AerialSettings.FOCUS_SAKURA to Brush.horizontalGradient(listOf(Color(0xFFFF6FB5), Color(0xFFFF9E58), Color(0xFFFFE27A))),
                            AerialSettings.FOCUS_FROST to Brush.horizontalGradient(listOf(Color(0xFFEAF9FF), Color(0xFF8FD8FF), Color(0xFF3AC6FF))),
                            AerialSettings.FOCUS_GALAXY to Brush.horizontalGradient(listOf(Color(0xFF7A3CFF), Color(0xFF3D7BFF), Color(0xFFFF4FB8))),
                            AerialSettings.FOCUS_NEON_PINK to Brush.horizontalGradient(listOf(Color(0xFFFF2D95), Color(0xFFFF6FB5), Color(0xFFFFC2E6))),
                            AerialSettings.FOCUS_AURORA_FIRE to Brush.horizontalGradient(listOf(Color(0xFF52FFD4), Color(0xFF42CFFF), Color(0xFFFF9E58), Color(0xFFFF5D70))),
                        ),
                    )
                }

                GroupTitle(R.string.st_group_plate)
                Group { note ->
                    Choices(
                        R.string.st_plate, stringResource(R.string.st_plate_hint), note,
                        listOf(
                            AerialSettings.PLATE_NARROW to R.string.st_plate_narrow,
                            AerialSettings.PLATE_WIDE to R.string.st_plate_wide,
                            AerialSettings.PLATE_GLASS to R.string.st_plate_full,
                            AerialSettings.PLATE_LEFT to R.string.st_plate_left,
                            AerialSettings.PLATE_RIGHT to R.string.st_plate_right,
                            AerialSettings.PLATE_CINEMA to R.string.st_plate_cinema,
                            AerialSettings.PLATE_CASCADE to R.string.st_plate_cascade,
                            AerialSettings.PLATE_NONE to R.string.st_plate_none,
                        ),
                        AerialSettings.plateMode, AerialSettings::choosePlateMode, first = true,
                        perLine = 4,
                        hintOf = {
                            stringResource(
                                when (it) {
                                    AerialSettings.PLATE_NARROW -> R.string.st_plate_narrow_hint
                                    AerialSettings.PLATE_WIDE -> R.string.st_plate_wide_hint
                                    AerialSettings.PLATE_LEFT -> R.string.st_plate_left_hint
                                    AerialSettings.PLATE_RIGHT -> R.string.st_plate_right_hint
                                    AerialSettings.PLATE_CINEMA -> R.string.st_plate_cinema_hint
                                    AerialSettings.PLATE_CASCADE -> R.string.st_plate_cascade_hint
                                    AerialSettings.PLATE_NONE -> R.string.st_plate_none_hint
                                    else -> R.string.st_plate_full_hint
                                },
                            )
                        },
                    )
                    if (AerialSettings.homePlate) Choices(
                        R.string.st_plate_border, stringResource(R.string.st_plate_border_hint), note,
                        listOf(
                            AerialSettings.PLATE_BORDER_NONE to R.string.st_plate_border_none,
                            AerialSettings.PLATE_BORDER_CANOPY to R.string.st_plate_border_canopy,
                            AerialSettings.PLATE_BORDER_PHOTON to R.string.st_plate_border_photon,
                            AerialSettings.PLATE_BORDER_CROWN to R.string.st_plate_border_crown,
                            AerialSettings.PLATE_BORDER_MIRAGE to R.string.st_plate_border_mirage,
                            AerialSettings.PLATE_BORDER_RIPPLE to R.string.st_plate_border_ripple,
                            AerialSettings.PLATE_BORDER_ORIGAMI to R.string.st_plate_border_origami,
                            AerialSettings.PLATE_BORDER_HALO to R.string.st_plate_border_halo,
                            AerialSettings.PLATE_BORDER_LOTUS to R.string.st_plate_border_lotus,
                            AerialSettings.PLATE_BORDER_PRISM to R.string.st_plate_border_prism,
                            AerialSettings.PLATE_BORDER_AURA to R.string.st_plate_border_aura,
                            AerialSettings.PLATE_BORDER_NEXUS to R.string.st_plate_border_nexus,
                            AerialSettings.PLATE_BORDER_TIDE to R.string.st_plate_border_tide,
                            AerialSettings.PLATE_BORDER_FIREFLY to R.string.st_plate_border_firefly,
                            AerialSettings.PLATE_BORDER_CRYSTAL_WINGS to R.string.st_plate_border_crystal_wings,
                        ),
                        AerialSettings.plateBorder, AerialSettings::choosePlateBorder,
                        compact = true, perLine = 4,
                        hintOf = {
                            stringResource(
                                when (it) {
                                    AerialSettings.PLATE_BORDER_CANOPY -> R.string.st_plate_border_canopy_hint
                                    AerialSettings.PLATE_BORDER_PHOTON -> R.string.st_plate_border_photon_hint
                                    AerialSettings.PLATE_BORDER_CROWN -> R.string.st_plate_border_crown_hint
                                    AerialSettings.PLATE_BORDER_MIRAGE -> R.string.st_plate_border_mirage_hint
                                    AerialSettings.PLATE_BORDER_RIPPLE -> R.string.st_plate_border_ripple_hint
                                    AerialSettings.PLATE_BORDER_ORIGAMI -> R.string.st_plate_border_origami_hint
                                    AerialSettings.PLATE_BORDER_HALO -> R.string.st_plate_border_halo_hint
                                    AerialSettings.PLATE_BORDER_LOTUS -> R.string.st_plate_border_lotus_hint
                                    AerialSettings.PLATE_BORDER_PRISM -> R.string.st_plate_border_prism_hint
                                    AerialSettings.PLATE_BORDER_AURA -> R.string.st_plate_border_aura_hint
                                    AerialSettings.PLATE_BORDER_NEXUS -> R.string.st_plate_border_nexus_hint
                                    AerialSettings.PLATE_BORDER_TIDE -> R.string.st_plate_border_tide_hint
                                    AerialSettings.PLATE_BORDER_FIREFLY -> R.string.st_plate_border_firefly_hint
                                    AerialSettings.PLATE_BORDER_CRYSTAL_WINGS -> R.string.st_plate_border_crystal_wings_hint
                                    else -> R.string.st_plate_border_hint
                                },
                            )
                        },
                    )
                    if (AerialSettings.homePlate) Choices(
                        R.string.st_plate_effect, stringResource(R.string.st_plate_effect_hint), note,
                        listOf(
                            AerialSettings.PLATE_STYLE_FROST to R.string.st_plate_effect_frost,
                            AerialSettings.PLATE_STYLE_SMOKE to R.string.st_plate_effect_smoke,
                            AerialSettings.PLATE_STYLE_AURORA to R.string.st_plate_effect_aurora,
                            AerialSettings.PLATE_STYLE_CANDY to R.string.st_plate_effect_candy,
                            AerialSettings.PLATE_STYLE_SUNSET to R.string.st_plate_effect_sunset,
                            AerialSettings.PLATE_STYLE_GLACIER to R.string.st_plate_effect_glacier,
                            AerialSettings.PLATE_STYLE_GALAXY to R.string.st_plate_effect_galaxy,
                            AerialSettings.PLATE_STYLE_RAINBOW to R.string.st_plate_effect_rainbow,
                            AerialSettings.PLATE_STYLE_EMERALD to R.string.st_plate_effect_emerald,
                            AerialSettings.PLATE_STYLE_ROSE to R.string.st_plate_effect_rose,
                            AerialSettings.PLATE_STYLE_OBSIDIAN to R.string.st_plate_effect_obsidian,
                            AerialSettings.PLATE_STYLE_OCEAN to R.string.st_plate_effect_ocean,
                            AerialSettings.PLATE_STYLE_PEACH to R.string.st_plate_effect_peach,
                            AerialSettings.PLATE_STYLE_NEON to R.string.st_plate_effect_neon,
                            AerialSettings.PLATE_STYLE_VIOLET to R.string.st_plate_effect_violet,
                            AerialSettings.PLATE_STYLE_ROSE_NEON to R.string.st_plate_effect_rose_neon,
                            AerialSettings.PLATE_STYLE_BUTTERFLY to R.string.st_plate_effect_butterfly,
                            AerialSettings.PLATE_STYLE_WISTERIA to R.string.st_plate_effect_wisteria,
                            AerialSettings.PLATE_STYLE_MIDNIGHT to R.string.st_plate_effect_midnight,
                            AerialSettings.PLATE_STYLE_AURORA_FIRE to R.string.st_plate_effect_aurora_fire,
                        ),
                        AerialSettings.plateStyle, AerialSettings::choosePlateStyle,
                        compact = true, perLine = 4,
                        swatches = mapOf(
                            AerialSettings.PLATE_STYLE_FROST to SolidColor(Color(0xFFB9C2CC)),
                            AerialSettings.PLATE_STYLE_SMOKE to SolidColor(Color(0xFF3C4148)),
                            AerialSettings.PLATE_STYLE_AURORA to Brush.horizontalGradient(listOf(Color(0xFF42E8CB), Color(0xFF4EB7FF), Color(0xFF8B7CFF), Color(0xFFD16EFF))),
                            AerialSettings.PLATE_STYLE_CANDY to Brush.horizontalGradient(listOf(Color(0xFFFF8FBE), Color(0xFFFFCF8A), Color(0xFFFFF4A6), Color(0xFF70E8D2))),
                            AerialSettings.PLATE_STYLE_SUNSET to Brush.horizontalGradient(listOf(Color(0xFFFF6F91), Color(0xFFFF8A5C), Color(0xFFB66DFF))),
                            AerialSettings.PLATE_STYLE_GLACIER to Brush.horizontalGradient(listOf(Color(0xFF6DEBFF), Color(0xFF7B9DFF), Color(0xFFB3F4FF))),
                            AerialSettings.PLATE_STYLE_GALAXY to Brush.horizontalGradient(listOf(Color(0xFF614FE8), Color(0xFFA855F7), Color(0xFFEC64C0))),
                            AerialSettings.PLATE_STYLE_RAINBOW to Brush.horizontalGradient(listOf(Color(0xFFFF5D70), Color(0xFFFF9E58), Color(0xFFFFF178), Color(0xFF4CFFA8), Color(0xFF42CFFF), Color(0xFF8B5CFF), Color(0xFFFF4FD8))),
                            AerialSettings.PLATE_STYLE_EMERALD to Brush.horizontalGradient(listOf(Color(0xFF38E0A2), Color(0xFF26B8B2), Color(0xFFE4C86B))),
                            AerialSettings.PLATE_STYLE_ROSE to Brush.horizontalGradient(listOf(Color(0xFFFF9FCB), Color(0xFFD8A1FF), Color(0xFF9CB8FF))),
                            AerialSettings.PLATE_STYLE_OBSIDIAN to Brush.horizontalGradient(listOf(Color(0xFF141620), Color(0xFF5D4428), Color(0xFFD9A653))),
                            AerialSettings.PLATE_STYLE_OCEAN to Brush.horizontalGradient(listOf(Color(0xFF204FA8), Color(0xFF158FCB), Color(0xFF56E0E4))),
                            AerialSettings.PLATE_STYLE_PEACH to Brush.horizontalGradient(listOf(Color(0xFFFFAC8E), Color(0xFFFF8FB5), Color(0xFFC4A1FF))),
                            AerialSettings.PLATE_STYLE_NEON to Brush.horizontalGradient(listOf(Color(0xFF3520C8), Color(0xFF7735EF), Color(0xFFFF3BC8))),
                            AerialSettings.PLATE_STYLE_VIOLET to Brush.horizontalGradient(listOf(Color(0xFF7832C7), Color(0xFF914DFF), Color(0xFF5CCFF2), Color(0xFF3B218C))),
                            AerialSettings.PLATE_STYLE_ROSE_NEON to Brush.horizontalGradient(listOf(Color(0xFFD71C86), Color(0xFFFF4EB8), Color(0xFFFF92D7), Color(0xFF7E2BBF))),
                            AerialSettings.PLATE_STYLE_BUTTERFLY to Brush.horizontalGradient(listOf(Color(0xFF34D9EB), Color(0xFF6482FF), Color(0xFFB96BFF), Color(0xFFFF75C9))),
                            AerialSettings.PLATE_STYLE_WISTERIA to Brush.horizontalGradient(listOf(Color(0xFFE7E8FF), Color(0xFFC9B7FF), Color(0xFF9B8BE8), Color(0xFFC8E5FF))),
                            AerialSettings.PLATE_STYLE_MIDNIGHT to Brush.horizontalGradient(listOf(Color(0xFF0A1642), Color(0xFF163D91), Color(0xFF4B35B8), Color(0xFF281657))),
                            AerialSettings.PLATE_STYLE_AURORA_FIRE to Brush.horizontalGradient(listOf(Color(0xFFFF7D71), Color(0xFFFFAA8E), Color(0xFFF16CC7), Color(0xFF6A67E8))),
                        ),
                        hintOf = {
                            stringResource(
                                when (it) {
                                    AerialSettings.PLATE_STYLE_SMOKE -> R.string.st_plate_effect_smoke_hint
                                    AerialSettings.PLATE_STYLE_AURORA -> R.string.st_plate_effect_aurora_hint
                                    AerialSettings.PLATE_STYLE_CANDY -> R.string.st_plate_effect_candy_hint
                                    AerialSettings.PLATE_STYLE_SUNSET -> R.string.st_plate_effect_sunset_hint
                                    AerialSettings.PLATE_STYLE_GLACIER -> R.string.st_plate_effect_glacier_hint
                                    AerialSettings.PLATE_STYLE_GALAXY -> R.string.st_plate_effect_galaxy_hint
                                    AerialSettings.PLATE_STYLE_RAINBOW -> R.string.st_plate_effect_rainbow_hint
                                    AerialSettings.PLATE_STYLE_EMERALD -> R.string.st_plate_effect_emerald_hint
                                    AerialSettings.PLATE_STYLE_ROSE -> R.string.st_plate_effect_rose_hint
                                    AerialSettings.PLATE_STYLE_OBSIDIAN -> R.string.st_plate_effect_obsidian_hint
                                    AerialSettings.PLATE_STYLE_OCEAN -> R.string.st_plate_effect_ocean_hint
                                    AerialSettings.PLATE_STYLE_PEACH -> R.string.st_plate_effect_peach_hint
                                    AerialSettings.PLATE_STYLE_NEON -> R.string.st_plate_effect_neon_hint
                                    AerialSettings.PLATE_STYLE_VIOLET -> R.string.st_plate_effect_violet_hint
                                    AerialSettings.PLATE_STYLE_ROSE_NEON -> R.string.st_plate_effect_rose_neon_hint
                                    AerialSettings.PLATE_STYLE_BUTTERFLY -> R.string.st_plate_effect_butterfly_hint
                                    AerialSettings.PLATE_STYLE_WISTERIA -> R.string.st_plate_effect_wisteria_hint
                                    AerialSettings.PLATE_STYLE_MIDNIGHT -> R.string.st_plate_effect_midnight_hint
                                    AerialSettings.PLATE_STYLE_AURORA_FIRE -> R.string.st_plate_effect_aurora_fire_hint
                                    else -> R.string.st_plate_effect_frost_hint
                                },
                            )
                        },
                    )
                }
                GroupTitle(R.string.st_section_motion)
                Group { note ->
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
                if (page == SheetSection.Home) {
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.st_home_layout)
                // What is on Home and where; then the clock; then how the remote feels.
                Group { note ->
                    Choices(
                        R.string.st_layout, stringResource(R.string.st_home_layout_hint), note,
                        listOf(true to R.string.st_home_one_row, false to R.string.st_home_standard),
                        AerialSettings.oneRowHome, AerialSettings::chooseOneRowHome, first = true, focusRequester = pageFirst,
                    )
                    // Two rows show the second row whole; only one row has a peek to hide.
                    if (AerialSettings.oneRowHome) Choices(
                        R.string.st_peek, stringResource(R.string.st_peek_hint), note,
                        listOf(true to R.string.st_peek_show, false to R.string.st_peek_hide),
                        AerialSettings.peekNextRow, AerialSettings::choosePeekNextRow,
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
                GroupTitle(R.string.st_status_and_clock)
                Group { note ->
                    Choices(
                        R.string.st_status_bar, stringResource(R.string.st_status_bar_hint), note,
                        listOf(false to R.string.st_status_bar_on, true to R.string.st_status_bar_hide),
                        AerialSettings.pillOnFocusOnly, AerialSettings::choosePillOnFocusOnly, first = true,
                    )
                    Choices(
                        R.string.st_status_detailed, stringResource(R.string.st_status_detailed_hint), note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        AerialSettings.statusDetailed, AerialSettings::chooseStatusDetailed,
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

                GroupTitle(R.string.st_group_actions)
                Group { note ->
                    Choices(
                        R.string.st_sounds, null, note,
                        listOf(UiSounds.Tv to R.string.st_sounds_tv, UiSounds.Aerial to R.string.st_sounds_aerial, UiSounds.Off to R.string.st_off),
                        AerialSettings.uiSounds, { AerialSettings.chooseUiSounds(it); Sounds.prepare() }, first = true,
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
                }
                }
                if (page == SheetSection.Family) {
                // The PIN, the modes that keep others out, and the apps taken off Home: what the
                // family, rather than the owner, decides.
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.st_section_family)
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
                if (page == SheetSection.System) {
                // About Aerial, last (issue #1606): Control Center shows only a new version.
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.st_section_system)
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
                if (page == SheetSection.Phone) {
                Spacer(Modifier.height(22.dp))
                SectionTitle(R.string.st_section_phone)
                Spacer(Modifier.height(4.dp))
                PhonePage(phoneUrl, qr)
                }
                // Room under the last row of any page, now that a page ends where it ends.
                Spacer(Modifier.height(24.dp))
                }
                }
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
            CompositionLocalProvider(LocalControlsFocusable provides visible) {
                sheet(true)
            }
        }
        // Above the sheet, its own full screen: Back comes back to the sheet.
        if (localOpen) LocalImportScreen(onDismiss = { localOpen = false })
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
private fun WallpaperRows(takeFocus: Boolean, onRemoveAsk: (Wallpaper) -> Unit) {
    val items = Wallpapers.items
    val selected = Wallpapers.selectedId
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    val dailyTitle = stringResource(R.string.wp_daily_latest)
    val rotateTitle = stringResource(R.string.wp_photos_rotate)
    val videosTitle = stringResource(R.string.wp_videos_rotate)
    val list = remember(items, selected, dailyTitle, rotateTitle, videosTitle) {
        buildList {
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
            addAll(items.filter { it.kind == WallpaperKind.Builtin && (it.id in Wallpapers.FEATURED_BUILTINS || it.id == selected) })
            addAll(items.filter { it.kind == WallpaperKind.Auto })
            // The inputs' pictures last: a choice for a home with a set-top box, not the usual one.
            addAll(items.filter { it.kind == WallpaperKind.Source })
        }
    }
    var note by remember { mutableStateOf<String?>(null) }
    // Held OK on something that cannot go says so under the row, instead of doing nothing.
    var message by remember { mutableStateOf<String?>(null) }
    val builtinNote = stringResource(R.string.wp_remove_builtin)
    // A row clips to its bounds, and the focused card grows by 8%: room on the left for that,
    // with the row moved back by as much so the cards still line up with the titles.
    LazyRow(
        modifier = Modifier.offset(x = (-10).dp).drawWithContent {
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
                if (wp === list.first()) first else null,
                onFocused = {
                    note = hint
                    message = null
                },
                onLongPress = { if (removable) onRemoveAsk(wp) else message = builtinNote },
            )
        }
    }
    Box(Modifier.height(42.dp).padding(start = 4.dp, top = 8.dp)) {
        (message ?: note)?.let { BasicText(it, style = Type.Caption.copy(color = Palette.TertiaryLabel), maxLines = 2, overflow = TextOverflow.Ellipsis) }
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
    focusRequester: FocusRequester?,
    onFocused: () -> Unit,
    /** Held OK asks to remove it; null where the card cannot go (see [WallpaperRows]). */
    onLongPress: (() -> Unit)? = null,
) {
    val selected = Wallpapers.selectedId == wp.id
    // A moving wallpaper's card is made again when the frame it stopped on changes, also while the
    // sheet is open: the film stopped as the sheet opened is decoded seconds later (Xiaomi MiTV-MFTR0).
    val picture = if (wp.kind == WallpaperKind.Live || wp.kind == WallpaperKind.Video) Wallpapers.pictureVersion else 0
    // The picture is cut to the card's continuous outline once, at the size it is drawn, so the
    // card is one image draw and nothing is clipped (see SmoothCorners.kt).
    val density = LocalDensity.current
    val cardW = with(density) { 168.dp.roundToPx() }
    val cardH = with(density) { 94.dp.roundToPx() }
    val corner = with(density) { CardCorner.toPx() }
    val thumb by produceState<ImageBitmap?>(null, wp.id, Wallpapers.items, picture, cardW, cardH) {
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
        focusRequester = focusRequester,
        focusedScale = 1.08f,
        // The first card is the row's left edge: Left from it is the rail, not a page picked by
        // whatever item happens to sit nearest to the card's height.
        modifier = Modifier.focusProperties {
            if (focusRequester != null) left = railLeft?.invoke() ?: FocusRequester.Cancel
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
        Column(Modifier.width(168.dp)) {
            Box(
                Modifier
                    .size(168.dp, 94.dp)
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
                                    state.focused -> if (Palette.lightPanels) Palette.Accent else Palette.Focus
                                    selected -> Palette.Accent.copy(alpha = 0.65f)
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
                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(Palette.Accent),
                        contentAlignment = Alignment.Center,
                    ) { GlyphIcon(Glyph.Check, Palette.Ink, 13.dp) }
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
                    color = if (state.focused) Palette.Accent else Palette.SecondaryLabel,
                    fontWeight = if (state.focused) FontWeight.SemiBold else FontWeight.Normal,
                ),
            )
        }
    }
}

/** The pages of this sheet, in the order the rail down the left lists them. */
private enum class SheetSection(val title: Int, val glyph: Glyph) {
    Wallpaper(R.string.wp_wallpaper, Glyph.Photo),
    Appearance(R.string.st_appearance, Glyph.Switches),
    Home(R.string.st_home_layout, Glyph.Home),
    Family(R.string.st_section_family, Glyph.Shield),
    System(R.string.st_section_system, Glyph.Info),
    Phone(R.string.st_section_phone, Glyph.Globe),
}

/** The rail's item for the page on show: Left from a row's first chip lands on it, so the rail is
 * always one press away from the settings it heads (the sheet used to cancel that Left outright). */
private val LocalRailFocus = compositionLocalOf<(() -> FocusRequester?)?> { null }

/**
 * The sheet stays composed after its first draw (see the panel at the end of [WallpaperSheet]),
 * but while it is closed its own focusables must be invisible to Home's focus search.
 */
private val LocalSheetFocusable = compositionLocalOf { true }

/** Pages whose first setting is a chip row: Right from the rail goes to that row, not to whichever row happens to sit nearest the rail. */
private val PAGE_FIRST_SECTIONS = setOf(SheetSection.Appearance, SheetSection.Home)

/**
 * One page in the rail: the heading of a page, marked while it is the one shown. Arriving on it with
 * the remote turns the page, so a page is never a thing to be opened on top of the last one.
 */
/**
 * The pages of the sheet down the left. Two layouts share this column: the console rail it has
 * always had (small glyph and name, accent stripe on the current page), and the light sidebar taken
 * from the second reference — a brand block, the page's name large, and the current page as a filled
 * pill with a chevron, as on a nature-light settings page.
 */
@Composable
private fun SheetRail(
    style: Int,
    section: SheetSection,
    onPick: (SheetSection) -> Unit,
    railScroll: ScrollState,
    railFocuses: MutableMap<SheetSection, FocusRequester>,
    pageFirst: FocusRequester,
) {
    val light = style == AerialSettings.UI_SIDEBAR
    // Which row owns the rail's focus, so the page's old pale marker can disappear
    // the moment the focus moves to another row, instead of lingering beside it.
    var railFocusPage by remember { mutableStateOf<SheetSection?>(null) }
    Column(
        Modifier
            .width(if (light) 238.dp else 204.dp)
            .fillMaxHeight()
            .background(Palette.Panel.copy(alpha = AerialSettings.panelAlpha * if (light) 0.96f else 0.84f))
            .padding(horizontal = if (light) 14.dp else 12.dp, vertical = if (light) 20.dp else 18.dp),
    ) {
        if (light) {
            // Keep the brand block outside the scrolling menu. Otherwise bringing the last rail
            // item into view scrolls the whole column and pushes fastTv / Personalization offscreen.
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(24.dp)
                Spacer(Modifier.width(9.dp))
                BasicText(
                    stringResource(R.string.app_name),
                    style = Type.Title.copy(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Palette.Label),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(20.dp))
            BasicText(stringResource(R.string.wp_title), style = Type.LargeTitle.copy(fontSize = 30.sp), maxLines = 1)
            Spacer(Modifier.height(4.dp))
            BasicText(
                stringResource(R.string.st_ui_tagline),
                style = Type.Caption.copy(color = Palette.SecondaryLabel),
                maxLines = 1,
            )
            Spacer(Modifier.height(18.dp))
        }
        Column(
            Modifier
                .then(if (light) Modifier.weight(1f) else Modifier.fillMaxHeight())
                .verticalScroll(railScroll)
                .latestBringIntoView(railScroll),
        ) {
            if (!light) {
                BasicText(stringResource(R.string.wp_title), style = Type.LargeTitle, maxLines = 1)
                Spacer(Modifier.height(8.dp))
            }
            SheetSection.entries.forEach { page ->
                val itemFocus = remember(page) { FocusRequester() }
                SideEffect { railFocuses[page] = itemFocus }
                RailItem(
                    section = page,
                    railFocusPage = railFocusPage,
                    title = page.title,
                    glyph = page.glyph,
                    selected = section == page,
                    onArrive = { onPick(page) },
                    focusRequester = itemFocus,
                    rightFocus = if (section == page && page in PAGE_FIRST_SECTIONS) pageFirst else null,
                    light = light,
                    onRailFocus = { hasFocus ->
                        railFocusPage = when {
                            hasFocus -> page
                            railFocusPage == page -> null
                            else -> railFocusPage
                        }
                    },
                )
                Spacer(Modifier.height(if (light) 6.dp else 2.dp))
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/**
 * The pages across the top instead of a rail, from the third reference: the name small at the left,
 * the page's title large under it, then the pages as tabs with the current one underlined in the
 * accent. The page's own settings start below, exactly as on the rail layouts.
 */
@Composable
private fun SheetTabs(
    section: SheetSection,
    onPick: (SheetSection) -> Unit,
    railFocuses: MutableMap<SheetSection, FocusRequester>,
    pageFirst: FocusRequester,
) {
    Column(Modifier.fillMaxWidth().padding(start = 2.dp, end = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(20.dp)
            Spacer(Modifier.width(8.dp))
            BasicText(
                stringResource(R.string.app_name),
                style = Type.Title.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Palette.Label),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        BasicText(stringResource(R.string.wp_title), style = Type.LargeTitle.copy(fontSize = 32.sp), maxLines = 1)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Top) {
            SheetSection.entries.forEach { page ->
                val itemFocus = remember(page) { FocusRequester() }
                SideEffect { railFocuses[page] = itemFocus }
                TabItem(
                    title = page.title,
                    selected = section == page,
                    onArrive = { onPick(page) },
                    focusRequester = itemFocus,
                )
            }
        }
    }
}

/** One page of [SheetTabs]: its name, and an accent rule under the current page. */
@Composable
private fun TabItem(
    title: Int,
    selected: Boolean,
    onArrive: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier
            .padding(end = 26.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onArrive()
            }
            .focusable(LocalSheetFocusable.current)
            // A finger picks a page too, as on the rail; it takes the focus, so the tab under the
            // finger and the page on show are the same one.
            .pointerInput(title) { detectTapGestures { focusRequester?.requestFocus() } }
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        BasicText(
            stringResource(title),
            style = Type.Body.copy(
                fontSize = 19.sp,
                color = if (selected || focused) Palette.Label else Palette.SecondaryLabel,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    when {
                        selected -> Palette.Accent
                        focused -> Palette.Accent.copy(alpha = 0.42f)
                        else -> Color.Transparent
                    },
                ),
        )
    }
}

/** The fastTv mark of the references: a leaf outline in the accent, over a short stem. */
@Composable
private fun BrandMark(size: Dp) {
    Canvas(Modifier.size(size)) {
        val side = this.size.minDimension
        val leaf = Palette.Accent
        rotate(-32f) {
            drawOval(
                color = leaf,
                topLeft = Offset(side * 0.16f, side * 0.10f),
                size = Size(side * 0.68f, side * 0.50f),
                style = Stroke(width = side * 0.085f),
            )
        }
        drawLine(
            color = leaf,
            start = Offset(side * 0.26f, side * 0.98f),
            end = Offset(side * 0.56f, side * 0.52f),
            strokeWidth = side * 0.075f,
        )
    }
}

@Composable
private fun RailItem(
    section: SheetSection,
    railFocusPage: SheetSection?,
    title: Int,
    glyph: Glyph,
    selected: Boolean,
    onArrive: () -> Unit,
    focusRequester: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    light: Boolean = false,
    onRailFocus: (Boolean) -> Unit,
) {
    // The page keeps its pale marker only while the rail itself is idle. The instant a
    // different row takes the focus, that marker goes away: the focused row is already
    // showing the new page's colour, even before the debounced page turn lands.
    val showSelected = selected && (railFocusPage == null || railFocusPage == section)
    var focused by remember { mutableStateOf(false) }
    // Keep the item geometry fixed. The light rail uses the same short, eased fade as the Home
    // tiles, without the old black arrival shade that looked like a trailing shadow.
    val background by animateColorAsState(
        targetValue = when {
            // Focus owns the deep filled pill. The current page keeps only a pale marker after
            // focus returns to the settings, so crossing left/right is obvious without movement.
            light && focused -> Palette.Accent
            light && showSelected -> Palette.AccentDim
            focused -> Palette.CardFocused.copy(alpha = 0.72f)
            showSelected -> Palette.AccentDim.copy(alpha = 0.52f)
            // Transparent black interpolates through grey and was the dark flash in the rail.
            // Keep the accent's RGB while its alpha fades, and remove the old item immediately.
            light -> Palette.Accent.copy(alpha = 0f)
            else -> Color.Transparent
        },
        animationSpec = if (light && !focused) {
            snap()
        } else {
            tween(if (light) 170 else 300, easing = if (light) FastOutSlowInEasing else Motion.EaseOut)
        },
        label = "rail-background",
    )
    val rainbowRail = Palette.accentIsRainbow && (showSelected || focused)
    val edge by animateColorAsState(
        targetValue = if (focused) {
            when {
                rainbowRail && light -> Color(0x9917251C)
                light && showSelected -> Palette.Ink.copy(alpha = 0.72f)
                else -> Palette.Accent
            }
        } else if (light) {
            Palette.Accent.copy(alpha = 0f)
        } else {
            Color.Transparent
        },
        animationSpec = if (light && !focused) {
            snap()
        } else {
            tween(if (light) 170 else 260, easing = if (light) FastOutSlowInEasing else Motion.EaseOut)
        },
        label = "rail-edge",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (light) 54.dp else 42.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            // Right goes to the page's own first control, not to whichever row happens to sit
            // nearest the rail's height: the rows start further right than the rail, so the top
            // row lost the race to the second one and the first setting was skipped.
            .focusProperties { if (rightFocus != null) right = rightFocus }
            .clip(RoundedCornerShape(if (light) 16.dp else 8.dp))
            .then(
                if (rainbowRail) {
                    // The selected page keeps a seven-colour wash even after focus moves right;
                    // while focused it is as vivid as the single-colour themes' filled pill.
                    val alpha = if (light && focused) 0.96f else if (light) 0.42f else 0.36f
                    Modifier.background(Brush.horizontalGradient(Palette.Rainbow.map { it.copy(alpha = alpha) }))
                } else {
                    Modifier.background(background)
                },
            )
            .smoothBorder(if (focused) 2.dp else 0.dp, edge, if (light) 16.dp else 8.dp)
            .drawBehind {
                if (showSelected && !light) {
                    val stripeHeight = 22.dp.toPx()
                    val stripeTop = (size.height - stripeHeight) / 2f
                    val stripeSize = Size(3.dp.toPx(), stripeHeight)
                    val stripeAt = androidx.compose.ui.geometry.Offset(0f, stripeTop)
                    if (rainbowRail) {
                        drawRect(Brush.verticalGradient(Palette.Rainbow), stripeAt, stripeSize)
                    } else {
                        drawRect(Palette.Accent, stripeAt, stripeSize)
                    }
                }
            }
            .onFocusChanged {
                focused = it.isFocused
                onRailFocus(it.isFocused)
                if (it.isFocused) onArrive()
            }
            .focusable(LocalSheetFocusable.current)
            // A finger on the page (a phone driving the TV) picks a page as well: touch does not
            // walk the focus, so without this the rail could only be reached with a remote. It
            // moves the focus too, or the item tapped and the page shown would wear two different
            // marks (the one focused still purple, the one shown still washed in the accent).
            .pointerInput(title) { detectTapGestures { focusRequester?.requestFocus() } }
            .padding(horizontal = if (light) 16.dp else 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val contentColor = when {
            rainbowRail && light -> Color(0xFF17251C)
            rainbowRail -> Palette.Label
            light && focused -> Palette.Ink
            light && showSelected -> Palette.Accent
            showSelected || focused -> Palette.Accent
            else -> Palette.SecondaryLabel
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(glyph, contentColor, if (light) 20.dp else 17.dp)
            Spacer(Modifier.width(if (light) 12.dp else 10.dp))
            BasicText(
                stringResource(title),
                style = Type.Body.copy(fontSize = if (light) 16.sp else 14.sp, color = contentColor),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            // The current page carries a chevron at the end of its pill, as the reference does.
            if (light && showSelected) GlyphIcon(Glyph.ChevronRight, contentColor, 16.dp)
        }
    }
}

@Composable
private fun SectionTitle(title: Int, subtitle: Int? = null) {
    BasicText(
        stringResource(title),
        // The page's own heading now: the rail says which page, and this says it again larger.
        style = Type.LargeTitle.copy(fontSize = 28.sp),
        modifier = Modifier.padding(start = 0.dp),
    )
    if (subtitle != null) {
        Spacer(Modifier.height(5.dp))
        BasicText(
            stringResource(subtitle),
            style = Type.Callout.copy(color = Palette.TertiaryLabel),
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
    Column(Modifier.fillMaxWidth().onSizeChanged { height = it.height.toFloat() }.bringIntoViewResponder(withNote)) {
        Column(
            Modifier
                .fillMaxWidth()
                // A touch more lift than before and a softer corner: with cards now separated by
                // their own headings, the card itself can read as one piece of glass.
                .smoothBackground(Palette.Card.copy(alpha = AerialSettings.panelAlpha * 0.92f), 14.dp)
                .smoothBorder(1.dp, Palette.Hairline, 14.dp)
                .onFocusChanged { inside = it.hasFocus },
        ) { rows { focusedNote = it } }
        Box(Modifier.height(38.dp).padding(start = 16.dp, top = 7.dp)) {
            (if (inside) focusedNote ?: note else note)?.let {
                BasicText(it, style = Type.Caption.copy(color = Palette.TertiaryLabel), maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    height: Dp = 58.dp,
    control: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, hint) { if (focused) note(hint) }
    if (!first) Box(Modifier.padding(start = 18.dp).fillMaxWidth().height(1.dp).background(Palette.Hairline))
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .drawBehind {
                if (focused) {
                    // Only the slim leading stripe marks the row. A full-width wash behind the
                    // label and chips read as a coloured "underlay" — violet on the rainbow theme,
                    // especially on the first row — and competed with the chip that owns the focus.
                    val stripeHeight = size.height * 0.56f
                    drawRect(
                        brush = if (Palette.accentIsRainbow) Brush.verticalGradient(Palette.Rainbow)
                        else SolidColor(Palette.Accent),
                        topLeft = Offset(0f, (size.height - stripeHeight) / 2f),
                        size = Size(4.dp.toPx(), stripeHeight),
                    )
                }
            }
            .padding(start = 18.dp, end = 10.dp)
            .onFocusChanged {
                // At once as well, so the row above's note does not show for a frame under this row.
                if (it.hasFocus && !focused) note(hint)
                focused = it.hasFocus
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            stringResource(label),
            style = if (focused && Palette.accentIsRainbow) {
                Type.Body.copy(brush = Palette.AccentBrush, fontWeight = FontWeight.SemiBold)
            } else {
                Type.Body.copy(
                    color = if (focused) Palette.Accent else Palette.Label,
                    fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                )
            },
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        control()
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
    /** Optional solid or gradient dot, used by the two colour pickers. */
    swatches: Map<T, Brush>? = null,
) {
    var focusedValue by remember { mutableStateOf<T?>(null) }
    val rowHint = if (hintOf != null) hintOf(focusedValue ?: current) else hint
    val lines = if (perLine > 0) options.chunked(perLine) else listOf(options)
    SettingRow(
        label, rowHint, note, first,
        height = if (lines.size > 1) 44.dp * lines.size + 8.dp * (lines.size - 1) + 18.dp else 58.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var seen = 0
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            swatch = swatches?.get(value),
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
    swatch: Brush? = null,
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
        // Focus is a bright filled pill with contrasting content; the saved choice remains the
        // quieter dim-accent pill with its check. The two states no longer share the same outline.
        val fg = when {
            state.focused && Palette.accentIsRainbow -> Color(0xFF17251C)
            state.focused -> Palette.Ink
            on -> Palette.Accent
            else -> Palette.Label
        }
        val bg = when {
            state.focused -> Palette.Accent
            on -> Palette.AccentDim.copy(alpha = 0.72f)
            else -> Palette.Card.copy(alpha = 0.52f)
        }
        val focusBorder = if (Palette.lightPanels) Palette.Ink else Palette.Label
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (state.focused) Palette.AccentBrush else SolidColor(bg))
                .then(
                    if (Palette.accentIsRainbow && (state.focused || on)) {
                        Modifier.smoothBorder(if (state.focused) 3.dp else 2.dp, Palette.Rainbow, 10.dp)
                    } else {
                        Modifier.smoothBorder(
                            when {
                                state.focused -> 3.dp
                                on -> 2.dp
                                else -> 1.dp
                            },
                            when {
                                state.focused -> focusBorder
                                on -> Palette.Accent
                                else -> Palette.Hairline
                            },
                            10.dp,
                        )
                    },
                )
                .height(42.dp)
                .padding(horizontal = if (compact) 15.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            if (swatch != null) Box(Modifier.size(10.dp).clip(CircleShape).background(swatch))
            if (on) GlyphIcon(Glyph.Check, fg, 14.dp)
            BasicText(
                label,
                maxLines = 1,
                softWrap = false,
                style = if (Palette.accentIsRainbow && on && !state.focused && !Palette.lightPanels) {
                    Type.Body.copy(brush = Palette.AccentBrush)
                } else {
                    Type.Body.copy(color = fg, fontWeight = if (state.focused) FontWeight.SemiBold else FontWeight.Normal)
                },
            )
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
        val focus by animateFloatAsState(if (state.focused) 1f else 0f, tween(140, easing = Motion.EaseOut), label = "action-focus")
        val fg = if (state.focused) Palette.Accent else Palette.Label
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (state.focused) Palette.CardFocused.copy(alpha = 0.76f) else Palette.Card.copy(alpha = 0.52f))
                .smoothBorder(if (state.focused) 2.dp else 1.dp, if (state.focused) Palette.Accent else Palette.Hairline, 10.dp)
                .height(42.dp)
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
private fun ScreensaverChoice(
    onStart: () -> Unit,
    onFocusMode: (ScreensaverMode?) -> Unit,
    firstFocus: FocusRequester? = null,
) {
    // Standby only where the guard can put the TV to sleep (issue #1436), or still chosen.
    val sleep = remember { HomeGuardService.canSleep } || Wallpapers.screensaver == ScreensaverMode.Sleep
    val modes = listOf(
        ScreensaverMode.Aerial to R.string.ss_aerial,
        ScreensaverMode.Photos to R.string.ss_photos,
        ScreensaverMode.Clock to R.string.ss_clock,
        ScreensaverMode.Videos to R.string.ss_videos,
        ScreensaverMode.System to R.string.ss_system,
    ).let { if (sleep) it + (ScreensaverMode.Sleep to R.string.ss_sleep) else it }
    val hasStart = Wallpapers.screensaver != ScreensaverMode.Sleep
    // The choice first, then the action that tries it.
    // Five choices and "Start Now" in words did not fit the row: the chips took the whole width
    // and the row's label ("类别") was squeezed to one clipped letter, then run over by the first
    // chip. Every chip here is narrow, and "Start Now" is the play glyph alone — still read out
    // by its name — so the label keeps its room whatever the TV's own widths are.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEachIndexed { index, (mode, label) ->
            Chip(
                stringResource(label), on = Wallpapers.screensaver == mode, compact = true,
                onFocused = { onFocusMode(mode) },
                rowStart = index == 0, rowEnd = !hasStart && index == modes.lastIndex,
                focusRequester = if (index == 0) firstFocus else null,
            ) { Wallpapers.chooseScreensaver(mode) }
        }
        // Nothing to try with Standby: starting it puts the TV to sleep. A chip like the choices
        // beside it, so the row's Right sweep ends on it instead of stepping over a glyph-only pill.
        if (hasStart) Chip(
            stringResource(R.string.ss_start_short), on = false, compact = true,
            onFocused = { onFocusMode(null) }, rowEnd = true,
        ) { onStart() }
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
            Modifier.size(212.dp).smoothBackground(Color.White, 20.dp).padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (qr != null) {
                Image(qr, contentDescription = null, contentScale = ContentScale.Fit, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize())
            } else {
                GlyphIcon(Glyph.Offline, Color.Black.copy(alpha = 0.35f), 40.dp)
            }
        }
        Spacer(Modifier.width(30.dp))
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
                BasicText(url.removePrefix("http://"), style = Type.Body.copy(fontSize = 16.sp), maxLines = 1)
            }
        }
    }
}

private val SheetHeight = 540.dp
private val SheetCorner = 0.dp

/**
 * How much of the screen's bottom the settled sheet hides whole: its height less its rounded top
 * corners, under which Home shows. Home drew all of itself under the opaque sheet every frame,
 * three full-screen layers and the tiles that nobody sees (Xiaomi MiTV-MFTR0).
 */
val SheetCovers = SheetHeight - SheetCorner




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
    // A clean starts a new set: only the page on screen is put back, the rest are disposed.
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
