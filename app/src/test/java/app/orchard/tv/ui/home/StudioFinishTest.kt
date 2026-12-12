package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.SofaSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudioFinishTest {
    @Test fun setRoundTripsWithoutChangingTheIconOrStatus() {
        val base = LookSelection(PlateOutline.PrismLoop, PlateMaterial.Lagoon, IconStyle.Obsidian,
            FocusStyle.Underline, AerialSettings.FOCUS_CHAMPAGNE, SofaSettings.MINIMAL)
        assertEquals(16, LookSet.entries.size)
        assertEquals(16, LookSet.entries.map { it.focus }.distinct().size)
        assertEquals(16, LookSet.entries.map { it.outline }.distinct().size)
        assertEquals(16, LookSet.entries.map { it.outline.matchingMaterial }.distinct().size)
        for (set in LookSet.entries) {
            val look = set.wearing(base)
            assertEquals(base.iconStyle, look.iconStyle)
            assertEquals(base.statusStyle, look.statusStyle)
            assertEquals(look.outline.matchingMaterial, look.material)
            assertEquals(look.outline, PlateOutline.fromId(look.outline.id))
            assertEquals(look.material, PlateMaterial.fromId(look.material.id))
            assertEquals(look, LookSelection.fromJson(look.toJson()))
            assertTrue(look.focusStyle.periodMs > 0)
        }
    }

    @Test fun illustratedEdgesNeverPaintInsideTheFocusedRow() {
        for (outline in PlateOutline.entries.filter { it.illustrated }) {
            for ((width, height) in listOf(304 to 44, 850 to 98, 1480 to 388)) {
                val gap = PlateClearance(width * .012f, height * .03f)
                val extra = requireNotNull(outline.outsets(width.toFloat(), gap))
                val w = (width + extra.side * 2).roundToInt()
                val h = (height + extra.top + extra.bottom).roundToInt()
                val image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                InlaidRim(outline, RectF(0f, 0f, w.toFloat(), h.toFloat()), w / 850f).draw(Canvas(image))
                val x = ceil(extra.side + gap.horizontal).toInt()
                val y = ceil(extra.top + gap.vertical).toInt()
                val pixels = IntArray((w - 2 * x) * (h - 2 * y))
                image.getPixels(pixels, 0, w - 2 * x, x, y, w - 2 * x, h - 2 * y)
                assertTrue("$outline at ${w}x$h", pixels.all { Color.alpha(it) == 0 })
                image.recycle()
            }
        }
    }

    @Test fun everyOutlineCanRenderWithSolidAndTranslucentFinishes() {
        val resources = RuntimeEnvironment.getApplication().resources
        val shelf = Rect(0f, 0f, 850f, 106f)
        val gap = PlateClearance(6f, 4f)
        for (outline in PlateOutline.entries) {
            val art = outline.artwork
            val outsets = outline.outsets(shelf.width, gap)
            val materials = listOf(PlateMaterial.AmberDusk, PlateMaterial.ClearGlass, outline.matchingMaterial)
            for (material in materials) {
                val bitmap = if (art == null) {
                    bakeContourFill(resources, outline, material, shelf, 1f, null, outsets)
                } else {
                    val edges = outsets ?: PlateOutsets(60f, 14f, 12f)
                    bakePlateArtwork(resources, art, material, shelf, gap, edges.side, edges.top, edges.bottom, null)
                }.asAndroidBitmap()
                val y = ((outsets?.top ?: 0f) + shelf.height / 2).toInt()
                val x = bitmap.width / 2
                if (material == PlateMaterial.AmberDusk) {
                    for (dx in -360..360 step 4) {
                        assertEquals("$outline at $dx", 255, Color.alpha(bitmap.getPixel(x + dx, y)))
                    }
                } else if (material == PlateMaterial.ClearGlass) {
                    assertTrue("$outline", Color.alpha(bitmap.getPixel(x,y)) in 1..254)
                }
                if (outline == PlateOutline.PrismLoop) {
                    assertEquals(0, Color.alpha(bitmap.getPixel(bitmap.width / 12, y)))
                    if (material == PlateMaterial.AmberDusk) {
                        val radius = bitmap.width / 7
                        assertNotEquals(bitmap.getPixel(radius, y), bitmap.getPixel(radius, y - 32))
                    }
                }
                System.getenv("FASTTV_PLATE_PREVIEWS")?.let { path ->
                    File(path, "${outline.name}-${material.name}.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                bitmap.recycle()
            }
        }
    }
}
