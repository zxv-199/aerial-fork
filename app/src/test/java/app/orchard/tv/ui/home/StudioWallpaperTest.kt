package app.orchard.tv.ui.home

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class StudioWallpaperTest {
    private fun image() = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)

    @Test fun cancelledDecodeDropsOwnedImageWithoutPublishing() = runBlocking {
        val source = image()
        val task = Job()
        val result = runCatching {
            withContext(task) {
                renderStudioWallpaper("a", true, { task.cancel(); source }) { fail("stale preview") }
            }
        }
        assertTrue(result.exceptionOrNull() is CancellationException)
        assertTrue(source.isRecycled)
    }

    @Test fun publishedPixelsStayLiveAndOnlyAnUnusedImmutableSourceIsReleased() = runBlocking {
        for (shade in listOf(false, true)) for (mutable in listOf(false, true)) {
            val source = if (mutable) image() else image().copy(Bitmap.Config.ARGB_8888, false)
            var preview: StudioWallpaper? = null
            renderStudioWallpaper("b", shade, { source }) { preview = it }
            val home = checkNotNull(preview).home.asAndroidBitmap()
            val frost = checkNotNull(preview).frost.asAndroidBitmap()
            assertEquals(shade && !mutable, source.isRecycled)
            assertNotSame(home, frost)
            assertFalse(home.isRecycled || frost.isRecycled)
            home.recycle()
            frost.recycle()
        }
    }
}
