package app.orchard.tv.ui.control

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.orchard.tv.CcPage
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.settings.BreakReminder
import app.orchard.tv.settings.QuickAction
import app.orchard.tv.settings.QuickBindings
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.system.LaunchFallback
import app.orchard.tv.system.SystemProbe
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.update.SelfCompile
import kotlinx.coroutines.delay

@Composable
internal fun QuickActions(
    vm: HomeViewModel, onDismiss: () -> Unit, onLaunch: (AppEntry) -> Unit, onOpen: (Intent) -> Unit,
) {
    val context = LocalContext.current
    val bindings = remember(context) { QuickBindings(context) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    val frequent = vm.frequentApps
    val recent = vm.recentApps.filterNot { it in frequent }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PanelHeader(stringResource(R.string.sofa_tools), onDismiss)
        Column(
            Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DashboardButton(stringResource(R.string.quick_undo), Glyph.Move, Modifier.fillMaxWidth(),
                enabled = vm.canUndoMove, compact = true) {
                if (vm.undoLastMove()) first.requestFocus()
            }
            DashboardButton(stringResource(R.string.quick_long, actionLabel(bindings.longMenu)),
                Glyph.Switches, Modifier.fillMaxWidth(), first, compact = true) {
                bindings.chooseLongMenu(next(bindings.longMenu))
            }
            DashboardButton(stringResource(R.string.quick_double, actionLabel(bindings.doubleMenu)),
                Glyph.Switches, Modifier.fillMaxWidth(), compact = true) {
                bindings.chooseDoubleMenu(next(bindings.doubleMenu))
            }
            ReminderRow(vm)
            DashboardButton(stringResource(R.string.sofa_system), Glyph.Gear, Modifier.fillMaxWidth(), compact = true) {
                vm.whenUnlocked {
                    LaunchFallback.arm(SystemProbe.settingsFallbacks(context))
                    onOpen(SystemProbe.settingsIntent(context))
                }
            }
            if (vm.homeStatus == HomeStatus.NotDefault) {
                DashboardButton(stringResource(R.string.cc_setup_title), Glyph.Shield, Modifier.fillMaxWidth(), compact = true) {
                    vm.overlay = Overlay.ControlCenter(CcPage.Setup)
                }
            }
            if (Restricted.enabled && Restricted.suspended) {
                val label = if (Restricted.kind == RestrictedKind.Kids) R.string.cc_kids_back else R.string.cc_elders_back
                DashboardButton(stringResource(label), Glyph.Kids, Modifier.fillMaxWidth(), compact = true) {
                    Restricted.start()
                    vm.overlay = Overlay.None
                }
            }
            LaunchedEffect(context) { SelfCompile.recheck(context) }
            if (SelfCompile.offered) {
                DashboardButton(stringResource(R.string.cc_self_compile), Glyph.Download, Modifier.fillMaxWidth(), compact = true) {
                    SelfCompile.run(context, auto = false)
                }
            }
            val caption = TextStyle(color = Palette.SecondaryLabel, fontSize = TvUi.detail)
            if (frequent.isNotEmpty()) {
                BasicText(stringResource(R.string.cc_frequent), style = caption,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                frequent.forEach { app ->
                    DashboardButton(app.label, Glyph.Play, Modifier.fillMaxWidth(), compact = true) { onLaunch(app) }
                }
            }
            if (vm.keepHistory && (recent.isNotEmpty() || frequent.isEmpty())) {
                BasicText(stringResource(R.string.quick_recent), style = caption,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                if (recent.isEmpty()) BasicText(stringResource(R.string.quick_empty), style = caption,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                recent.forEach { app ->
                    DashboardButton(app.label, Glyph.Play, Modifier.fillMaxWidth(), compact = true) { onLaunch(app) }
                }
            }
            var confirm by remember { mutableStateOf(false) }
            LaunchedEffect(confirm) {
                if (confirm) {
                    delay(4000)
                    confirm = false
                }
            }
            DashboardButton(stringResource(R.string.cc_history), Glyph.Calendar, Modifier.fillMaxWidth(), compact = true,
                value = stringResource(if (vm.keepHistory) R.string.cc_allow else R.string.quick_off)) {
                confirm = false
                vm.setHistoryEnabled(!vm.keepHistory)
            }
            DashboardButton(stringResource(if (confirm) R.string.cc_history_reset else R.string.cc_history_clear),
                Glyph.Trash, Modifier.fillMaxWidth(), compact = true) {
                if (confirm) {
                    first.requestFocus()
                    vm.clearLaunchHistory()
                }
                confirm = !confirm
            }
        }
    }
}

private fun next(action: QuickAction): QuickAction = QuickAction.entries[(action.ordinal + 1) % QuickAction.entries.size]

@Composable private fun actionLabel(action: QuickAction): String = stringResource(when (action) {
    QuickAction.None -> R.string.quick_off
    QuickAction.Scenes -> R.string.scene_title
    QuickAction.Studio -> R.string.sofa_studio
    QuickAction.Gallery -> R.string.sg_gallery
    QuickAction.QuickPanel -> R.string.quick_panel
    QuickAction.ControlCenter -> R.string.quick_control_center
})

@Composable
private fun ReminderRow(vm: HomeViewModel) {
    val intervals = BreakReminder.intervals
    var minutes by remember { mutableStateOf(30) }
    val deadline = vm.breakAt
    val active = deadline > 0
    var left by remember(deadline) { mutableStateOf(BreakReminder.remaining(deadline, SystemClock.elapsedRealtime())) }
    LaunchedEffect(deadline) {
        while (deadline > SystemClock.elapsedRealtime()) {
            val ms = deadline - SystemClock.elapsedRealtime()
            delay((ms % 60_000L).takeIf { it > 0 } ?: 60_000L)
            left = BreakReminder.remaining(deadline, SystemClock.elapsedRealtime())
        }
    }
    DashboardButton(stringResource(if (active) R.string.cc_stop_timer else R.string.cc_break),
        Glyph.Moon, Modifier.fillMaxWidth(), compact = true,
        value = stringResource(R.string.cc_minutes, if (active) left else minutes),
        step = if (active) null else { direction ->
            minutes = intervals[(intervals.indexOf(minutes) + direction).coerceIn(intervals.indices)]
        }) { vm.setReminder(if (active) 0 else minutes) }
    BasicText(stringResource(R.string.cc_break_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
}
