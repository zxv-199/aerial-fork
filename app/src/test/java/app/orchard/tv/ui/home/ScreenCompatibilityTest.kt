package app.orchard.tv.ui.home

import android.graphics.Color
import android.util.DisplayMetrics
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.ui.theme.canvasDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ScreenCompatibilityTest {
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun prewarmingPreservesTheShadowPixelsForEveryIconStyle() = runBlocking {
        try {
            for (style in IconStyle.entries) {
                val expected = TileShadows.get(242, 136, style, 2f).image.asAndroidBitmap()
                TileShadows.clear()
                val warm = withContext(Dispatchers.Default) {
                    TileShadows.get(242, 136, style, 2f).image.asAndroidBitmap().apply { prepareToDraw() }
                }
                assertTrue(style.name, expected.sameAs(warm))
                assertEquals(0, Color.alpha(warm.getPixel(0, 0)))
                val center = Color.alpha(warm.getPixel(warm.width / 2, warm.height / 2))
                val edge = Color.alpha(warm.getPixel(warm.width / 2, 40))
                assertTrue(style.name, center in 175..180 && edge in 1 until center)
            }
        } finally {
            TileShadows.clear()
        }
    }

    @Test fun precomputedGridShadowIsReusedAndTrimDoesNotRecycleLiveDrawings() = runBlocking {
        val shelf = TileShadows.get(210, 118, IconStyle.Rounded, 2f)
        val grid = withContext(Dispatchers.Default) {
            TileShadows.get(256, 144, IconStyle.Rounded, 2f).also { it.image.prepareToDraw() }
        }
        try {
            assertEquals(42f, grid.ext, 0f)
            assertEquals(340, grid.image.width)
            assertEquals(228, grid.image.height)
            assertFalse(grid.image.asAndroidBitmap().isMutable)
            repeat(20) {
                assertSame(shelf, TileShadows.get(210, 118, IconStyle.Rounded, 2f))
                assertSame(grid, TileShadows.get(256, 144, IconStyle.Rounded, 2f))
            }
            TileShadows.clear()
            assertFalse(grid.image.asAndroidBitmap().isRecycled)
            assertNotSame(grid, TileShadows.get(256, 144, IconStyle.Rounded, 2f))
        } finally {
            TileShadows.clear()
        }
    }

    @Test fun shadowsAreBoundedAndMatchBothStyleAndDisplayDensity() {
        try {
            val original = TileShadows.get(256, 144, IconStyle.Rounded, 2f)
            val otherStyle = TileShadows.get(256, 144, IconStyle.Obsidian, 2f)
            assertNotSame(original, otherStyle)
            val otherDisplay = TileShadows.get(256, 144, IconStyle.Obsidian, 1f)
            assertNotSame(otherStyle, otherDisplay)
            assertEquals(21f, otherDisplay.ext, 0f)
            assertNotSame(original, TileShadows.get(256, 144, IconStyle.Rounded, 2f))
        } finally {
            TileShadows.clear()
        }
    }

    @Test fun switchingRowsRetainsBothSetsOfFocusPathsAndRespectsAppearanceChanges() {
        val cache = TileFocusCache(org.robolectric.RuntimeEnvironment.getApplication().resources)
        fun focus(width: Float, weight: Int = 100, accent: Int = AerialSettings.FOCUS_AURORA) =
            cache.get(FocusStyle.TwinComet, IconStyle.Rounded, Size(width, width * 9 / 16), 2f, accent, weight)
        val shelf = focus(210f)
        val grid = focus(256f)
        assertNotSame(shelf, grid)
        repeat(20) {
            assertSame(shelf, focus(210f))
            assertSame(grid, focus(256f))
        }
        assertNotSame(grid, focus(256f, weight = 120))
        assertNotSame(grid, focus(256f, accent = AerialSettings.FOCUS_FROST))
    }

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

    @Test fun repeatedMemoryEventsAreSafe() = runBlocking {
        repeat(25) {
            TileFaces.prepare(emptySet())
            TileFaces.coolDown()
            TileFaces.trimMemory()
        }
    }
}
