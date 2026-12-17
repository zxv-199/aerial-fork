package app.orchard.tv.ui.control

import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orchard.tv.CcPage
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.WallpaperFocus
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.apps.SourceLooks
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockAdjustment
import app.orchard.tv.settings.ClockSession
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.system.DeviceProfile
import app.orchard.tv.system.HisenseLaserPanel
import app.orchard.tv.system.HisenseLcdPanel
import app.orchard.tv.system.OutputDevice
import app.orchard.tv.system.Sounds
import app.orchard.tv.system.SourceKind
import app.orchard.tv.system.SystemProbe
import app.orchard.tv.ui.components.LocalControlsFocusable
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.components.dismissOnTap
import app.orchard.tv.ui.components.smoothBackground
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.home.MenuRow
import app.orchard.tv.ui.home.LocalAssignedLook
import app.orchard.tv.ui.home.dateText
import app.orchard.tv.ui.home.kidsTimeLine
import app.orchard.tv.ui.home.timeText
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.wallpaper.ClockOverlay
import app.orchard.tv.update.ReleaseNotes
import app.orchard.tv.update.Updates
import app.orchard.tv.wallpaper.PhoneServer
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PanelWarm { None, Fade, Scale }

/**
 * tvOS Control Center: a glass panel that drops in from the top-right corner over a blurred Home.
 * Inputs open as a second page inside the same panel, the way tvOS shows audio routes.
 */
@Composable
internal fun ControlCenter(
    clockMove: MutableState<ClockSession?>,
    visible: Boolean,
    requestedPage: CcPage,
    progress: State<Float>,
    lift: State<Float>,
    vm: HomeViewModel,
    now: LocalDateTime,
    iconMax: Int,
    shelfMax: Int,
    onOpen: (android.content.Intent) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onClose: () -> Unit,
    onPreviewTop: (Dp) -> Unit,
    /** Draw the closed panel once, nearly transparent, so that its first opening is not its first draw (HomeScreen). */
    warm: PanelWarm = PanelWarm.None,
    focusInputSettings: Boolean = false,
    focus: ControlCenterFocus = ControlCenterFocus.Default,
) {
    val reduced = LocalReducedMotion.current
    val panelOnScreen by remember(progress) { derivedStateOf { progress.value > 0f } }
    // Retain the outgoing layout until transparent so a secondary page never flashes Main.
    var lastPage by remember { mutableStateOf(requestedPage) }
    LaunchedEffect(requestedPage, visible) { if (visible) lastPage = requestedPage }
    val page = if (!visible && panelOnScreen) lastPage else requestedPage
    var fullPreview by remember(page) { mutableStateOf(false) }
    var comparing by remember(fullPreview) { mutableStateOf(false) }
    fun back() {
        if (page == CcPage.Looks) LookStudioState.dismiss()
        when (page) {
            CcPage.Main -> onClose()
            CcPage.IconSize, CcPage.ShelfSize -> vm.overlay = if (focus == ControlCenterFocus.Personalize) {
                Overlay.Wallpaper(if (page == CcPage.IconSize) WallpaperFocus.IconSize else WallpaperFocus.ShelfSize)
            } else Overlay.ControlCenter(focus = page.returnFocus())
            CcPage.Looks -> vm.overlay = if (focus == ControlCenterFocus.Personalize) {
                Overlay.Wallpaper(WallpaperFocus.Studio)
            } else Overlay.ControlCenter(focus = ControlCenterFocus.Looks)
            CcPage.Update -> vm.overlay = Overlay.Wallpaper(WallpaperFocus.Update)
            CcPage.InputSettings -> vm.overlay = Overlay.ControlCenter(CcPage.Inputs, focusInputSettings = true)
            else -> vm.overlay = Overlay.ControlCenter(focus = page.returnFocus())
        }
    }
    BackHandler(enabled = visible) { back() }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        // Let focus and the entrance reach the screen before checking for a new release.
        delay(250)
        Updates.checkIfStale(maxAgeMs = Updates.CONTROL_CENTER_MAX_AGE_MS)
    }
    // Whether Aerial is the default home, read again each time the panel opens. Recreated after a
    // standby kill, Aerial kept the "not the default home screen" it read while the firmware was
    // still waking, and the activity's polling (MainActivity) never ran: Xiaomi MiTV-AZFP0,
    // Android 9, whose log showed onCreate but no onStart for that instance (issue #892).
    LaunchedEffect(visible) { if (visible) vm.refreshPanel() }

    val movingClock = clockMove.value
    if (visible && page == CcPage.ClockSize && movingClock != null) {
        fun savePosition() {
            // A scheduled look may be active. Persist only the offsets, never its face or weather.
            AerialSettings.applyDisplay(AerialSettings.display.withOffsetsFrom(movingClock.selected))
            clockMove.value = null
        }
        ClockOverlay(movingClock, ClockAdjustment.Move, onResize = ::savePosition) {
            savePosition()
            back()
        }
        return
    }

    if (visible || panelOnScreen) Box(Modifier.fillMaxSize().dismissOnTap(onClose))

    val design = Editions.current
    var tools by remember(page) { mutableStateOf(false) }
    val themed = design.custom && !Restricted.active
    val primary = themed && (page == CcPage.Main || page == CcPage.Looks)
    val centered = page.livePreview || page == CcPage.Quick || page == CcPage.PanelOptions
    val panelWidth = if (primary) when (design) {
        Edition.Coast -> 854.dp
        Edition.Ocean -> if (page == CcPage.Looks) 764.dp else 712.dp
        Edition.Pine -> if (page == CcPage.Looks) 680.dp else 520.dp
        else -> 918.dp
    } else when (page) {
        CcPage.Main -> if (Restricted.active) 372.dp else 352.dp
        CcPage.Looks -> 920.dp
        CcPage.Scenes -> 560.dp
        CcPage.Quick -> 428.dp
        else -> 372.dp
    }
    val width by animateDpAsState(panelWidth,
        tween(if (reduced || !design.side || !primary) 0 else 240, easing = Motion.Glide),
        label = "control-width",
    )
    val panelTop = when {
        primary && tools -> if (design.side) 18.dp else 64.dp
        primary && design == Edition.Coast -> if (page == CcPage.Looks) 118.dp else 192.dp
        primary && design == Edition.Ocean -> if (page == CcPage.Looks) 62.dp else 102.dp
        primary && design == Edition.Silk -> if (page == CcPage.Looks) 53.dp else 90.dp
        primary -> 12.dp
        page == CcPage.Looks -> 10.dp
        else -> 24.dp
    }
    val sideInset = if (themed || page == CcPage.Looks) 20.dp else 28.dp
    val alignment = when {
        page == CcPage.ClockSize -> Alignment.BottomCenter
        themed && design == Edition.Pine -> Alignment.TopStart
        centered || themed -> Alignment.TopCenter
        else -> Alignment.TopEnd
    }
    Box(Modifier.fillMaxSize().padding(top = panelTop, start = sideInset, end = sideInset,
        bottom = if (page == CcPage.ClockSize) 20.dp else 0.dp),
        contentAlignment = alignment) {
        if (fullPreview) {
            var showHint by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(3400)
                showHint = false
            }
            if (showHint || comparing) BasicText(
                stringResource(if (comparing) R.string.atelier_original else R.string.atelier_compare),
                Modifier.align(Alignment.TopCenter).background(Color(0xCF0A1221), RoundedCornerShape(18.dp))
                    .padding(horizontal = 17.dp, vertical = 8.dp),
                style = Type.Callout.copy(color = Color.White),
            )
        }
        // The fade is normally drawn into an unscaled layer. When it reaches full
        // opacity the spring is still scaling the contents directly. Prime both
        // transforms inside a faint parent, never fading every child individually.
        val priming = warm != PanelWarm.None && !visible && !panelOnScreen
        val sample = if (priming && warm == PanelWarm.Scale)
            Modifier.graphicsLayer(scaleX = .97f, scaleY = .97f) else Modifier
        Box(
            Modifier.graphicsLayer {
                val amount = progress.value
                alpha = if (fullPreview) 0f else if (priming) .004f else amount
                val depth = if (reduced || priming) 0f else lift.value
                scaleX = 1f - .032f * depth
                scaleY = scaleX
                translationY = 10.dp.toPx() * depth
                transformOrigin = TransformOrigin(when (alignment) {
                    Alignment.TopCenter -> .5f
                    Alignment.TopStart -> .05f
                    else -> .95f
                }, .58f)
                translationX = when {
                    !visible && !priming && amount <= 0f -> size.width * 3f
                    alignment == Alignment.TopStart -> -TvUi.gap.toPx() * depth
                    alignment == Alignment.TopEnd -> TvUi.gap.toPx() * depth
                    else -> 0f
                }
            }.then(sample),
        ) {
            CompositionLocalProvider(LocalControlsFocusable provides visible) {
            Column(
                Modifier
                    .width(width)
                    .consumeTaps()
                    .then(if (themed) Modifier.editionPanel(design, solid = !primary || tools) else Modifier.controlSurface()),
            ) {
                AnimatedContent(
                    targetState = if (page.adjusting) CcPage.IconSize else page,
                    transitionSpec = {
                        // Fade only, and snap the panel size. Animating the panel's height re-measures
                        // both pages (and their scrollables) every frame, and sliding the new page on
                        // top of the cross-fade makes its first frame land late; on low-end TV SoCs
                        // that is felt as a stutter when opening and leaving pages.
                        (fadeIn(tween(if (reduced) 0 else 115, easing = Motion.EaseOut)) togetherWith fadeOut(tween(0)))
                            .using(SizeTransform { _, _ -> tween(0) })
                    },
                    label = "cc-page",
                ) { p ->
                    // Keep room for focused rows inside the fade layer so their scaled edges are not clipped.
                    val inset = if (p == CcPage.Looks) TvUi.gutter else 14.dp
                    Box(Modifier.padding(horizontal = if (p == CcPage.Looks) 20.dp else inset, vertical = inset)) pageContent@{
                        // Closing sets the page back to Main while the panel fades out; that page must
                        // not take focus from the tile Home has just put it back on.
                        if (p != page && !(p == CcPage.IconSize && page.adjusting)) return@pageContent
                        when (p) {
                            CcPage.Main -> if (Restricted.active) {
                                KidsPage(vm, now, visible)
                            } else {
                                SofaDashboard(vm, now, iconMax, shelfMax, visible, focus, onClose, onOpen)
                            }
                            CcPage.Looks -> {
                                val density = LocalDensity.current
                                var contentHeight by remember { mutableStateOf(0.dp) }
                                LaunchedEffect(fullPreview, contentHeight, panelTop, visible) {
                                    if (visible) onPreviewTop(if (fullPreview) 0.dp else panelTop + inset * 2 + contentHeight + 8.dp)
                                }
                                Box(Modifier.onSizeChanged { contentHeight = with(density) { it.height.toDp() } }) {
                                    LookStudio(fullPreview, { fullPreview = it }, comparing, { comparing = it }, { tools = it }) { back() }
                                }
                            }
                            CcPage.Quick -> QuickActions(vm, { back() }, onLaunch, onOpen)
                            CcPage.Scenes -> ScenePanel(vm, iconMax, shelfMax) { back() }
                            CcPage.PanelOptions -> ShortcutOrder { back() }
                            CcPage.IconSize, CcPage.ShelfSize, CcPage.ClockSize -> {
                                val look = LocalAssignedLook.current
                                SizePanel(vm, page, focus, iconMax, shelfMax, onMove = {
                                    clockMove.value = ClockSession(look.display).apply { adjust(ClockAdjustment.Move) }
                                }, back = ::back)
                            }
                            CcPage.Inputs -> InputsPage(vm, visible && page == p, focusInputSettings, onOpen, ::back)
                            CcPage.InputSettings -> InputSettingsPage(vm, visible && page == p, ::back)
                            CcPage.Update -> UpdatePage(visible, ::back)
                            CcPage.Setup -> SetupPage(vm, visible, onOpen, ::back)
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Control Center in Kids and Elders mode (Restricted): the time, brightness, the day's
 * time left, and leaving the mode with the PIN. No inputs, network, settings or Personalize.
 */
@Composable
private fun KidsPage(vm: HomeViewModel, now: LocalDateTime, takeFocus: Boolean) {
    val first = remember { FocusRequester() }
    val context = LocalContext.current
    val laser = remember { HisenseLaserPanel.usable(context) }
    val showsBrightness = remember { OutputDevice.showsBrightness() && !SystemProbe.hidesBrightness(context) }
    PollBrightness(vm, laser, enabled = takeFocus)
    LaunchedEffect(Unit) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    Column {
        BasicText(timeText(now), style = Type.SmallClock.copy(fontSize = Type.LargeTitle.fontSize * 1.05f))
        BasicText(dateText(now), style = Type.Callout)
        kidsTimeLine()?.let {
            Spacer(Modifier.height(6.dp))
            BasicText(it, style = Type.Callout.copy(color = Palette.SecondaryLabel))
        }
        Spacer(Modifier.height(12.dp))
        if (showsBrightness) BrightnessRow(vm, laser)
        Spacer(Modifier.height(6.dp))
        MenuRow(
            Glyph.Shield,
            stringResource(if (Restricted.kind == RestrictedKind.Kids) R.string.cc_kids_leave else R.string.cc_elders_leave),
            focusRequester = first,
            onClick = vm::leaveKidsMode,
        )
    }
}

@Composable
internal fun dashboardHasBrightness(): Boolean {
    val context = LocalContext.current
    return remember(context) { OutputDevice.showsBrightness() && !SystemProbe.hidesBrightness(context) }
}

@Composable
internal fun DashboardBrightness(vm: HomeViewModel, active: Boolean) {
    val context = LocalContext.current
    val laser = remember(context) { HisenseLaserPanel.usable(context) }
    PollBrightness(vm, laser, enabled = active)
    BrightnessRow(vm, laser)
}

/** The QR carries only the read-only guide address. The manager URL stays private. */
@Composable
private fun installationQr(setup: Boolean): ImageBitmap? {
    val context = LocalContext.current
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(setup) {
        qr = withContext(Dispatchers.IO) {
            val guide = PhoneServer.guideUrl(context)
            val url = if (guide != null) {
                "$guide#v=${Updates.current}&setup=${if (setup) 1 else 0}"
            } else {
                if (setup) Updates.PROJECT_URL else "${Updates.PROJECT_URL}/releases/latest"
            }
            PhoneServer.qr(url).asImageBitmap()
        }
    }
    return qr
}

@Composable
private fun UpdatePage(takeFocus: Boolean, back: () -> Unit) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    DisposableEffect(Unit) { onDispose { Updates.resetInstall() } }
    val canInstall = remember { Updates.canInstall(context) }
    val qr = installationQr(setup = false)
    Column {
        MenuRow(
            Glyph.ChevronLeft, stringResource(R.string.cc_update_title, Updates.available ?: Updates.current),
            focusRequester = if (canInstall) null else first,
            onClick = back,
        )
        if (canInstall) {
            val state = Updates.install
            MenuRow(
                Glyph.Download,
                when (state) {
                    is Updates.Install.Downloading -> stringResource(R.string.cc_update_downloading, (state.fraction * 100).toInt())
                    Updates.Install.Waiting -> stringResource(R.string.cc_update_waiting)
                    else -> stringResource(R.string.cc_update_install)
                },
                focusRequester = first,
                onClick = { Updates.install(context) },
            )
        }
        Column(Modifier.padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(10.dp))
            val status = when (val state = Updates.install) {
                Updates.Install.Waiting -> stringResource(R.string.cc_update_waiting)
                Updates.Install.Opened -> stringResource(R.string.cc_update_opened)
                Updates.Install.NeedsPermission -> stringResource(R.string.cc_update_permission)
                Updates.Install.NeedsStoragePermission -> stringResource(R.string.cc_update_storage_permission)
                is Updates.Install.Failed -> stringResource(
                    when (state.reason) {
                        Updates.Failure.Download -> R.string.cc_update_failed_download
                        Updates.Failure.Blocked -> R.string.cc_update_failed_blocked
                        Updates.Failure.NotOfficial -> R.string.cc_update_failed_signature
                        Updates.Failure.NotNewer -> R.string.cc_update_failed_older
                    },
                )
                else -> stringResource(R.string.cc_update_current, Updates.current)
            }
            BasicText(status, style = Type.Caption)
        }
        // Read when the page opens too: the check that found the version may have missed them.
        LaunchedEffect(Unit) { if (Updates.notes.isEmpty()) Updates.loadNotes() }
        Updates.notes.takeIf { it.isNotEmpty() }?.let { notes ->
            Spacer(Modifier.height(10.dp))
            UpdateNotes(notes)
        }
        Column(Modifier.padding(horizontal = 14.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(104.dp).smoothBackground(Color.White, 12.dp).padding(TvUi.gap)) {
                    qr?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(stringResource(if (canInstall) R.string.cc_update_scan_else else R.string.cc_update_scan), style = Type.Body)
                    Spacer(Modifier.height(6.dp))
                    BasicText(stringResource(R.string.cc_update_keeps), style = Type.Caption)
                }
            }
        }
    }
}

/**
 * What the update brings, release by release. The lines are not controls: focused (Down from the
 * install button), Up and Down scroll it a few lines at a time, and past either end focus moves on
 * as from any row. The panel has room for about ten lines under the install button and above the
 * QR code; a bar on the right shows how much more there is.
 */
@Composable
private fun UpdateNotes(notes: List<ReleaseNotes>) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    val step = with(LocalDensity.current) { 64.dp.toPx() }
    val glow by animateFloatAsState(if (focused) 1f else 0f, tween(140, easing = Motion.EaseOut), label = "notes-focus")
    val scrollable = scroll.maxValue > 0
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = glow }.smoothBackground(Palette.Fill, 12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 164.dp)
                .onFocusChanged { focused = it.isFocused }
                .onKeyEvent { e ->
                    val down = when (e.nativeKeyEvent.keyCode) {
                        NativeKeyEvent.KEYCODE_DPAD_DOWN -> true
                        NativeKeyEvent.KEYCODE_DPAD_UP -> false
                        else -> return@onKeyEvent false
                    }
                    if (if (down) scroll.value >= scroll.maxValue else scroll.value <= 0) return@onKeyEvent false
                    if (e.type == KeyEventType.KeyDown) {
                        Sounds.step()
                        scope.launch { scroll.animateScrollBy(if (down) step else -step, spring(dampingRatio = 1f, stiffness = 500f)) }
                    }
                    true
                }
                .focusProperties { canFocus = scrollable }
                .focusable()
                .drawWithContent {
                    drawContent()
                    if (scroll.maxValue <= 0) return@drawWithContent
                    // The scroll bar, inside the right padding.
                    val track = size.height - 16.dp.toPx()
                    val thumb = (track * size.height / (size.height + scroll.maxValue)).coerceAtLeast(12.dp.toPx())
                    val top = 8.dp.toPx() + (track - thumb) * scroll.value / scroll.maxValue
                    drawRoundRect(
                        if (focused) Palette.SecondaryLabel else Palette.TertiaryLabel,
                        topLeft = Offset(size.width - 6.dp.toPx(), top),
                        size = Size(2.5.dp.toPx(), thumb),
                        cornerRadius = CornerRadius(1.25.dp.toPx()),
                    )
                }
                .verticalScroll(scroll)
                .padding(start = 14.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            notes.forEachIndexed { i, release ->
                if (i > 0) Spacer(Modifier.height(10.dp))
                BasicText(stringResource(R.string.cc_update_notes, release.version), style = Type.Callout.copy(color = Palette.Label))
                release.changes.forEach { line ->
                    Row(Modifier.padding(top = 4.dp)) {
                        BasicText("•", style = Type.Caption, modifier = Modifier.width(10.dp))
                        BasicText(line, style = Type.Caption, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * For a TV where Aerial was installed from the APK alone (a USB stick, an app store): it opens, but
 * Home, power-on and wake still go to the stock launcher (issue #213). The settings pages that can
 * fix that on the TV itself, where the TV has them, and a QR code to the setup guide.
 */
@Composable
private fun SetupPage(vm: HomeViewModel, takeFocus: Boolean, onOpen: (android.content.Intent) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    val guard = remember { SystemProbe.guardSettingsIntent(context) }
    val home = remember { SystemProbe.homeSettingsIntent(context) }
    val revival = remember { SystemProbe.revivalSettingsIntent(context) }
    val qr = installationQr(setup = true)
    Column {
        MenuRow(Glyph.ChevronLeft, stringResource(R.string.cc_setup_title), focusRequester = first, onClick = back)
        BasicText(stringResource(R.string.cc_setup_body), style = Type.Caption, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        guard?.let { MenuRow(Glyph.Shield, stringResource(R.string.cc_setup_guard), onClick = { vm.whenUnlocked { onOpen(it) } }, trailing = stringResource(R.string.cc_setup_guard_where) + " ›") }
        home?.let { MenuRow(Glyph.Check, stringResource(R.string.cc_setup_home), onClick = { vm.whenUnlocked { onOpen(it) } }, trailing = "›") }
        revival?.let { MenuRow(Glyph.Moon, stringResource(R.string.cc_setup_revival), onClick = { vm.whenUnlocked { onOpen(it) } }, trailing = stringResource(R.string.cc_setup_revival_where) + " ›") }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp)) {
            Box(Modifier.size(104.dp).smoothBackground(Color.White, 12.dp).padding(TvUi.gap)) {
                qr?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                BasicText(stringResource(R.string.cc_setup_scan), style = Type.Body)
                Spacer(Modifier.height(6.dp))
                BasicText(stringResource(R.string.cc_setup_scan_hint), style = Type.Caption)
            }
        }
    }
}

/**
 * A Control Center slider: focus it, then Left and Right change the level, OK does [onClick].
 * Shared by the panel's controls. On a touch screen a tap does [onClick]
 * and a sideways drag steps the level, [steps] steps across the width of the row.
 */
@Composable
internal fun SliderRow(
    glyph: Glyph,
    /** A spoken name for rows represented by a glyph. */
    label: String,
    level: Float,
    value: String,
    steps: Int,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    switchRow: ((Int) -> Unit)? = null,
    showLabel: Boolean = true,
    onLongSelect: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    // Each step ticks, as focus does; a step past either end bumps instead. Read through state:
    // the drag handler below is made once and outlives this composition's values.
    val atLevel by rememberUpdatedState(level)
    val doStep by rememberUpdatedState(onStep)
    val step = { by: Int ->
        if ((by > 0 && atLevel >= 0.999f) || (by < 0 && atLevel <= 0.001f)) Sounds.limit() else Sounds.step()
        doStep(by)
    }
    val stepCount by rememberUpdatedState(steps.coerceAtLeast(1))
    Pressable(
        onClick = onClick,
        onLongSelect = onLongSelect,
        focusedScale = TvUi.rowScale,
        modifier = modifier.fillMaxWidth(),
        label = label,
        focusRequester = focusRequester,
        onKey = { e ->
            val code = e.nativeKeyEvent.keyCode
            if (switchRow != null && (code == NativeKeyEvent.KEYCODE_DPAD_UP || code == NativeKeyEvent.KEYCODE_DPAD_DOWN)) {
                if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0)
                    switchRow(if (code == NativeKeyEvent.KEYCODE_DPAD_UP) -1 else 1)
                return@Pressable true
            }
            if (code != NativeKeyEvent.KEYCODE_DPAD_LEFT && code != NativeKeyEvent.KEYCODE_DPAD_RIGHT) return@Pressable false
            if (e.type == KeyEventType.KeyDown) step(if (code == NativeKeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1)
            true
        },
    ) { state ->
        val accent = controlAccent()
        val fg = if (state.focused) accent else Palette.Label
        val fraction by animateFloatAsState(level.coerceIn(0f, 1f),
            spring(dampingRatio = 1f, stiffness = 700f), label = "slider-level")
        Row(
            Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    // The level only moves in the steps the system takes, so the drag is counted
                    // out in steps rather than set to an exact point.
                    var travelled = 0f
                    detectHorizontalDragGestures(onDragStart = { travelled = 0f }) { change, dx ->
                        change.consume()
                        travelled += dx
                        val pitch = size.width.toFloat() / stepCount
                        while (travelled >= pitch) { step(1); travelled -= pitch }
                        while (travelled <= -pitch) { step(-1); travelled += pitch }
                    }
                }
                .clip(RoundedCornerShape(TvUi.control))
                .background(Palette.Label.copy(alpha = if (state.focused) .12f else if (Editions.current.custom) 0f else .07f))
                .then(
                    if (!state.focused && Editions.current.custom) Modifier
                    else if (Palette.accentIsRainbow && state.focused) {
                        Modifier.smoothBorder(2.dp, Palette.Rainbow, 12.dp)
                    } else {
                        Modifier.smoothBorder(if (state.focused) 2.dp else 1.dp, if (state.focused) accent else Palette.Hairline, 12.dp)
                    },
                )
                .height(if (switchRow != null) 42.dp else 35.dp).padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showLabel) GlyphIcon(glyph, fg, 18.dp, level = level)
            if (switchRow == null && showLabel) BasicText(
                label, Modifier.widthIn(max = 96.dp),
                style = Type.Callout.copy(color = fg, fontSize = TvUi.detail),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Canvas(Modifier.weight(1f).height(6.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Palette.Label.copy(alpha = 0.12f), cornerRadius = r)
                val levelSize = Size(size.width * fraction, size.height)
                if (Palette.accentIsRainbow) {
                    drawRoundRect(Brush.horizontalGradient(Palette.Rainbow, startX = 0f, endX = levelSize.width.coerceAtLeast(1f)), size = levelSize, cornerRadius = r)
                } else {
                    drawRoundRect(accent, size = levelSize, cornerRadius = r)
                }
                if (switchRow != null) {
                    drawCircle(Palette.Label.copy(alpha = .5f), radius = 1.dp.toPx(), center = center)
                }
                val knob = Offset(levelSize.width, center.y)
                drawCircle(accent.copy(.2f), radius = 8.dp.toPx(), center = knob)
                drawCircle(fg, radius = 5.dp.toPx(), center = knob)
            }
            if (switchRow == null) BasicText(
                value,
                style = Type.Headline.copy(color = fg, textAlign = TextAlign.End),
                modifier = Modifier.widthIn(min = 28.dp),
            )
        }
    }
}

@Composable
private fun SizePanel(
    vm: HomeViewModel,
    page: CcPage,
    focus: ControlCenterFocus,
    iconMax: Int,
    shelfMax: Int,
    onMove: () -> Unit,
    back: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    val control = sizeControl(page, iconMax, shelfMax)
    val value = stringResource(R.string.cc_scale_value, control.current())
    val clock = page == CcPage.ClockSize
    val reset = { control.set(AerialSettings.DEFAULT_SCALE_PERCENT) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PanelHeader(stringResource(control.label), back) {
            BasicText(value, style = Type.Title.copy(color = Palette.Label))
        }
        SliderRow(
            glyph = control.glyph, label = stringResource(control.label),
            level = control.fraction(), value = value, focusRequester = first,
            steps = (control.max - control.min) / control.step, onStep = control::adjust,
            modifier = Modifier.semantics { stateDescription = value },
            switchRow = { direction ->
                val count = if (focus == ControlCenterFocus.Personalize) 2 else sizePages.size
                val next = sizePages[(sizePages.indexOf(page) + direction + count) % count]
                vm.overlay = Overlay.ControlCenter(next, focus = focus)
            },
            onClick = if (clock) onMove else reset,
            onLongSelect = if (clock) reset else null,
        )
        BasicText(stringResource(if (clock) R.string.sofa_clock_size_hint else R.string.sofa_size_hint), style = Type.Callout.copy(
            fontSize = TvUi.detail, color = Palette.Label.copy(alpha = .85f), textAlign = TextAlign.Center,
        ), modifier = Modifier.fillMaxWidth())
    }
}

/** Reads the level every 700 ms while the brightness row is on screen. Neither the DLP light
 * engine nor the picture service announces a change, and the TV's own slider can be moved with the
 * panel still up, so nothing else would refresh either.
 *
 * Only the on-screen copy polls: the closed panel draws this page once at 1 %, so that its first
 * opening is not its first draw (ControlCenter's warm path), and a LaunchedEffect runs from there
 * too — that copy would read the picture service for a panel nobody can see.
 */
@Composable
private fun PollBrightness(vm: HomeViewModel, laser: Boolean, enabled: Boolean) {
    val context = LocalContext.current
    val xgimi = remember { SystemProbe.xgimiBrightnessLevel() != null }
    LaunchedEffect(xgimi, laser, enabled) {
        if (!enabled || (!xgimi && !laser && !DeviceProfile.hisenseLcd)) return@LaunchedEffect
        // XGIMI's Boost is discovered once, before the first poll; it has no saying on a laser set.
        if (xgimi) vm.discoverBrightnessBoost()
        while (isActive) {
            delay(700)
            vm.refreshBrightness()
        }
    }
}

/**
 * Brightness where Aerial may change it; otherwise a row that opens the TV's picture settings, and
 * says so: a bare "Brightness" with no slider read as broken (Vidda 85V1F-S, FFalcon, issue #130).
 */
@Composable
private fun BrightnessRow(vm: HomeViewModel, laser: Boolean) {
    val context = LocalContext.current
    // XGIMI (GMUI): the real brightness is the DLP light-engine level. It reads through the HAL
    // class (SystemProbe.xgimiBrightnessLevel) and, on this firmware, writes through it too, so the
    // row is a slider of the light engine's own levels (1..10) rather than a percentage of the
    // system setting that moves nothing. [laser] comes from the page: it is the light source's own
    // 0..10 level, which the system setting does not move either.
    val xgimi = remember { SystemProbe.xgimiBrightnessLevel() != null }
    val level = vm.brightness
    if (level == null) {
        DashboardButton(
            stringResource(R.string.cc_brightness), Glyph.Sun, Modifier.fillMaxWidth(),
            compact = true, value = stringResource(R.string.cc_brightness_in_settings),
        ) {
            vm.overlay = Overlay.None
            SystemProbe.openPictureSettings(context)
        }
    } else {
        SliderRow(
            label = stringResource(R.string.cc_brightness),
            glyph = Glyph.Sun,
            level = level,
            // A laser set's level is 11 notches of its own, not a percentage of anything: show the
            // notch, the number the TV's own slider shows (4, not 40).
            value = when {
                DeviceProfile.hisenseLcd -> HisenseLcdPanel.notch(level).toString() + " / " + HisenseLcdPanel.MAX
                vm.brightnessBoost == true -> "10+"
                laser -> Math.round(level * HisenseLaserPanel.LEVEL_MAX).toString()
                else -> stringResource(R.string.cc_scale_value, Math.round(level * 100))
            },
            // Brightness.adjust moves 5% a step, and stops at 1%; XGIMI steps its own levels and a
            // Hisense laser set its own 11 notches. Only the drag pitch follows this; a key is one
            // step either way.
            steps = when {
                DeviceProfile.hisenseLcd -> HisenseLcdPanel.MAX
                laser -> HisenseLaserPanel.LEVEL_MAX
                xgimi -> SystemProbe.xgimiBrightnessMax
                else -> 20
            },
            onStep = vm::adjustBrightness,
            onClick = {},
        )
    }
}

@Composable
private fun InputsPage(
    vm: HomeViewModel,
    takeFocus: Boolean,
    focusInputSettings: Boolean,
    onOpen: (android.content.Intent) -> Unit,
    back: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val settings = remember { FocusRequester() }
    val shown = vm.shownSources
    val empty = vm.sources.isEmpty()
    LaunchedEffect(takeFocus, focusInputSettings, empty, shown.isEmpty()) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        val target = if ((focusInputSettings || shown.isEmpty()) && vm.sources.isNotEmpty()) settings else first
        runCatching { target.requestFocus() }
    }
    Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState())) {
        MenuRow(Glyph.ChevronLeft, stringResource(R.string.cc_inputs), onClick = back,
            focusRequester = if (empty) first else null)
        Spacer(Modifier.height(8.dp))
        if (shown.isEmpty()) {
            BasicText(stringResource(R.string.cc_no_inputs), style = Type.Callout, modifier = Modifier.padding(14.dp))
        }
        val connected = stringResource(R.string.input_connected)
        shown.forEachIndexed { i, source ->
            MenuRow(
                glyph = when (source.kind) {
                    SourceKind.Hdmi, SourceKind.DisplayPort -> Glyph.Hdmi
                    SourceKind.Tuner -> Glyph.Antenna
                    SourceKind.Av -> Glyph.Av
                    SourceKind.Usb -> Glyph.Usb
                    SourceKind.Other -> Glyph.Input
                },
                text = source.label,
                // What the owner named the input on its tile, else what HDMI-CEC reports.
                trailing = SourceLooks.of(source.id)?.let { it.name ?: it.device?.let { d -> stringResource(d.label) } }
                    ?: source.deviceName ?: if (source.connected) connected else null,
                focusRequester = if (i == 0) first else null,
                onClick = { onOpen(source.intent) },
            )
        }
        // Switching is this page's one job; what Aerial does with the inputs is a page further in.
        if (vm.sources.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            MenuRow(
                Glyph.Gear, stringResource(R.string.cc_inputs_settings),
                onClick = { vm.overlay = Overlay.ControlCenter(CcPage.InputSettings) },
                focusRequester = settings,
            )
        }
    }
}

/**
 * What Aerial does with the inputs: which ones are tiles on Home (any number) and which one the
 * TV starts on (one, or none). Kept apart from the list that switches inputs.
 */
@Composable
private fun InputSettingsPage(vm: HomeViewModel, takeFocus: Boolean, back: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(takeFocus, vm.sources.isEmpty()) {
        if (!takeFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }
    fun name(source: app.orchard.tv.system.TvSource) = source.deviceName?.let { "${source.label} · $it" } ?: source.label
    Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState())) {
        MenuRow(Glyph.ChevronLeft, stringResource(R.string.cc_inputs_settings), onClick = back,
            focusRequester = if (vm.sources.isEmpty()) first else null)

        val shown = vm.shownSources
        // Which inputs the list has: firmwares list ports the TV does not have (issue #279).
        Spacer(Modifier.height(10.dp))
        BasicText(stringResource(R.string.cc_inputs_list), style = Type.Callout, modifier = Modifier.padding(start = 14.dp, bottom = 6.dp))
        vm.sources.forEachIndexed { i, source ->
            val listed = source.id !in AerialSettings.hiddenSources
            ChoiceRow(
                text = name(source),
                selected = listed,
                focusRequester = if (i == 0) first else null,
                onClick = { vm.setSourceHidden(source, listed) },
            )
        }
        BasicText(
            stringResource(R.string.cc_inputs_list_hint),
            style = Type.Caption,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
        )

        Spacer(Modifier.height(18.dp))
        BasicText(stringResource(R.string.cc_inputs_pin), style = Type.Callout, modifier = Modifier.padding(start = 14.dp, bottom = 6.dp))
        shown.forEach { source ->
            val pinned = source.id in AerialSettings.pinnedSources
            ChoiceRow(
                text = name(source),
                selected = pinned,
                focusRequester = null,
                onClick = { vm.setSourcePinned(source, !pinned) },
            )
        }
        BasicText(
            stringResource(R.string.cc_inputs_pin_hint),
            style = Type.Caption,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
        )

        Spacer(Modifier.height(18.dp))
        BasicText(stringResource(R.string.cc_inputs_boot), style = Type.Callout, modifier = Modifier.padding(start = 14.dp, bottom = 6.dp))
        ChoiceRow(
            text = stringResource(R.string.cc_inputs_boot_none),
            selected = !AerialSettings.hasBootTarget,
            focusRequester = null,
            onClick = { vm.chooseBootTarget() },
        )
        // An app is chosen from its tile's menu; here it only shows, and "nothing" clears it.
        AerialSettings.bootApp?.let { pkg ->
            ChoiceRow(
                text = vm.entry(pkg)?.label ?: pkg,
                selected = true,
                focusRequester = null,
                onClick = {},
            )
        }
        shown.forEach { source ->
            ChoiceRow(
                text = name(source),
                selected = source.id == AerialSettings.bootSource,
                focusRequester = null,
                onClick = { vm.chooseBootTarget(sourceId = source.id) },
            )
        }
        BasicText(
            stringResource(R.string.cc_inputs_boot_hint),
            style = Type.Caption,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
        )

        // A device switching itself on over HDMI-CEC takes the TV (issue #1020); off unless chosen.
        Spacer(Modifier.height(18.dp))
        BasicText(stringResource(R.string.cc_inputs_cec), style = Type.Callout, modifier = Modifier.padding(start = 14.dp, bottom = 6.dp))
        ChoiceRow(stringResource(R.string.st_on), AerialSettings.cecSwitch, null) { AerialSettings.chooseCecSwitch(true) }
        ChoiceRow(stringResource(R.string.st_off), !AerialSettings.cecSwitch, null) { AerialSettings.chooseCecSwitch(false) }
        BasicText(
            stringResource(R.string.cc_inputs_cec_hint),
            style = Type.Caption,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp),
        )
    }
}

/** A row in a list of choices: the chosen one carries a check, as in tvOS settings. */
@Composable
private fun ChoiceRow(text: String, selected: Boolean, focusRequester: FocusRequester?, onClick: () -> Unit) {
    Pressable(onClick = onClick, focusRequester = focusRequester, focusedScale = TvUi.rowScale, modifier = Modifier.fillMaxWidth()) { state ->
        val face = actionFace(state.focused, selected, quiet = true)
        val fg = face.ink
        Row(
            face.paint(Modifier.fillMaxWidth()).height(TvUi.rowHeight).padding(horizontal = TvUi.inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(text, style = Type.Body.copy(color = fg), modifier = Modifier.weight(1f))
            if (selected) GlyphIcon(Glyph.Check, fg, 16.dp)
        }
    }
}
