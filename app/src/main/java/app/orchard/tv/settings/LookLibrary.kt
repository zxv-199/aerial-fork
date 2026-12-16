package app.orchard.tv.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.orchard.tv.wallpaper.WallpaperKind
import app.orchard.tv.wallpaper.Wallpapers
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class LookScheme(val name: String, val selection: LookSelection)

internal enum class LookKind { SET, OUTLINE, MATERIAL }

internal enum class LookSlot { Wallpaper, Day, Night }

internal data class LookAssignments(
    val wallpaperId: String, val isDay: Boolean, val bySlot: Map<LookSlot, LookSelection>,
) {
    val active: LookSlot? = listOf(LookSlot.Wallpaper, if (isDay) LookSlot.Day else LookSlot.Night)
        .firstOrNull { it in bySlot }
    val selection: LookSelection? get() = bySlot[active]
}

internal data class StudioOptions(
    val grid: Boolean = true, val keepMaterial: Boolean = false, val keepFocus: Boolean = false,
    val keepClock: Boolean = false, val keepWeather: Boolean = false, val keepIcon: Boolean = false,
) {
    fun combine(base: LookSelection, next: LookSelection) = next.copy(
        material = if (keepMaterial) base.material else next.material,
        focusStyle = if (keepFocus) base.focusStyle else next.focusStyle,
        focusAccent = if (keepFocus) base.focusAccent else next.focusAccent,
        clockStyle = if (keepClock) base.clockStyle else next.clockStyle,
        weatherStyle = if (keepWeather) base.weatherStyle else next.weatherStyle,
        iconStyle = if (keepIcon) base.iconStyle else next.iconStyle,
    )
}

/** Saved looks, favorites and the history of actually applied selections. */
internal class LookLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(Editions.key("look_library"), Context.MODE_PRIVATE)

    val revision get() = sharedRevision

    var options: StudioOptions
        get() = StudioOptions(prefs.getBoolean("grid", true), prefs.getBoolean("keep_material", false),
            prefs.getBoolean("keep_focus", false), prefs.getBoolean("keep_clock", false),
            prefs.getBoolean("keep_weather", false), prefs.getBoolean("keep_icon", false))
        set(value) = prefs.edit {
            putBoolean("grid", value.grid)
            putBoolean("keep_material", value.keepMaterial)
            putBoolean("keep_focus", value.keepFocus)
            putBoolean("keep_clock", value.keepClock)
            putBoolean("keep_weather", value.keepWeather)
            putBoolean("keep_icon", value.keepIcon)
        }

    // Assignments are snapshots, local to this TV. They never travel with exported schemes.
    private fun slotKey(slot: LookSlot, wallpaper: String) = when (slot) {
        LookSlot.Wallpaper -> "wall:$wallpaper"
        LookSlot.Day -> "at_day"
        LookSlot.Night -> "at_night"
    }

    fun assignments(wallpaper: String, hour: Int): LookAssignments {
        if (SceneProfiles.manualWallpaper == Wallpapers.selectedId) {
            return LookAssignments(wallpaper, hour in 7..18, emptyMap())
        }
        val slots = LookSlot.entries.mapNotNull { slot ->
            val text = prefs.getString(slotKey(slot, wallpaper), null) ?: return@mapNotNull null
            runCatching { LookSelection.fromJson(JSONObject(text)) }.getOrNull()?.let { slot to it }
        }
        return LookAssignments(wallpaper, hour in 7..18, slots.toMap())
    }

    fun bind(slot: LookSlot, wallpaper: String, value: LookSelection?) = synchronized(writeLock) {
        if (SceneProfiles.manualWallpaper != null) SceneProfiles.setManual(null)
        val key = slotKey(slot, wallpaper)
        prefs.edit { if (value == null) remove(key) else putString(key, value.copy(wallpaperId = null).toJson().toString()) }
        sharedRevision++
    }

    fun rename(name: String, newName: String): Boolean = synchronized(writeLock) {
        val next = newName.trim()
        val list = schemes
        if (!validName(next) || list.none { it.name == name } || list.any { it.name == next && next != name }) return false
        writeSchemes(list.map { if (it.name == name) it.copy(name = next) else it })
        true
    }

    val history: List<LookSelection>
        get() {
            val stored = prefs.getString("look_history", null) ?: return listOfNotNull(previous)
            return runCatching {
                val array = JSONArray(stored)
                (0 until minOf(MAX_RECENT, array.length())).mapNotNull { index ->
                    array.optJSONObject(index)?.let(LookSelection::fromJson)
                }
            }.getOrDefault(emptyList())
        }

    val schemes: List<LookScheme>
        get() = prefs.getString("schemes", null)
            ?.let { runCatching { JSONArray(it) }.getOrNull() }
            ?.let { array -> List(array.length()) { readScheme(array.optJSONObject(it)) }.filterNotNull() }
            .orEmpty()

    val previous: LookSelection?
        get() = prefs.getString("previous", null)?.let {
            try {
                LookSelection.fromJson(JSONObject(it))
            } catch (_: JSONException) {
                null
            }
        }

    fun save(name: String, selection: LookSelection): Boolean = synchronized(writeLock) {
        val valid = name.trim().takeIf(::validName) ?: return false
        val existing = schemes
        val replacement = LookScheme(valid, selection)
        val updated = if (existing.any { it.name == valid }) {
            existing.map { if (it.name == valid) replacement else it }
        } else {
            if (existing.size >= MAX_SCHEMES) return false
            existing + replacement
        }
        writeSchemes(updated)
        true
    }

    fun remove(name: String) = synchronized(writeLock) {
        val existing = schemes
        val updated = existing.filterNot { it.name == name }
        if (updated.size != existing.size) writeSchemes(updated)
    }

    fun export(): JSONObject = JSONObject()
        .put("version", FORMAT_VERSION)
        .put("schemes", encodeSchemes(schemes))

    /** Merge complete, validated imports. The user's existing names cannot be overwritten. */
    fun import(json: JSONObject): Boolean = synchronized(writeLock) {
        if (json.opt("version") != FORMAT_VERSION) return false
        val array = json.optJSONArray("schemes") ?: return false
        if (array.length() > MAX_SCHEMES) return false
        val imported = List(array.length()) { readScheme(array.optJSONObject(it)) ?: return false }
        if (imported.distinctBy { it.name }.size != imported.size) return false
        val existing = schemes.associateBy { it.name }
        if (imported.any { existing[it.name]?.let { saved -> saved != it } == true }) return false
        val merged = existing.values + imported.filterNot { it.name in existing }
        if (merged.size > MAX_SCHEMES) return false
        writeSchemes(merged)
        true
    }

    fun favorites(kind: LookKind): Set<Int> = idList("favorites_${kind.name}").toSet()

    fun recent(kind: LookKind): List<Int> = idList("recent_${kind.name}")

    fun toggleFavorite(kind: LookKind, id: Int) = synchronized(writeLock) {
        val values = favorites(kind)
        val updated = if (id in values) values - id else values + id
        prefs.edit { putString("favorites_${kind.name}", updated.joinToString(",")) }
    }

    /** Apply from a committed UI action, so browsing never changes the undo point or recent items. */
    fun apply(selection: LookSelection, assignments: LookAssignments? = null) = synchronized(writeLock) {
        val target = selection.wallpaperId?.takeIf { id ->
            Wallpapers.canPick(id) || Wallpapers.resolve(id)?.kind == WallpaperKind.Builtin
        }
        val current = assignments?.selection ?: LookSelection.capture()
        val before = if (target == null) current else current.copy(wallpaperId = Wallpapers.selectedId)
        val slot = assignments?.active
        when {
            target != null -> {
                // A deliberate set takes priority without overwriting the old wallpaper's bindings.
                selection.apply()
                if (target != Wallpapers.selectedId) Wallpapers.select(target)
                SceneProfiles.setManual(target)
            }
            slot != null -> bind(slot, assignments.wallpaperId, selection)
            else -> selection.apply()
        }
        prefs.edit {
            if (before != selection) {
                val recent = (listOf(before) + history).distinct().filterNot { it == selection }.take(MAX_RECENT)
                putString("previous", before.toJson().toString())
                putString("look_history", JSONArray(recent.map { it.toJson() }).toString())
            }
            putRecent(LookKind.SET, selection.outline.id)
            putRecent(LookKind.OUTLINE, selection.outline.id)
            putRecent(LookKind.MATERIAL, selection.material.id)
        }
    }

    fun restorePrevious(): Boolean = synchronized(writeLock) {
        val selection = previous ?: return false
        apply(selection)
        true
    }

    private fun android.content.SharedPreferences.Editor.putRecent(kind: LookKind, id: Int) {
        val updated = (listOf(id) + recent(kind).filterNot { it == id }).take(MAX_RECENT)
        putString("recent_${kind.name}", updated.joinToString(","))
    }

    private fun idList(key: String) = prefs.getString(key, null)
        ?.split(',')?.mapNotNull(String::toIntOrNull).orEmpty()

    private fun writeSchemes(schemes: List<LookScheme>) = prefs.edit {
        putString("schemes", encodeSchemes(schemes).toString())
    }

    private fun encodeSchemes(schemes: List<LookScheme>) = JSONArray().apply {
        for (scheme in schemes) {
            put(JSONObject().put("name", scheme.name).put("selection", scheme.selection.toJson()))
        }
    }

    private fun readScheme(json: JSONObject?): LookScheme? {
        json ?: return null
        val name = (json.opt("name") as? String)?.takeIf(::validName) ?: return null
        val selection = json.optJSONObject("selection")?.let(LookSelection::fromJson) ?: return null
        return LookScheme(name, selection)
    }

    companion object {
        const val MAX_SCHEMES = 12
        private const val MAX_RECENT = 12
        private const val FORMAT_VERSION = 1
        private val writeLock = Any()
        // The phone editor and the on-screen studio open separate handles to the same library.
        private var sharedRevision by mutableIntStateOf(0)

        private fun validName(value: String) = value.isNotBlank() && value.length <= 36 &&
            value == value.trim() && value.none { it.isISOControl() }
    }
}
