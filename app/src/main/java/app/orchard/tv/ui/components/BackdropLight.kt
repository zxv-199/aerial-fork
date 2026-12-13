package app.orchard.tv.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.geometry.Rect

/** Perceptual brightness in the part of the existing blurred wallpaper covered by a surface. */
internal data class BackdropLight(
    val mean: Float = .5f,
    val darkest: Float = .5f,
    val brightest: Float = .5f,
    val direction: Float = 0f,
) {
    val useDarkInk: Boolean get() = mean * .8f + darkest * .2f > .55f
}

/** Normalised screen coordinates. Read only 15 samples when the image or sampling area changes. */
internal fun Bitmap.backdropLight(area: Rect): BackdropLight {
    if (isRecycled || area.isEmpty || (Build.VERSION.SDK_INT >= 26 && config == Bitmap.Config.HARDWARE)) {
        return BackdropLight()
    }
    var lo = 1f
    var hi = 0f
    var sum = 0f
    var direction = 0f
    repeat(3) { row ->
        val y = ((area.top + area.height * (row + .5f) / 3) * height).toInt().coerceIn(0, height - 1)
        repeat(5) { column ->
            val x = ((area.left + area.width * (column + .5f) / 5) * width).toInt().coerceIn(0, width - 1)
            val pixel = getPixel(x, y)
            val value = ((pixel shr 16 and 255) * .2126f + (pixel shr 8 and 255) * .7152f +
                (pixel and 255) * .0722f) / 255f
            lo = minOf(lo, value)
            hi = maxOf(hi, value)
            sum += value
            direction += value * (column - 2)
        }
    }
    return BackdropLight(sum / 15f, lo, hi, (direction / 9f).coerceIn(-1f, 1f))
}
