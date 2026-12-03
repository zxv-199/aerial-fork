package app.orchard.tv.system

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import androidx.annotation.RequiresApi
import java.io.File

/**
 * What "cleaning junk" means on a TV nobody can root: the caches every app leaves behind. Reading
 * their sizes needs the usage-access grant (StorageStatsManager refuses otherwise); Aerial's own
 * cache is always readable, and it is the only one a plain app may empty — everything else is
 * opened in the system's own storage page, which is where a person clears it.
 */
object Junk {

    /** The size of [file] and everything under it, in bytes; 0 when it is not there. */
    fun sizeOf(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        return children.sumOf { sizeOf(it) }
    }

    /** Aerial's own caches: the film frames it copies, the files it unpacks. */
    fun ownCache(context: Context): Long =
        sizeOf(context.cacheDir) + sizeOf(context.codeCacheDir) + sizeOf(File(context.filesDir, "tmp"))

    /** Whether the owner has granted usage access, without which no other app's cache is readable. */
    fun canMeasureOthers(context: Context): Boolean = runCatching {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /**
     * Every app's cache, Aerial's included: the bytes and how many apps have some. Null when the
     * grant is missing or the platform refuses to answer (some firmwares do, quietly).
     */
    fun totalCache(context: Context): Pair<Long, Int>? {
        if (!canMeasureOthers(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return measureAll(context)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun measureAll(context: Context): Pair<Long, Int>? {
        return runCatching {
            val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
            val volume = StorageManager.UUID_DEFAULT
            var bytes = 0L
            var apps = 0
            context.packageManager.getInstalledApplications(0).forEach { app ->
                val cache = runCatching {
                    stats.queryStatsForPackage(volume, app.packageName, Process.myUserHandle()).cacheBytes
                }.getOrDefault(0L)
                if (cache > 0L) {
                    bytes += cache
                    apps++
                }
            }
            bytes to apps
        }.getOrNull()
    }

    /** Empties Aerial's own caches; returns the bytes that went away. */
    fun clearOwn(context: Context): Long {
        val dirs = listOfNotNull(context.cacheDir, context.codeCacheDir, File(context.filesDir, "tmp"))
        var freed = 0L
        dirs.forEach { dir ->
            val before = sizeOf(dir)
            dir.listFiles()?.forEach { child -> runCatching { child.deleteRecursively() } }
            freed += (before - sizeOf(dir)).coerceAtLeast(0L)
        }
        return freed
    }

    /** "820 MB" or "2.4 GB". */
    fun text(bytes: Long): String = Memory.text(bytes)
}
