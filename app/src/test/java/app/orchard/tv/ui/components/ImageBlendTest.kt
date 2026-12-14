package app.orchard.tv.ui.components

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ImageBlendTest {
    @Test fun blendNeverDimsTheWallpaperOrHidesMoreOfTheFilm() {
        for (i in 0..100) for (j in 0..100) {
            val alpha = i / 100f
            val progress = j / 100f
            val front = alpha * progress
            val back = underAlpha(alpha, progress)
            assertEquals(alpha, front + back * (1f - front), .00001f)
        }
    }

    @Test fun firstPictureAndReducedMotionDoNotFadeFromBlack() = runBlocking {
        val images = ImageBlend<String>(null)
        images.show("first", 450)
        assertEquals(1f, images.progress, 0f)
        images.show("second", 0)
        assertSame("second", images.current)
        assertNull(images.previous)
        images.show(null, 450)
        assertNull(images.current)
        assertNull(images.previous)
    }

    private class Frames : MonotonicFrameClock {
        val requests = Channel<Unit>(Channel.UNLIMITED)
        val frames = Channel<Long>(Channel.UNLIMITED)
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            requests.send(Unit)
            return onFrame(frames.receive())
        }

        suspend fun step(ms: Long) {
            frames.send(ms * 1_000_000L)
            requests.receive()
        }
    }

    @Test fun interruptedPreviewCanReverseAndReleaseThePreviousImage() {
        val clock = Frames()
        runBlocking(clock) {
            val images = ImageBlend("a")
            val first = launch { images.show("b", 200) }
            clock.requests.receive()
            clock.step(1)
            clock.step(81)
            val before = images.progress
            first.cancel()
            first.join()
            val reverse = launch { images.show("a", 200) }
            clock.requests.receive()
            assertSame("a", images.current)
            assertSame("b", images.previous)
            assertEquals(1f - before, images.progress, .0001f)
            clock.step(101)
            clock.frames.send(401_000_000L)
            reverse.join()
            assertNull(images.previous)
            assertEquals(1f, images.progress, 0f)
        }
    }
}
