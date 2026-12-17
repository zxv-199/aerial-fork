package app.orchard.tv.ui.control

import android.content.Intent
import android.view.KeyEvent as NativeKey
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.CcPage
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.settings.ClockDisplay
import app.orchard.tv.ui.home.fitClock
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.PanelShortcut
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.system.LaunchFallback
import app.orchard.tv.system.NetKind
import app.orchard.tv.system.Sounds
import app.orchard.tv.system.SystemProbe
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.smoothBorder
import app.orchard.tv.ui.home.timeText
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.PanelTone
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import java.time.LocalDateTime

internal fun CcPage.returnFocus() = when (this) {
    CcPage.Looks -> ControlCenterFocus.Looks
    CcPage.Inputs -> ControlCenterFocus.Inputs
    CcPage.Setup -> ControlCenterFocus.Quick
    CcPage.Quick -> ControlCenterFocus.Quick
    CcPage.Scenes -> ControlCenterFocus.Scenes
    CcPage.PanelOptions -> ControlCenterFocus.Options
    CcPage.IconSize -> ControlCenterFocus.IconSize
    CcPage.ShelfSize -> ControlCenterFocus.ShelfSize
    CcPage.ClockSize -> ControlCenterFocus.ClockSize
    else -> ControlCenterFocus.Personalize
}

internal fun panelGradient(tone: PanelTone, light: Boolean, alpha: Float): Brush {
    val body = tone.surface(light)
    val top = if (light) lerp(body, Color.White, .82f) else lerp(body, tone.bright, .16f)
    val end = if (light) lerp(body, tone.deep, .048f) else lerp(body, Color.Black, .48f)
    val gleam = lerp(body, if (light) Color.White else tone.bright, if (light) .66f else .11f)
    return Brush.linearGradient(
        0f to top.copy(alpha), .29f to body.copy(alpha), .55f to end.copy(alpha),
        .76f to gleam.copy(alpha), 1f to end.copy(alpha),
    )
}

/** Shared glass and hairline for both settings surfaces. */
@Composable
internal fun Modifier.controlSurface(): Modifier {
    val light = Palette.lightPanels
    val opacity = when (AerialSettings.panelStyle) {
        AerialSettings.PANEL_CLEAR -> .5f
        AerialSettings.PANEL_SOLID -> .94f
        AerialSettings.PANEL_OPAQUE -> 1f
        else -> .7f
    }
    val tone = PanelTone.fromId(AerialSettings.accentTheme)
    val fill = remember(tone, light) { panelGradient(tone, light, 1f) }
    return panelGlass(fill, opacity)
}

internal class DockScale(
    val min: Int, val max: Int, val label: Int, val glyph: Glyph, val get: () -> Int, val set: (Int) -> Unit,
) {
    private val normal = AerialSettings.DEFAULT_SCALE_PERCENT
    val step = if (max - normal < 20) 1 else 2
    fun current() = get().coerceIn(min, max)
    fun fraction(): Float {
        val delta = current() - normal
        val span = if (delta < 0) normal - min else max - normal
        return .5f + .5f * delta / span.coerceAtLeast(1)
    }
    fun adjust(direction: Int) {
        val old = current()
        val next = (old + direction * step).coerceIn(min, max)
        set(if ((old - normal) * (next - normal) < 0) normal else next)
    }
}

internal val sizePages = listOf(CcPage.IconSize, CcPage.ShelfSize, CcPage.ClockSize)

internal fun sizeControl(page: CcPage, iconMax: Int, shelfMax: Int) = when (page) {
    CcPage.ClockSize -> DockScale(
        ClockDisplay.MIN_SCALE, ClockDisplay.MAX_SCALE, R.string.st_clock_size, Glyph.Clock,
        { AerialSettings.display.scale }, { AerialSettings.applyDisplay(AerialSettings.display.copy(scale = it)) },
    )
    CcPage.IconSize -> DockScale(
        AerialSettings.APP_ICON_SIZE_MIN, iconMax, R.string.cc_icon_size, Glyph.Move,
        { AerialSettings.iconSizePercent }, AerialSettings::chooseIconSize,
    )
    CcPage.ShelfSize -> DockScale(
        AerialSettings.SHELF_SIZE_MIN, shelfMax, R.string.cc_shelf_size, Glyph.ShelfSize,
        { AerialSettings.shelfSizePercent }, AerialSettings::chooseShelfSize,
    )
    else -> error("Not a size adjustment: $page")
}

@Composable
internal fun PanelHeader(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Pressable(onClick = back, label = stringResource(R.string.sofa_back)) { state ->
            Box(Modifier.size(28.dp).background(if (state.focused) Palette.Label else Palette.Label.copy(.09f), CircleShape),
                contentAlignment = Alignment.Center) {
                GlyphIcon(Glyph.ChevronLeft, if (state.focused) Palette.Ink else Palette.Label, 14.dp)
            }
        }
        Spacer(Modifier.width(9.dp))
        BasicText(title, style = Type.Headline.copy(fontSize = 17.sp), maxLines = 1,
            modifier = Modifier.weight(1f), overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

private val PanelShortcut.label get() = when (this) {
    PanelShortcut.Looks -> R.string.sofa_try
    PanelShortcut.Inputs -> R.string.cc_inputs
    PanelShortcut.Network -> R.string.cc_network
    PanelShortcut.Personalize -> R.string.wp_title
}

private val PanelShortcut.glyph get() = when (this) {
    PanelShortcut.Looks -> Glyph.Wand
    PanelShortcut.Inputs -> Glyph.Input
    PanelShortcut.Network -> Glyph.Wifi
    PanelShortcut.Personalize -> Glyph.Palette
}

private val PanelShortcut.focus get() = when (this) {
    PanelShortcut.Looks -> ControlCenterFocus.Looks
    PanelShortcut.Inputs -> ControlCenterFocus.Inputs
    PanelShortcut.Network -> ControlCenterFocus.Network
    PanelShortcut.Personalize -> ControlCenterFocus.Personalize
}

@Composable
internal fun SofaDashboard(
    vm: HomeViewModel, now: LocalDateTime, iconMax: Int, shelfMax: Int,
    active: Boolean, focus: ControlCenterFocus, close: () -> Unit, onOpen: (Intent) -> Unit,
) {
    val first = remember { FocusRequester() }
    val design = Editions.current
    val switch = remember { FocusRequester() }
    val switching = remember { booleanArrayOf(false) }
    val shortcuts = SofaSettings.panelOrder
    val brightness = SofaSettings.shows(SofaSettings.BRIGHTNESS) && dashboardHasBrightness()
    val sizes = SofaSettings.shows(SofaSettings.SIZES)
    val initial = when {
        focus == ControlCenterFocus.Default -> shortcuts.first().focus
        !sizes && sizePages.any { it.returnFocus() == focus } -> shortcuts.first().focus
        else -> focus
    }
    LaunchedEffect(active, initial, design) {
        if (active) {
            if (switching[0]) switch.requestFocus() else first.requestFocus()
            // The inputs page always refreshes cable status itself. Here we only need
            // discovery if the catalog has no inputs yet.
            if (vm.sources.isEmpty()) vm.refreshSources()
        }
    }
    val silk = design == Edition.Silk
    val coast = design == Edition.Coast
    val ocean = design == Edition.Ocean
    // In a wide panel, a slightly taller neighbour (notably Clean) can win the Up search.
    val topRow = if (coast || ocean) Modifier.focusProperties { up = switch } else Modifier
    @Composable
    fun Features(modifier: Modifier) {
        Row(modifier.then(topRow), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (i in 0..1) {
                val button = shortcuts[i]
                PanelAction(button, vm, first.takeIf { button.focus == initial }, Modifier.weight(1f), i, onOpen)
            }
        }
    }
    @Composable
    fun Controls(modifier: Modifier) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(if (silk) 14.dp else 9.dp)) {
            val buttons: @Composable RowScope.() -> Unit = {
                for (i in 2..3) {
                    val button = shortcuts[i]
                    PanelAction(button, vm, first.takeIf { button.focus == initial }, Modifier.weight(1f), i, onOpen)
                }
                if (sizes) for (page in sizePages) {
                    val control = sizeControl(page, iconMax, shelfMax)
                    val caption = when (page) {
                        CcPage.IconSize -> R.string.sofa_icon_size
                        CcPage.ShelfSize -> R.string.sofa_shelf_size
                        else -> control.label
                    }
                    DashboardButton(
                        stringResource(caption), control.glyph, Modifier.weight(1f),
                        first.takeIf { page.returnFocus() == initial }, tile = true,
                        value = stringResource(R.string.cc_scale_value, control.current()),
                    ) { vm.overlay = Overlay.ControlCenter(page) }
                }
            }
            val row = Modifier.fillMaxWidth().then(topRow)
            if (SofaSettings.shows(SofaSettings.MEMORY)) MemoryCard(vm.cleaner, active, row, buttons)
            else Row(row, horizontalArrangement = Arrangement.spacedBy(3.dp), content = buttons)
            if (brightness) DashboardBrightness(vm, active)
        }
    }
    @Composable
    fun Options() {
        DashboardButton(stringResource(R.string.sofa_options), Glyph.Switches, Modifier.width(40.dp),
            first.takeIf { initial == ControlCenterFocus.Options }, compact = true, iconOnly = true) {
            vm.overlay = Overlay.ControlCenter(CcPage.PanelOptions)
        }
    }
    @Composable
    fun Actions(modifier: Modifier) {
        @Composable
        fun Recent(size: Modifier) {
            DashboardButton(stringResource(R.string.quick_recent), Glyph.Play, size,
                first.takeIf { initial == ControlCenterFocus.Quick }, compact = true) {
                vm.overlay = Overlay.ControlCenter(CcPage.Quick)
            }
        }
        @Composable
        fun Scenes(size: Modifier) {
            DashboardButton(stringResource(R.string.scene_title), Glyph.CloudSun, size,
                first.takeIf { initial == ControlCenterFocus.Scenes }, compact = true) {
                vm.overlay = Overlay.ControlCenter(CcPage.Scenes)
            }
        }
        if (coast) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Recent(Modifier.fillMaxWidth())
                Scenes(Modifier.fillMaxWidth())
            }
        } else {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Recent(Modifier.weight(1.2f))
                Scenes(Modifier.weight(1f))
                if (!design.custom) Options()
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
            val title = stringResource(R.string.cc_title)
            if (design.custom) EditionHeading(title, Modifier.weight(1f))
            else BasicText(title, Modifier.weight(1f), style = Type.Title.copy(fontSize = 18.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (silk) Actions(Modifier.width(280.dp))
            EditionSwitch(switch) { switching[0] = it }
            if (design.custom) Options() else {
                if (vm.breakAt > 0L) {
                    GlyphIcon(Glyph.Moon, Palette.Accent, 15.dp)
                    Spacer(Modifier.width(7.dp))
                }
                BasicText(timeText(now), style = Type.Headline)
            }
            Pressable(onClick = close, label = stringResource(R.string.sofa_back)) { state ->
                val ink = if (state.focused) controlInk() else Palette.Label
                val fill = if (state.focused) Palette.Accent else Palette.Label.copy(.09f)
                Box(Modifier.size(28.dp).focusFill(state.focused, fill, CircleShape), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Close, ink, 13.dp)
                }
            }
        }
        if (ocean) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Features(Modifier.weight(1.1f).height(176.dp))
                Controls(Modifier.weight(1f).oceanInset().padding(11.dp))
            }
            Actions(Modifier.fillMaxWidth())
        } else if (design.side || !design.custom) {
            Features(Modifier.fillMaxWidth())
            Controls(Modifier.fillMaxWidth())
            Actions(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(if (silk) 18.dp else 15.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Features(Modifier.width(if (silk) 445.dp else 258.dp).height(if (silk) 205.dp else 124.dp))
                if (silk) {
                    Controls(Modifier.weight(1f).satinBlock().padding(14.dp))
                } else {
                    Controls(Modifier.weight(1f))
                    Box(Modifier.size(1.dp, 116.dp).background(Palette.Hairline))
                    Column(Modifier.width(215.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Actions(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelAction(
    button: PanelShortcut, vm: HomeViewModel, requester: FocusRequester?, modifier: Modifier,
    slot: Int, onOpen: (Intent) -> Unit,
) {
    val context = LocalContext.current
    val network = button == PanelShortcut.Network
    val icon = if (!network) button.glyph else when (vm.network.kind) {
        NetKind.Wifi -> Glyph.Wifi
        NetKind.Ethernet -> Glyph.Ethernet
        NetKind.Offline -> Glyph.Offline
    }
    val level = if (network) vm.network.level else 1f
    val title = stringResource(button.label)
    val target = if (network) {
        val status = stringResource(if (vm.network.kind == NetKind.Offline) R.string.net_offline else R.string.input_connected)
        modifier.semantics { stateDescription = status }
    } else modifier
    val open: () -> Unit = {
        when (button) {
            PanelShortcut.Looks -> vm.overlay = Overlay.ControlCenter(CcPage.Looks)
            PanelShortcut.Inputs -> vm.overlay = if (vm.sources.isEmpty() && SystemProbe.openInputPicker(context))
                Overlay.None else Overlay.ControlCenter(CcPage.Inputs)
            PanelShortcut.Network -> vm.whenUnlocked {
                val pages = SystemProbe.networkSettingsIntents(context, ethernet = vm.network.kind == NetKind.Ethernet)
                LaunchFallback.arm(pages.drop(1))
                onOpen(pages.first())
            }
            PanelShortcut.Personalize -> vm.overlay = Overlay.Wallpaper()
        }
    }
    if (slot < 2 && Editions.current.custom) {
        EditionFeature(title, icon, target, requester, open)
    } else if (slot < 2) {
        FeatureTile(title, icon, level, slot == 0, target, requester, open)
    } else {
        DashboardButton(title, icon, target, requester, tile = true, level = level, click = open)
    }
}

@Composable
internal fun ShortcutOrder(back: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(TvUi.gap)) {
        PanelHeader(stringResource(R.string.sofa_options), back)
        SofaSettings.panelOrder.forEachIndexed { i, item ->
            fun cycle(direction: Int) {
                val items = PanelShortcut.entries
                val index = SofaSettings.panelOrder[i].ordinal
                SofaSettings.chooseShortcut(i, items[(index + direction + items.size) % items.size])
            }
            DashboardButton(stringResource(R.string.sofa_slot, i + 1), item.glyph, Modifier.fillMaxWidth(),
                first.takeIf { i == 0 }, compact = true, value = stringResource(item.label), step = ::cycle) { cycle(1) }
        }
        BasicText(stringResource(R.string.sofa_slot_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
        val sections = listOf(
            SofaSettings.SIZES to R.string.cc_size_rows,
            SofaSettings.BRIGHTNESS to R.string.cc_brightness,
            SofaSettings.MEMORY to R.string.cc_clean,
        )
        BasicText(stringResource(R.string.cc_edit_rows), style = Type.Caption.copy(color = Palette.SecondaryLabel))
        sections.forEach { (row, label) ->
            val shown = SofaSettings.shows(row)
            DashboardButton(stringResource(label), if (shown) Glyph.Check else Glyph.EyeSlash,
                Modifier.fillMaxWidth(), compact = true,
                value = stringResource(if (shown) R.string.cc_show else R.string.cc_hide)) {
                SofaSettings.toggleRow(row)
            }
        }
        BasicText(stringResource(R.string.cc_rows_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
    }
}

@Composable
internal fun controlAccent(): Color = Palette.Accent

/** A rainbow focus uses the same bright band in both skins. Solid text follows its own tone. */
internal fun controlInk(): Color = if (Palette.accentIsRainbow) Color(0xFF041429) else controlInk(Palette.Accent)

internal fun controlInk(accent: Color): Color {
    val dark = Color(0xFF041429)
    val light = accent.luminance() + .05f
    return if (light / (dark.luminance() + .05f) > 1.05f / light) dark else Color.White
}

@Composable
internal fun DashboardButton(
    title: String, glyph: Glyph, modifier: Modifier, requester: FocusRequester? = null, enabled: Boolean = true,
    tile: Boolean = false, compact: Boolean = false, iconOnly: Boolean = false, level: Float = 1f,
    value: String? = null, step: ((Int) -> Unit)? = null, click: () -> Unit,
) {
    Pressable(
        onClick = click, modifier = modifier, focusRequester = requester, enabled = enabled,
        focusedScale = TvUi.rowScale, label = if (iconOnly) title else null,
        onKey = { event ->
            val code = event.nativeKeyEvent.keyCode
            if (step == null || code != NativeKey.KEYCODE_DPAD_LEFT && code != NativeKey.KEYCODE_DPAD_RIGHT) {
                false
            } else {
                if (event.type == KeyEventType.KeyDown) {
                    Sounds.step()
                    step(if (code == NativeKey.KEYCODE_DPAD_RIGHT) 1 else -1)
                }
                true
            }
        },
    ) { state ->
        val accent = controlAccent()
        val fill by animateColorAsState(
            if (state.focused) accent else Palette.Label.copy(alpha = if (Palette.lightPanels) .065f else .085f),
            tween(if (LocalReducedMotion.current) 0 else 90, easing = Motion.EaseOut), label = "quick-tile",
        )
        val ink = when {
            state.focused -> controlInk()
            !enabled -> Palette.SecondaryLabel
            else -> Palette.Label
        }
        if (tile) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val rim = if (state.focused) Color.White.copy(.9f) else Palette.Label.copy(.16f)
                Box(
                    Modifier.widthIn(max = 46.dp).aspectRatio(1f).focusFill(state.focused, fill, CircleShape)
                        .border(if (state.focused) 2.dp else 1.dp, rim, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (value == null) {
                        GlyphIcon(glyph, if (!state.focused && glyph == Glyph.Offline) Palette.Red else ink, 23.dp, level = level)
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlyphIcon(glyph, ink, 16.dp)
                            BasicText(value, style = Type.Headline.copy(fontSize = 11.sp, color = ink), maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                BasicText(title, Modifier.fitClock(), style = Type.Callout.copy(
                    color = if (state.focused) accent else Palette.Label, fontSize = 11.sp, textAlign = TextAlign.Center,
                ), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            return@Pressable
        }
        val radius = TvUi.control
        val flat = Editions.current.custom && compact && !state.focused && step == null && value == null
        Box(
            Modifier.fillMaxWidth().height(if (compact) TvUi.chipHeight else TvUi.rowHeight)
                .then(if (flat) Modifier else Modifier.focusFill(state.focused, fill, RoundedCornerShape(radius))
                    .smoothBorder(1.dp, if (state.focused) Color.White.copy(.4f) else Palette.Hairline, radius)),
            contentAlignment = Alignment.Center,
        ) {
            if (iconOnly) {
                GlyphIcon(glyph, ink, 17.dp)
            } else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyph, ink, 17.dp)
                Spacer(Modifier.width(9.dp))
                BasicText(title, style = Type.Callout.copy(color = ink, fontSize = if (compact) 13.sp else 14.sp),
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (value != null) BasicText(
                    value, Modifier.widthIn(max = if (glyph == Glyph.Wifi || glyph == Glyph.Offline || glyph == Glyph.Ethernet) 71.dp else 160.dp),
                    style = Type.Headline.copy(color = ink, fontSize = if (glyph == Glyph.Sun) 12.sp else 14.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                if (enabled) GlyphIcon(Glyph.ChevronRight, ink, 12.dp)
            }
        }
    }
}
