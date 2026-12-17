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
    private val weak = LinkedHashMap<Key, WeakReference<ImageBitmap>>(4, .75f, true)
    private val upright = LinkedHashMap<Pair<String, Int>, Boolean>(16, .75f, true)
    private var generation = 0L
    private var maxRetained = 2

    @Synchronized internal fun resize(limit: Int) {
        maxRetained = limit.coerceIn(1, 2)
        trimRecent()
    }

    private fun trimRecent() {
        while (recent.size > maxRetained) {
            val oldest = recent.keys.first()
            recent.remove(oldest)?.let { rememberWeak(oldest, it) }
        }
    }

    @Synchronized fun clear() {
        generation++
        recent.clear()
        weak.clear()
        upright.clear()
    }

    private fun rememberWeak(key: Key, image: ImageBitmap) {
        weak[key] = WeakReference(image)
        if (weak.size > 4) weak.remove(weak.keys.first())
    }

    // Keep a path back to images still held by the renderer, but never pin the gallery on exit.
    @Synchronized fun cool() {
        generation++
        for ((key, image) in recent) rememberWeak(key, image)
        recent.clear()
    }

    @Synchronized internal fun retainedBytes() = recent.values.sumOf { it.width.toLong() * it.height * 4 }

    @Synchronized fun isPortrait(id: String, revision: Int): Boolean? = upright[id to revision]

    @Synchronized fun orientation(id: String, revision: Int, portrait: Boolean) {
        upright[id to revision] = portrait
        if (upright.size > 32) upright.remove(upright.keys.first())
    }

    @Synchronized fun find(key: Key): ImageBitmap? = recent[key] ?: weak[key]?.get()

    @Synchronized private fun publish(key: Key, bitmap: Bitmap, epoch: Long): ImageBitmap {
        val image = bitmap.asImageBitmap()
        if (epoch == generation) {
            // At most two 1440x810 previews. Never pin full-resolution slides after a fade.
            if (bitmap.allocationByteCount <= 1440 * 810 * 4) {
                recent[key] = image
                trimRecent()
            } else {
                rememberWeak(key, image)
            }
        }
        return image
    }

    /** Serialize large allocations. A cancelled waiter never starts a native decode. */
    suspend fun load(key: Key, decode: () -> Bitmap?): ImageBitmap? {
        // A hot preview need not wait behind a different full-resolution decode.
        currentCoroutineContext().ensureActive()
        val epoch = synchronized(this) {
            find(key)?.let { return it }
            generation
        }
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
