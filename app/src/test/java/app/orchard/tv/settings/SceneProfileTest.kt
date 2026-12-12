package app.orchard.tv.settings

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SceneProfileTest {
    @Test fun profilesCarryOnlyOptedInHardware() {
        val looks = Scene.entries.map { it.set.wearing(LookSelection.defaults()) }
        assertEquals(6, looks.distinct().size)
        Scene.entries.forEachIndexed { i, s ->
            val p = SceneProfile(looks[i], s.finish, s.idle, 101, 99)
            assertEquals(p, SceneProfile.read(JSONObject(p.json().toString())))
            assertFalse(p.json().has("light"))
            assertFalse(p.json().has("wallpaper"))
            assertFalse(p.json().has("panel_tint"))
            val full = p.copy(wallpaper = "daily:latest", light = 43)
            assertEquals(full, SceneProfile.read(full.json()))
        }
    }
    @Test fun importedValuesCannotBreakDrawing() {
        val f = Finish.read(JSONObject().put("speed", 0).put("opacity", 330).put("weight", -2))
        assertEquals(50, f.speed)
        assertEquals(100, f.opacity)
        assertEquals(70, f.weight)
        assertNull(SceneProfile.read(JSONObject()))
    }
}
