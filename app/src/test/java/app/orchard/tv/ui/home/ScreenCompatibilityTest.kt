package app.orchard.tv.ui.home

import android.util.DisplayMetrics
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.ui.theme.canvasDensity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScreenCompatibilityTest {
    @Test fun transientDisplayMetricsDoNotProduceEmptyBitmaps() {
        val dm = DisplayMetrics().apply { density = Float.NaN }
        assertEquals(1f, canvasDensity(dm), .001f)
        dm.density = 1.5f
        assertEquals(1.5f, canvasDensity(dm), .001f)
        for ((w, h) in listOf(1280 to 720, 1920 to 1080, 3840 to 2160)) {
            dm.widthPixels = w
            dm.heightPixels = h
            assertEquals(w / 960f, canvasDensity(dm), .001f)
        }
    }

    @Test fun repeatedMemoryEventsAndLostDisplayAreSafe() = runBlocking {
        repeat(25) {
            TileFaces.prepareSize(emptyList(), Float.NaN, 80f, 2f, IconStyle.Rounded, false)
            TileFaces.prepareSize(emptyList(), 200f, 0f, 2f, IconStyle.Rounded, true)
            TileFaces.coolDown()
            TileFaces.trimMemory()
        }
    }
}
