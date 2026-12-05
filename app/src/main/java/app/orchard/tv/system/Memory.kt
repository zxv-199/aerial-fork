package app.orchard.tv.system

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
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
     * Kills the background of the apps the owner installed, and only those. System apps, apps
     * updated into the system image, launchers, keyboards, media and VPN services are left alone:
     * killing them breaks the TV (a Hisense loses its tuner and its inputs; some sets restart).
     * Aerial itself is excluded as well. No root needed; nothing on screen is touched.
     */
    fun release(context: Context) {
        val am = runCatching {
            context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        }.getOrNull() ?: return
        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledApplications(0) }.getOrNull() ?: return
        var killed = 0
        packages.forEach { app ->
            if (!isUserApp(app, context)) return@forEach
            runCatching { am.killBackgroundProcesses(app.packageName) }
            killed++
        }
        // On a rooted or engineering build "am force-stop" really stops them (killBackgroundProcesses
        // only drops their cached state); try it as a bonus, silently ignored elsewhere. Still the
        // same user-app list, so the firmware is never stopped.
        if (killed > 0) {
            packages.forEach { app ->
                if (!isUserApp(app, context)) return@forEach
                runCatching {
                    val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", "am force-stop ${app.packageName}"))
                    // Android 11 answers at once; on an older or slower set do not block the
                    // caller, just let the shell finish on its own.
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        if (!p.waitFor(300, java.util.concurrent.TimeUnit.MILLISECONDS)) p.destroy()
                    }
                }
            }
        }
    }

    /**
     * True for an app the owner put on the TV (sideloaded or from a store). Anything that shipped
     * in the system image, including an app later updated there, is false: FLAG_SYSTEM covers the
     * image, FLAG_UPDATED_SYSTEM_APP an update installed over it.
     */
    private fun isUserApp(app: ApplicationInfo, context: Context): Boolean {
        if (app.packageName == context.packageName) return false
        val system = app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        return !system && app.enabled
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
