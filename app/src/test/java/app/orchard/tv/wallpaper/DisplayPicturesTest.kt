package app.orchard.tv.wallpaper

import android.graphics.Bitmap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DisplayPicturesTest {
    private val key = DisplayPictures.Key("test", 32, 32, 1, Crop(), false)
    private fun image() = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)

    @Test fun hitDoesNotQueueBehindDecodeAndTrimPreventsStaleInsertion() = runBlocking {
        DisplayPictures.clear()
        val cached = checkNotNull(DisplayPictures.load(key, ::image))
        val other = key.copy(id = "other")
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val slow = async(Dispatchers.Default) {
            DisplayPictures.load(other) {
                started.countDown()
                check(release.await(10, TimeUnit.SECONDS))
                image()
            }
        }
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            withTimeout(2000) {
                assertSame(cached, DisplayPictures.load(key) { error("cache miss") })
            }
            DisplayPictures.clear()
            release.countDown()
            val old = checkNotNull(slow.await())
            assertNotSame(old, DisplayPictures.load(other, ::image))
        } finally {
            release.countDown()
            DisplayPictures.clear()
        }
    }

    @Test fun aPressureChangeDemotesOnlyTheOldestPictureAndNeverRecyclesVisiblePixels() = runBlocking {
        DisplayPictures.clear()
        try {
            val first = checkNotNull(DisplayPictures.load(key, ::image))
            val other = key.copy(id = "second")
            val second = checkNotNull(DisplayPictures.load(other, ::image))
            assertSame(first, DisplayPictures.find(key))
            DisplayPictures.resize(1)
            assertEquals(32L * 32 * 4, DisplayPictures.retainedBytes())
            assertSame(first, DisplayPictures.find(key))
            assertSame(second, DisplayPictures.find(other))
            DisplayPictures.resize(2)
            DisplayPictures.load(key.copy(id = "third"), ::image)
            assertEquals(2L * 32 * 32 * 4, DisplayPictures.retainedBytes())
        } finally {
            DisplayPictures.resize(2)
            DisplayPictures.clear()
        }
    }

    @Test fun galleryExitReleasesStrongReferencesAndKeepsLiveImagesReusable() = runBlocking {
        DisplayPictures.clear()
        try {
            val other = key.copy(id = "other")
            val first = checkNotNull(DisplayPictures.load(key, ::image))
            val second = checkNotNull(DisplayPictures.load(other, ::image))
            assertEquals(2L * 32 * 32 * 4, DisplayPictures.retainedBytes())
            DisplayPictures.cool()
            assertEquals(0L, DisplayPictures.retainedBytes())
            assertSame(first, DisplayPictures.load(key) { error("redundant decode") })
            assertSame(second, DisplayPictures.find(other))
            assertNull(DisplayPictures.find(key.copy(whole = true)))
            assertNull(DisplayPictures.find(key.copy(crop = Crop(zoom = 2f))))
            assertNull(DisplayPictures.find(key.copy(revision = 2)))
            DisplayPictures.orientation(key.id, 1, true)
            assertEquals(true, DisplayPictures.isPortrait(key.id, 1))
            assertNull(DisplayPictures.isPortrait(key.id, 2))
            DisplayPictures.clear()
            assertNull(DisplayPictures.find(key))
            assertNull(DisplayPictures.isPortrait(key.id, 1))
        } finally {
            DisplayPictures.clear()
        }
    }

    @Test fun aCancelledRequestNeverReusesOrPublishesPixels() = runBlocking {
        val job = Job()
        val source = image()
        DisplayPictures.clear()
        try {
            val outcome = runCatching {
                withContext(job) { DisplayPictures.load(key) { job.cancel(); source } }
            }
            assertTrue(outcome.exceptionOrNull() is CancellationException)
            assertTrue(source.isRecycled)
            assertNull(DisplayPictures.load(key) { null })
        } finally {
            DisplayPictures.clear()
        }
    }
}
