package app.orchard.tv.wallpaper

import android.app.Application
import android.graphics.Bitmap
import java.io.File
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
        Wallpapers.pickForSaver(id, true)
        assertEquals(ScreensaverMode.Photos, Wallpapers.screensaver)
        assertEquals(id, Wallpapers.pickedMedia(WallpaperKind.Photo).single().id)
        assertNotNull(Wallpapers.thumbnail(id))
        assertNull(Wallpapers.screensaverPicture())
        assertEquals(setOf(id), prefs.getStringSet("saver_picks", null))
        assertEquals(original, Wallpapers.selectedId)
        Wallpapers.chooseScreensaver(null)
        assertTrue(Wallpapers.screensaverFollows)
        assertEquals(original, Wallpapers.screensaverPicture()?.id)
        Wallpapers.chooseScreensaver(ScreensaverMode.Photos)
        assertEquals(id, Wallpapers.pickedMedia(WallpaperKind.Photo).single().id)
        Wallpapers.deletePhoto(id)
        assertTrue(Wallpapers.saverPicks.isEmpty())
        assertEquals(original, Wallpapers.screensaverPicture()?.id)
        assertEquals(original, prefs.getString("selected", null))
        assertTrue(File(app.filesDir, "photos").listFiles().orEmpty().isEmpty())
    }
}
