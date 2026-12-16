package app.orchard.tv.ui.wallpaper

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.guard.HomeGuardService
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.system.SystemScreensaver
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.control.actionFace
import app.orchard.tv.ui.theme.*
import app.orchard.tv.wallpaper.*
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
internal fun <T> GalleryOptions(label: Int, current: T, values: List<Pair<T, String>>, choose: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(stringResource(label), Modifier.width(134.dp), style = Type.Body, maxLines = 2)
        for ((value, text) in values) {
            Pressable({ choose(value) }, Modifier.weight(1f).height(35.dp), focusedScale = TvUi.buttonScale) { state ->
                val face = actionFace(state.focused, value == current)
                Box(face.paint(Modifier.matchParentSize(), RoundedCornerShape(12.dp)))
                BasicText(text, Modifier.align(Alignment.Center).padding(horizontal = 3.dp),
                    style = Type.Callout.copy(color = face.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun SaverControls(
    plan: SaverPlan, update: (SaverPlan) -> Unit, advancedPage: Boolean,
    first: FocusRequester, advanced: () -> Unit, back: () -> Unit,
) {
    val context = LocalContext.current
    val options = plan.options
    val mode = plan.mode ?: Wallpapers.followingMode()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText(stringResource(if (advancedPage) R.string.sg_advanced else R.string.sg_playback),
            Modifier.weight(1f), style = Type.Title)
        GalleryAction(if (advancedPage) R.string.sg_playback else R.string.sg_back,
            Modifier.width(190.dp), first, glyph = Glyph.ChevronLeft, click = back)
    }
    if (advancedPage) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            GalleryAction(R.string.ss_system, Modifier.weight(1f), selected = mode == ScreensaverMode.System) {
                update(plan.copy(mode = ScreensaverMode.System))
            }
            if (HomeGuardService.canSleep || mode == ScreensaverMode.Sleep) {
                GalleryAction(R.string.ss_sleep, Modifier.weight(1f), selected = mode == ScreensaverMode.Sleep) {
                    update(plan.copy(mode = ScreensaverMode.Sleep))
                }
            }
        }
        BasicText(stringResource(if (mode == ScreensaverMode.Sleep) R.string.ss_sleep_hint else R.string.ss_system_hint),
            style = Type.Body.copy(color = Palette.SecondaryLabel))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        BasicText(stringResource(R.string.sg_source), Modifier.width(131.dp), style = Type.Body)
        GalleryAction(R.string.sg_follow, Modifier.weight(1f), selected = plan.mode == null) {
            update(plan.copy(mode = if (plan.mode == null) mode else null))
        }
        GalleryAction(mode.title, Modifier.weight(1f), selected = plan.mode != null) { update(plan.copy(mode = mode)) }
    }
    if (mode == ScreensaverMode.System) {
        val delay = remember { SystemScreensaver.firmwareDelayMs(context) }
        BasicText(when {
            delay == null -> stringResource(R.string.ss_delay_system)
            delay == 0L -> stringResource(R.string.ss_delay_system_off)
            else -> stringResource(R.string.ss_delay_system_minutes, ((delay + 30_000) / 60_000).coerceAtLeast(1).toInt())
        }, style = Type.Body)
    } else {
        GalleryOptions(R.string.ss_delay, plan.minutes, AerialSettings.screensaverChoices.map {
            it to if (it == AerialSettings.NEVER) stringResource(R.string.ss_never) else stringResource(R.string.ss_minutes, it)
        }) { update(plan.copy(minutes = it)) }
    }
    when (mode) {
        ScreensaverMode.Clock -> {
            ClockSizeSlider(options.scale) { update(plan.copy(options = options.copy(scale = it))) }
            GalleryOptions(R.string.ui_drift, options.drift, listOf(
                true to stringResource(R.string.st_on), false to stringResource(R.string.st_off),
            )) { update(plan.copy(options = options.copy(drift = it))) }
            GalleryOptions(R.string.sg_clock_bg, options.ground, listOf(
                ClockGround.Horizon to stringResource(R.string.sg_horizon),
                ClockGround.Wallpaper to stringResource(R.string.wp_wallpaper),
                ClockGround.Black to stringResource(R.string.st_ring_black),
            )) { update(plan.copy(options = options.copy(ground = it))) }
        }
        ScreensaverMode.Photos -> GalleryOptions(R.string.sg_interval, plan.seconds, AerialSettings.slideSeconds.map {
            it to stringResource(R.string.sg_seconds, it)
        }) { update(plan.copy(seconds = it)) }
        else -> Unit
    }
    if (mode == ScreensaverMode.Photos || mode == ScreensaverMode.Videos && plan.mode != null) {
        GalleryOptions(R.string.sg_order, options.shuffle, listOf(
            false to stringResource(R.string.sg_sequence), true to stringResource(R.string.sg_shuffle),
        )) { update(plan.copy(options = options.copy(shuffle = it))) }
    }
    if (mode == ScreensaverMode.Photos || mode == ScreensaverMode.Aerial) {
        GalleryOptions(R.string.sg_labels, plan.time to plan.caption, listOf(
            (false to false) to stringResource(R.string.sg_clean),
            (true to false) to stringResource(R.string.ss_show_time),
            (false to true) to stringResource(if (mode == ScreensaverMode.Photos) R.string.sg_caption else R.string.ss_show_caption),
            (true to true) to stringResource(R.string.sg_both),
        )) { update(plan.copy(time = it.first, caption = it.second)) }
    }
    if (mode != ScreensaverMode.System && mode != ScreensaverMode.Sleep) {
        GalleryOptions(R.string.sg_night, options.night, NightHours.entries.map {
            it to if (it == NightHours.Off) stringResource(R.string.st_off) else
                "%02d–%02d".format(it.start, it.end)
        }) { update(plan.copy(options = options.copy(night = it))) }
    }
    GalleryAction(R.string.sg_advanced, Modifier.fillMaxWidth(), glyph = Glyph.Gear, click = advanced)
}
