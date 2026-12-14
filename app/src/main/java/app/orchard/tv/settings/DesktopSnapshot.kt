package app.orchard.tv.settings

import android.content.Context
import android.util.AtomicFile
import app.orchard.tv.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Only desktop choices travel. Never include PINs, service settings, access tokens or media. */
internal object DesktopSnapshot {
    private val settings = setOf(
        "focus_style", "focus_accent", "peek_next_row", "home_columns", "home_icon_size", "home_shelf_size",
        "clock_side", "clock_date", "clock_opacity", "weather_mode", "status_mode", "large_clock", "clock_style", "clock_hours", "photo_minutes", "plate_border", "plate_style",
        "ring_style", "film_frame", "sharp_backdrop", "show_all_names", "show_app_names", "wallpaper_always_moves",
        "show_weather", "pill_on_focus_only", "panel_tint", "panel_style", "surface_style", "icon_style",
        "status_detailed_v2", "screensaver_clock", "screensaver_caption", "ui_sounds_kind", "screensaver_minutes",
        "horizon_clock", "saver_slide",
        "aerial_quality", "effects", "pill_style", "idle_wallpaper", "timed_skin", "show_rate", "show_accessories",
        "hidden_rows", "control_shortcuts", "source_looks", "app_names", "back_choice", "pinned_sources", "hidden_sources", "manual_scene", "finish",
    )
    val groups = listOf("settings", "layout", "wallpaper", "look_library", "quick_actions", "icon_library")
    fun allowed(group: String, key: String) = when (group) {
        "settings" -> key in settings || Scene.entries.any { key == "scene_" + it.name }
        "layout" -> key in setOf("order", "folders", "hidden", "initialized")
        "wallpaper" -> key in setOf("selected", "screensaver", "saver_picks", "saver_favorites",
            "saver_face", "saver_ground", "saver_night", "saver_shuffle")
        "look_library" -> key in setOf("schemes", "previous", "look_history", "grid", "keep_material", "keep_focus",
            "at_day", "at_night") || key.startsWith("wall:") || key.startsWith("favorites_") || key.startsWith("recent_")
        "icon_library" -> key == "use_own" || key == "use_library" || key.startsWith("choice:") || key.startsWith("borrow:")
        "quick_actions" -> key == "long_menu" || key == "double_menu"
        else -> false
    }

    fun metadata(context: Context) = JSONObject().apply {
        put("format", 1)
        put("version", BuildConfig.VERSION_NAME)
        for (group in groups) {
            val values = JSONObject()
            context.getSharedPreferences(group, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                if (allowed(group, key)) values.put(key, if (value is Set<*>) JSONArray(value.toList()) else value)
            }
            put(group, values)
        }
    }

    fun write(context: Context, output: OutputStream) {
        val archive = ZipOutputStream(object : java.io.FilterOutputStream(output) {
            override fun close() = flush()
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        })
        archive.use { zip ->
            zip.putNextEntry(ZipEntry("desktop.json"))
            zip.write(metadata(context).toString().toByteArray())
            zip.closeEntry()
            for (icon in File(context.filesDir, "icons").listFiles().orEmpty()) {
                if (!icon.isFile || icon.extension != "png") continue
                zip.putNextEntry(ZipEntry("icons/" + icon.name))
                icon.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun checkpoint(context: Context) = File(context.noBackupFilesDir, "fasttv-before-update.zip")

    @Synchronized
    fun beforeUpdate(context: Context) = checkpointTo(context, checkpoint(context))

    @Synchronized
    fun checkpointTo(context: Context, destination: File) {
        val file = AtomicFile(destination)
        val output = file.startWrite()
        try {
            write(context, output)
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
    }
}
