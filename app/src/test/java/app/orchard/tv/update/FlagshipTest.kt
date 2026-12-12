package app.orchard.tv.update

import app.orchard.tv.settings.DesktopSnapshot
import app.orchard.tv.ui.home.RenderBudget
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FlagshipTest {
    @Test fun staleMirrorCannotHideNewRelease() {
        val api = """{"tag_name":"v1.0"}"""
        for (list in listOf(listOf("0.64", api), listOf(api, null, "0.95"), listOf("1.0", "0.9"))) {
            assertEquals("1.0", ReleaseFeed.newest(list))
        }
        assertEquals("1.10", ReleaseFeed.newest(listOf("1.9", "v1.10", "1.20-rc")))
        assertNull(ReleaseFeed.newest(listOf(null, "bad", """{"tag_name":"v5.2","draft":true}""")))
        assertFalse(ReleaseFeed.matches("0.92", "0.63", 240, 200))
        assertTrue(ReleaseFeed.matches("0.92", "0.92-guard", 278, 277))
        assertFalse(ReleaseFeed.matches("0.92", "0.92", 277, 277))
    }

    @Test fun checkpointContainsOnlyDesktopPreferences() {
        val app = RuntimeEnvironment.getApplication()
        val settings = app.getSharedPreferences("settings", 0)
        settings.edit().putInt("home_columns", 6).putString("pin_hash", "excluded").commit()
        DesktopSnapshot.beforeUpdate(app)
        ZipInputStream(DesktopSnapshot.checkpoint(app).inputStream()).use {
            assertEquals("desktop.json", it.nextEntry.name)
            val values = JSONObject(it.readBytes().decodeToString()).getJSONObject("settings")
            assertEquals(6, values.getInt("home_columns"))
            assertFalse(values.has("pin_hash"))
        }
    }

    @Test fun constrainedDevicesCacheFewerPictures() {
        val small = RenderBudget.forDevice(512, true)
        val large = RenderBudget.forDevice(512, false)
        assertTrue(small.faces < large.faces && small.previews < large.previews)
        assertTrue(small.thumbnails < large.thumbnails)
    }
}
