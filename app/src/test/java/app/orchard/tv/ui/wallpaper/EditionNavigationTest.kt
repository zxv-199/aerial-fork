package app.orchard.tv.ui.wallpaper

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import app.orchard.tv.R
import app.orchard.tv.WallpaperFocus
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.StatusMode
import app.orchard.tv.settings.WeatherMode
import app.orchard.tv.system.HomeStatus
import app.orchard.tv.ui.home.WithAssignedLook
import java.time.LocalDateTime
import app.orchard.tv.wallpaper.Wallpapers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi", application = android.app.Application::class)
class EditionNavigationTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun openSheet(edition: Edition, focus: WallpaperFocus = WallpaperFocus.Default, dismiss: () -> Unit = {}) =
        compose.runOnUiThread {
            val context = RuntimeEnvironment.getApplication()
            AerialSettings.init(context)
            Wallpapers.init(context)
            Editions.choose(edition)
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                activity.get().setContent {
                    key(Editions.current) {
                        WithAssignedLook(LocalDateTime.of(2026, 1, 1, 12, 0), false) {
                            WallpaperSheet(onStudio = {}, iconMax = 110, shelfMax = 110, onSize = {},
                                focusTarget = focus, visible = true, onDismiss = dismiss, hiddenCount = 0,
                                onHiddenApps = {}, onHomeLock = {}, onStartScreensaver = {}, onPin = {}, onKids = {},
                                homeStatus = HomeStatus.Default, onUpdate = {})
                        }
                    }
                }
                activity.windowFocusChanged(true)
            }
        }

    @Test fun pineClockChoicesAreStagedUntilAppliedAndReturnToTheRail() {
        val app = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Pine)
        fun item(id: Int) = compose.onNode(hasText(app.getString(id)) and hasClickAction())
        fun press(id: Int) {
            item(id).performClick()
            compose.mainClock.advanceTimeBy(250)
        }
        try {
            compose.mainClock.advanceTimeBy(500)
            val original = AerialSettings.display
            press(R.string.st_status_and_clock)
            press(R.string.clock_face_flip)
            assertEquals(original, AerialSettings.display)
            press(R.string.wp_cancel)
            item(R.string.st_status_and_clock).assertIsFocused()
            assertEquals(original, AerialSettings.display)
            press(R.string.st_status_and_clock)
            press(R.string.clock_face_flip)
            item(R.string.clock_face_glass).performSemanticsAction(SemanticsActions.RequestFocus)
            press(R.string.st_status_bar)
            press(R.string.clock_custom)
            press(R.string.wp_weather)
            press(R.string.clock_icon)
            press(R.string.look_apply)
            item(R.string.st_status_and_clock).assertIsFocused()
            assertEquals(AerialSettings.CLOCK_STYLE_FLIP, AerialSettings.clockStyle)
            assertEquals(StatusMode.Custom, AerialSettings.display.status)
            assertEquals(WeatherMode.Icon, AerialSettings.display.weather)
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun returningFromUpdateFocusesTheUpdateButtonAcrossEditions() =
        checkReturnFocus(WallpaperFocus.Update) { R.string.cc_about_latest }

    @Test fun returningFromStudioFocusesItsEntryAcrossEditions() =
        checkReturnFocus(WallpaperFocus.Studio) { if (it.custom) R.string.edition_try else R.string.sofa_studio }

    private fun checkReturnFocus(destination: WallpaperFocus, label: (Edition) -> Int) {
        val context = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Classic, destination)
        try {
            for (style in Edition.entries) {
                compose.runOnUiThread { Editions.choose(style) }
                compose.mainClock.advanceTimeBy(550)
                compose.onNodeWithText(context.getString(label(style))).assertIsFocused()
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun wallpaperEntryRestoresAnOffscreenPageAndAcceptsOk() {
        val context = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Classic)
        try {
            for (style in Edition.entries.filter { it.custom }) {
                compose.runOnUiThread { Editions.choose(style) }
                compose.mainClock.advanceTimeBy(550)
                fun press(code: Int) {
                    compose.runOnUiThread {
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                    }
                    compose.mainClock.advanceTimeBy(300)
                }
                val tab = context.getString(SheetSection.Wallpaper.title)
                fun open() {
                    compose.onNode(hasText(tab) and hasClickAction()).performClick()
                    compose.mainClock.advanceTimeBy(450)
                }
                open()
                // Walk far enough for the initial cover to leave the lazy row, then return.
                val goal = Wallpapers.items.first { it.id == "grad:aurora" }
                for (i in 0..20) {
                    if (compose.onAllNodes(hasText(goal.title) and isFocused()).fetchSemanticsNodes().isNotEmpty()) break
                    press(KeyEvent.KEYCODE_DPAD_RIGHT)
                }
                compose.onNodeWithText(goal.title).assertIsFocused()
                compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
                compose.mainClock.advanceTimeBy(400)
                open()
                val expected = goal
                compose.onNodeWithText(expected.title).assertIsFocused()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                assertEquals(expected.id, Wallpapers.selectedId)
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun everyCategoryOpensItsOwnControlsAndBackRestoresItsNavigationItem() {
        val context = RuntimeEnvironment.getApplication()
        var dismissals = 0
        val host = openSheet(Edition.Coast) { dismissals++ }
        try {
            fun text(id: Int) = compose.onNodeWithText(context.getString(id))
            fun back() {
                compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
                compose.mainClock.advanceTimeBy(200)
            }
            val destinations = listOf(
                SheetSection.Wallpaper to R.string.wp_local_in,
                SheetSection.Saver to R.string.sg_online,
                SheetSection.Home to R.string.st_peek,
                SheetSection.Status to R.string.st_status_bar,
                SheetSection.Motion to R.string.st_sounds,
                SheetSection.System to R.string.st_section_family,
            )
            for (style in Edition.entries.filter { it.custom }) {
                val before = dismissals
                compose.runOnUiThread { Editions.choose(style) }
                compose.mainClock.advanceTimeBy(350)
                text(R.string.look_panels).assertIsDisplayed()
                for ((category, setting) in destinations) {
                    // The arrow must enter the highlighted category, even while the old page is visible.
                    if (category == SheetSection.Home) {
                        text(category.title).performSemanticsAction(SemanticsActions.RequestFocus)
                        text(category.title).assertIsFocused()
                        val arrow = if (style == Edition.Coast) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_RIGHT
                        compose.runOnUiThread {
                            host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, arrow))
                            host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, arrow))
                        }
                    } else text(category.title).performClick()
                    compose.mainClock.advanceTimeBy(350)
                    text(setting).assertIsDisplayed()
                    text(R.string.atelier_title).assertDoesNotExist()
                    back()
                    assertEquals("$style / $category", before, dismissals)
                    compose.onNode(hasText(context.getString(category.title)) and hasClickAction()).assertIsFocused()
                }
                text(R.string.edition_interface).performClick()
                compose.mainClock.advanceTimeBy(250)
                text(R.string.look_panels).assertIsDisplayed()
                text(R.string.look_auto).performSemanticsAction(SemanticsActions.RequestFocus)
                text(R.string.look_auto).assertIsFocused().performClick()
                compose.waitForIdle()
                back()
                assertEquals("$style / interface", before, dismissals)
                text(R.string.edition_interface).assertIsFocused()
                back()
                assertEquals("$style / navigation", before + 1, dismissals)
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }
}
