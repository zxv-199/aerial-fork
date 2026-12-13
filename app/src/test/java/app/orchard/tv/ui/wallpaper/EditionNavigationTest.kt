package app.orchard.tv.ui.wallpaper

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.system.HomeStatus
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

    @Test fun everyCategoryOpensItsOwnControlsAndBackRestoresItsNavigationItem() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        Wallpapers.init(context)
        var dismissals = 0
        val host = compose.runOnUiThread {
            Editions.choose(Edition.Coast)
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                activity.get().setContent {
                    key(Editions.current) {
                        WallpaperSheet(onStudio = {}, iconMax = 110, shelfMax = 110, onSize = {},
                            visible = true, onDismiss = { dismissals++ }, hiddenCount = 0,
                            onHiddenApps = {}, onHomeLock = {}, onStartScreensaver = {}, onPin = {}, onKids = {},
                            homeStatus = HomeStatus.Default, onUpdate = {})
                    }
                }
                activity.windowFocusChanged(true)
            }
        }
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
                    text(category.title).performClick()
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
