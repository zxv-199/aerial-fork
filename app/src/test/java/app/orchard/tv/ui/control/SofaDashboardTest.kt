package app.orchard.tv.ui.control

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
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
import app.orchard.tv.settings.ClockSession
import app.orchard.tv.settings.ClockTravel
import app.orchard.tv.settings.LookAssignments
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.ui.home.AssignedLook
import app.orchard.tv.ui.home.LocalAssignedLook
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
                    R.string.sofa_free_ram, R.string.cc_clean, R.string.st_clock_size, R.string.quick_recent, R.string.scene_title)) {
                    compose.onNodeWithText(context.getString(label)).assertIsDisplayed()
                }
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun clockShortPressSwitchesModesAndHoldOnlyResetsTheActiveSetting() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        CustomIcons.init(context)
        val initial = AerialSettings.display.copy(scale = 116, shiftX = 24, shiftY = 9)
        AerialSettings.applyDisplay(initial)
        val moving = mutableStateOf<ClockSession?>(null)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                val activity = controller.get()
                val vm = ViewModelProvider(activity)[HomeViewModel::class.java]
                vm.overlay = Overlay.ControlCenter(CcPage.ClockSize)
                val look = AssignedLook(LookLibrary(context), LookAssignments("", true, emptyMap()))
                val progress = mutableStateOf(1f)
                val lift = mutableStateOf(0f)
                activity.setContent {
                    CompositionLocalProvider(LocalAssignedLook provides look) {
                        ControlCenter(moving, true, (vm.overlay as Overlay.ControlCenter).page,
                            progress, lift, vm, LocalDateTime.of(2026, 1, 1, 9, 0), 110, 112, {}, {}, {}, {})
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            fun press(code: Int, hold: Boolean = false) {
                compose.runOnIdle { host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)) }
                if (hold) compose.mainClock.advanceTimeBy(950)
                compose.runOnIdle { host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)) }
                compose.waitForIdle()
            }
            val ok = KeyEvent.KEYCODE_DPAD_CENTER
            press(ok)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(initial.copy(shiftX = 27, shiftY = 6), moving.value?.preview)
            assertEquals(initial, AerialSettings.display)
            press(ok, hold = true)
            val reset = initial.copy(shiftX = 0, shiftY = 0)
            assertEquals(reset, moving.value?.preview)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(ok)
            assertEquals(null, moving.value)
            assertEquals(reset.copy(shiftY = 3), AerialSettings.display)
            press(ok, hold = true)
            assertEquals(null, moving.value)
            assertEquals(reset.copy(shiftY = 3, scale = 100), AerialSettings.display)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_ENTER)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.runOnIdle { host.get().onBackPressedDispatcher.onBackPressed() }
            compose.runOnIdle {
                assertEquals(reset.copy(shiftX = 3, shiftY = 3, scale = 102), AerialSettings.display)
                val vm = ViewModelProvider(host.get())[HomeViewModel::class.java]
                assertEquals(Overlay.ControlCenter(focus = ControlCenterFocus.ClockSize), vm.overlay)
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun clockMovementCatchesCrossedAlignmentsAndCanLeaveThemInEitherDirection() {
        val travel = ClockTravel(-32..440, -12..105, listOf(0, 204, 408))
        assertEquals(204, travel.horizontalStep(197, 12))
        assertEquals(207, travel.horizontalStep(204, 3))
        assertEquals(204, travel.horizontalStep(207, -12))
        assertEquals(192, travel.horizontalStep(204, -12))
        assertEquals(0, travel.horizontalStep(-2, 3))
        assertEquals(408, travel.horizontalStep(410, -3))
        assertEquals(440, travel.horizontalStep(438, 12))
        assertEquals(-32, travel.horizontalStep(-31, -12))
    }

    @Test fun clockScaleKeepsTheCurrentFaceAndDoesNotResizeTheShelf() {
        AerialSettings.init(RuntimeEnvironment.getApplication())
        val initial = AerialSettings.display.copy(scale = 124, shiftX = 28, weatherStyle = 27, style = 27)
        AerialSettings.applyDisplay(initial)
        val shelf = AerialSettings.shelfSizePercent
        val icon = AerialSettings.iconSizePercent
        val clock = sizeControl(CcPage.ClockSize, 110, 116)
        assertEquals(124, clock.current())
        clock.set(100)
        assertEquals(.5f, clock.fraction(), .0001f)
        repeat(100) { clock.adjust(-1) }
        assertEquals(initial.copy(scale = 60), AerialSettings.display)
        assertEquals(0f, clock.fraction(), .0001f)
        repeat(100) { clock.adjust(1) }
        assertEquals(initial.copy(scale = 200), AerialSettings.display)
        assertEquals(1f, clock.fraction(), .0001f)
        assertEquals(shelf, AerialSettings.shelfSizePercent)
        assertEquals(icon, AerialSettings.iconSizePercent)
        assertEquals(ControlCenterFocus.ClockSize, CcPage.ClockSize.returnFocus())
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
            for ((id, page) in listOf(R.string.sofa_icon_size to CcPage.IconSize, R.string.sofa_shelf_size to CcPage.ShelfSize,
                R.string.st_clock_size to CcPage.ClockSize)) {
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
