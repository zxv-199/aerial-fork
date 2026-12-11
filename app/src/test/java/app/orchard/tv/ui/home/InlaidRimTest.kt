package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InlaidRimTest {
    @Test fun ornamentalFramesProtectTheEntireIconRowAndAcceptOtherMaterials() {
        val resources = RuntimeEnvironment.getApplication().resources
        val outlines = PlateOutline.entries.filter { it.id in 130..139 }
        assertEquals(10, outlines.size)
        for (outline in outlines) {
            for (width in listOf(350f, 850f)) {
                val shelf = Rect(50f, 20f, 50f + width, 112f)
                val side = 42f
                val top = 7f
                val artwork = requireNotNull(outline.artwork)
                for (material in listOf(outline.matchingMaterial, PlateMaterial.ClearGlass)) {
                    val frame = bakePlateArtwork(resources, artwork, material, shelf, PlateClearance(12f, 8f),
                        side, top, 8f, null).asAndroidBitmap()
                    val y = (top + shelf.height / 2).toInt()
                    assertEquals(0, Color.alpha(frame.getPixel(0, 0)))
                    for (x in (side + 12).toInt()..(side + width - 12).toInt() step 5) {
                        val alpha = Color.alpha(frame.getPixel(x, y))
                        if (material == PlateMaterial.ClearGlass) org.junit.Assert.assertTrue(alpha in 1..150)
                        else assertEquals(255, alpha)
                    }
                    val preview = System.getenv("FASTTV_PLATE_PREVIEWS")
                    if (preview != null && width == 850f && material == outline.matchingMaterial) {
                        File(preview, "${outline.name}.png").outputStream().use {
                            frame.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    frame.recycle()
                }
            }
        }
    }

    @Test fun opaqueGradientsReachBothEndsAndStayInsideEachContour() {
        val outlines = listOf(PlateOutline.DecoGallery, PlateOutline.SilverTide,
            PlateOutline.AmberStrings, PlateOutline.CeladonScroll)
        val materials = PlateMaterial.entries.filter { it.texture == null && it.colors.all { color -> color.alpha == 1f } }
        val resources = RuntimeEnvironment.getApplication().resources
        for (width in listOf(260, 960)) {
            val height = 68
            val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            for (outline in outlines) {
                val rim = InlaidRim(outline, bounds, 1f)
                for (material in materials) {
                    bitmap.eraseColor(Color.TRANSPARENT)
                    canvas.drawPath(rim.edge, maskPaint)
                    paintPlateFill(canvas, resources, bounds, bounds, material, null)
                    rim.draw(canvas)
                    val nearLeft = bitmap.getPixel(12, height / 2)
                    val nearRight = bitmap.getPixel(width - 13, height / 2)
                    assertEquals(255, Color.alpha(nearLeft))
                    assertEquals(255, Color.alpha(nearRight))
                    assertEquals(255, Color.alpha(bitmap.getPixel(width / 2, height / 2)))
                    assertEquals(0, Color.alpha(bitmap.getPixel(0, 0)))
                    if (material.horizontalGradient) assertNotEquals(nearLeft, nearRight)
                }
            }
            bitmap.recycle()
        }
    }
}
