package app.orchard.tv.wallpaper

import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Only the decoder owns these pixels until dispatch back to the caller succeeds.
 * Never recycle a published image, including when a 320x180 window aliases Home. */
internal suspend fun bakeBackdrop(
    dispatcher: CoroutineDispatcher,
    shade: Boolean,
    window: Boolean,
    decode: () -> Bitmap?,
): Triple<Bitmap?, Bitmap?, Bitmap?> {
    var home: Bitmap? = null
    var frost: Bitmap? = null
    var copy: Bitmap? = null
    try {
        val result = withContext(dispatcher) {
            ensureActive()
            val picture = decode() ?: return@withContext Triple(null, null, null)
            home = picture
            ensureActive()
            // Sample the unshaded picture for the glass. Only the window uses the shaded one.
            frost = Images.frost(picture)
            ensureActive()
            val shaded = if (shade) Images.shadeForHome(picture) else picture
            home = shaded
            if (shaded !== picture) picture.recycle()
            ensureActive()
            if (window) copy = Images.windowCopy(shaded)
            Triple(shaded, frost, copy)
        }
        home = null
        frost = null
        copy = null
        return result
    } finally {
        if (copy !== home) copy?.recycle()
        frost?.recycle()
        home?.recycle()
    }
}
