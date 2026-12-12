package app.orchard.tv.settings

import app.orchard.tv.wallpaper.PhoneDesktop
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DesktopRestoreTest {
    @Test fun roundTripAndRollbackDoNotCarryPins() {
        val app = RuntimeEnvironment.getApplication()
        val p = app.getSharedPreferences("settings", 0)
        val layout = app.getSharedPreferences("layout", 0)
        p.edit().putInt("home_columns", 5).putString("pin_hash", "old").commit()
        layout.edit().putStringSet("hidden", setOf("example.app")).putString("order", "one,two").commit()
        DesktopSnapshot.beforeUpdate(app)
        p.edit().putInt("home_columns", 6).putString("pin_hash", "local").commit()
        layout.edit().clear().commit()
        assertFalse(DesktopRestore.apply(app, DesktopSnapshot.checkpoint(app)) { false })
        assertEquals(6, p.getInt("home_columns", 0))
        assertTrue(DesktopRestore.apply(app, DesktopSnapshot.checkpoint(app)) { true })
        assertEquals(5, p.getInt("home_columns", 0))
        assertEquals("local", p.getString("pin_hash", null))
        assertEquals(setOf("example.app"), layout.getStringSet("hidden", null))
        assertTrue(DesktopRestore.apply(app, DesktopRestore.rollback(app)) { true })
        assertEquals(6, p.getInt("home_columns", 0))
        assertFalse(layout.contains("order"))
    }

    @Test fun malformedArchivesLeaveDesktopAlone() {
        val app = RuntimeEnvironment.getApplication()
        val p = app.getSharedPreferences("settings", 0)
        p.edit().putInt("home_columns", 6).commit()
        val archive = File(app.cacheDir, "bad.zip")
        ZipOutputStream(archive.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("desktop.json"))
            z.write(DesktopSnapshot.metadata(app).toString().toByteArray())
            z.closeEntry()
            z.putNextEntry(ZipEntry("icons/not-an-icon.png"))
            z.write(byteArrayOf(1, 2))
            z.closeEntry()
        }
        assertFalse(DesktopRestore.apply(app, archive) { true })
        for (bad in listOf(JSONObject().put("pin_hash","x"), JSONObject().put("home_columns","x"),
            JSONObject().put("scene_Night","{}"))) {
            assertTrue(runCatching { DesktopRestore.validate(DesktopSnapshot.metadata(app).put("settings", bad)) }.isFailure)
        }
        assertEquals(6, p.getInt("home_columns", 0))
    }

    @Test fun noRemoteOutsideForeground() {
        assertFalse(PhoneDesktop.command("ok"))
        assertFalse(PhoneDesktop.command("power"))
        assertFalse(PhoneDesktop.wear("Gold"))
    }
}
