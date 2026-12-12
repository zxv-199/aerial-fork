package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import app.orchard.tv.weather.WeatherKind
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherArtTest {
    @Test fun fourSkiesStayOpaqueAndStableAcrossRedraws() {
        val skies = listOf(6, 12, 18, 23).map(Sky::at)
        assertTrue(skies == Sky.entries)
        var previous: Bitmap? = null
        for (sky in skies) {
            val art = HorizonArt(960f, 540f, sky)
            fun frame() = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888).apply { art.draw(Canvas(this)) }
            val image = frame()
            assertTrue(image.sameAs(frame()))
            previous?.let { assertFalse(it.sameAs(image)) }
            previous = image
            for (x in listOf(0, 959)) for (y in listOf(0, 539)) assertTrue(Color.alpha(image.getPixel(x, y)) == 255)
            System.getenv("FASTTV_WEATHER_PREVIEW")?.let { folder ->
                File(folder, "$sky.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private fun frame(art: WeatherArt, t: Float, side: Int): Bitmap {
        val image = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        Canvas(image).apply {
            scale(side / 64f, side / 64f)
            art.draw(this, t)
        }
        return image
    }

    @Test fun allConditionsMoveAndSettleWithoutChangingShapeAtTheSeam() {
        val output = System.getenv("FASTTV_WEATHER_PREVIEW")
        for (kind in WeatherKind.entries) for (day in listOf(true, false)) {
            val art = WeatherArt(kind, day)
            for (side in listOf(21, 56, 112)) {
                val still = frame(art, 0f, side)
                assertTrue(kind.name, still.sameAs(frame(art, 1f, side)))
                assertFalse(kind.name, still.sameAs(frame(art, .18f, side)))
                assertTrue(Color.alpha(still.getPixel(0, 0)) == 0)
                assertTrue(Color.alpha(still.getPixel(side / 2, side / 2)) > 0)
            }
            if (output != null && (day || kind == WeatherKind.Clear || kind == WeatherKind.PartlyCloudy)) {
                val target = File(output, "frames").apply { mkdirs() }
                repeat(96) { i ->
                    File(target, "$kind-$day-$i.png").outputStream().use {
                        frame(art, i / 96f, 144).compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
        }
    }

    @Test fun clearAndPartlyCloudyHaveIndependentNightArtwork() {
        for (kind in listOf(WeatherKind.Clear, WeatherKind.PartlyCloudy)) {
            assertFalse(frame(WeatherArt(kind, true), 0f, 56).sameAs(frame(WeatherArt(kind, false), 0f, 56)))
        }
    }
}
