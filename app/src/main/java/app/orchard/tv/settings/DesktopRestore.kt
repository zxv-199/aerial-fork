package app.orchard.tv.settings

import android.content.Context
import android.graphics.BitmapFactory
import app.orchard.tv.apps.CustomIcons
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipFile

/** Parse the entire bounded archive in a private staging directory before touching live files. */
internal object DesktopRestore {
    const val MAX_BYTES = 128L * 1024 * 1024
    private val integers = setOf("mode", "tint", "opacity", "icon", "hidden_rows", "home_icon_size", "home_shelf_size", "home_columns", "focus_accent",
        "clock_scale", "clock_dx", "clock_dy", "wall_light", "wall_blur", "saver_scale", "saver_light", "saver_blur",
        "clock_side", "clock_opacity", "clock_style", "weather_style", "photo_minutes", "plate_border", "plate_style", "ring_style",
        "film_frame", "panel_tint", "panel_style", "surface_style", "icon_style", "screensaver_minutes",
        "back_choice", "pill_style", "idle_wallpaper", "idle_display", "saver_slide", "saver_face")
    private val flags = setOf("paired", "clock_date", "peek_next_row", "large_clock", "sharp_backdrop", "show_all_names",
        "show_app_names", "grid_names_only", "wallpaper_always_moves", "show_weather", "pill_on_focus_only", "status_detailed_v2",
        "screensaver_clock", "screensaver_caption", "timed_skin", "show_rate", "show_accessories",
        "grid", "keep_material", "keep_focus", "keep_clock", "keep_weather", "keep_icon", "initialized", "horizon_clock", "saver_shuffle", "saver_drift")
    private val sets = setOf("pinned_sources", "hidden_sources", "hidden", "use_own", "use_library", "saver_picks", "saver_favorites")
    private val input = Regex("input-[0-9a-f]{40}")

    private fun strings(list: JSONArray): Set<String> {
        require(list.length() <= 4096)
        return (0 until list.length()).map { (list.get(it) as String).also { key ->
            require(key.isNotBlank() && key.length <= 512)
        } }.toSet()
    }

    private fun validateString(key: String, text: String) {
        when {
            key.startsWith("scope:") -> require(text in setOf("both", "wall", "saver", "library"))
            key.startsWith("crop:") -> require(app.orchard.tv.wallpaper.Crop.parse(text) != null)
            key == "app_names" -> JSONObject(text).let { names ->
                names.keys().forEach { require(names.get(it) is String) }
            }
            key == "source_looks" -> JSONObject(text).let { names ->
                names.keys().forEach { names.getJSONObject(it) }
            }
            key == "folders" -> JSONArray(text).let { folders ->
                val ids = mutableSetOf<String>()
                for (i in 0 until folders.length()) {
                    val f = folders.getJSONObject(i)
                    require(ids.add(f.getString("id")) && f.getString("name").length <= 256)
                    require(strings(f.getJSONArray("apps")).none { it.startsWith("folder:") })
                }
            }
            key == "order" -> {
                val items = text.split(',').filter(String::isNotEmpty)
                require(items.size <= 4096 && items.size == items.distinct().size)
            }
            key.startsWith("scene_") -> require(SceneProfile.read(JSONObject(text)) != null)
            key == "finish" -> Finish.read(JSONObject(text))
            key == "schemes" || key == "look_history" -> JSONArray(text)
            key == "previous" || key.startsWith("wall:") || key == "at_day" || key == "at_night" -> JSONObject(text)
            else -> require(text.length <= 32768)
        }
    }

    internal fun validate(root: JSONObject) {
        require(root.get("format") == 1)
        for (group in DesktopSnapshot.groups) {
            if ((group == "icon_library" || group.startsWith("design_")) && !root.has(group)) continue
            val values = root.getJSONObject(group)
            require(values.length() <= 4096)
            values.keys().forEach { key ->
                require(key.length <= 512 && DesktopSnapshot.allowed(group, key))
                val value = values.get(key)
                when (val field = DesktopSnapshot.field(key)) {
                    in integers -> require(value is Int)
                    in flags -> require(value is Boolean)
                    in sets -> strings(value as JSONArray)
                    else -> validateString(field, value as String)
                }
            }
        }
    }

    private fun unpack(archive: File, icons: File, media: PortableMedia): JSONObject {
        require(archive.length() in 1..PortableMedia.LIMIT)
        var config: JSONObject? = null
        var remaining = MAX_BYTES
        ZipFile(archive).use { zip ->
            require(zip.size() in 1..4609)
            zip.entries().asSequence().forEach { entry ->
                val name = entry.name
                if (PortableMedia.validPath(name)) {
                    media.stage(zip, entry)
                    return@forEach
                }
                require(entry.size in 1..minOf(remaining, 5L * 1024 * 1024))
                remaining -= entry.size
                val data = ByteArray(entry.size.toInt())
                zip.getInputStream(entry).use { stream ->
                    java.io.DataInputStream(stream).readFully(data)
                    require(stream.read() == -1)
                }
                require(CRC32().apply { update(data) }.value == entry.crc)
                if (name == "desktop.json") {
                    require(config == null)
                    config = JSONObject(String(data, Charsets.UTF_8)).also(::validate)
                } else {
                    require(name.startsWith("icons/") && name.endsWith(".png") && name.length <= 261)
                    val key = name.removePrefix("icons/").removeSuffix(".png")
                    require(input.matches(key) || CustomIcons.isValidKey(key))
                    val dest = File(icons, "$key.png")
                    require(!dest.exists())
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                    require(bounds.outMimeType == "image/png" && bounds.outWidth in 1..2048 && bounds.outHeight in 1..2048)
                    requireNotNull(BitmapFactory.decodeByteArray(data, 0, data.size)).recycle()
                    dest.writeBytes(data)
                }
            }
        }
        return requireNotNull(config)
    }

    private fun write(context: Context, root: JSONObject) {
        for (group in DesktopSnapshot.groups) {
            val values = root.optJSONObject(group) ?: continue
            val prefs = context.getSharedPreferences(group, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            prefs.all.keys.filter { DesktopSnapshot.allowed(group, it) }.forEach(editor::remove)
            values.keys().forEach { key ->
                when (val value = values.get(key)) {
                    is String -> editor.putString(key, value)
                    is Int -> editor.putInt(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is JSONArray -> editor.putStringSet(key, strings(value))
                    else -> error("Unsupported setting")
                }
            }
            check(editor.commit())
        }
    }

    fun rollback(context: Context) = File(context.noBackupFilesDir, "fasttv-before-restore.zip")

    @Synchronized
    fun apply(context: Context, archive: File, allowed: () -> Boolean): Boolean = runCatching {
        val stage = File(context.filesDir, "desktop-" + java.util.UUID.randomUUID())
        check(stage.mkdir())
        val next = File(stage, "next")
        val media = PortableMedia(context, File(stage, "media"))
        val old = File(stage, "old")
        val icons = File(context.filesDir, "icons")
        try {
            check(next.mkdir())
            val values = unpack(archive, next, media)
            media.validate()
            check(allowed())
            val previous = DesktopSnapshot.metadata(context)
            DesktopSnapshot.checkpointTo(context, rollback(context))
            check(allowed())
            if (icons.exists()) check(icons.renameTo(old))
            try {
                media.install()
                check(next.renameTo(icons))
                write(context, values)
            } catch (failure: Exception) {
                media.rollback()
                if (icons.exists()) check(icons.renameTo(next))
                if (old.exists()) check(old.renameTo(icons))
                write(context, previous)
                throw failure
            }
            old.deleteRecursively()
        } finally {
            media.clear()
            next.deleteRecursively()
            stage.delete()
        }
        true
    }.getOrDefault(false)
}
