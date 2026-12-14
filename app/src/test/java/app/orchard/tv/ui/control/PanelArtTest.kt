package app.orchard.tv.ui.control

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import app.orchard.tv.R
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
        val art = panelArt(resources)
        assertEquals(PanelArt.entries.toSet(), art.keys)
        for ((tile, image) in art) {
            val expected = Bitmap.createBitmap(original, tile.cell % 4 * w, tile.cell / 4 * h, w, h)
            assertTrue(tile.name, expected.sameAs(image.asAndroidBitmap()))
            expected.recycle()
        }
        assertTrue(art.values.sumOf { it.asAndroidBitmap().allocationByteCount } < original.allocationByteCount * 2 / 3)
    }
}
