package app.orchard.tv.settings

import android.content.Context
import android.util.AtomicFile
import app.orchard.tv.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Automatic checkpoints never include user media. Never include authentication or device permissions. */
internal object DesktopSnapshot {
    private val settings = setOf(
        "design", "mode", "tint", "opacity", "icon", "paired", "dock", "edition_shortcuts",
        "focus_style", "focus_accent", "peek_next_row", "home_columns", "home_icon_size", "home_shelf_size",
        "clock_side", "clock_date", "clock_opacity", "weather_mode", "weather_style", "status_mode", "large_clock", "clock_style", "clock_hours", "photo_minutes", "plate_border", "plate_style",
        "ring_style", "film_frame", "sharp_backdrop", "show_all_names", "show_app_names", "grid_names_only", "wallpaper_always_moves",
        "show_weather", "pill_on_focus_only", "panel_tint", "panel_style", "surface_style", "icon_style",
        "status_detailed_v2", "screensaver_clock", "screensaver_caption", "ui_sounds_kind", "screensaver_minutes",
        "horizon_clock", "saver_slide", "clock_scale", "clock_dx", "clock_dy", "wall_light", "wall_blur",
        "aerial_quality", "effects", "clock_motion_mode", "weather_motion_mode",
        "theme_link", "atmosphere", "atmosphere_power", "pill_style", "idle_wallpaper", "idle_display", "timed_skin", "show_rate", "show_accessories",
        "hidden_rows", "control_shortcuts", "source_looks", "app_names", "back_choice", "pinned_sources", "hidden_sources", "manual_scene", "finish",
    )
    private val libraries = "ABCD".map { "design_" + it + "_look_library" }
    private val design = Regex("^design_[A-D]_")
    fun field(key: String) = key.replaceFirst(design, "")
    private val mediaKey = Regex("(scope|crop):(photo:(saver-)?[a-z0-9]{1,64}|video:[0-9a-f]{32})")
    val groups = libraries + listOf("settings", "layout", "wallpaper", "look_library", "quick_actions", "icon_library")
    fun allowed(group: String, key: String) = when (if (group in libraries) "look_library" else group) {
        "settings" -> field(key) in settings || (field(key) == "wallpaper" && key != "wallpaper") || Scene.entries.any { field(key) == "scene_" + it.name }
        "layout" -> key in setOf("order", "folders", "hidden", "initialized")
        "wallpaper" -> mediaKey.matches(key) || key in setOf("selected", "screensaver", "saver_picks", "saver_favorites",
            "saver_face", "saver_ground", "saver_night", "saver_shuffle", "saver_scale", "saver_drift", "saver_light", "saver_blur")
        "look_library" -> key in setOf("schemes", "previous", "look_history", "grid", "keep_material", "keep_focus", "keep_clock", "keep_weather", "keep_icon",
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

    fun write(context: Context, output: OutputStream, media: List<File> = emptyList()) {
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
            // Android's deflater can corrupt the first entry after a mid-stream level change.
            // Keep JPEG/video bytes verbatim and compute the required CRC with bounded memory.
            val buffer = ByteArray(65536)
            for (file in media) {
                val path = file.relativeTo(context.filesDir).invariantSeparatorsPath
                require(PortableMedia.validPath(path))
                val checksum = CRC32()
                file.inputStream().use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        checksum.update(buffer, 0, n)
                    }
                    zip.putNextEntry(ZipEntry(path).apply {
                        method = ZipEntry.STORED
                        size = file.length()
                        compressedSize = size
                        crc = checksum.value
                    })
                    input.channel.position(0)
                    input.copyTo(zip, buffer.size)
                }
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
