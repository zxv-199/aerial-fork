package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
class ColorfulOutlineTest {
    private val designs = PlateOutline.entries
    private val closed = designs.filter { it.artwork.rail == null }

    @Test fun everyMaskAndRimShareOneDecodeBufferAtBothScales() {
        val resources = RuntimeEnvironment.getApplication().resources
        for (outline in closed) for (sample in listOf(1, 2)) {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inMutable = true
                inSampleSize = sample
            }
            val mask = BitmapFactory.decodeResource(resources, outline.artwork.mask, options)
            val width = mask.width
            val height = mask.height
            options.inBitmap = mask
            val rim = BitmapFactory.decodeResource(resources, outline.artwork.drawable, options)
            assertTrue(outline.name, mask === rim)
            assertEquals(width, rim.width)
            assertEquals(height, rim.height)
            rim.recycle()
        }
    }

    @Test fun customOpacityIsAppliedOnceToTheCombinedCoats() {
        val resources = RuntimeEnvironment.getApplication().resources
        val outline = PlateOutline.Sapphire
        val material = PlateMaterial.Smoke
        val shelf = Rect(0f, 0f, 650f, 108f)
        val gap = PlateClearance(12f, 5f)
        val (side, top, bottom) = outline.outsets(shelf.width, gap)
        val light = Bitmap.createBitmap(8, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
        val sample = PlateSample(light, IntSize(960, 540), shelf)
        for (opacity in listOf(20, 55, 100)) {
            val finish = Finish(opacity = opacity, blend = 40, reflection = 0)
            val frame = bakePlateArtwork(resources, outline.artwork, material, shelf, gap,
                side, top, bottom, sample, finish).asAndroidBitmap()
            val expected = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
            expected.eraseColor(Color.WHITE)
            paintPlateFill(Canvas(expected), RectF(0f, 0f, frame.width.toFloat(), frame.height.toFloat()),
                RectF(side, top, side + shelf.width, top + shelf.height), material, sample, finish)
            for (x in 40..610 step 23) {
                val px = (side + x).toInt()
                val py = (top + shelf.height / 2).toInt()
                assertEquals("Opacity $opacity at $x", expected.getPixel(px, py), frame.getPixel(px, py))
            }
            assertEquals(0, frame.getPixel(0, 0))
        }
    }

    @Test fun reflectedLightRespondsToTheBackdropWithoutChangingCoverage() {
        val image = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        val light = Bitmap.createBitmap(8, 4, Bitmap.Config.ARGB_8888)
        val sample = PlateSample(light, IntSize(64, 32), Rect(0f, 0f, 64f, 32f))
        val canvas = Canvas(image)
        val bounds = RectF(0f, 0f, 64f, 32f)
        fun reflected(background: Int): Int {
            image.eraseColor(Color.TRANSPARENT)
            canvas.drawRoundRect(bounds, 10f, 10f, android.graphics.Paint().apply { color = 0x90707070.toInt() })
            light.eraseColor(background)
            lightPlate(canvas, bounds, sample, 100)
            assertEquals(0, image.getPixel(0, 0))
            return image.getPixel(32, 15).also { assertEquals(144, Color.alpha(it)) }
        }
        val warm = reflected(Color.RED)
        val cool = reflected(Color.BLUE)
        assertTrue(Color.red(warm) > Color.red(cool))
        assertTrue(Color.blue(cool) > Color.blue(warm))
    }

    @Test fun pairedFinishesAreDistinctOnTheSameFrame() {
        val resources = RuntimeEnvironment.getApplication().resources
        val reference = PlateOutline.Sapphire.artwork
        val midpoints = mutableSetOf<Int>()
        for (outline in designs) {
            val glass = outline.matchingMaterial
            assertEquals(outline.id + 100, glass.id)
            assertEquals(glass, PlateMaterial.fromId(glass.id))
            val raster = bakePlateArtwork(resources, reference, glass, Rect(0f, 0f, 600f, 108f),
                PlateClearance(12f, 8f), 42f, 7f, 8f, null).asAndroidBitmap()
            val center = raster.getPixel(raster.width / 2, raster.height / 2)
            assertTrue(Color.alpha(center) in 1..254)
            assertTrue(midpoints.add(center))
            assertEquals(0, Color.alpha(raster.getPixel(0, 0)))
            raster.recycle()
        }
    }

    @Test fun decorativeBandsScaleWithTheWidthOfTheOpening() {
        assertEquals((301..318) + (331..336) + (343..348) + (355..358), designs.map { it.id }.sorted())
        for (outline in designs) {
            val art = outline.artwork
            val gap = PlateClearance(-4f, -2f)
            for (width in listOf(350f, 900f, 1800f)) {
                val (side, top, bottom) = art.frameOutsets(width, gap)
                val outer = width + 2f * side
                assertTrue(art.frameAspect > 0f && side > 0f && top > 0f && bottom > 0f)
                assertEquals(width - 2f * gap.horizontal, outer * (art.right - art.left), .001f)
                assertEquals(top + gap.vertical, outer * art.top / art.frameAspect * art.rimScaleY, .001f)
                assertEquals(bottom + gap.vertical, outer * (1f - art.bottom) / art.frameAspect * art.rimScaleY, .001f)
            }
        }
    }

    @Test fun compactChainPreservesSideAndFocusClearanceAtAnyScale() {
        for (scale in listOf(.6f, 1f, 1.2f, 2f)) {
            val gap = PlateClearance(6f * scale, -4f * scale)
            // Chain's 1536 px atlas has 140 px ends and 101 / 83 px decorative bands.
            val width = (1536f - 280f) * scale + 2f * gap.horizontal
            val edges = PlateOutline.Chain.outsets(width, gap)
            assertEquals(140f * scale, edges.side + gap.horizontal, .001f)
            assertEquals(57.57f * scale, edges.top + gap.vertical, .001f)
            assertEquals(47.31f * scale, edges.bottom + gap.vertical, .001f)
        }
    }

    @Test fun everyMaterialFillsEachPreviewWithoutLeakingOutsideTheRim() {
        val resources = RuntimeEnvironment.getApplication().resources
        val shelf = Rect(0f, 0f, 260f, 49f)
        val gap = PlateClearance(11f, 5f)
        for (outline in closed) {
            val (side, top, bottom) = outline.outsets(shelf.width, gap)
            for (material in PlateMaterial.entries) {
                val plate = bakePlateArtwork(resources, outline.artwork, material, shelf, gap, side, top, bottom, null)
                    .asAndroidBitmap()
                val name = "$outline / $material"
                assertEquals(name, 0, Color.alpha(plate.getPixel(0, 0)))
                assertEquals(name, 0, Color.alpha(plate.getPixel(plate.width - 1, plate.height - 1)))
                for (x in 13..247 step 11) for (y in 7..42 step 7) {
                    val alpha = Color.alpha(plate.getPixel((x + side).toInt(), (y + top).toInt()))
                    assertTrue("$name ($x, $y) coverage $alpha", alpha >= material.opacity - 1)
                }
                plate.recycle()
            }
        }
    }

    @Test fun outlinesKeepTheIconRowClearAndAllowMaterialChanges() {
        val resources = RuntimeEnvironment.getApplication().resources
        for (outline in closed) {
            val artwork = outline.artwork
            for ((width, height) in listOf(350f to 80f, 900f to 108.25f, 900f to 230f)) {
                val shelf = Rect(0f, 0f, width, height)
                val clearance = if (width == 350f) PlateClearance(-4f, -2f) else PlateClearance(1.32f, 6f)
                val (side, top, bottom) = artwork.frameOutsets(width, clearance)
                for (material in listOf(PlateMaterial.Smoke, PlateMaterial.Polar, outline.matchingMaterial)) {
                    val frame = bakePlateArtwork(resources, artwork, material, shelf, clearance,
                        side, top, bottom, null).asAndroidBitmap()
                    assertEquals("${outline.name} corner", 0, Color.alpha(frame.getPixel(0, 0)))
                    assertEquals("${outline.name} corner", 0, Color.alpha(frame.getPixel(frame.width - 1, 0)))

                    // Compare the protected focus strip with an unobstructed material sample.
                    val expected = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(expected)
                    val surface = RectF(0f, 0f, frame.width.toFloat(), frame.height.toFloat())
                    canvas.drawColor(Color.WHITE)
                    paintPlateFill(canvas, surface,
                        RectF(side, top, side + width, top + shelf.height), material, null)
                    for (y in (top + clearance.vertical + 4).toInt()..(top + shelf.height - clearance.vertical - 4).toInt() step 5) {
                        for (x in (side + clearance.horizontal + 4).toInt()..(side + width - clearance.horizontal - 4).toInt() step 5) {
                            assertEquals("${outline.name}, $material at ($x,$y)", expected.getPixel(x, y), frame.getPixel(x, y))
                        }
                    }
                    val middleAlpha = Color.alpha(frame.getPixel(frame.width / 2, (top + shelf.height / 2).toInt()))
                    assertTrue(middleAlpha in 1..254)

                    // The transparent material alone cannot account for opaque detail on either end.
                    if (material == PlateMaterial.Smoke) {
                        val edgeWidth = (side + clearance.horizontal).toInt()
                        val pixels = IntArray(edgeWidth * frame.height)
                        for (x in listOf(0, frame.width - edgeWidth)) {
                            frame.getPixels(pixels, 0, edgeWidth, x, 0, edgeWidth, frame.height)
                            assertTrue("${outline.name} missing rim at $x", pixels.count { Color.alpha(it) > 160 } > 20)
                        }
                    }
                    val preview = System.getenv("FASTTV_PLATE_PREVIEWS")
                    if (preview != null && height == 108.25f && material == outline.matchingMaterial) {
                        File(preview, "${outline.name}.png").outputStream().use {
                            frame.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    expected.recycle()
                    frame.recycle()
                }
            }
        }
    }
}
