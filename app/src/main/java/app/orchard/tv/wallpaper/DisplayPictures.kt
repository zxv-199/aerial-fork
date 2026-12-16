package app.orchard.tv.wallpaper

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Only unshaded, read-only display images. Wallpaper baking owns and mutates its own pixels. */
internal object DisplayPictures {
    internal data class Key(
        val id: String, val width: Int, val height: Int, val revision: Int, val crop: Crop,
        val whole: Boolean,
    )
    private val gate = Mutex()
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val cards = Dispatchers.IO.limitedParallelism(2)
    private val recent = LinkedHashMap<Key, ImageBitmap>(4, .75f, true)
    private val large = LinkedHashMap<Key, WeakReference<ImageBitmap>>()
    private var generation = 0L

    @Synchronized fun clear() {
        generation++
        recent.clear()
        large.clear()
    }

    @Synchronized private fun find(key: Key): ImageBitmap? = recent[key] ?: large[key]?.get()

    @Synchronized private fun publish(key: Key, bitmap: Bitmap, epoch: Long): ImageBitmap {
        val image = bitmap.asImageBitmap()
        if (epoch == generation) {
            // At most two 1440x810 previews. Never pin full-resolution slides after a fade.
            if (bitmap.allocationByteCount <= 1440 * 810 * 4) {
                recent[key] = image
                if (recent.size > 2) recent.remove(recent.keys.first())
            } else {
                large[key] = WeakReference(image)
                if (large.size > 2) large.remove(large.keys.first())
            }
        }
        return image
    }

    /** Serialize large allocations. A cancelled waiter never starts a native decode. */
    suspend fun load(key: Key, decode: () -> Bitmap?): ImageBitmap? {
        val epoch = synchronized(this) { generation }
        return withContext(Dispatchers.IO) {
            gate.withLock {
                ensureActive()
                find(key)?.let { return@withLock it }
                val bitmap = decode() ?: return@withLock null
                try {
                    ensureActive()
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    bitmap.recycle()
                    throw cancelled
                }
                publish(key, bitmap, epoch)
            }
        }
    }

    suspend fun card(id: String): ImageBitmap? {
        Wallpapers.cachedThumbnail(id)?.let { return it.asImageBitmap() }
        return withContext(cards) {
            currentCoroutineContext().ensureActive()
            Wallpapers.thumbnail(id)?.asImageBitmap()
        }
    }
}
