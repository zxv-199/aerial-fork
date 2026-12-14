package app.orchard.tv.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SurfaceMaskTest {
    private val w = 613
    private val h = 229
    private val radius = 34.5f
    private fun surface() = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

    // Skia rounds path coverage and shader modulation differently in A8 and premultiplied ARGB.
    // Compare stored channels directly so unpremultiplying a faint edge cannot amplify rounding.
    private fun compare(expected: Bitmap, actual: Bitmap) {
        fun bytes(bitmap: Bitmap) = ByteBuffer.allocate(bitmap.byteCount).apply { bitmap.copyPixelsToBuffer(this) }.array()
        val reference = bytes(expected)
        val rendered = bytes(actual)
        for (i in reference.indices) {
            val delta = kotlin.math.abs((reference[i].toInt() and 255) - (rendered[i].toInt() and 255))
            check(delta <= 1) { "Channel $i differs by $delta" }
        }
    }

    private fun verifyStorage(mask: Bitmap) {
        assertFalse(mask.isMutable)
        assertEquals(Bitmap.Config.ALPHA_8, mask.config)
        assertTrue(mask.allocationByteCount <= (w + 3) * h)
    }

    @Test fun glassMaskPreservesCoverageIncludingSquareBottomCorners() {
        for (bottom in listOf(0f, radius)) {
            val mask = smoothMask(w, h, radius, bottom)
            verifyStorage(mask)
            val expected = surface()
            val actual = surface()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val outline = smoothRectPath(Rect(0f, 0f, w.toFloat(), h.toFloat()), radius, bottom)
            Canvas(expected).drawPath(outline.asAndroidPath(), paint)
            Canvas(actual).drawBitmap(mask, 0f, 0f, paint)
            compare(expected, actual)
        }
    }

    @Test fun gradientFollowsTheRingAndKeepsItsTransparentCentre() {
        val ring = smoothRing(w, h, radius, 2.5f)
        verifyStorage(ring)
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), 0f, Color.CYAN, Color.MAGENTA, Shader.TileMode.CLAMP)
        }
        val result = surface()
        Canvas(result).drawBitmap(ring, 0f, 0f, paint)
        val expected = surface()
        val canvas = Canvas(expected)
        canvas.drawPaint(paint)
        val coverage = surface()
        Canvas(coverage).drawBitmap(ring, 0f, 0f, Paint().apply { color = Color.WHITE })
        canvas.drawBitmap(coverage, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        assertEquals(Color.TRANSPARENT, result.getPixel(w / 2, h / 2))
        assertTrue(Color.blue(result.getPixel(w / 2, 1)) > 240)
        compare(expected, result)
    }
}
