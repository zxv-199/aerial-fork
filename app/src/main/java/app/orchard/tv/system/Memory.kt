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
     * Kills the background processes of everything but Aerial itself, which is what a TV's "clean
     * memory" does: no root needed for other apps' processes, and nothing on screen is touched.
     */
    fun release(context: Context) {
        val am = runCatching {
            context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        }.getOrNull() ?: return
        val packages = runCatching { context.packageManager.getInstalledApplications(0) }.getOrNull() ?: return
        packages.forEach { app ->
            if (app.packageName != context.packageName) {
                runCatching { am.killBackgroundProcesses(app.packageName) }
            }
        }
    }

    /** "820 MB" or "2.4 GB": the size a person reads at a glance. */
    fun text(bytes: Long): String = if (bytes >= 1L shl 30) {
        String.format(Locale.US, "%.1f GB", bytes / 1_073_741_824f)
    } else {
        "${(bytes / 1_048_576L).coerceAtLeast(0L)} MB"
    }
}
