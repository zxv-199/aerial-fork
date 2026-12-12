package app.orchard.tv.ui.control

import android.content.Intent
import android.view.KeyEvent as NativeKey
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.CcPage
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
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
    else -> ControlCenterFocus.Personalize
}

internal fun panelGradient(tone: PanelTone, light: Boolean, alpha: Float): Brush {
    val body = tone.surface(light)
    val top = if (light) lerp(body, Color.White, .78f) else lerp(body, tone.bright, .12f)
    val end = if (light) lerp(body, tone.deep, .048f) else lerp(body, Color.Black, .48f)
    val middle = if (tone == PanelTone.Rainbow) lerp(body, Color(0xFF388AB6), .16f) else body
    return Brush.linearGradient(listOf(top, middle, end).map { it.copy(alpha = alpha) })
}

/** Shared glass and hairline for both settings surfaces. */
@Composable
internal fun Modifier.controlSurface(): Modifier {
    val tint = Palette.Accent
    val light = Palette.lightPanels
    val opacity = when (AerialSettings.panelStyle) {
        AerialSettings.PANEL_CLEAR -> .76f
        AerialSettings.PANEL_SOLID -> .96f
        AerialSettings.PANEL_OPAQUE -> 1f
        else -> .90f
    }
    val tone = PanelTone.fromId(AerialSettings.accentTheme)
    val fill = remember(tone, light, opacity) { panelGradient(tone, light, opacity) }
    return clip(RoundedCornerShape(22.dp)).background(fill)
        .smoothBorder(1.dp, if (light) Color.White.copy(alpha = .72f) else tint.copy(alpha = .32f), 22.dp)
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

internal fun sizeControl(page: CcPage, iconMax: Int, shelfMax: Int) =
    if (page == CcPage.IconSize) DockScale(
        AerialSettings.APP_ICON_SIZE_MIN, iconMax, R.string.cc_icon_size, Glyph.Move,
        { AerialSettings.iconSizePercent }, AerialSettings::chooseIconSize,
    ) else DockScale(
        AerialSettings.SHELF_SIZE_MIN, shelfMax, R.string.cc_shelf_size, Glyph.ShelfSize,
        { AerialSettings.shelfSizePercent }, AerialSettings::chooseShelfSize,
    )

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
    PanelShortcut.Personalize -> R.string.sofa_settings
}

private val PanelShortcut.glyph get() = when (this) {
    PanelShortcut.Looks -> Glyph.Photo
    PanelShortcut.Inputs -> Glyph.Input
    PanelShortcut.Network -> Glyph.Wifi
    PanelShortcut.Personalize -> Glyph.Gear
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
    val context = LocalContext.current
    val first = remember { FocusRequester() }
    val sizes = SofaSettings.shows(SofaSettings.SIZES)
    val initial = when {
        !sizes && focus in listOf(ControlCenterFocus.Default, ControlCenterFocus.IconSize, ControlCenterFocus.ShelfSize) ->
            SofaSettings.shortcuts.first().focus
        focus == ControlCenterFocus.Default -> ControlCenterFocus.IconSize
        else -> focus
    }
    LaunchedEffect(active, initial) {
        if (active) {
            first.requestFocus()
            vm.refreshSources()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        PanelHeader(stringResource(R.string.cc_title), close) {
            if (vm.breakAt > 0L) {
                GlyphIcon(Glyph.Moon, Palette.Accent, 15.dp)
                Spacer(Modifier.width(7.dp))
            }
            BasicText(timeText(now), style = Type.Headline.copy(fontSize = 15.sp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for (button in SofaSettings.shortcuts) {
                val network = button == PanelShortcut.Network
                val icon = if (!network) button.glyph else when (vm.network.kind) {
                    NetKind.Wifi -> Glyph.Wifi
                    NetKind.Ethernet -> Glyph.Ethernet
                    NetKind.Offline -> Glyph.Offline
                }
                DashboardButton(stringResource(button.label), icon, Modifier.weight(1f),
                    first.takeIf { button.focus == initial }, tile = true,
                    level = if (network) vm.network.level else 1f) {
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
            }
        }
        if (sizes) for (page in listOf(CcPage.IconSize, CcPage.ShelfSize)) {
            val control = sizeControl(page, iconMax, shelfMax)
            DashboardButton(
                stringResource(control.label), control.glyph, Modifier.fillMaxWidth(),
                first.takeIf { page.returnFocus() == initial }, compact = true,
                value = stringResource(R.string.cc_scale_value, control.current()),
                step = { dir ->
                    control.adjust(dir)
                    vm.overlay = Overlay.ControlCenter(page)
                },
            ) { vm.overlay = Overlay.ControlCenter(page) }
        }
        if (SofaSettings.shows(SofaSettings.BRIGHTNESS)) DashboardBrightness(vm, active)
        if (SofaSettings.shows(SofaSettings.MEMORY)) MemoryCard(vm.cleaner, active)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            DashboardButton(stringResource(R.string.quick_recent), Glyph.Play, Modifier.weight(1.2f),
                first.takeIf { initial == ControlCenterFocus.Quick }, compact = true) {
                vm.overlay = Overlay.ControlCenter(CcPage.Quick)
            }
            DashboardButton(stringResource(R.string.scene_title), Glyph.CloudSun, Modifier.weight(1f),
                first.takeIf { initial == ControlCenterFocus.Scenes }, compact = true) {
                vm.overlay = Overlay.ControlCenter(CcPage.Scenes)
            }
            DashboardButton(stringResource(R.string.sofa_options), Glyph.Switches, Modifier.width(40.dp),
                first.takeIf { initial == ControlCenterFocus.Options }, compact = true, iconOnly = true) {
                vm.overlay = Overlay.ControlCenter(CcPage.PanelOptions)
            }
        }
    }
}

@Composable
internal fun ShortcutOrder(back: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelHeader(stringResource(R.string.sofa_options), back)
        SofaSettings.shortcuts.forEachIndexed { i, item ->
            fun cycle(direction: Int) {
                val items = PanelShortcut.entries
                val index = SofaSettings.shortcuts[i].ordinal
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

internal fun controlInk(accent: Color) = if (accent.luminance() > .34f) Color(0xFF041429) else Color.White

@Composable
internal fun DashboardButton(
    title: String, glyph: Glyph, modifier: Modifier, requester: FocusRequester? = null, enabled: Boolean = true,
    tile: Boolean = false, compact: Boolean = false, iconOnly: Boolean = false, level: Float = 1f,
    value: String? = null, step: ((Int) -> Unit)? = null, click: () -> Unit,
) {
    Pressable(
        onClick = click, modifier = modifier, focusRequester = requester, enabled = enabled,
        focusedScale = 1.025f, label = if (iconOnly) title else null,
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
            state.focused -> controlInk(accent)
            !enabled -> Palette.SecondaryLabel
            else -> Palette.Label
        }
        val radius = if (tile) 14.dp else 13.dp
        Box(
            Modifier.fillMaxWidth().height(if (tile) 54.dp else if (compact) 35.dp else 43.dp)
                .background(fill, RoundedCornerShape(radius))
                .smoothBorder(1.dp, if (state.focused) Color.White.copy(.4f) else Palette.Hairline, radius),
            contentAlignment = Alignment.Center,
        ) {
            if (tile) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GlyphIcon(glyph, if (!state.focused && glyph == Glyph.Offline) Palette.Red else ink, 20.dp, level = level)
                    Spacer(Modifier.height(4.dp))
                    BasicText(title, style = Type.Callout.copy(color = ink, fontSize = 12.sp, textAlign = TextAlign.Center),
                        modifier = Modifier.padding(horizontal = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else if (iconOnly) {
                GlyphIcon(glyph, ink, 17.dp)
            } else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyph, ink, 17.dp)
                Spacer(Modifier.width(9.dp))
                BasicText(title, style = Type.Callout.copy(color = ink, fontSize = if (compact) 13.sp else 14.sp),
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (value != null) BasicText(
                    value, Modifier.widthIn(max = 160.dp),
                    style = Type.Headline.copy(color = ink, fontSize = if (glyph == Glyph.Sun) 12.sp else 14.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                if (enabled) GlyphIcon(Glyph.ChevronRight, ink, 12.dp)
            }
        }
    }
}
