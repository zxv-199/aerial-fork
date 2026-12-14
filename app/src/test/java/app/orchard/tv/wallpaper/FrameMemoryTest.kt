package app.orchard.tv.wallpaper

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FrameMemoryTest {
    @Test fun keyFrameStripesMatchFullBufferIncludingTheLastPartialRowGroup() {
        for ((w, h) in listOf(1 to 1, 31 to 64, 103 to 65, 128 to 241, 1920 to 1080)) {
            val src = IntArray(w * h) { 0xff000000.toInt() or (it * 7919) }
            val reference = Bitmap.createBitmap(src, w, h, Bitmap.Config.ARGB_8888)
            val result = FilmKeyFrame.renderRows(w, h) { row, buffer, start ->
                assertTrue(buffer.size <= w * 64)
                src.copyInto(buffer, start, row * w, (row + 1) * w)
            }
            assertTrue("$w x $h", reference.sameAs(result))
            result.recycle()
            reference.recycle()
        }
    }

    @Test fun exactSizedFrameIsReusedOnlyWhenWritable() {
        val source = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
        assertSame(source, Images.drawableFrame(source, 320, 180, crop = true))
        assertFalse(source.isRecycled)
        val copy = source.copy(Bitmap.Config.ARGB_8888, false)
        val result = checkNotNull(Images.drawableFrame(copy, 320, 180, crop = false))
        assertTrue(copy.isRecycled && result.isMutable && source.sameAs(result))
    }

    @Test fun supersededBuffersAreReleasedWithoutChangingCropOrScale() {
        for (crop in listOf(false, true)) {
            val source = Bitmap.createBitmap(384, 240, Bitmap.Config.ARGB_8888)
            for (x in 0 until source.width) source.setPixel(x, 12, Color.CYAN)
            val expected = if (crop) Images.cover(source, 192, 108) else Bitmap.createScaledBitmap(source, 192, 108, true)
            val result = checkNotNull(Images.drawableFrame(source, 192, 108, crop))
            assertTrue(source.isRecycled && result.isMutable && expected.sameAs(result))
        }
    }
}
