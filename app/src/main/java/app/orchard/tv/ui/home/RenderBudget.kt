package app.orchard.tv.ui.home

import android.app.ActivityManager
import android.content.Context
import app.orchard.tv.ui.control.resizeLookPreviews
import app.orchard.tv.wallpaper.Wallpapers

/** Cache fewer decoded images under pressure without changing resolution or effects. */
internal data class RenderBudget(val faces: Int, val previews: Int, val thumbnails: Int) {
    companion object {
        private const val MIB = 1024 * 1024
        fun forDevice(heapMiB: Int, lowRam: Boolean): RenderBudget = when {
            lowRam || heapMiB <= 128 -> RenderBudget(4 * MIB, MIB, 8)
            heapMiB <= 256 -> RenderBudget(6 * MIB, 2 * MIB, 14)
            else -> RenderBudget(8 * MIB, 3 * MIB, 24)
        }

        fun configure(context: Context) {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val budget = runCatching { forDevice(am.memoryClass, am.isLowRamDevice) }
                .getOrElse { forDevice(128, true) }
            TileFaces.resize(budget.faces)
            app.orchard.tv.ui.components.resizeSurfaceCache(budget.faces)
            resizeLookPreviews(budget.previews)
            Wallpapers.thumbnailLimit = budget.thumbnails
        }
    }
}
