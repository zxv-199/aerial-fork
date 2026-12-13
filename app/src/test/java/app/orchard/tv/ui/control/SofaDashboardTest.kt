package app.orchard.tv.ui.control

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import app.orchard.tv.CcPage
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.apps.CustomIcons
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.Edition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
class SofaDashboardTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun editionButtonCyclesEveryLayoutWithoutLosingControls() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        CustomIcons.init(context)
        Shadows.shadowOf(context.packageManager).setSystemFeature("android.software.leanback", true)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                val activity = controller.get()
                val vm = ViewModelProvider(activity)[HomeViewModel::class.java]
                activity.setContent {
                    val width = when (Editions.current) {
                        Edition.Classic -> 324.dp
                        Edition.Coast -> 826.dp
                        Edition.Ocean -> 684.dp
                        Edition.Pine -> 388.dp
                        Edition.Silk -> 890.dp
                    }
                    Box(Modifier.width(width)) {
                        SofaDashboard(vm, LocalDateTime.of(2026, 1, 1, 9, 0), 110, 112,
                            false, ControlCenterFocus.Default, {}, {})
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            val settings = context.getString(R.string.edition_switch)
            for (style in Edition.entries) {
                val current = style.code.ifEmpty { settings }
                if (style == Edition.Coast || style == Edition.Ocean) {
                    val trial = compose.onNodeWithText(context.getString(R.string.sofa_try))
                    val personalize = compose.onNodeWithText(context.getString(R.string.wp_title))
                    assertTrue(trial.getUnclippedBoundsInRoot().left < personalize.getUnclippedBoundsInRoot().left)
                    personalize.performSemanticsAction(SemanticsActions.RequestFocus)
                    personalize.assertIsFocused()
                    compose.runOnUiThread {
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP))
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_UP))
                    }
                    compose.onNodeWithText(current).assertIsFocused()
                }
                compose.onNodeWithText(current).assertIsDisplayed().performClick()
                compose.runOnIdle { assertEquals(style.next(), Editions.current) }
                for (label in listOf(R.string.wp_title, R.string.sofa_try, R.string.cc_network,
                    R.string.cc_inputs, R.string.sofa_icon_size, R.string.sofa_shelf_size,
                    R.string.sofa_free_ram, R.string.quick_recent, R.string.scene_title)) {
                    compose.onNodeWithText(context.getString(label)).assertIsDisplayed()
                }
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun networkBrightnessAndCleaningFitOnTheFirstPage() {
        val context = RuntimeEnvironment.getApplication()
        CustomIcons.init(context)
        AerialSettings.init(context)
        Shadows.shadowOf(context.packageManager).setSystemFeature("android.software.leanback", true)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                val activity = controller.get()
                val vm = ViewModelProvider(activity)[HomeViewModel::class.java]
                activity.setContent {
                    Box(Modifier.width(324.dp)) {
                        SofaDashboard(vm, LocalDateTime.of(2026, 1, 1, 9, 0), 110, 112,
                            false, ControlCenterFocus.Default, {}, {})
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            fun text(id: Int) = compose.onNodeWithText(context.getString(id))
            for (id in listOf(R.string.cc_network, R.string.cc_brightness, R.string.cc_clean,
                R.string.sofa_icon_size, R.string.sofa_shelf_size, R.string.sofa_free_ram, R.string.quick_recent,
                R.string.scene_title)) {
                text(id).assertIsDisplayed()
            }
            val title = text(R.string.cc_title).getUnclippedBoundsInRoot()
            val last = text(R.string.scene_title).getUnclippedBoundsInRoot()
            assertTrue("keep the dock visible below the controls", last.bottom - title.top < 358.dp)
            for (id in listOf(R.string.sofa_try, R.string.wp_title, R.string.cc_inputs)) text(id).assertIsDisplayed()
            text(R.string.wp_wallpaper).assertDoesNotExist()
            text(R.string.cc_settings).assertDoesNotExist()
            for ((id, page) in listOf(R.string.sofa_icon_size to CcPage.IconSize, R.string.sofa_shelf_size to CcPage.ShelfSize)) {
                text(id).performClick()
                compose.runOnIdle {
                    val vm = ViewModelProvider(host.get())[HomeViewModel::class.java]
                    assertEquals(page, (vm.overlay as Overlay.ControlCenter).page)
                }
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }
}
