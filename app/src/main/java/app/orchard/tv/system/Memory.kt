package app.orchard.tv.system

import android.app.ActivityManager
import android.content.Context
import java.util.Locale

/**
 * The set's memory, for the two places that offer to free some: the Personalization page and the
 * row in Control Center (the owner, 2026-12-02). Reading it is a binder call to the system's own
 * ActivityManager, so nothing here holds a listener or a wake lock.
 */
object Memory {

    /** Total and available memory, in bytes; null when the service is not there to ask. */
    fun read(context: Context): Pair<Long, Long>? = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        info.totalMem to info.availMem
    }.getOrNull()

    /** The share of it in use, 0 to 1; 0 when nothing could be read. */
    fun used(context: Context): Float = read(context)?.let { (total, avail) ->
        if (total > 0) ((total - avail).toFloat() / total).coerceIn(0f, 1f) else 0f
    } ?: 0f

    /**
     * The owner's "strong clean": every installed package is included, system apps as well, and
     * only this launcher and the Android core process are protected. killBackgroundProcesses works with the app's normal
     * permission; the force-stop attempt is stronger on firmware that grants it and is ignored
     * elsewhere. No package is uninstalled and no data is erased.
     */
    fun release(context: Context) {
        val am = runCatching {
            context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        }.getOrNull() ?: return
        val packages = runCatching { context.packageManager.getInstalledApplications(0) }
            .getOrNull()
            ?.filter { it.packageName != context.packageName && it.packageName != "android" }
            ?: return

        packages.forEach { app ->
            runCatching { am.killBackgroundProcesses(app.packageName) }
        }
        // A normal third-party app usually cannot force-stop another UID. On an engineering or
        // privileged build the same command really stops the process and its services. Never wait
        // indefinitely on a firmware prompt; the regular background kill above has already run.
        if (packages.isNotEmpty()) runCatching {
            val commands = packages.joinToString(";") { "am force-stop ${it.packageName}" }
            val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", commands))
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                if (!p.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)) p.destroy()
            }
        }
    }

    /** "820 MB" or "2.4 GB": the size a person reads at a glance. */
    fun text(bytes: Long): String = if (bytes >= 1L shl 30) {
        String.format(Locale.US, "%.1f GB", bytes / 1_073_741_824f)
    } else {
        "${(bytes / 1_048_576L).coerceAtLeast(0L)} MB"
    }

    /** "3.4 G": the same, shorter, for the Control Center's meter. */
    fun gb(bytes: Long): String = String.format(Locale.US, "%.1f G", bytes / 1_073_741_824f)
}
