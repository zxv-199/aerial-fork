package app.orchard.tv.ui.home

import android.app.ActivityManager
import android.content.Context
import app.orchard.tv.ui.control.resizeLookPreviews
import app.orchard.tv.wallpaper.DisplayPictures
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Cache fewer decoded images under pressure without changing resolution or effects. */
internal data class RenderBudget(val faces: Int, val previews: Int, val thumbnails: Int) {
    companion object {
        private const val MIB = 1024 * 1024
        fun forDevice(heapMiB: Int, lowRam: Boolean): RenderBudget = when {
            lowRam || heapMiB <= 128 -> RenderBudget(4 * MIB, MIB, 8)
            heapMiB <= 256 -> RenderBudget(6 * MIB, 2 * MIB, 14)
            else -> RenderBudget(8 * MIB, 3 * MIB, 24)
        }

        // Keep a dead band around the OS threshold. Rebuilding an evicted row on
        // every small fluctuation costs more than retaining it for a little longer.
        internal fun pressured(available: Long, threshold: Long, low: Boolean, was: Boolean): Boolean {
            if (low) return true
            if (available <= 0L || threshold <= 0L) return was
            return available - threshold < (if (was) 256L else 96L) * MIB
        }

        private var constrained = false
        private fun applyBudget(budget: RenderBudget, tight: Boolean) {
            TileFaces.resize(budget.faces)
            app.orchard.tv.ui.components.resizeSurfaceCache(budget.faces)
            resizeLookPreviews(budget.previews)
            Wallpapers.thumbnailLimit = budget.thumbnails
            Wallpapers.coolThumbnails(budget.thumbnails)
            DisplayPictures.resize(if (tight) 1 else 2)
            constrained = tight
        }

        internal suspend fun monitor(context: Context) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val info = ActivityManager.MemoryInfo()
            delay(2500)
            while (true) {
                val tight = withContext(Dispatchers.IO) {
                    runCatching { am.getMemoryInfo(info) }.getOrNull()?.let {
                        pressured(info.availMem, info.threshold, info.lowMemory, constrained)
                    }
                }
                if (tight != null && tight != constrained) {
                    if (tight) applyBudget(forDevice(128, true), true) else configure(context)
                }
                delay(25_000)
            }
        }

        fun configure(context: Context) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val budget = runCatching { forDevice(am.memoryClass, am.isLowRamDevice) }
                .getOrElse { forDevice(128, true) }
            applyBudget(budget, false)
        }
    }
}
