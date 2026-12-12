package app.orchard.tv.ui.control

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.CcPage
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.settings.QuickAction
import app.orchard.tv.settings.QuickBindings
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.RestrictedKind
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.system.LaunchFallback
import app.orchard.tv.system.SystemProbe
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.update.SelfCompile
import app.orchard.tv.ui.theme.Palette

@Composable
internal fun QuickActions(
    vm: HomeViewModel, onDismiss: () -> Unit, onLaunch: (AppEntry) -> Unit, onOpen: (Intent) -> Unit,
) {
    val context = LocalContext.current
    val bindings = remember(context) { QuickBindings(context) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    val recent = vm.recentApps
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
            val caption = TextStyle(color = Palette.SecondaryLabel, fontSize = 13.sp)
            BasicText(stringResource(R.string.quick_recent), style = caption,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
            if (recent.isEmpty()) {
                BasicText(stringResource(R.string.quick_empty), style = caption,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            recent.forEach { app ->
                DashboardButton(app.label, Glyph.Play, Modifier.fillMaxWidth(), compact = true) { onLaunch(app) }
            }
        }
    }
}

private fun next(action: QuickAction): QuickAction = QuickAction.entries[(action.ordinal + 1) % QuickAction.entries.size]

@Composable private fun actionLabel(action: QuickAction): String = stringResource(when (action) {
    QuickAction.None -> R.string.quick_off
    QuickAction.QuickPanel -> R.string.quick_panel
    QuickAction.ControlCenter -> R.string.quick_control_center
})
