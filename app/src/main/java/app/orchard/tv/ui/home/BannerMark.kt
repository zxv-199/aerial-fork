package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** One independent mark per source, shared by all paired shells and both focus sizes.
 * A negative match reuses the original photo. Neither path changes the catalogue. */
internal object BannerMarks {
    private val marks = object : LruCache<ImageBitmap, ImageBitmap>(3 * 1024 * 1024) {
        override fun sizeOf(key: ImageBitmap, value: ImageBitmap) =
            key.asAndroidBitmap().allocationByteCount + if (value === key) 0 else value.asAndroidBitmap().allocationByteCount
    }

    fun trim() = marks.evictAll()

    @Composable
    fun rememberMark(source: ImageBitmap): ImageBitmap {
        var result by remember(source) { mutableStateOf(marks.get(source)) }
        if (result == null) LaunchedEffect(source) {
            result = withContext(Dispatchers.Default) {
                marks.get(source) ?: (isolate(source.asAndroidBitmap())?.asImageBitmap() ?: source).also {
                    marks.put(source, it)
                    it.prepareToDraw()
                }
            }
        }
        return result ?: source
    }

    private fun difference(a: Int, b: Int) = maxOf(abs(Color.red(a) - Color.red(b)),
        abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))

    // Only flat or smoothly shaded backgrounds with a matching perimeter qualify.
    // Reject edge-to-edge logos, photography and artwork with no unambiguous mark.
    fun isolate(source: Bitmap): Bitmap? {
        val w = source.width
        val h = source.height
        if (w < 40 || h < 20 || w > 1024 || h > 576 || source.isRecycled) return null
        val px = IntArray(w * h)
        source.getPixels(px, 0, w, 0, 0, w, h)
        val distance = ByteArray(px.size)
        var strong = 0
        var border = 0
        var light = 0
        for (y in 0 until h) {
            val row = y*w
            val left = px[row+1]
            val right = px[row+w-2]
            if (left ushr 24 < 248 || right ushr 24 < 248 || difference(left, right) > 52) return null
            if (y > 0 && difference(left, px[row-w+1]) > 14) return null
            if (Color.green(left) > 202) light++
            val red = Color.red(left)
            val green = Color.green(left)
            val blue = Color.blue(left)
            val dr = Color.red(right) - red
            val dg = Color.green(right) - green
            val db = Color.blue(right) - blue
            for (x in 0 until w) {
                val i = row+x
                val d = difference(px[i], Color.rgb(red + dr*x/w, green + dg*x/w, blue + db*x/w))
                if (d > 34 && (x < 2 || x >= w-2 || y < 2 || y >= h-2)) border++
                if (d > 72) strong++
                distance[i] = d.toByte()
            }
        }
        if (border > (w+h)/20 || strong !in px.size/75..px.size*52/100) return null
        if (light > h*3/4) {
            // Preserve enclosed light areas of line-art logos. The outside is the only
            // white region connected to the perimeter. Keep a thin white keyline.
            val queue = IntArray(px.size)
            var first = 0
            var next = 0
            fun visit(i: Int) {
                if (px[i] != 0 && (distance[i].toInt() and 255) < 68) {
                    px[i] = 0
                    queue[next++] = i
                }
            }
            visit(0)
            while (first < next) {
                val i = queue[first++]
                if (i >= w) visit(i-w)
                if (i < px.size-w) visit(i+w)
                if (i%w > 0) visit(i-1)
                if (i%w < w-1) visit(i+1)
            }
            if (next < px.size/3) return null
            val radius = (h / 66).coerceIn(1, 5)
            for (i in px.indices) {
                if ((distance[i].toInt() and 255) < 72) continue
                for (dy in -radius..radius) for (dx in -radius..radius) {
                    val j = i+dy*w+dx
                    if (j in px.indices && px[j] == 0 && dx*dx+dy*dy <= radius*radius) px[j] = Color.WHITE
                }
            }
        } else {
            for (i in px.indices) {
                val d = distance[i].toInt() and 255
                val alpha = ((d - 12) * 4).coerceIn(0, 255)
                px[i] = (px[i] and 0xffffff) or (alpha shl 24)
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}
