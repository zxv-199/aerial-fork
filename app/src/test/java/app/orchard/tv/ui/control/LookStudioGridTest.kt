package app.orchard.tv.ui.control

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookAssignments
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookSlot
import app.orchard.tv.settings.LookSet
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.ui.home.AssignedLook
import app.orchard.tv.ui.home.LocalAssignedLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
class LookStudioGridTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun remotePreviewsEveryEditionWithoutCommittingTheWallpaper() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        for (style in Edition.entries.filter { it.custom }) {
            val host = compose.runOnUiThread {
                Editions.choose(style)
                val look = AssignedLook(LookLibrary(context), LookAssignments("", true, emptyMap()))
                val width = when (style) {
                    Edition.Ocean -> 724.dp
                    Edition.Pine -> 376.dp
                    Edition.Coast -> 814.dp
                    else -> 878.dp
                }
                Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                    controller.get().setContent {
                        CompositionLocalProvider(LocalAssignedLook provides look) {
                            Box(Modifier.width(width)) {
                                LookStudio(false, {}, false, {}) { error("Navigation must not commit") }
                            }
                        }
                    }
                    controller.windowFocusChanged(true)
                }
            }
            try {
                fun text(id: Int) = compose.onNodeWithText(context.getString(id))
                fun layout(id: Int) {
                    compose.onNodeWithContentDescription(context.getString(id)).performClick()
                    compose.mainClock.advanceTimeBy(100)
                }
                compose.waitForIdle()
                text(PlateOutline.Chain.label).assertIsDisplayed()
                val apply = compose.onNodeWithText(context.getString(R.string.studio_apply_set))
                apply.assertIsDisplayed()
                val bottom = apply.getUnclippedBoundsInRoot().bottom
                assertTrue("Shelf space for $style, footer ends at $bottom", bottom < if (style.side) 365.dp else 300.dp)
                for (code in listOf(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    compose.runOnUiThread {
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                    }
                    compose.waitForIdle()
                }
                compose.mainClock.advanceTimeBy(100)
                compose.runOnIdle {
                    assertEquals(PlateOutline.Wings, LookStudioState.preview?.outline)
                    assertNull(LookStudioState.preview?.wallpaperId)
                    assertEquals(style.defaultWallpaper, Wallpapers.selectedId)
                }
                text(PlateOutline.Wings.label).assertIsNotSelected().performClick().assertIsSelected()
                layout(R.string.atelier_row)
                text(PlateOutline.Wings.label).assertIsDisplayed().assertIsSelected()
                assertTrue(!LookLibrary(context).options.grid)
                compose.runOnIdle { assertEquals(PlateOutline.Wings, LookStudioState.preview?.outline) }
                layout(R.string.atelier_grid)
                text(PlateOutline.Wings.label).assertIsDisplayed()
                assertTrue(LookLibrary(context).options.grid)

                // The fourth effect starts on the lower row in all editions.
                text(R.string.st_group_focus).performClick()
                compose.mainClock.advanceTimeBy(120)
                fun y(id: Int) = text(id).getUnclippedBoundsInRoot().top
                assertTrue("Two rows in $style", y(R.string.spark_frostbloom) < y(R.string.spark_starglint))
                text(R.string.atelier_more).performClick()
                text(R.string.atelier_row).performClick()
                compose.mainClock.advanceTimeBy(120)
                // Keep the chosen fourth effect visible across different page widths.
                text(R.string.spark_starglint).assertIsDisplayed()
                if (style.side) text(R.string.spark_frostbloom).assertDoesNotExist()
                else if (style == Edition.Coast) assertEquals(y(R.string.spark_frostbloom), y(R.string.spark_starglint))
                else assertEquals(y(R.string.spark_ruby), y(R.string.spark_starglint))
                layout(R.string.atelier_grid)
                assertTrue(y(R.string.spark_frostbloom) < y(R.string.spark_starglint))

                // Go backwards through the wrap. The last effects must keep the width
                // of ordinary cards, share a row, and remain reachable in both layouts.
                fun arrow(key: Int) {
                    compose.runOnUiThread {
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
                        host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
                    }
                    compose.mainClock.advanceTimeBy(100)
                }
                fun assertLastGrid(labels: List<Int>) {
                    val cells = labels.takeLast(6).map { text(it).assertIsDisplayed().getUnclippedBoundsInRoot() }
                    for (column in 0..2) {
                        val top = cells[column]
                        val lower = cells[column + 3]
                        assertTrue("Missing row in $style", top.bottom < lower.top)
                        assertTrue("Column $column shifted in $style",
                            kotlin.math.abs((top.left + top.right - lower.left - lower.right).value) < 3f)
                    }
                }
                text(R.string.spark_starglint).requestFocus().assertIsFocused()
                repeat(3) { arrow(KeyEvent.KEYCODE_DPAD_LEFT) }
                text(R.string.spark_frostbloom).assertIsFocused()
                arrow(KeyEvent.KEYCODE_DPAD_LEFT)
                text(R.string.spark_gilt).assertIsFocused().assertIsNotSelected()
                assertLastGrid(FocusStyle.entries.map { it.label })
                assertEquals(y(R.string.spark_pulse), y(R.string.spark_gilt))
                val pulse = text(R.string.spark_pulse).getUnclippedBoundsInRoot()
                assertTrue(pulse.right < text(R.string.spark_gilt).getUnclippedBoundsInRoot().left)
                arrow(KeyEvent.KEYCODE_DPAD_LEFT)
                text(R.string.spark_pulse).assertIsFocused()
                arrow(KeyEvent.KEYCODE_DPAD_UP)
                text(FocusStyle.Ginkgo.label).assertIsFocused()
                assertLastGrid(FocusStyle.entries.map { it.label })
                arrow(KeyEvent.KEYCODE_DPAD_DOWN)
                text(R.string.spark_pulse).assertIsFocused()
                arrow(KeyEvent.KEYCODE_DPAD_RIGHT)
                arrow(KeyEvent.KEYCODE_DPAD_RIGHT)
                text(R.string.spark_frostbloom).assertIsFocused()

                for ((tab, labels) in listOf(
                    R.string.look_outlines to PlateOutline.entries.map { it.label },
                    R.string.look_icons to IconStyle.entries.map { it.label },
                )) {
                    text(tab).performClick()
                    compose.mainClock.advanceTimeBy(120)
                    arrow(KeyEvent.KEYCODE_DPAD_DOWN)
                    if (tab == R.string.look_outlines) {
                        text(labels.first()).requestFocus().assertIsFocused()
                        arrow(KeyEvent.KEYCODE_DPAD_LEFT)
                    } else {
                        text(IconStyle.Wings.label).assertIsFocused()
                        for (i in IconStyle.Wings.ordinal downTo 0) {
                            text(labels[i]).assertIsFocused()
                            arrow(KeyEvent.KEYCODE_DPAD_LEFT)
                        }
                    }
                    text(labels.last()).assertIsFocused()
                    assertLastGrid(labels)
                    repeat(5) { arrow(KeyEvent.KEYCODE_DPAD_LEFT) }
                    text(labels[labels.size - 6]).assertIsFocused()
                    assertLastGrid(labels)
                    arrow(KeyEvent.KEYCODE_DPAD_LEFT)
                    text(labels[labels.size - 7]).assertIsFocused()
                    for (label in labels.takeLast(6)) {
                        arrow(KeyEvent.KEYCODE_DPAD_RIGHT)
                        text(label).assertIsFocused()
                    }
                    assertLastGrid(labels)
                    arrow(KeyEvent.KEYCODE_DPAD_RIGHT)
                    text(labels.first()).assertIsFocused()
                }
                text(R.string.look_materials).performClick()
                text(R.string.atelier_more).performClick()
                text(R.string.glass_universal).performClick()
                compose.mainClock.advanceTimeBy(120)
                text(R.string.glass_clear).assertIsDisplayed()
                text(R.string.glass_snow).assertDoesNotExist()
            } finally {
                compose.runOnUiThread { host.close() }
                compose.waitForIdle()
            }
        }
    }

    @Test fun movingThroughTheGridChangesOnlyTheLiveShelf() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        val before = LookSelection.capture()
        val base = before.withOutline(PlateOutline.Frost)
        val assignment = LookAssignments("", true, mapOf(LookSlot.Day to base))
        val look = AssignedLook(LookLibrary(context), assignment)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                controller.get().setContent {
                    CompositionLocalProvider(LocalAssignedLook provides look) {
                        Box(Modifier.width(880.dp)) {
                            LookStudio(false, {}, false, {}) { error("Navigation must not commit") }
                        }
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            fun text(id: Int) = compose.onNodeWithText(context.getString(id))
            fun press(code: Int) {
                compose.runOnUiThread {
                    host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                    host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                }
                compose.waitForIdle()
            }
            val featured = PlateOutline.entries.take(6)
            for (outline in featured) text(outline.label).assertIsDisplayed()
            val bottom = text(R.string.studio_apply_outline).getUnclippedBoundsInRoot().bottom
            assertTrue("Leave room for the actual shelf", bottom < 306.dp)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.mainClock.advanceTimeBy(90)
            compose.runOnIdle { assertEquals(PlateOutline.Lantern, look.outline) }
            text(PlateOutline.Frost.label).assertIsSelected()
            text(PlateOutline.Lantern.label).assertIsNotSelected()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            text(PlateOutline.Lantern.label).assertIsSelected()
            text(PlateOutline.Frost.label).assertIsNotSelected()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            compose.mainClock.advanceTimeBy(90)
            compose.runOnIdle { assertEquals(PlateOutline.Wings, look.outline) }
            text(PlateOutline.Lantern.label).assertIsSelected()
            text(PlateOutline.Wings.label).assertIsNotSelected()
            repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            compose.mainClock.advanceTimeBy(90)
            compose.runOnIdle {
                assertEquals(PlateOutline.Moon, look.outline)
                assertEquals(before, LookSelection.capture())
                assertNull(LookStudioState.preview?.wallpaperId)
            }
            val original = Wallpapers.selectedId
            text(R.string.look_sets).performClick()
            compose.mainClock.advanceTimeBy(100)
            compose.runOnIdle { assertEquals(PlateOutline.Lantern, look.outline) }
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            compose.mainClock.advanceTimeBy(100)
            compose.runOnIdle {
                assertNull(LookStudioState.preview?.wallpaperId)
                assertTrue(LookSet.entries.any { it.outline == look.outline && it.focus == look.focus })
                assertEquals(original, Wallpapers.selectedId)
                assertEquals(before, LookSelection.capture())
            }
            text(R.string.look_outlines).performClick()
            compose.mainClock.advanceTimeBy(100)
            text(PlateOutline.Lantern.label).assertIsSelected()
            compose.runOnIdle { assertNull(LookStudioState.preview?.wallpaperId) }
        } finally {
            compose.runOnUiThread { host.close() }
        }
        assertNull(LookStudioState.preview)
        assertEquals(base.outline, look.outline)
    }

    @Test fun fullScreenHoldComparesAndOnlyTheConfirmedChoiceIsApplied() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        val before = LookSelection.capture()
        val look = AssignedLook(LookLibrary(context), LookAssignments("", true, emptyMap()))
        var dismissed = false
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                controller.get().setContent {
                    var full by remember { mutableStateOf(false) }
                    var comparing by remember(full) { mutableStateOf(false) }
                    CompositionLocalProvider(LocalAssignedLook provides look) {
                        Box(Modifier.width(880.dp)) {
                            LookStudio(full, { full = it }, comparing, { comparing = it }) { dismissed = true }
                        }
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            fun text(id: Int) = compose.onNodeWithText(context.getString(id))
            fun key(code: Int, action: Int) {
                compose.runOnUiThread { host.get().dispatchKeyEvent(KeyEvent(action, code)) }
                compose.waitForIdle()
            }
            fun press(code: Int) {
                key(code, KeyEvent.ACTION_DOWN)
                key(code, KeyEvent.ACTION_UP)
                compose.mainClock.advanceTimeBy(100)
            }
            text(PlateOutline.Frost.label).performClick().assertIsSelected()
            text(PlateOutline.Frost.label).requestFocus()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            compose.runOnIdle { assertEquals(PlateOutline.Chain, look.outline) }
            text(R.string.atelier_full).performClick()
            compose.waitForIdle()
            compose.runOnIdle { assertEquals(PlateOutline.Frost, look.outline) }
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            compose.runOnIdle { assertEquals(PlateOutline.Lantern, look.outline) }
            key(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN)
            compose.mainClock.advanceTimeBy(900)
            compose.runOnIdle { assertEquals(before, LookStudioState.preview) }
            key(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP)
            text(PlateOutline.Frost.label).assertIsSelected()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            text(PlateOutline.Lantern.label).assertIsSelected().requestFocus().assertIsFocused()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            text(PlateOutline.Aurora.label).assertIsFocused().assertIsNotSelected()
            compose.runOnIdle {
                assertEquals(PlateOutline.Aurora, look.outline)
                assertEquals(before, LookSelection.capture())
                assertTrue(!dismissed && look.library.history.isEmpty())
            }
            text(R.string.studio_apply_outline).performClick()
            compose.runOnIdle {
                assertTrue(dismissed)
                assertEquals(PlateOutline.Lantern, LookSelection.capture().outline)
                assertEquals(listOf(before), look.library.history)
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }
}
