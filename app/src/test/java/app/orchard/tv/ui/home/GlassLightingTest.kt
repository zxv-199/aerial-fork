package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.ui.components.BackdropLight
import app.orchard.tv.ui.components.backdropLight
import app.orchard.tv.ui.control.glassOpacity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassLightingTest {
    private val body = RectF(0f, 0f, 160f, 32f)
    private fun image(color: Int) = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888).apply {
        eraseColor(color)
    }

    private fun sample(color: Int, moving: Boolean = false) =
        PlateSample(image(color), IntSize(160, 90), Rect(0f, 55f, 160f, 87f), moving)

    @Test fun reflectionMasksAreSharedAndLeaveTheLogoAndCornersClear() {
        for (style in IconStyle.entries) {
            val edge = tileReflection(240, 135, style, 2f)
            assertTrue(edge === tileReflection(240, 135, style, 2f))
            val mask = edge.asAndroidBitmap()
            assertEquals(0, Color.alpha(mask.getPixel(120, 67)))
            assertEquals(0, Color.alpha(mask.getPixel(0, 0)))
            assertTrue(Color.alpha(mask.getPixel(120, 1)) > 0)
        }
    }

    @Test fun slideOnlyBetweenNeighboursOnTheSameRow() {
        assertTrue(canSlideFocus(0, 1, 6))
        assertTrue(canSlideFocus(8, 7, 6))
        for ((from, to) in listOf(-1 to 0, 0 to -1, 0 to 5, 5 to 6, 6 to 5, 4 to 10, 0 to 3)) {
            assertFalse(canSlideFocus(from, to, 6))
        }
    }

    @Test fun edgeLightFollowsLocalHueWithoutBoostingShadows() {
        val photo = image(Color.RED)
        Canvas(photo).drawRect(80f, 0f, 160f, 90f, Paint().apply { color = Color.BLUE })
        val warm = photo.backdropLight(Rect(0f, 0f, .5f, 1f)).reflection
        val cold = photo.backdropLight(Rect(.5f, 0f, 1f, 1f)).reflection
        assertTrue(warm.red > warm.blue && cold.blue > cold.red)
        val dark = image(Color.rgb(1, 0, 0)).backdropLight(Rect(0f, 0f, 1f, 1f)).reflection
        assertTrue(dark.red - dark.blue < .02f)
    }

    @Test fun oppositeCornersUseLocalInkAndSetLightDirection() {
        val photo = image(Color.BLACK)
        Canvas(photo).drawRect(80f, 0f, 160f, 90f, Paint().apply { color = Color.WHITE })
        assertTrue(photo.backdropLight(Rect(.55f, .1f, .95f, .7f)).useDarkInk)
        assertFalse(photo.backdropLight(Rect(.05f, .1f, .4f, .7f)).useDarkInk)
        assertTrue(photo.backdropLight(Rect(0f, 0f, 1f, 1f)).direction > .9f)
        photo.recycle()
        assertEquals(BackdropLight(), photo.backdropLight(Rect(0f, 0f, 1f, 1f)))
    }

    @Test fun glassStrengthensTheBackingOnlyWhenContrastDrops() {
        val white = sample(Color.WHITE).light
        val black = sample(Color.BLACK).light
        assertEquals(.5f, glassOpacity(.5f, true, white), .001f)
        assertEquals(.5f, glassOpacity(.5f, false, black), .001f)
        assertTrue(glassOpacity(.5f, true, black) > .8f)
        assertTrue(glassOpacity(.5f, false, white) > .8f)
        assertEquals(1f, glassOpacity(1f, true, black), 0f)
    }

    @Test fun reflectionsChangeWithWallpaperWithoutPaintingOutsideTheOrnament() {
        fun render(color: Int): Int {
            val plate = image(Color.TRANSPARENT)
            val canvas = Canvas(plate)
            canvas.drawRect(20f, 1f, 140f, 31f, Paint().apply { this.color = 0x80606060.toInt() })
            lightPlate(canvas, body, sample(color), 100)
            assertEquals(0, plate.getPixel(10, 10))
            assertEquals(128, Color.alpha(plate.getPixel(60, 5)))
            return plate.getPixel(60, 5)
        }
        assertNotEquals(render(Color.BLACK), render(Color.WHITE))
    }

    @Test fun videoOnlyContributesAmbientLightAndNeverFreezesInTheFill() {
        fun render(source: PlateSample?): Int {
            val plate = image(Color.WHITE)
            paintPlateFill(Canvas(plate), body, body, PlateMaterial.Smoke, source)
            return plate.getPixel(60, 16)
        }
        assertEquals(render(null), render(sample(Color.WHITE, moving = true)))
        assertNotEquals(render(null), render(sample(Color.WHITE)))
    }

    @Test fun frostKeepsTheUnderlyingDesktopVisibleDuringTheFade() {
        val desktop = Color.rgb(240, 166, 85)
        val blurred = image(Color.rgb(80, 121, 223))
        val dark = blurred.copy(Bitmap.Config.ARGB_8888, true)
        Canvas(dark).drawColor(Color.argb(140, 0, 0, 0))
        for ((f, v) in listOf(.12f to .04f, .72f to .234f, .72f to .45f, 1f to 0f)) {
            val expected = image(desktop)
            Canvas(expected).apply {
                drawBitmap(dark, 0f, 0f, Paint().apply { alpha = (f * 255 + .5f).toInt() })
                drawColor(Color.argb((v * 255 + .5f).toInt(), 0, 0, 0))
            }
            val actual = image(desktop)
            Canvas(actual).drawBitmap(blurred, 0f, 0f, Paint().apply {
                colorFilter = frostFilter((frostShade(f, v) * 255 + .5f).toInt()).asAndroidColorFilter()
                alpha = (overlayAlpha(f, v) * 255 + .5f).toInt()
            })
            for (shift in listOf(0, 8, 16)) {
                fun channel(b: Bitmap) = ((b.getPixel(1, 1) ushr shift) and 255).toFloat()
                assertEquals(channel(expected), channel(actual), 2f)
            }
        }
    }

    @Test fun singlePassFrostKeepsBothWallpaperAndVeilContributions() {
        for (f in listOf(0f, .01f, .32f, .72f, 1f)) {
            for (veil in listOf(0f, .05f, .234f, .45f)) {
                val alpha = overlayAlpha(f, veil)
                assertEquals((1f - f) * (1f - veil), 1f - alpha, .00001f)
                assertEquals(f * .45f * (1f - veil), alpha * (1f - frostShade(f, veil)), .00001f)
            }
        }
    }
}
