package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.Rail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveRailTest {
    @Test fun switchingToWiderWingsCannotStretchThePreviousLayer() {
        val row = RailRow.sample(840f, 96f)
        val rail = LiveRail(Rail.Silver, PlateMaterial.Palladium, Finish(), row, 0f)
        val initial = Rect(90f, 400f, 870f, 500f)
        val zoomed = Rect(54f, 390f, 906f, 500f)
        val previous = PlacedPlate(PlateOutline.SilverArc, initial, rail)
        previous.place(PlateOutline.SilverArc, zoomed)
        for (outline in listOf(PlateOutline.Crane, PlateOutline.Chain, PlateOutline.Moon)) {
            previous.place(outline, initial)
            assertEquals(zoomed, previous.shelf)
        }
    }

    @Test fun bothRailsStayUnderTheIconsAndTravelWithFocus() {
        for (rail in Rail.entries) {
            val material = if (rail == Rail.Silver) PlateMaterial.Palladium else PlateMaterial.Ion
            fun draw(index: Int, shift: Float = 0f, tint: Color = Color.Red, fill: PlateMaterial = material): Bitmap {
                val row = RailRow(.125f, .15f, .7f, List(6) { tint })
                val result = Bitmap.createBitmap(1536, 250, Bitmap.Config.ARGB_8888)
                LiveRail(rail, fill, Finish(), row, 0f).draw(Canvas(result),
                    Rect(0f, 0f, 1536f, 200f), index, shift, 1f)
                return result
            }
            val start = draw(2)
            val shifted = draw(3, -.15f)
            val end = draw(3)
            val highlightY = 140 + if (rail == Rail.Silver) 45 else 2
            fun lit(bitmap: Bitmap, x: Int) = android.graphics.Color.green(bitmap.getPixel(x, highlightY))
            assertTrue(lit(start, 653) > 210 && lit(shifted, 653) > 210)
            assertTrue(lit(end, 653) < 150 && lit(end, 883) > 210)
            for (x in 0 until start.width step 5) {
                for (y in 0 until 90 step 5) assertTrue(start.getPixel(x, y) == 0)
            }
            assertFalse(start.sameAs(draw(2, tint = Color.Green)))
            assertFalse(start.sameAs(draw(2, fill = PlateMaterial.Alloy)))
        }
    }
}
