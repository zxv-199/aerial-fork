package app.orchard.tv.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

/** Perceptual brightness in the part of the existing blurred wallpaper covered by a surface. */
internal data class BackdropLight(
    val mean: Float = .5f,
    val darkest: Float = .5f,
    val brightest: Float = .5f,
    val direction: Float = 0f,
    val reflection: Color = Color.Unspecified,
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
    var red = 0
    var green = 0
    var blue = 0
    repeat(3) { row ->
        val y = ((area.top + area.height * (row + .5f) / 3) * height).toInt().coerceIn(0, height - 1)
        repeat(5) { column ->
            val x = ((area.left + area.width * (column + .5f) / 5) * width).toInt().coerceIn(0, width - 1)
            val pixel = getPixel(x, y)
            val r = pixel shr 16 and 255
            val g = pixel shr 8 and 255
            val b = pixel and 255
            red += r
            green += g
            blue += b
            val value = (r * .2126f + g * .7152f + b * .0722f) / 255f
            lo = minOf(lo, value)
            hi = maxOf(hi, value)
            sum += value
            direction += value * (column - 2)
        }
    }
    // Keep the hue, but avoid amplifying near-black noise into a saturated rim.
    val gain = .72f / maxOf(15 * 52, red, green, blue)
    val reflection = Color(.28f + gain * red, .28f + gain * green, .28f + gain * blue)
    return BackdropLight(sum / 15f, lo, hi, (direction / 9f).coerceIn(-1f, 1f), reflection)
}
