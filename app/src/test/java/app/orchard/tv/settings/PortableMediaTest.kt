package app.orchard.tv.settings

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Rect
import app.orchard.tv.wallpaper.Crop
import app.orchard.tv.wallpaper.Images
import app.orchard.tv.wallpaper.MediaFiles
import app.orchard.tv.wallpaper.PhoneDesktop
import java.io.File
import java.util.zip.ZipFile
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PortableMediaTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun prefs(group: String) = context.getSharedPreferences(group, 0)
    private fun photo(): File {
        val file = File(context.filesDir, "photos/saver-ab123.jpg")
        file.parentFile!!.mkdirs()
        val bitmap = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xff004488.toInt())
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
        bitmap.recycle()
        return file
    }

    @Test fun migrationCarriesFourDesignsAndMediaButNotTrashOrPin() {
        val source = photo()
        val digest = MediaFiles.digest(source)
        for (letter in "ABCD") {
            prefs("settings").edit().putInt("design_${letter}_plate_border", 306)
                .putBoolean("design_${letter}_paired", true)
                .putString("design_${letter}_wallpaper", "photo:saver-ab123").commit()
            prefs("design_${letter}_look_library").edit().putString("favorites_SET", "301,304").commit()
        }
        prefs("settings").edit().putString("design", "C").putString("pin_hash", "private").commit()
        val wall = prefs("wallpaper")
        wall.edit().putString("scope:photo:saver-ab123", "wall").putString("crop:photo:saver-ab123", "1.0,0.0,2.5")
            .putLong("trash:photo:other", 1234).commit()
        val backup = File(context.cacheDir, "phone.zip")
        backup.outputStream().use { DesktopSnapshot.write(context, it, listOf(source)) }
        ZipFile(backup).use { zip ->
            val json = zip.getInputStream(zip.getEntry("desktop.json")).bufferedReader().use { it.readText() }
            assertFalse(json.contains("pin_hash"))
            assertFalse(json.contains("trash:"))
            val entry = requireNotNull(zip.getEntry("photos/saver-ab123.jpg"))
            assertEquals(java.util.zip.ZipEntry.STORED, entry.method)
            assertArrayEquals(source.readBytes(), zip.getInputStream(entry).use { it.readBytes() })
        }
        source.delete()
        DesktopSnapshot.groups.forEach { prefs(it).edit().clear().commit() }
        assertFalse(DesktopRestore.apply(context, backup) { false })
        assertFalse(source.exists())
        assertTrue(DesktopRestore.apply(context, backup) { true })
        assertEquals(digest, MediaFiles.digest(source))
        assertEquals("C", prefs("settings").getString("design", null))
        assertEquals("1.0,0.0,2.5", wall.getString("crop:photo:saver-ab123", null))
        assertEquals("wall", wall.getString("scope:photo:saver-ab123", null))
        for (letter in "ABCD") {
            assertTrue(prefs("settings").getBoolean("design_${letter}_paired", false))
            assertEquals("301,304", prefs("design_${letter}_look_library").getString("favorites_SET", ""))
        }
        assertTrue(DesktopRestore.apply(context, backup) { true })
        source.writeText("a different existing file")
        prefs("settings").edit().putString("design", "D").commit()
        assertFalse(DesktopRestore.apply(context, backup) { true })
        assertEquals("D", prefs("settings").getString("design", null))
        assertEquals("a different existing file", source.readText())
    }

    @Test fun streamedArchivePreservesEveryEntryAcrossBufferBoundaries() {
        val dir = File(context.filesDir, "screensaver-videos/" + "1".repeat(32)).apply { mkdirs() }
        val photo = photo()
        val film = File(dir, "video.mp4")
        val info = File(dir, "info.json").apply { writeText("""{"name":"sample.mp4"}""") }
        val random = java.util.Random(43)
        val block = ByteArray(65536)
        film.outputStream().use { output ->
            repeat(448) {
                random.nextBytes(block)
                output.write(block)
            }
            output.write(block, 0, 817)
        }
        val files = listOf(photo, film, info)
        val input = java.io.PipedInputStream(256 * 1024)
        val output = java.io.PipedOutputStream(input)
        val writer = java.util.concurrent.FutureTask {
            output.buffered(65536).use { DesktopSnapshot.write(context, it, files) }
        }
        kotlin.concurrent.thread(isDaemon = true) { writer.run() }
        val read = File(context.cacheDir, "check-stream.tmp")
        java.util.zip.ZipInputStream(input).use { zip ->
            assertEquals("desktop.json", zip.nextEntry.name)
            DesktopRestore.validate(JSONObject(zip.readBytes().decodeToString()))
            for (expected in files) {
                val entry = requireNotNull(zip.nextEntry)
                assertEquals(expected.relativeTo(context.filesDir).invariantSeparatorsPath, entry.name)
                assertEquals(java.util.zip.ZipEntry.STORED, entry.method)
                assertEquals(expected.length(), entry.size)
                read.outputStream().use { zip.copyTo(it, 8192) }
                assertEquals(MediaFiles.digest(expected), MediaFiles.digest(read))
            }
            assertNull(zip.nextEntry)
            writer.get(10, java.util.concurrent.TimeUnit.SECONDS)
        }
        read.delete()
        files.forEach { it.delete() }
    }

    @Test fun rejectInvalidPathsAndMediaSettings() {
        assertTrue(PortableMedia.validPath("screensaver-videos/" + "a".repeat(32) + "/video.mp4"))
        for (path in listOf("photos/../a.jpg", "photos/x.jpg.exe", "screensaver-videos/x/info.json", "/photos/x.jpg"))
            assertFalse(PortableMedia.validPath(path))
        for ((key, value) in listOf("scope:photo:test" to "bad", "crop:photo:test" to "1,NaN,2", "crop:photo:test" to "0,1,0")) {
            val metadata = DesktopSnapshot.metadata(context)
            metadata.getJSONObject("wallpaper").put(key, value)
            assertTrue(runCatching { DesktopRestore.validate(metadata) }.isFailure)
        }
    }

    @Test fun cropMatchesPhoneAndLeavesSourceIntact() {
        val file = photo()
        val digest = MediaFiles.digest(file)
        assertEquals(Rect(0, 0, 90, 60), Images.cropRect(180, 120, 90, 60, Crop(0f, 0f, 2f)))
        assertEquals(Rect(90, 60, 180, 120), Images.cropRect(180, 120, 90, 60, Crop(1f, 1f, 2f)))
        assertEquals(Rect(0, 360, 1280, 1080), Images.cropRect(1280, 1080, 1920, 1080, Crop(.5f, 1f, 1f)))
        val result = requireNotNull(Images.decodeCover(file, 160, 90, crop = Crop(.3f, .8f, 2.5f)))
        assertEquals(160, result.width)
        assertEquals(90, result.height)
        result.recycle()
        assertEquals(digest, MediaFiles.digest(file))
    }

    @Test fun phoneSharesOneImportableStyleAndNeedsForegroundToEdit() {
        AerialSettings.init(context)
        val options = PhoneDesktop.options(context)
        val selection = options.getJSONObject("current")
        selection.put("outline", 302).put("material", 402).put("focusStyle", "ruby").put("dock", JSONObject.NULL)
        val scheme = JSONObject().put("name", "FastTV test").put("selection", selection)
        val shared = JSONObject().put("version", 1).put("schemes", JSONArray().put(scheme))
        val library = LookLibrary(context)
        assertTrue(library.import(shared))
        assertEquals(302, library.schemes.single().selection.outline.id)
        val revision = library.revision
        LookLibrary(context).bind(LookSlot.Day, "grad:blue", library.schemes.single().selection)
        assertTrue(library.revision > revision)
        assertFalse(PhoneDesktop.edit("preview", mapOf("outline" to "302","material" to "402","focusStyle" to "ruby")))
        assertNull(LookStudioState.preview)
    }
}
