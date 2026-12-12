package app.orchard.tv.settings

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal data class LookScheme(val name: String, val selection: LookSelection)

internal enum class LookKind { OUTLINE, MATERIAL }

/** Saved looks, favorites and the history of actually applied selections. */
internal class LookLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("look_library", Context.MODE_PRIVATE)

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
    fun apply(selection: LookSelection) = synchronized(writeLock) {
        val before = LookSelection.capture()
        selection.apply()
        prefs.edit {
            if (before != selection) putString("previous", before.toJson().toString())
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

        private fun validName(value: String) = value.isNotBlank() && value.length <= 36 &&
            value == value.trim() && value.none { it.isISOControl() }
    }
}
