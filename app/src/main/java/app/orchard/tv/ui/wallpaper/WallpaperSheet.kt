package app.orchard.tv.ui.wallpaper

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import app.orchard.tv.BuildConfig
import app.orchard.tv.CcPage
import app.orchard.tv.R
import app.orchard.tv.WallpaperFocus
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockSession
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.Effects
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.settings.IdleDisplay
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.settings.Atmosphere
import app.orchard.tv.settings.SkyMotion
import app.orchard.tv.settings.UiSounds
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.components.LocalControlsFocusable
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.components.dismissOnTap
import app.orchard.tv.ui.components.smoothBackground
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.control.DashboardButton
import app.orchard.tv.ui.control.LookPlatePreview
import app.orchard.tv.ui.control.actionFace
import app.orchard.tv.ui.control.controlAccent
import app.orchard.tv.ui.control.controlInk
import app.orchard.tv.ui.control.controlSurface
import app.orchard.tv.ui.control.floatingSurface
import app.orchard.tv.ui.control.focusFill
import app.orchard.tv.ui.control.sizeControl
import app.orchard.tv.ui.home.appliedLook
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.PanelTone
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.update.Updates
import app.orchard.tv.wallpaper.DisplayPictures
import app.orchard.tv.wallpaper.PhoneServer
import app.orchard.tv.wallpaper.Wallpaper
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.weather.Weather
import app.orchard.tv.weather.WeatherKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Wallpaper and screensaver, chosen on the TV. A sheet rises from the bottom and leaves the top of
 * the screen showing Home, so a new wallpaper can be seen the moment it is chosen. A QR code on the
 * right opens the same settings on a phone, where sending photos is easy.
 */
@Composable
internal fun WallpaperSheet(
    clockEditor: MutableState<ClockSession?> = remember { mutableStateOf(null) },
    clockLook: app.orchard.tv.ui.home.AssignedLook? = null,
    onStudio: () -> Unit,
    iconMax: Int,
    shelfMax: Int,
    onSize: (CcPage) -> Unit,
    visible: Boolean,
    progress: State<Float>,
    focusTarget: WallpaperFocus = WallpaperFocus.Default,
    onDismiss: () -> Unit,
    hiddenCount: Int,
    onHiddenApps: () -> Unit,
    onHomeLock: (on: Boolean) -> Unit,
    galleryOpen: MutableState<Boolean> = remember { mutableStateOf(false) },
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
    var editor by clockEditor
    val hiddenAppsFocus = remember { FocusRequester() }
    var importing by remember { mutableStateOf(false) }
    var imported by remember { mutableStateOf<String?>(null) }
    var localOpen by remember { mutableStateOf(false) }
    var gallery by galleryOpen
    var importFiles by remember { mutableStateOf<List<android.net.Uri>?>(null) }
    var forSaver by remember { mutableStateOf(false) }
    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        importing = false
        if (uris.isNotEmpty()) importFiles = uris
    }
    // The picture or film asked to be removed, while the question stands.
    var removing by remember { mutableStateOf<Wallpaper?>(null) }
    var wallpaperAnchor by remember { mutableStateOf<String?>(null) }
    val modal = importing || localOpen || importFiles != null || removing != null
    var phoneUrl by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        val url = withContext(Dispatchers.IO) { PhoneServer.start(context) }
        phoneUrl = url
        qr = url?.let { withContext(Dispatchers.Default) { PhoneServer.qr(it).asImageBitmap() } }
    }

    // The sheet is composed once and kept composed, closed, off the bottom of the screen,
    // instead of being composed afresh on the opening frame. That first composition was the
    // opening hitch: about 220 ms of main-thread work, against 4 ms once the same tree had been
    // built before. Drawn for a few frames nearly transparent, so its glyphs and shaders reach the GPU
    // before the owner ever opens it.
    // The parent schedules a short draw after startup. Do not shadow its warm flag
    // or animate the hidden sheet out across the desktop when priming finishes.
    val onScreen by remember(progress) { derivedStateOf { progress.value > 0f } }
    val settled by remember(visible, progress) { derivedStateOf { visible && progress.value >= .999f } }

    // Hidden apps return to this sheet; wait until its entrance has settled before requesting focus.
    LaunchedEffect(visible, focusTarget, settled) {
        if (!visible || !settled || focusTarget != WallpaperFocus.HiddenApps) return@LaunchedEffect
        withFrameNanos { }
        runCatching { hiddenAppsFocus.requestFocus() }
    }

    if (visible) {
        Box(Modifier.fillMaxSize().dismissOnTap { if (gallery) gallery = false else if (editor == null) onDismiss() else editor = null })
    }

    val transition = Modifier.graphicsLayer {
        val amount = progress.value
        val priming = warm && !visible && amount == 0f
        alpha = if (priming) .004f else amount
        if (!priming && amount == 0f) translationX = size.width * 3f
    }
    // Fade the actual panel and its shadow, not a transparent TV-sized render target.
    // The extra room is internal to the layer and never changes the measured layout.
    val bleed = TvUi.elevation * 2
    val panelTransition = Modifier.layout { measurable, constraints ->
        val extra = bleed.roundToPx()
        val layer = measurable.measure(constraints.offset(extra * 2, extra * 2))
        layout(layer.width - extra * 2, layer.height - extra * 2) { layer.place(-extra, -extra) }
    }.then(transition).padding(bleed)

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
            LaunchedEffect(visible, modal) {
                if (!visible) {
                    imported = null
                    importing = false
                    importFiles = null
                    removing = null
                }
                if (modal) pendingPick[0]?.cancel()
            }
            val pickSection: (SheetSection) -> Unit = pick@{ page ->
                if (modal || gallery) return@pick
                pendingPick[0]?.cancel()
                pendingPick[0] = scope.launch {
                    delay(140)
                    if (section != page) section = page
                }
            }
            LaunchedEffect(visible, focusTarget, design) {
                pendingPick[0]?.cancel()
                if (!visible) {
                    // Finish the fade on the last page. Reopening cancels this reset.
                    snapshotFlow { progress.value }.first { it <= 0f }
                    gallery = false
                    wallpaperAnchor = null
                    if (!modal) section = SheetSection.Appearance
                    return@LaunchedEffect
                }
                section = when (focusTarget) {
                    WallpaperFocus.HiddenApps, WallpaperFocus.Update -> SheetSection.System
                    WallpaperFocus.Saver -> SheetSection.Saver
                    WallpaperFocus.IconSize, WallpaperFocus.ShelfSize -> SheetSection.Home
                    WallpaperFocus.Default, WallpaperFocus.Studio -> SheetSection.Appearance
                }
                if (focusTarget == WallpaperFocus.Saver) {
                    gallery = true
                    return@LaunchedEffect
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
                if (modal || gallery) return
                pendingPick[0]?.cancel()
                if (page == SheetSection.Saver || page == SheetSection.Wallpaper) {
                    section = page
                    gallery = true
                    return
                }
                if (page == SheetSection.Status) {
                    section = page
                    editor = ClockSession(clockLook?.display ?: AerialSettings.display)
                    return
                }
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
            fun finishClock(apply: Boolean) {
                if (apply) editor?.let { session ->
                    val selected = session.selected
                    val binding = clockLook?.assignments
                    val slot = binding?.active
                    val look = binding?.selection
                    if (slot != null && look != null) {
                        val base = AerialSettings.display
                        AerialSettings.applyDisplay(selected.copy(style = base.style, weatherStyle = base.weatherStyle))
                        if (selected.style != look.clockStyle || selected.weatherStyle != look.weatherStyle) {
                            clockLook.library.bind(slot, binding.wallpaperId,
                                look.copy(clockStyle = selected.style, weatherStyle = selected.weatherStyle))
                        }
                    } else AerialSettings.applyDisplay(selected)
                }
                editor = null
                pendingPick[0]?.cancel()
                pendingPick[0] = scope.launch {
                    repeat(2) { withFrameNanos { } }
                    if (visible && section == SheetSection.Status) railFocuses.getValue(section).requestFocus()
                }
            }
            BackHandler(enabled = visible && !modal && !gallery) {
                pendingPick[0]?.cancel()
                val first = SheetSection.entries.first()
                when {
                    editor != null -> finishClock(false)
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
                // The two preview pages need finite height. Do not decode retained, hidden pages.
                if (page == SheetSection.Wallpaper || page == SheetSection.Saver) {
                    if (active && (visible || onScreen)) MediaSummary(page, pageFirst) { enter(page) }
                    else Spacer(Modifier.fillMaxSize())
                    return@CompositionLocalProvider
                }
                val pageScroll = remember { ScrollState(0) }
                LaunchedEffect(active) { if (active) pageScroll.scrollTo(0) }
                Column(
                    Modifier.fillMaxSize().settingsScrollIndicator(pageScroll)
                        .verticalScroll(pageScroll).latestBringIntoView(pageScroll),
                ) {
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
                            AerialSettings.APP_NAMES_GRID to R.string.st_names_grid,
                        ),
                        AerialSettings.appNameMode, AerialSettings::chooseAppNameMode,
                        perLine = 4, compact = true,
                    )
                    Choices(
                        R.string.sofa_idle, stringResource(R.string.sofa_idle_hint), note,
                        SofaSettings.idleSeconds.map { it to if (it == 0) stringResource(R.string.st_off)
                            else stringResource(R.string.sofa_seconds, it) },
                        SofaSettings.idle, SofaSettings::chooseIdle, compact = true, perLine = 5,
                    )
                    Choices(
                        R.string.sofa_idle_content, stringResource(R.string.sofa_idle_content_hint), note,
                        listOf(
                            IdleDisplay.Wallpaper to stringResource(R.string.sofa_idle_wallpaper),
                            IdleDisplay.Time to stringResource(R.string.sofa_idle_time),
                            IdleDisplay.Info to stringResource(R.string.sofa_idle_info),
                        ),
                        SofaSettings.idleDisplay, SofaSettings::chooseIdleDisplay, compact = true, perLine = 3,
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
                    val modes = listOf(
                        SkyMotion.Off to R.string.st_off, SkyMotion.Minute to R.string.st_motion_minute,
                        SkyMotion.Continuous to R.string.st_motion_continuous,
                    )
                    Choices(
                        R.string.st_clock_motion, stringResource(R.string.st_clock_motion_hint), note,
                        modes, AerialSettings.clockMotion, AerialSettings::chooseClockMotion,
                    )
                    Choices(
                        R.string.st_weather_motion, stringResource(R.string.st_weather_motion_hint), note,
                        modes, AerialSettings.weatherMotion, AerialSettings::chooseWeatherMotion,
                    )
                    val themeRow = remember { FocusRequester() }
                    val wallpaperRow = remember { FocusRequester() }
                    val strengthRow = remember { FocusRequester() }
                    Choices(
                        R.string.st_theme_link, stringResource(R.string.st_theme_link_hint), note,
                        listOf(false to R.string.st_off, true to R.string.st_on),
                        AerialSettings.themeLink, AerialSettings::chooseThemeLink,
                        selectedFocus = themeRow, nextRow = wallpaperRow,
                    )
                    Choices(
                        R.string.st_atmosphere, stringResource(R.string.st_atmosphere_hint), note,
                        listOf(
                            Atmosphere.Off to R.string.st_off, Atmosphere.Weather to R.string.st_atmo_weather,
                            Atmosphere.Breeze to R.string.st_atmo_breeze, Atmosphere.Stars to R.string.st_atmo_stars,
                            Atmosphere.Rain to R.string.st_atmo_rain, Atmosphere.Snow to R.string.st_atmo_snow,
                            Atmosphere.Rays to R.string.st_atmo_rays, Atmosphere.Storm to R.string.st_atmo_storm,
                        ), AerialSettings.atmosphere, AerialSettings::chooseAtmosphere, compact = true, singleStrip = true,
                        selectedFocus = wallpaperRow, previousRow = themeRow, nextRow = strengthRow,
                    )
                    Choices(
                        R.string.st_atmo_power, null, note,
                        listOf(25, 50, 75, 100).map { it to "$it%" },
                        AerialSettings.atmospherePower, AerialSettings::chooseAtmospherePower, compact = true,
                        selectedFocus = strengthRow, previousRow = wallpaperRow,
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
                    ClockSummary(pageFirst, clockLook?.display ?: AerialSettings.display) { enter(SheetSection.Status) }
                }
                if (page == SheetSection.System) {
                    if (!custom) Spacer(Modifier.height(22.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TvUi.gutter)) {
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
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(TvUi.card)),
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
                Spacer(Modifier.height(if (custom) 8.dp else 24.dp))
                }
                }
            }
            }
            val trackPage = Modifier.onFocusChanged { pageHasFocus = it.hasFocus }.focusGroup()
            val session = editor
            if (gallery) {
                DisposableEffect(Unit) { onDispose { DisplayPictures.cool() } }
                val leave: () -> Unit = {
                    wallpaperAnchor = null
                    gallery = false
                    pendingPick[0]?.cancel()
                    pendingPick[0] = scope.launch {
                        repeat(2) { withFrameNanos { } }
                        if (visible) railFocuses.getValue(section).requestFocus()
                    }
                }
                if (section == SheetSection.Wallpaper) {
                    WallpaperGallery(imported, { imported = null }, visible && !modal, wallpaperAnchor, { wallpaperAnchor = it },
                        onRemove = { removing = it },
                        fromLink = { forSaver = false; importFiles = emptyList() },
                        browse = {
                            forSaver = false
                            importing = true
                            if (runCatching { pickMedia.launch(arrayOf("image/*", "video/*")) }.isFailure) {
                                importing = false
                                localOpen = true
                            }
                        }, close = leave)
                } else {
                    SaverGallery(imported, { imported = null }, visible && !modal,
                        browse = {
                            forSaver = true
                            importing = true
                            if (runCatching { pickMedia.launch(arrayOf("image/*", "video/*")) }.isFailure) {
                                importing = false
                                localOpen = true
                            }
                        },
                        fromLink = { forSaver = true; importFiles = emptyList() },
                        close = leave,
                    )
                }
            } else if (session != null) {
                ClockEditor(session, ::finishClock)
            } else if (custom) {
                EditionAppearance(section, railFocuses, firstControls.getValue(section), trackPage,
                    studioFocus, onStudio, onDismiss, pickSection, ::enter, panelTransition, settings)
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
        val fullScreen = gallery || editor != null || !Editions.current.custom
        Box(Modifier.fillMaxSize().then(if (fullScreen) transition else Modifier)) {
            CompositionLocalProvider(LocalControlsFocusable provides (visible && !modal)) {
                sheet()
            }
        }
        // Above the sheet, its own full screen: Back comes back to the sheet.
        if (localOpen) LocalImportScreen(onDismiss = { localOpen = false }, saver = forSaver) { imported = it }
        if (visible) importFiles?.let { files ->
            GalleryImportPanel(files, phoneUrl, asWallpaper = !forSaver, onAdded = { imported = it }) { importFiles = null }
        }
        removing?.let { wp ->
            RemoveWallpaperDialog(
                wp = wp,
                onCancel = { removing = null },
                onRemove = {
                    removing = null
                    Wallpapers.changeMedia(setOf(wp.id), "delete")
                },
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
                    focusRequester = item, focusedScale = TvUi.rowScale,
                ) { state ->
                    val fg = when {
                        state.focused -> controlInk()
                        selected && !railActive -> accent
                        else -> Palette.Label
                    }
                    val bg = when {
                        state.focused -> accent
                        selected && !railActive -> accent.copy(alpha = .14f)
                        else -> Color.Transparent
                    }
                    Row(Modifier.fillMaxSize().focusFill(state.focused, bg, RoundedCornerShape(13.dp)).padding(horizontal = 12.dp),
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
        val button = if (focused) controlInk() else tint
        val wash = Brush.horizontalGradient(listOf(tint.copy(if (focused) .21f else .09f), ink.copy(.035f)))
        Row(
            Modifier.fillMaxSize()
                .background(wash, RoundedCornerShape(TvUi.card))
                .smoothBorder(if (focused) 2.dp else 1.dp, if (focused) tint else Palette.Hairline, 16.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.focusFill(focused, if (focused) tint else tint.copy(.14f), RoundedCornerShape(9.dp))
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
    singleStrip: Boolean = false,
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
            modifier = if (themed || singleStrip) Modifier.width(when {
                singleStrip && title.length <= 4 -> 78.dp
                !Editions.current.side -> 172.dp
                title.length <= 4 -> 70.dp
                else -> 110.dp
            }) else Modifier.weight(1f),
            maxLines = if (themed) 2 else 1, overflow = TextOverflow.Ellipsis,
        )
        if (themed || singleStrip) {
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
    singleStrip: Boolean = false,
    selectedFocus: FocusRequester? = null,
    previousRow: FocusRequester? = null,
    nextRow: FocusRequester? = null,
) {
    var focusedValue by remember { mutableStateOf<T?>(null) }
    val rowHint = if (hintOf != null) hintOf(focusedValue ?: current) else hint
    val lines = if (perLine > 0) options.chunked(perLine) else listOf(options)
    SettingRow(
        label, rowHint, note, first, singleStrip = singleStrip,
        height = if (lines.size > 1) 44.dp * lines.size + 8.dp * (lines.size - 1) + 18.dp else LocalSettingHeight.current,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(TvUi.gap)) {
            var seen = 0
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (Editions.current.side || singleStrip) 4.dp else 10.dp)) {
                    line.forEachIndexed { inLine, (value, text) ->
                        val index = seen + inLine
                        Chip(
                            if (text is Int) stringResource(text) else text.toString(),
                            on = current == value,
                            onFocused = if (hintOf != null) ({ focusedValue = value }) else null,
                            rowStart = inLine == 0,
                            focusRequester = if (selectedFocus != null && value == current) selectedFocus
                                else if (index == 0) focusRequester else null,
                            modifier = if (previousRow == null && nextRow == null) Modifier else Modifier.focusProperties {
                                if (previousRow != null) up = previousRow
                                if (nextRow != null) down = nextRow
                            },
                            rowEnd = inLine == line.lastIndex,
                            compact = compact, singleStrip = singleStrip,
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
internal fun WeatherValue() {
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
    singleStrip: Boolean = false,
    rowStart: Boolean = false,
    rowEnd: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val rail = LocalRailFocus.current
    Pressable(
        onClick = onClick, focusRequester = focusRequester, focusedScale = TvUi.buttonScale,
        // Left is not cancelled on a row's first chip: the rail is where it should go.
        modifier = modifier.focusProperties {
            if (rowStart) left = rail?.invoke() ?: FocusRequester.Cancel
            if (rowEnd) right = FocusRequester.Cancel
        },
    ) { state ->
        if (onFocused != null) LaunchedEffect(state.focused) { if (state.focused) onFocused() }
        val face = actionFace(state.focused, on, quiet = true)
        val fg = face.ink
        Row(
            face.paint(Modifier).height(TvUi.chipHeight)
                .padding(horizontal = when {
                    singleStrip -> if (Editions.current.side) 5.dp else 8.dp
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
        Column(Modifier.width(520.dp).floatingSurface().padding(TvUi.dialogInset)) {
            BasicText(stringResource(R.string.wp_remove_title), style = Type.Title)
            Spacer(Modifier.height(10.dp))
            BasicText(
                wp.title,
                style = Type.Body.copy(color = Palette.SecondaryLabel),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            BasicText(stringResource(R.string.ml_confirm), style = Type.Caption.copy(color = Palette.TertiaryLabel), maxLines = 2)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(TvUi.gutter)) {
                DialogChip(
                    stringResource(R.string.wp_cancel), danger = false, rowStart = true,
                    focusRequester = cancelFocus, rightFocus = removeFocus, onClick = onCancel,
                )
                DialogChip(
                    stringResource(R.string.ml_delete), danger = true, rowEnd = true,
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
        focusedScale = TvUi.buttonScale,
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
        val face = actionFace(state.focused, danger = danger)
        val fg = face.ink
        Row(
            face.paint(Modifier).height(TvUi.actionHeight).padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { BasicText(label, style = Type.Body.copy(color = fg)) }
    }
}

/** A pill that does something rather than choosing a value: white when focused, a glyph after its label. */
@Composable
private fun ActionChip(label: String, glyph: Glyph, onClick: () -> Unit, focusRequester: FocusRequester? = null) {
    val rail = LocalRailFocus.current
    Pressable(
        onClick = onClick, focusRequester = focusRequester, focusedScale = TvUi.buttonScale,
        modifier = Modifier.focusProperties {
            // A row whose only control is this pill: Left reaches the rail from it.
            left = rail?.invoke() ?: FocusRequester.Cancel
            right = FocusRequester.Cancel
        },
    ) { state ->
        val face = actionFace(state.focused)
        val fg = face.ink
        Row(
            face.paint(Modifier).height(TvUi.chipHeight)
                .padding(start = 20.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText(label, style = Type.Body.copy(color = fg))
            GlyphIcon(glyph, fg, 18.dp)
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
                BasicText(url.removePrefix("http://"), style = Type.Body.copy(fontSize = TvUi.heading), maxLines = 2)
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
