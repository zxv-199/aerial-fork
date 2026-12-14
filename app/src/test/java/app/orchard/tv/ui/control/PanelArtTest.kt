package app.orchard.tv.ui.control

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PanelArtTest {
    @Test fun everyPreloadedPanelKeepsTheExactAtlasPixels() {
        val resources = RuntimeEnvironment.getApplication().resources
        val original = BitmapFactory.decodeResource(resources, R.drawable.edition_art)
        val w = original.width / 4
        val h = original.height / 4
        val cells = mapOf(
            Edition.Classic to emptySet(),
            Edition.Coast to setOf(0, 1, 2),
            Edition.Ocean to setOf(5, 8, 9, 14),
            Edition.Pine to setOf(4),
            Edition.Silk to setOf(12, 13),
        )
        var previous = panelArt(resources, Edition.Classic)
        for (style in Edition.entries) {
            val art = panelArt(resources, style, previous)
            val expectedCells = cells.getValue(style) + if (style.custom) cells.getValue(style.next()) else emptySet()
            assertEquals(style.name, expectedCells, art.keys.map { it.cell }.toSet())
            for ((tile, image) in art) {
                if (tile in previous) assertSame(tile.name, previous[tile], image)
                val expected = Bitmap.createBitmap(original, tile.cell % 4 * w, tile.cell / 4 * h, w, h)
                assertTrue(tile.name, expected.sameAs(image.asAndroidBitmap()))
                expected.recycle()
            }
            assertTrue(art.values.sumOf { it.asAndroidBitmap().allocationByteCount } < original.allocationByteCount / 2)
            previous = art
        }
        assertTrue(panelArt(resources, Edition.Classic, previous).isEmpty())
    }
}
