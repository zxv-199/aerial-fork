package app.orchard.tv.ui.wallpaper

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.runtime.mutableStateOf
import java.io.File
import kotlinx.coroutines.runBlocking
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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import app.orchard.tv.ui.home.ApplyPanelPalette
import app.orchard.tv.ui.theme.Palette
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
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import app.orchard.tv.wallpaper.SaverInbox
import app.orchard.tv.wallpaper.SaverPlan
import app.orchard.tv.wallpaper.ScreensaverMode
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
                    ApplyPanelPalette(Editions.current, 12)
                    key(Editions.current) {
                        WithAssignedLook(LocalDateTime.of(2026, 1, 1, 12, 0), false) {
                            WallpaperSheet(onStudio = {}, iconMax = 110, shelfMax = 110, onSize = {},
                                focusTarget = focus, visible = true, onDismiss = dismiss, hiddenCount = 0,
                                onHiddenApps = {}, onHomeLock = {}, onPin = {}, onKids = {},
                                homeStatus = HomeStatus.Default, onUpdate = {})
                        }
                    }
                }
                activity.windowFocusChanged(true)
            }
        }

    @Test fun rainbowSwatchAppliesToTheLivePanelAcrossEditions() {
        val host = openSheet(Edition.Classic)
        val context = RuntimeEnvironment.getApplication()
        val label = context.getString(R.string.st_accent_rainbow)
        try {
            for (style in Edition.entries) {
                compose.runOnUiThread { Editions.choose(style) }
                compose.mainClock.advanceTimeBy(600)
                compose.onNodeWithContentDescription(label).performClick()
                for (light in listOf(false, true)) {
                    val mode = if (light) R.string.look_light else R.string.look_night
                    compose.onNodeWithText(context.getString(mode)).performClick()
                    compose.mainClock.advanceTimeBy(450)
                    compose.runOnIdle {
                        assertEquals(style.name, true, Palette.accentIsRainbow)
                        assertEquals(style.name, light, Palette.lightPanels)
                    }
                    capturePreview(host.get(), "Rainbow-$style-$light")
                }
                compose.onNodeWithContentDescription(context.getString(R.string.st_accent_ice)).performClick()
                compose.mainClock.advanceTimeBy(250)
                compose.runOnIdle { assertEquals(style.name, false, Palette.accentIsRainbow) }
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun bothClockStripsReachTheLastFaceAndOnlyApplyTheConfirmedCard() {
        val app = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Pine)
        fun item(id: Int) = compose.onNode(hasText(app.getString(id)) and hasClickAction())
        fun click(id: Int) {
            item(id).performClick()
            compose.mainClock.advanceTimeBy(350)
        }
        fun key(code: Int) {
            compose.runOnUiThread {
                host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
            compose.mainClock.advanceTimeBy(360)
        }
        fun lastCard() {
            item(R.string.clock_face_flip).performSemanticsAction(SemanticsActions.RequestFocus)
            compose.mainClock.advanceTimeBy(350)
            for ((_, label) in clockFaces.dropWhile { it.first != AerialSettings.CLOCK_STYLE_FLIP }.drop(1)) {
                key(KeyEvent.KEYCODE_DPAD_RIGHT)
                item(label).assertIsFocused()
            }
        }
        val original = AerialSettings.display
        val before = SaverPlan.current()
        try {
            compose.mainClock.advanceTimeBy(500)
            click(R.string.st_status_and_clock)
            lastCard()
            capturePreview(host.get(), "Desktop-Faces")
            assertEquals(original, AerialSettings.display)
            key(KeyEvent.KEYCODE_DPAD_CENTER)
            key(KeyEvent.KEYCODE_DPAD_LEFT)
            click(R.string.look_apply)
            assertEquals(AerialSettings.CLOCK_STYLE_ORBIT, AerialSettings.clockStyle)
            assertEquals(before, SaverPlan.current())
            click(SheetSection.Saver.title)
            click(R.string.ss_clock)
            lastCard()
            key(KeyEvent.KEYCODE_DPAD_LEFT)
            key(KeyEvent.KEYCODE_DPAD_CENTER)
            key(KeyEvent.KEYCODE_DPAD_RIGHT)
            capturePreview(host.get(), "Saver-Faces")
            assertEquals(before, SaverPlan.current())
            click(R.string.sg_apply)
            assertEquals(AerialSettings.CLOCK_STYLE_PRISM, Wallpapers.saverOptions.face)
            assertEquals(AerialSettings.CLOCK_STYLE_ORBIT, AerialSettings.clockStyle)
        } finally {
            compose.runOnUiThread {
                Wallpapers.applySaver(before)
                AerialSettings.applyDisplay(original)
                host.close()
            }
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

    @Test fun galleryPreviewCancelApplyAndReentryKeepTheWallpaperAndDesktopClock() {
        val host = openSheet(Edition.Pine, WallpaperFocus.Saver)
        val app = RuntimeEnvironment.getApplication()
        fun press(label: Int) {
            compose.onNode(hasText(app.getString(label)) and hasClickAction()).performClick()
            compose.mainClock.advanceTimeBy(300)
        }
        fun back() {
            compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(300)
        }
        val before = SaverPlan.current()
        val wallpaper = Wallpapers.selectedId
        val clock = AerialSettings.display
        try {
            compose.mainClock.advanceTimeBy(500)
            press(R.string.ss_clock)
            press(R.string.clock_face_flip)
            press(R.string.sg_playback)
            press(R.string.st_ring_black)
            back()
            press(R.string.sg_preview)
            back()
            compose.onNodeWithText(app.getString(R.string.sg_preview)).assertIsFocused()
            back()
            compose.onNode(hasText(app.getString(R.string.ss_clock)) and hasClickAction()).assertIsFocused()
            back()
            assertEquals(before, SaverPlan.current())
            press(R.string.sg_gallery)
            press(R.string.ss_clock)
            press(R.string.clock_face_flip)
            press(R.string.sg_apply)
            assertEquals(ScreensaverMode.Clock, Wallpapers.screensaver)
            assertEquals(AerialSettings.CLOCK_STYLE_FLIP, Wallpapers.saverOptions.face)
            assertEquals(wallpaper, Wallpapers.selectedId)
            assertEquals(clock, AerialSettings.display)
        } finally {
            compose.runOnUiThread {
                Wallpapers.applySaver(before)
                host.close()
            }
        }
    }

    @Test fun returningFromImportFocusesTheNewPhotoWithoutChangingThePlaylist() =
        checkGalleryImport(asWallpaper = false)

    @Test fun returningFromImportFocusesTheNewWallpaperWithoutApplyingIt() =
        checkGalleryImport(asWallpaper = true)

    private fun checkGalleryImport(asWallpaper: Boolean) {
        val app = RuntimeEnvironment.getApplication()
        val active = mutableStateOf(true)
        val added = mutableStateOf<String?>(null)
        val host = compose.runOnUiThread {
            Wallpapers.init(app)
            Editions.choose(Edition.Classic)
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                activity.get().setContent {
                    WithAssignedLook(LocalDateTime.of(2026, 1, 1, 12, 0), false) {
                        val consume = { added.value = null }
                        if (asWallpaper) {
                            WallpaperGallery(added.value, consume, active.value, null, {}, {}, {}, {}, {})
                        } else {
                            SaverGallery(added.value, consume, active.value, {}, {}, {})
                        }
                    }
                }
                activity.windowFocusChanged(true)
            }
        }
        val before = SaverPlan.current()
        val original = Wallpapers.selectedId
        val path = File(app.cacheDir, "gallery-test.png")
        val photo = Bitmap.createBitmap(90, 50, Bitmap.Config.ARGB_8888)
        path.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        var id: String? = null
        try {
            compose.mainClock.advanceTimeBy(400)
            compose.onNodeWithText(app.getString(if (asWallpaper) R.string.wg_builtin else R.string.sg_featured))
                .performSemanticsAction(SemanticsActions.RequestFocus)
            compose.runOnUiThread { active.value = false }
            compose.mainClock.advanceTimeBy(100)
            id = requireNotNull(runBlocking { Wallpapers.addPhotoFile(path, asWallpaper, selectNow = false) })
            compose.runOnUiThread { added.value = id; active.value = true }
            compose.mainClock.advanceTimeBy(550)
            val title = Wallpapers.items.single { it.id == id }.title
            compose.onNode(hasText(title) and isFocused()).assertIsDisplayed()
            assertEquals(null, added.value)
            assertEquals(original, Wallpapers.selectedId)
            assertEquals(before, SaverPlan.current())
        } finally {
            compose.runOnUiThread {
                host.close()
                id?.let(Wallpapers::deletePhoto)
            }
            path.delete()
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

    @Test fun onlineWallpaperIsStagedOnTheTvAndBackRestoresTheAddButton() {
        val host = openSheet(Edition.Classic)
        val app = RuntimeEnvironment.getApplication()
        val link = "https://example.org/blue.webp"
        val before = Wallpapers.selectedId
        val saver = SaverPlan.current()
        fun button(id: Int) = compose.onNode(hasText(app.getString(id)) and hasClickAction())
        try {
            compose.mainClock.advanceTimeBy(550)
            button(SheetSection.Wallpaper.title).performClick()
            compose.mainClock.advanceTimeBy(400)
            button(R.string.sg_add).performClick()
            compose.mainClock.advanceTimeBy(300)
            button(R.string.sg_local).assertIsFocused()
            button(R.string.sg_online).performClick()
            compose.mainClock.advanceTimeBy(350)
            compose.runOnUiThread { assertEquals(true, SaverInbox.offer(link)) }
            compose.mainClock.advanceTimeBy(220)
            compose.onNodeWithText(link).assertIsDisplayed()
            button(R.string.sg_confirm).assertIsFocused()
            compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(300)
            button(R.string.sg_add).assertIsFocused()
            assertEquals(false, SaverInbox.offer(link))
            assertEquals(before, Wallpapers.selectedId)
            assertEquals(saver, SaverPlan.current())
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    private fun capturePreview(activity: ComponentActivity, name: String) {
        val output = System.getenv("FASTTV_PLATE_PREVIEWS") ?: return
        compose.runOnIdle {
            val root = activity.findViewById<android.view.View>(android.R.id.content)
            val frame = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(android.graphics.Canvas(frame))
            File(output, "$name.png").outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
            frame.recycle()
        }
    }

    @Test fun bothMediaPagesShowTheCurrentPreviewWithoutEnteringTheGallery() {
        val context = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Classic)
        try {
            for (style in Edition.entries) {
                compose.runOnUiThread { Editions.choose(style) }
                compose.mainClock.advanceTimeBy(400)
                for (section in listOf(SheetSection.Wallpaper, SheetSection.Saver)) {
                    val rail = compose.onNode(hasText(context.getString(section.title)) and hasClickAction())
                    rail.performSemanticsAction(SemanticsActions.RequestFocus)
                    compose.mainClock.advanceTimeBy(500)
                    rail.assertIsFocused()
                    compose.onNodeWithText(context.getString(R.string.clock_edit)).assertIsDisplayed()
                    compose.onNodeWithText(context.getString(R.string.sg_add)).assertDoesNotExist()
                    capturePreview(host.get(), "Summary-$style-$section")
                    if (section == SheetSection.Saver) {
                        val plan = SaverPlan.current()
                        try {
                            compose.runOnUiThread { Wallpapers.chooseScreensaver(ScreensaverMode.Clock) }
                            compose.mainClock.advanceTimeBy(350)
                            rail.assertIsFocused()
                            capturePreview(host.get(), "Summary-$style-Clock")
                        } finally {
                            compose.runOnUiThread { Wallpapers.chooseScreensaver(plan.mode) }
                        }
                    }
                }
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun longPhotoStripsHaveDirectAddAndReturnToTheirOwnTabBeforeTheRail() {
        val context = RuntimeEnvironment.getApplication()
        val host = openSheet(Edition.Classic)
        val image = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val file = File(context.cacheDir, "gallery-test.png")
        val imported = mutableSetOf<String>()
        repeat(16) { index ->
            image.eraseColor(0xff104889.toInt() + 0x070200 * index)
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            imported += requireNotNull(runBlocking { Wallpapers.addPhotoFile(file, asWallpaper = true, selectNow = false) })
        }
        image.recycle()
        file.delete()
        assertEquals(16, imported.size)
        val before = SaverPlan.current()
        val wallpaper = Wallpapers.selectedId
        fun press(code: Int) {
            compose.runOnUiThread {
                host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                host.get().dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
            }
            compose.mainClock.advanceTimeBy(220)
        }
        fun back() {
            compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(300)
        }
        fun button(id: Int) = compose.onNode(hasText(context.getString(id)) and hasClickAction())
        try {
            compose.mainClock.advanceTimeBy(500)
            for (section in listOf(SheetSection.Wallpaper, SheetSection.Saver)) {
                button(section.title).performClick()
                compose.mainClock.advanceTimeBy(450)
                button(R.string.ss_photos).performSemanticsAction(SemanticsActions.RequestFocus)
                compose.mainClock.advanceTimeBy(300)
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                repeat(8) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
                val title = Wallpapers.items.first { it.id.startsWith("photo:") }.title
                val current = compose.onNode(hasText(title) and isFocused())
                val id = current.fetchSemanticsNode().id
                capturePreview(host.get(), "Gallery-$section")
                press(KeyEvent.KEYCODE_DPAD_UP)
                button(R.string.sg_add).assertIsFocused()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                button(R.string.sg_local).assertIsDisplayed()
                back()
                button(R.string.sg_add).assertIsFocused()
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                assertEquals(id, current.fetchSemanticsNode().id)
                back()
                button(R.string.ss_photos).assertIsFocused()
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                assertEquals(id, current.fetchSemanticsNode().id)
                back()
                back()
                button(section.title).assertIsFocused()
                assertEquals(wallpaper, Wallpapers.selectedId)
                assertEquals(before, SaverPlan.current())
            }
        } finally {
            compose.runOnUiThread {
                host.close()
                Wallpapers.changeMedia(imported, "delete")
            }
        }
    }

    @Test fun wallpaperEntryRestoresTheLastBuiltinAndAcceptsOk() {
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
                val covers = Wallpapers.desktopItems().filter { it.kind == WallpaperKind.Builtin }
                assertEquals(3, covers.size)
                if (style == Edition.Coast) {
                    compose.waitUntil(8000) { covers.all { Wallpapers.cachedThumbnail(it.id) != null } }
                    compose.mainClock.advanceTimeBy(550)
                    capturePreview(host.get(), "Builtin")
                }
                val goal = if (covers.last().id == Wallpapers.selectedId) covers.first() else covers.last()
                repeat(2) {
                    if (compose.onAllNodes(hasText(goal.title) and isFocused()).fetchSemanticsNodes().isEmpty())
                        press(if (goal == covers.last()) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
                }
                compose.onNode(hasText(goal.title) and isFocused()).assertIsFocused()
                compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
                compose.mainClock.advanceTimeBy(400)
                compose.onNodeWithText(context.getString(R.string.wg_builtin)).assertIsFocused()
                compose.runOnUiThread { host.get().onBackPressedDispatcher.onBackPressed() }
                compose.mainClock.advanceTimeBy(300)
                open()
                val expected = goal
                compose.onNode(hasText(expected.title) and isFocused()).assertIsFocused()
                val before = Wallpapers.selectedId
                val saver = SaverPlan.current()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                assertEquals(before, Wallpapers.selectedId)
                compose.onNodeWithText(context.getString(R.string.wg_apply)).performClick()
                compose.mainClock.advanceTimeBy(400)
                assertEquals(expected.id, Wallpapers.selectedId)
                assertEquals(saver, SaverPlan.current())
                compose.runOnUiThread { Wallpapers.select(before) }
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
                SheetSection.Wallpaper to R.string.wg_view,
                SheetSection.Saver to R.string.sg_playback,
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
                    if (category == SheetSection.Wallpaper) {
                        text(R.string.wg_builtin).assertIsFocused()
                        back()
                    }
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
