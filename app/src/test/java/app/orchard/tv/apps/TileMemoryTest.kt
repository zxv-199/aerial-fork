package app.orchard.tv.apps

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TileMemoryTest {
    private fun source() = Bitmap.createBitmap(192, 108, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.rgb(12, 15, 17))
        setPixel(3, 4, Color.RED)
    }

    @Test fun onlyPixelIdenticalImmutableBackgroundsAreShared() {
        val buffer = source()
        fun copy() = buffer.copy(Bitmap.Config.ARGB_8888, false)
        val a = TileBackgrounds.share(copy()).asAndroidBitmap()
        val b = copy()
        assertSame(a, TileBackgrounds.share(b).asAndroidBitmap())
        assertTrue(b.isRecycled)
        assertFalse(a.isRecycled)
        assertSame(buffer, TileBackgrounds.share(buffer).asAndroidBitmap())
        buffer.setPixel(3, 4, Color.BLUE)
        val other = TileBackgrounds.share(copy()).asAndroidBitmap()
        assertNotSame(a, other)
        assertEquals(Color.BLUE, other.getPixel(3, 4))
        assertEquals(Color.RED, a.getPixel(3, 4))
    }

    @Test fun folderAndCustomArtKeepOriginalPixelsAndSharedSourcesAlive() {
        val buffer = source()
        val original = TileArtFactory.fromBanner(BitmapDrawable(RuntimeEnvironment.getApplication().resources, buffer))
        val owned = buffer.copy(Bitmap.Config.ARGB_8888, false)
        val art = TileArtFactory.fromOwnedBanner(owned)
        assertTrue(owned.isRecycled)
        assertFalse(buffer.isRecycled)
        assertTrue(art.back.asAndroidBitmap().sameAs(original.back.asAndroidBitmap()))
        assertTrue(art.backdrop.asAndroidBitmap().sameAs(original.backdrop.asAndroidBitmap()))
        val system = TileArtFactory.forSystem(SystemTile.Home)
        val folder = TileArtFactory.forFolder(listOf(original, art, system))
        val again = TileArtFactory.forFolder(listOf(art, original, system))
        assertTrue(folder.back.asAndroidBitmap().sameAs(again.back.asAndroidBitmap()))
        assertFalse(original.back.asAndroidBitmap().isRecycled)
        assertFalse(system.back.asAndroidBitmap().isRecycled)
        assertFalse(system.fore!!.asAndroidBitmap().isRecycled)
    }

    @Test fun smallBannerRetainsItsOriginalWhenBlurDoesNotResize() {
        val art = TileArtFactory.fromOwnedBanner(Bitmap.createBitmap(64, 36, Bitmap.Config.ARGB_8888))
        assertEquals(64, art.back.width)
        assertFalse(art.back.asAndroidBitmap().isRecycled)
    }
}
