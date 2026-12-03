package app.orchard.tv.wallpaper

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File

/**
 * The pictures and films kept on the TV itself, or on a stick plugged into it, chosen on the TV
 * (the phone page remains the other way in). Reading other apps' folders needs "all files access"
 * on Android 11 and later; Aerial can open the system's own screen for that grant, not grant it.
 */
object LocalMedia {
    private val IMAGE = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif")
    private val VIDEO = setOf("mp4", "mov", "m4v", "mkv", "webm")

    /** A film to be kept is copied whole into the app: this is what the TV's storage can take. */
    const val MAX_VIDEO_BYTES = 500L * 1024 * 1024

    /** Above this a film may stutter behind Home; it is still taken, with a word of warning. */
    const val BUSY_VIDEO_BPS = 50_000_000L

    fun isImage(file: File): Boolean = file.extension.lowercase() in IMAGE

    fun isVideo(file: File): Boolean = file.extension.lowercase() in VIDEO

    /** What the picker lists: folders, pictures and films; nothing else to scroll past. */
    fun shows(file: File): Boolean = file.isDirectory || isImage(file) || isVideo(file)

    fun granted(context: Context): Boolean = when {
        Build.VERSION.SDK_INT >= 30 -> Environment.isExternalStorageManager()
        Build.VERSION.SDK_INT >= 23 ->
            context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        else -> true
    }

    /** The system's screen for that grant, opened on this app when it has one of its own. */
    fun grantIntent(context: Context): Intent {
        val own = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:" + context.packageName),
        )
        val general = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        return if (own.resolveActivity(context.packageManager) != null) own else general
    }

    /**
     * Where the picker starts: the TV's shared storage first, then every card or stick the system
     * mounted. A stick is listed under /storage too, but only once the firmware has mounted it, so
     * both are asked for and duplicates dropped.
     */
    fun roots(context: Context): List<File> {
        val found = LinkedHashMap<String, File>()
        fun add(file: File?) {
            if (file != null && file.isDirectory && file.canRead()) found[file.absolutePath] = file
        }
        add(Environment.getExternalStorageDirectory())
        runCatching {
            context.getExternalFilesDirs(null).forEach { dir ->
                val path = dir?.absolutePath ?: return@forEach
                add(File(path.substringBefore("/Android/")))
            }
        }
        runCatching {
            File("/storage").listFiles()?.forEach { add(it) }
        }
        runCatching {
            listOf("/mnt/usb", "/mnt/media_rw").forEach { p -> File(p).listFiles()?.forEach { add(it) } }
        }
        return found.values.toList()
    }

    /** A name for a place: the card's own, or "内部存储" for the TV's shared storage. */
    fun title(file: File, internal: String): String =
        if (file.absolutePath == Environment.getExternalStorageDirectory().absolutePath) internal
        else file.name.ifBlank { file.absolutePath }

    fun readableSize(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> String.format("%.1f GB", bytes / 1024.0 / 1024 / 1024)
        bytes >= 1024L * 1024 -> String.format("%.0f MB", bytes / 1024.0 / 1024)
        else -> String.format("%.0f KB", bytes / 1024.0)
    }
}
