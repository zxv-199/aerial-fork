package app.orchard.tv.wallpaper

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SaverLibraryTest {
    @Test fun onlyValidPhotosEnterTheListAndWallpaperSurvivesImportAndRemoval() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("wallpaper", 0)
        val original = "grad:hills_night"
        prefs.edit().putString("selected", original).putString("screensaver", "clock").commit()
        Wallpapers.init(app)
        checkWallpaperCatalog()
        val staged = File(app.cacheDir, "upload-test.png")
        staged.writeText("empty")
        assertNull(Wallpapers.addPhotoFile(staged, false))
        assertTrue(Wallpapers.pickedMedia(WallpaperKind.Photo).isEmpty())
        assertEquals(ScreensaverMode.Clock, Wallpapers.screensaver)
        val photo = Bitmap.createBitmap(180, 100, Bitmap.Config.ARGB_8888)
        photo.eraseColor(0xff316eb4.toInt())
        staged.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val id = requireNotNull(Wallpapers.addPhotoFile(staged, false))
        val homePhoto = Wallpaper("photo:home", WallpaperKind.Photo, "Home")
        assertEquals(listOf(homePhoto), Wallpapers.rotatingPhotos(Wallpapers.items + homePhoto))
        assertTrue(Wallpapers.rotatingPhotos(Wallpapers.items).isEmpty())
        assertFalse(Wallpapers.desktopItems().any { it.id == id })
        Wallpapers.select(id)
        assertEquals(original, Wallpapers.selectedId)
        val initial = SaverPlan.current()
        val only = Wallpapers.items.single { it.id == id }
        val selected = initial.toggleMedia(only).favorite(id)
        assertEquals(initial, SaverPlan.current())
        assertTrue(Wallpapers.canRemoveFromSaver(only))
        assertFalse(Wallpapers.canRemoveFromSaver(homePhoto))
        Wallpapers.applySaver(selected.copy(options = selected.options.copy(
            face = 5, ground = ClockGround.Black, shuffle = false, night = NightHours.Evening,
        )))
        assertEquals(Wallpapers.saverOptions, SaverOptions.read(prefs))
        assertEquals(setOf(id), Wallpapers.saverOptions.favorites)
        assertEquals(ScreensaverMode.Photos, Wallpapers.screensaver)
        assertEquals(id, Wallpapers.pickedMedia(WallpaperKind.Photo).single().id)
        assertNotNull(Wallpapers.thumbnail(id))
        assertNull(Wallpapers.screensaverPicture())
        assertEquals(setOf(id), prefs.getStringSet("saver_picks", null))
        val saved = SaverPlan.current()
        // Reusing one file in both places must preserve picks when only one link is removed.
        assertEquals(id, Wallpapers.addPhotoFile(staged, asWallpaper = true, selectNow = false))
        assertEquals(1, Wallpapers.library.size)
        assertEquals("both", Wallpapers.library.single().usage)
        assertTrue(Wallpapers.changeMedia(setOf(id), "removeWall"))
        assertEquals(saved, SaverPlan.current())
        assertTrue(Wallpapers.desktopItems().none { it.id == id })
        photo.eraseColor(0xff235634.toInt())
        staged.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val desktop = requireNotNull(staged.inputStream().use { Wallpapers.addPhoto(it, selectNow = false) })
        assertTrue(Wallpapers.desktopItems().any { it.id == desktop })
        assertEquals(desktop, Wallpapers.rotatingPhotos(Wallpapers.items).single().id)
        assertEquals(original, Wallpapers.selectedId)
        Wallpapers.trimMemory()
        val requests = List(8) { i ->
            async(Dispatchers.IO) {
                checkNotNull(Wallpapers.thumbnail(if (i % 2 == 0) desktop else Wallpapers.ROTATE_PHOTOS))
            }
        }.awaitAll()
        val card = requests.first()
        requests.forEach { assertSame(card, it) }
        assertSame(card, Wallpapers.cachedThumbnail(Wallpapers.ROTATE_PHOTOS))
        Wallpapers.trimMemory()
        assertNull(Wallpapers.cachedThumbnail(desktop))
        assertFalse(card.isRecycled)
        val item = checkNotNull(Wallpapers.resolve(desktop))
        val shared = List(6) { i ->
            async(Dispatchers.Default) { checkNotNull(Wallpapers.displayPicture(item, 160, 90, i % 2 == 0)) }
        }.awaitAll()
        shared.forEach { assertSame(shared.first(), it) }
        assertNotSame(shared.first(), Wallpapers.displayPicture(item, 320, 180, true))
        Wallpapers.trimMemory()
        assertNotSame(shared.first(), Wallpapers.displayPicture(item, 160, 90, false))
        assertTrue(Wallpapers.setCrop(desktop, Crop(zoom = 1.5f)))
        assertNotSame(Wallpapers.displayPicture(item, 160, 90, false), Wallpapers.displayPicture(item, 160, 90, true))
        assertTrue(Wallpapers.setCrop(desktop, Crop()))
        Wallpapers.select(desktop)
        assertEquals(saved, SaverPlan.current())
        assertNull(Wallpapers.screensaverPicture())
        Wallpapers.select(original)
        Wallpapers.deletePhoto(desktop)
        assertEquals(saved, SaverPlan.current())
        assertEquals(original, Wallpapers.selectedId)
        Wallpapers.chooseScreensaver(null)
        assertTrue(Wallpapers.screensaverFollows)
        assertEquals(original, Wallpapers.screensaverPicture()?.id)
        Wallpapers.chooseScreensaver(ScreensaverMode.Photos)
        assertEquals(id, Wallpapers.pickedMedia(WallpaperKind.Photo).single().id)
        Wallpapers.deletePhoto(id)
        assertTrue(Wallpapers.saverPicks.isEmpty())
        assertTrue(Wallpapers.saverOptions.favorites.isEmpty())
        assertEquals(original, Wallpapers.selectedId)
        assertEquals(original, Wallpapers.screensaverPicture()?.id)
        assertEquals(original, prefs.getString("selected", null))
        assertTrue(Wallpapers.library.all { it.deleted > 0 })
        assertFalse(Wallpapers.changeMedia(setOf(id, "photo:missing"), "restore"))
        assertTrue(Wallpapers.changeMedia(setOf(id, desktop), "restore"))
        assertEquals(saved, SaverPlan.current())
        assertTrue(Wallpapers.changeMedia(setOf(id, desktop), "removeSaver"))
        assertTrue(Wallpapers.pickedMedia(WallpaperKind.Photo).isEmpty())
        assertTrue(id in Wallpapers.saverOptions.favorites)
        assertTrue(Wallpapers.desktopItems().any { it.id == desktop })
        assertEquals("library", Wallpapers.library.first { it.item.id == id }.usage)
        assertTrue(Wallpapers.setCrop(desktop, Crop(1f, 0f, 2f)))
        assertEquals("1.0,0.0,2.0", prefs.getString("crop:$desktop", null))
        assertTrue(Wallpapers.changeMedia(setOf(id, desktop), "delete"))
        assertTrue(Wallpapers.items.none { it.personal })
        assertTrue(Wallpapers.changeMedia(setOf(id, desktop), "restore"))
        assertEquals(Crop(1f, 0f, 2f), Wallpapers.library.first { it.item.id == desktop }.crop)
        Wallpapers.applySaver(initial)
        assertFalse(Wallpapers.emptyTrash(mapOf(id to 0L)))
        assertTrue(Wallpapers.changeMedia(setOf(id, desktop), "delete"))
        val batch = Wallpapers.library.associate { it.item.id to it.deleted }
        assertFalse(Wallpapers.emptyTrash(batch.mapValues { it.value - 1 }))
        assertTrue(Wallpapers.emptyTrash(batch))
        assertTrue(Wallpapers.library.isEmpty())
        assertTrue(File(app.filesDir, "photos").listFiles().orEmpty().isEmpty())
        checkDailyAndPlaybackReload(app)
    }

    private fun checkDailyAndPlaybackReload(app: Context) {
        val dir = File(app.filesDir, "daily").apply { mkdirs() }
        val picture = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val days = listOf("20261215", "20261214")
        for (date in days) File(dir, "$date.jpg").outputStream().use {
            picture.compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        picture.recycle()
        File(dir, "index.json").writeText(days.joinToString(prefix = "[", postfix = "]") {
            """{"date":"$it","title":"$it","caption":""}"""
        })
        val pinned = "daily:20261214"
        val latest = "daily:20261215"
        app.getSharedPreferences("wallpaper", 0).edit().putString("selected", pinned).commit()
        Wallpapers.reloadSelection()
        assertEquals(pinned, Wallpapers.resolve()?.id)
        assertEquals(latest, Wallpapers.resolve(Wallpapers.LATEST_DAILY)?.id)
        Wallpapers.favoriteWallpaper(latest)
        val plan = SaverPlan.current()
        Wallpapers.applySaver(plan.copy(mode = ScreensaverMode.Clock, options = plan.options.copy(
            scale = 185, drift = false, ground = ClockGround.Wallpaper, light = 62, blur = 37,
        )))
        Wallpapers.reloadSelection()
        assertEquals(pinned, Wallpapers.selectedId)
        assertEquals(setOf(latest), Wallpapers.saverOptions.favorites)
        assertEquals(185, Wallpapers.saverOptions.scale)
        assertEquals(62, Wallpapers.saverOptions.light)
        assertEquals(37, Wallpapers.saverOptions.blur)
        assertFalse(Wallpapers.saverOptions.drift)
        assertEquals(ClockGround.Wallpaper, Wallpapers.saverOptions.ground)
        Wallpapers.favoriteWallpaper(latest)
        assertTrue(Wallpapers.saverOptions.favorites.isEmpty())
    }

    private fun checkWallpaperCatalog() {
        val gallery = Wallpapers.desktopItems()
        assertTrue(gallery.none { it.kind == WallpaperKind.Builtin })
        for (id in listOf("edition:coast", "edition:ocean", "edition:pine")) {
            assertTrue(Wallpapers.canPick(id))
            assertEquals(id, Wallpapers.resolve(id)?.id)
        }
        assertFalse(Wallpapers.canPick(Wallpapers.LIVE))
        assertFalse(Wallpapers.canPick("grad:aurora"))
        assertNotNull(Wallpapers.resolve("grad:aurora"))
        assertEquals("edition:ocean", Wallpapers.desktopId(Wallpapers.LIVE))
        assertEquals("grad:hills_night", Wallpapers.desktopId("grad:hills_night"))
        assertEquals("edition:ocean", Wallpapers.resolve(Wallpapers.LATEST_DAILY)?.id)
    }
}
