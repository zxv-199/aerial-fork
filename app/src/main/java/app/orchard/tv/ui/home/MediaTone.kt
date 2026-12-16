package app.orchard.tv.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import app.orchard.tv.wallpaper.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A single reduced-size layer per source. Moving a slider only changes its opacity. */
@Composable
internal fun softLayer(image: ImageBitmap?, enabled: Boolean): ImageBitmap? {
    if (!enabled || image == null) return null
    return key(image) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.Default) { Images.frost(image.asAndroidBitmap()).asImageBitmap() }
        }.value
    }
}

/** Insert above the background but below captions, the clock and all interactive elements. */
@Composable
internal fun MediaTone(
    image: ImageBitmap?, light: Int, blur: Int, scale: ContentScale = ContentScale.FillBounds,
    video: Boolean = false, frost: ImageBitmap? = null, opacity: Float = 1f,
) {
    if (blur > 0) {
        val soft = frost ?: softLayer(image, enabled = true)
        // On a separate video plane leave the moving picture visible even at maximum diffusion.
        val strength = if (video) .64f else opacity
        if (soft != null) Image(soft, null, Modifier.fillMaxSize(), contentScale = scale, alpha = strength * blur / 100f)
    }
    if (light < 100) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (100 - light) / 100f)))
}
