package app.orchard.tv.ui.wallpaper

import android.os.Build
import android.view.KeyEvent as RemoteKey
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.*
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.SliderRow
import app.orchard.tv.ui.control.actionFace
import app.orchard.tv.ui.control.controlSurface
import app.orchard.tv.ui.control.editionPanel
import app.orchard.tv.ui.home.ClockDigits
import app.orchard.tv.ui.theme.*
import kotlinx.coroutines.delay

internal val clockFaces = listOf(
    AerialSettings.CLOCK_STYLE_MINIMAL to R.string.clock_face_thin,
    AerialSettings.CLOCK_STYLE_GLASS to R.string.clock_face_glass,
    AerialSettings.CLOCK_STYLE_INK to R.string.clock_face_ink,
    AerialSettings.CLOCK_STYLE_FLIP to R.string.clock_face_flip,
    AerialSettings.CLOCK_STYLE_CLASSIC to R.string.clock_face_shadow,
    AerialSettings.CLOCK_STYLE_NEON to R.string.clock_face_aurora,
    AerialSettings.CLOCK_STYLE_LIQUID to R.string.clock_face_liquid,
    AerialSettings.CLOCK_STYLE_SWISS to R.string.clock_face_swiss,
    AerialSettings.CLOCK_STYLE_SPLIT to R.string.clock_face_split,
    AerialSettings.CLOCK_STYLE_HAIRLINE to R.string.clock_face_hairline,
    AerialSettings.CLOCK_STYLE_GOLD to R.string.clock_face_gold,
    AerialSettings.CLOCK_STYLE_BRUSH to R.string.clock_face_brush,
    AerialSettings.CLOCK_STYLE_PRISM to R.string.clock_face_prism,
    AerialSettings.CLOCK_STYLE_ORBIT to R.string.clock_face_orbit,
) + SkyStyle.entries.filter { it.id > AerialSettings.CLOCK_STYLE_CRANE }.map {
    it.id to it.outline.label
} + listOf(
    AerialSettings.CLOCK_STYLE_VEIL to R.string.jewel_veil,
    AerialSettings.CLOCK_STYLE_CHAIN to R.string.jewel_chain,
    AerialSettings.CLOCK_STYLE_MOON to R.string.jewel_moon,
    AerialSettings.CLOCK_STYLE_BUTTERFLY to R.string.jewel_butterfly,
    AerialSettings.CLOCK_STYLE_CRANE to R.string.jewel_crane,
)

@Composable
internal fun ClockFaceStrip(current: Int, paging: Boolean = false, tile: @Composable (Int, Int, Modifier) -> Unit) {
    val state = rememberLazyListState((clockFaces.indexOfFirst { it.first == current } - 2).coerceAtLeast(0))
    if (paging) LaunchedEffect(current) {
        val index = clockFaces.indexOfFirst { it.first == current }
        if (index >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == index }) state.scrollToItem(index)
    }
    LazyRow(Modifier.fillMaxWidth(), state = state, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        items(clockFaces, key = { it.first }) { (style, label) -> tile(style, label, Modifier.width(126.dp)) }
    }
}

private val modes = listOf(
    StatusMode.Minimal to R.string.clock_minimal, StatusMode.Standard to R.string.clock_standard,
    StatusMode.Detailed to R.string.clock_detail, StatusMode.Custom to R.string.clock_custom,
)
private val weatherModes = listOf(
    WeatherMode.Off to R.string.st_off, WeatherMode.Icon to R.string.clock_icon,
    WeatherMode.Temperature to R.string.clock_temperature, WeatherMode.Detail to R.string.clock_detail,
)
private val toggle = listOf(true to R.string.st_on, false to R.string.st_off)
private enum class Tab(val title: Int) {
    Clock(R.string.st_clock), Status(R.string.st_status_bar), Weather(R.string.wp_weather)
}

@Composable
private fun Control(
    text: String, modifier: Modifier, checked: Boolean = false, requester: FocusRequester? = null,
    dial: Int? = null, primary: Boolean = false, onClick: () -> Unit,
) {
    Pressable(onClick, modifier.height(if (dial == null) 35.dp else 66.dp)
        .semantics { selected = checked }, focusRequester = requester, focusedScale = TvUi.buttonScale) { state ->
        val face = actionFace(state.focused, checked, primary = primary)
        Box(face.paint(Modifier.matchParentSize(), RoundedCornerShape(13.dp)))
        Column(Modifier.align(Alignment.Center).padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (dial != null) ClockDigits("09:41", dial, Type.Title.copy(fontSize = 25.sp,
                shadow = if (dial == AerialSettings.CLOCK_STYLE_CLASSIC) androidx.compose.ui.graphics.Shadow(
                    Color.Black.copy(.48f), androidx.compose.ui.geometry.Offset(0f, 3f), 6f) else null,
                color = face.ink), sample = true)
            BasicText(text, style = Type.Headline.copy(fontSize = 14.sp, color = face.ink),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (checked && !primary) GlyphIcon(Glyph.Check, face.ink, 12.dp,
            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp))
    }
}

@Composable
internal fun ClockSummary(first: FocusRequester, display: ClockDisplay = AerialSettings.display, open: () -> Unit) {
    val items = listOf(
        R.string.st_clock to if (display.on) clockFaces.first { it.first == display.style }.second else R.string.st_off,
        R.string.st_status_bar to modes.first { it.first == display.status }.second,
        R.string.wp_weather to weatherModes.first { it.first == display.weather }.second,
    )
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(label), Modifier.weight(1f), style = Type.Body)
                BasicText(stringResource(value), style = Type.Headline.copy(color = Palette.SecondaryLabel))
            }
        }
        Control(stringResource(R.string.clock_edit), Modifier.fillMaxWidth(), requester = first, onClick = open)
    }
}

@Composable
private fun <T> Choices(
    session: ClockSession, title: Int?, choices: List<Pair<T, Int>>, value: T,
    modifier: Modifier = Modifier, change: ClockDisplay.(T) -> ClockDisplay,
) {
    val selected = session.selected
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (title != null) BasicText(stringResource(title), style = Type.Headline.copy(fontSize = 14.sp),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 115.dp))
        choices.forEach { (item, label) ->
            val next = selected.change(item)
            Control(stringResource(label), Modifier.weight(1f).onFocusChanged {
                if (it.isFocused) session.browse(next)
            }, item == value) { session.select(next) }
        }
    }
}

@Composable
internal fun ClockSizeSlider(percent: Int, change: (Int) -> Unit) {
    SliderRow(Glyph.Calendar, stringResource(R.string.st_clock_size), (percent - 60) / 140f,
        "$percent%", 140, { by -> change((percent + by).coerceIn(60, 200)) }) { change(100) }
}

@Composable
private fun ClockOptions(session: ClockSession, size: FocusRequester) {
    val option = session.selected
    val position = listOf(AerialSettings.CLOCK_LEFT to R.string.st_clock_left, AerialSettings.CLOCK_CENTER to R.string.clock_center,
        AerialSettings.CLOCK_RIGHT to R.string.st_clock_right, AerialSettings.CLOCK_OFF to R.string.st_clock_off)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Choices(session, R.string.clock_position, position, option.side, Modifier.weight(1.65f)) { anchored(it) }
        if (option.on) {
            Choices(session, null, listOf(false to R.string.ui_inline, true to R.string.ui_stacked),
                option.large, Modifier.weight(1f)) { copy(large = it) }
            Choices(session, R.string.clock_date, toggle, option.date, Modifier.weight(1f)) { copy(date = it) }
        }
    }
    if (!option.on) {
        BasicText(stringResource(R.string.clock_off_hint), style = Type.Body.copy(color = Palette.SecondaryLabel))
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val label = stringResource(R.string.clock_arrange)
            Pressable({ session.adjust(ClockAdjustment.Size) },
                Modifier.weight(1f).height(38.dp).onFocusChanged { if (it.isFocused) session.browse() },
                focusRequester = size, focusedScale = TvUi.rowScale, label = label) { state ->
                val face = actionFace(state.focused, false)
                Box(face.paint(Modifier.matchParentSize(), RoundedCornerShape(13.dp)))
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlyphIcon(Glyph.Move, face.ink, 18.dp)
                    BasicText(label, Modifier.weight(1f), style = Type.Headline.copy(fontSize = 14.sp, color = face.ink))
                    BasicText(option.scale.toString() + "%", style = Type.Headline.copy(fontSize = 15.sp, color = face.ink))
                    GlyphIcon(Glyph.ChevronRight, face.ink, 14.dp)
                }
            }
            Control(stringResource(R.string.clock_reset_layout), Modifier.width(135.dp)
                .onFocusChanged { if (it.isFocused) session.browse() }) { session.resetGeometry() }
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        val weatherLocked = remember(session) { LookLibrary(context).options.keepWeather }
        ClockFaceStrip(option.style) { style, label, card ->
            val paired = option.weatherStyle == (SkyStyle.of(option.style)?.id ?: 0)
            val next = option.copy(style = style, weatherStyle =
                if (paired && !weatherLocked) SkyStyle.of(style)?.id ?: 0 else option.weatherStyle)
            Control(stringResource(label), card.onFocusChanged {
                if (it.isFocused) session.browse(next)
            }, style == option.style, dial = style) { session.select(next) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Choices(session, R.string.st_clock_hours, listOf(ClockHours.System to R.string.st_clock_hours_system,
                ClockHours.H12 to R.string.st_clock_hours_12, ClockHours.H24 to R.string.st_clock_hours_24),
                option.hours, Modifier.weight(1f)) { copy(hours = it) }
            BasicText(stringResource(R.string.scene_opacity), style = Type.Headline.copy(fontSize = 14.sp))
            Row(Modifier.width(300.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (opacity in listOf(40, 60, 80, 100)) {
                    val next = option.copy(opacity = opacity)
                    Control(stringResource(R.string.cc_scale_value, opacity), Modifier.weight(1f).onFocusChanged {
                        if (it.isFocused) session.browse(next)
                    }, opacity == option.opacity) { session.select(next) }
                }
            }
        }
    }
}

@Composable
private fun StatusOptions(session: ClockSession) {
    val option = session.selected
    Choices(session, null, modes, option.status) { copy(status = it) }
    if (option.status == StatusMode.Custom) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Choices(session, R.string.clock_memory, toggle, option.memory, Modifier.weight(1f)) { copy(memory = it) }
            Choices(session, R.string.sofa_speed, toggle, option.speed, Modifier.weight(1f)) { copy(speed = it) }
            if (Build.VERSION.SDK_INT >= 31) Choices(session, R.string.sofa_battery, toggle, option.accessories,
                Modifier.weight(1f)) { copy(accessories = it) }
        }
    } else {
        val hint = when (option.status) {
            StatusMode.Minimal -> R.string.clock_minimal_hint
            StatusMode.Standard -> R.string.clock_standard_hint
            else -> R.string.clock_detail_hint
        }
        BasicText(stringResource(hint), style = Type.Body.copy(color = Palette.SecondaryLabel))
    }
    Choices(session, R.string.clock_auto_hide, toggle, option.autoHide, Modifier.width(388.dp)) { copy(autoHide = it) }
}

@Composable
private fun WeatherOptions(session: ClockSession) {
    val option = session.selected
    Choices(session, null, weatherModes, option.weather) { copy(weather = it) }
    if (option.showWeather) {
        WeatherValue()
        BasicText(stringResource(R.string.clock_location_help, stringResource(R.string.atelier_system),
            stringResource(R.string.st_section_phone)), style = Type.Callout.copy(color = Palette.SecondaryLabel))
    }
}

@Composable
internal fun ClockEditor(session: ClockSession, finish: (Boolean) -> Unit) {
    var tab by remember(session) { mutableStateOf(Tab.Clock) }
    val first = remember { FocusRequester() }
    val size = remember { FocusRequester() }
    val mode = session.adjusting
    var returnTo by remember(session) { mutableStateOf(first) }
    if (mode != null) {
        ClockOverlay(session, mode) {
            returnTo = size
            session.adjust(null)
        }
        return
    }
    LaunchedEffect(session) { returnTo.requestFocus() }
    val design = Editions.current
    val surface = if (design.custom) Modifier.editionPanel(design, solid = true) else Modifier.controlSurface()
    Box(Modifier.fillMaxSize().padding(bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.width(880.dp).height(310.dp).consumeTaps().then(surface)
            .padding(horizontal = 20.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(R.string.st_status_and_clock), Modifier.weight(1f),
                    style = Type.Title.copy(fontSize = 21.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Tab.entries.forEach { item ->
                    Control(stringResource(item.title), Modifier.width(138.dp).onFocusChanged {
                        if (it.isFocused) session.browse()
                    }, item == tab, requester = first.takeIf { item == Tab.Clock }) { tab = item; session.browse() }
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)) {
                when (tab) {
                    Tab.Clock -> ClockOptions(session, size)
                    Tab.Status -> StatusOptions(session)
                    Tab.Weather -> WeatherOptions(session)
                }
            }
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(stringResource(if (tab == Tab.Clock && session.selected.on) R.string.clock_adjust_help else R.string.clock_help), Modifier.weight(1f),
                    style = Type.Callout.copy(color = Palette.SecondaryLabel), maxLines = 2)
                Control(stringResource(R.string.wp_cancel), Modifier.width(102.dp).onFocusChanged {
                    if (it.isFocused) session.browse()
                }) { finish(false) }
                Control(stringResource(R.string.look_apply), Modifier.width(126.dp).onFocusChanged {
                    if (it.isFocused) session.browse()
                }, checked = true, primary = true) { finish(true) }
            }
        }
    }
}

@Composable
internal fun ClockOverlay(
    session: ClockSession,
    mode: ClockAdjustment,
    onResize: (() -> Unit)? = null,
    finish: () -> Unit,
) {
    val target = remember { FocusRequester() }
    LaunchedEffect(Unit) { target.requestFocus() }
    BackHandler(onBack = finish)
    val resize = mode == ClockAdjustment.Size
    val hint = stringResource(when {
        resize -> R.string.clock_resize_keys
        onResize != null -> R.string.sofa_clock_move_hint
        else -> R.string.clock_move_keys
    })
    val percent = session.selected.scale
    var activity by remember(session) { mutableIntStateOf(0) }
    var visible by remember(session) { mutableStateOf(true) }
    LaunchedEffect(mode, activity) {
        visible = true
        delay(3500)
        visible = false
    }
    val opacity = animateFloatAsState(if (visible) 1f else 0f,
        tween(if (LocalReducedMotion.current) 0 else if (visible) 90 else 280, easing = Motion.EaseOut),
        label = "clock-position-help")
    Pressable(
        onClick = onResize ?: { session.adjust(if (resize) ClockAdjustment.Move else ClockAdjustment.Size) },
        onLongSelect = {
            activity++
            if (resize) session.resize(100 - percent) else session.resetPosition()
        },
        modifier = Modifier.fillMaxSize(), focusRequester = target, focusedScale = 1f,
        label = hint, onKey = { event ->
            val key = event.nativeKeyEvent
            val dx = when (key.keyCode) {
                RemoteKey.KEYCODE_DPAD_LEFT -> -1
                RemoteKey.KEYCODE_DPAD_RIGHT -> 1
                else -> 0
            }
            val dy = when (key.keyCode) {
                RemoteKey.KEYCODE_DPAD_UP -> -1
                RemoteKey.KEYCODE_DPAD_DOWN -> 1
                else -> 0
            }
            if (dx != 0 || dy != 0) {
                if (event.type == KeyEventType.KeyDown) {
                    activity++
                    val fast = key.repeatCount > 6
                    if (resize && dx != 0) session.resize(dx * if (fast) 5 else 1)
                    else {
                        if (resize) session.adjust(ClockAdjustment.Move)
                        val step = when {
                            fast -> 12
                            key.repeatCount > 2 -> 6
                            else -> 3
                        }
                        session.move(dx * step, dy * step)
                    }
                }
                true
            } else false
        },
    ) {
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            .graphicsLayer { alpha = opacity.value }
            .background(Color(0xe6081220), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlyphIcon(if (resize) Glyph.ShelfSize else Glyph.Move, Color.White, 16.dp)
            if (resize) Box(Modifier.width(124.dp).height(5.dp).background(Color.White.copy(.23f), RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxWidth((percent - 60) / 140f).fillMaxHeight()
                    .background(Color(0xff7de2ff), RoundedCornerShape(4.dp)))
            }
            BasicText(percent.toString() + "%", style = Type.Headline.copy(color = Color(0xff7de2ff)))
            BasicText(hint, style = Type.Callout.copy(color = Color.White), maxLines = 1)
        }
    }
}
