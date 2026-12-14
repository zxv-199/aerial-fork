package app.orchard.tv.wallpaper

import android.app.Application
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
        assertTrue(File(app.filesDir, "photos").listFiles().orEmpty().isEmpty())
        Wallpapers.applySaver(initial)
    }
}
