package app.orchard.tv.settings

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import org.json.JSONObject

internal data class Finish(
    val opacity: Int = 100, val frost: Int = 100, val reflection: Int = 100,
    val hue: Int = 210, val blend: Int = 0, val weight: Int = 100,
    val speed: Int = 100, val glow: Int = 100,
) {
    fun json(): JSONObject = JSONObject().put("opacity", opacity).put("frost", frost)
        .put("reflection", reflection).put("hue", hue).put("blend", blend)
        .put("weight", weight).put("speed", speed).put("glow", glow)

    companion object {
        fun read(j: JSONObject) = Finish(
            j.optInt("opacity", 100).coerceIn(20, 100), j.optInt("frost", 100).coerceIn(0, 150),
            j.optInt("reflection", 100).coerceIn(0, 150), j.optInt("hue", 210).coerceIn(0, 359),
            j.optInt("blend", 0).coerceIn(0, 80), j.optInt("weight", 100).coerceIn(70, 125),
            j.optInt("speed", 100).coerceIn(50, 180), j.optInt("glow", 100).coerceIn(55, 100),
        )
    }
}

internal enum class Scene(val set: LookSet, val status: Int, val idle: Int, val finish: Finish) {
    Daily(LookSet.Frost, SofaSettings.AUTO, 0, Finish()),
    Cinema(LookSet.Sapphire, SofaSettings.DARK, 15, Finish(speed = 70, glow = 80)),
    Night(LookSet.Moon, SofaSettings.MINIMAL, 30, Finish(speed = 55, glow = 65, reflection = 45)),
    Game(LookSet.Aurora, SofaSettings.DARK, 0, Finish(weight = 115, speed = 140)),
    Immersive(LookSet.Bamboo, SofaSettings.MINIMAL, 15, Finish(opacity = 70, speed = 75)),
    Showcase(LookSet.Crown, SofaSettings.ICE, 60, Finish(reflection = 135, weight = 110)),
}

internal data class SceneProfile(
    val look: LookSelection, val finish: Finish, val idle: Int, val icon: Int, val shelf: Int,
    val wallpaper: String? = null, val light: Int? = null,
) {
    fun json(): JSONObject = JSONObject().put("look", look.toJson()).put("finish", finish.json())
        .put("idle", idle).put("icon", icon).put("shelf", shelf)
        .put("wallpaper", wallpaper).put("light", light)

    companion object {
        fun read(j: JSONObject): SceneProfile? {
            val look = j.optJSONObject("look")?.let(LookSelection::fromJson) ?: return null
            val finish = j.optJSONObject("finish")?.let(Finish::read) ?: return null
            return SceneProfile(look, finish, j.optInt("idle").takeIf { it in SofaSettings.idleSeconds } ?: 0,
                j.optInt("icon", 100).coerceIn(AerialSettings.APP_ICON_SIZE_MIN, AerialSettings.APP_ICON_SIZE_MAX),
                j.optInt("shelf", 100).coerceIn(AerialSettings.SHELF_SIZE_MIN, AerialSettings.SHELF_SIZE_MAX),
                (j.opt("wallpaper") as? String)?.takeIf { it.isNotBlank() && it.length <= 256 },
                (j.opt("light") as? Int)?.takeIf { it in 0..100 })
        }
    }
}

/** Scene changes never write the panel tone or replace a wallpaper/day binding. */
internal object SceneProfiles {
    private lateinit var prefs: SharedPreferences
    var finish by mutableStateOf(Finish())
        private set
    var manualWallpaper by mutableStateOf<String?>(null)
        private set

    fun init(source: SharedPreferences) {
        prefs = source
        finish = runCatching { Finish.read(JSONObject(prefs.getString(Editions.readKey("finish"), null) ?: "{}")) }.getOrDefault(Finish())
        manualWallpaper = prefs.getString(Editions.key("manual_scene"), null)
    }

    fun setManual(id: String?) {
        manualWallpaper = id
        prefs.edit { putString(Editions.key("manual_scene"), id) }
    }

    fun adjust(next: Finish) {
        if (finish == next) return
        finish = next
        prefs.edit { putString(Editions.key("finish"), next.json().toString()) }
    }

    fun save(scene: Scene, profile: SceneProfile) {
        prefs.edit { putString(Editions.key("scene_" + scene.name), profile.json().toString()) }
    }

    fun profile(scene: Scene, base: LookSelection): SceneProfile {
        val saved = prefs.getString(Editions.key("scene_" + scene.name), null)
        return saved?.let { runCatching { SceneProfile.read(JSONObject(it)) }.getOrNull() }
            ?: SceneProfile(scene.set.wearing(base).copy(statusStyle = scene.status), scene.finish, scene.idle, 100, 100)
    }
}
