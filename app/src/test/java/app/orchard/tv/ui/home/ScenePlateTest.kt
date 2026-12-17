package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.drawGlyph
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScenePlateTest {
    private val sets = LookSet.entries.filter { it.outline.artwork.scene }
    private val res get() = RuntimeEnvironment.getApplication().resources

    @Test fun silhouettesAreOpenAndSingleScaleIncludingTallRows() {
        assertEquals(10, sets.size)
        for (set in sets) {
            val art = set.outline.artwork
            val source = BitmapFactory.decodeResource(res, art.drawable)
            assertEquals(set.name, art.frameAspect, source.width.toFloat() / source.height, .0001f)
            if (set.outline == PlateOutline.Gravity) {
                // The black core must occlude a bright wallpaper. The horizontal flare crosses it.
                val core = source.getPixel(1012, 195)
                assertEquals(255, core ushr 24)
                assertTrue(android.graphics.Color.red(core) < 10)
                assertTrue(android.graphics.Color.red(source.getPixel(1012, 236)) > 240)
            }
            val gap = PlateClearance(6f, 4f)
            val width = 840f * (art.right - art.left) + 12f
            fun render(h: Float, material: PlateMaterial, opacity: Int = 100): Bitmap {
                val (side, top, bottom) = art.frameOutsets(width, gap, h)
                return bakePlateArtwork(res, art, material, Rect(0f, 0f, width, h), gap,
                    side, top, bottom, null, Finish(opacity = opacity)).asAndroidBitmap()
            }
            val material = set.outline.matchingMaterial
            val frame = render(86f, material)
            val tall = render(252f, material)
            val other = render(86f, PlateMaterial.Lavender)
            val translucent = render(86f, material, 40)
            assertEquals(840, frame.width)
            assertFalse(frame.sameAs(other))
            val baseline = tall.height - frame.height
            val pixels = IntArray(frame.width * frame.height)
            frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
            assertTrue(set.name, pixels.count { it == 0 } > pixels.size / 4)
            assertTrue(set.name, pixels.count { it ushr 24 in 1..240 } > pixels.size / 50)
            assertTrue(set.name, pixels.count { it ushr 24 >= 245 } > 40)
            for (x in 0 until frame.width step 9) for (y in 0 until frame.height step 5) {
                val a = frame.getPixel(x, y) ushr 24
                assertEquals(a, other.getPixel(x, y) ushr 24)
                assertEquals(a * .4f, (translucent.getPixel(x, y) ushr 24).toFloat(), 1.1f)
                assertEquals(set.name, a.toFloat(), (tall.getPixel(x, y + baseline) ushr 24).toFloat(), 2f)
            }
            listOf(frame, tall, source, other, translucent).forEach { it.recycle() }
        }
    }

    @Test fun fullShelfWithLiveIconsOnTwoWallpapers() {
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val glyphs = listOf(Glyph.Speaker, Glyph.Mic, Glyph.Folder, Glyph.Hdmi, Glyph.Play, Glyph.Photo)
        val background = BitmapFactory.decodeResource(res, R.drawable.edition_coast)
        val dark = BitmapFactory.decodeResource(res, R.drawable.edition_ocean)
        for ((index, set) in sets.withIndex()) {
            val grid = GridMetrics(960.dp, 540.dp, 6, false, false, true, 6, set.outline)
            val zoom = grid.shelfZoom(100)
            val p = grid.shelfPlate
            val rect = Rect(zoom.x(p.left).value * 2, zoom.y(p.top).value * 2,
                zoom.x(p.right).value * 2, zoom.y(p.bottom).value * 2)
            val gap = PlateClearance(grid.clearanceH.value * 2 * zoom.scale, grid.clearanceV.value * 2 * zoom.scale)
            val (side, top, bottom) = set.outline.outsets(rect.width, gap, rect.height)
            val material = set.outline.matchingMaterial
            val icon = IconStyle.paired(set.outline)
            val row = RailRow.forShelf(grid, 100, List(6) { Color(set.sky.body) })
            val sheet = Bitmap.createBitmap(1920, 1060, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            for ((i, wallpaper) in listOf(dark, background).withIndex()) {
                val sample = PlateSample(wallpaper, IntSize(1920, 1080), rect)
                val frame = bakePlateArtwork(res, set.outline.artwork, material, rect, gap,
                    side, top, bottom, sample).asAndroidBitmap()
                assertTrue(set.name, rect.left - side >= 20f && rect.top - top >= 464f - .01f)
                assertEquals(1020f, rect.bottom + bottom, .1f)
                canvas.save()
                canvas.translate(0f, i * 530f - 540f)
                canvas.clipRect(0, 540, 1920, 1070)
                canvas.drawBitmap(wallpaper, null, RectF(0f, 0f, 1920f, 1080f), null)
                canvas.drawBitmap(frame, rect.left - side, rect.top - top, null)
                SceneContact(row, material, 100).draw(canvas, rect, rect.bottom - gap.vertical, 1f)
                CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr,
                    androidx.compose.ui.graphics.Canvas(canvas), Size(1920f,1080f)) {
                    glyphs.forEachIndexed { slot, glyph ->
                        val active = slot == 2
                        val s = grid.shelfSlot(slot)
                        val focus = if (active) tileFocusZoom(grid.shelfTileW, grid.shelfGap, 1f) else 1f
                        val w = grid.shelfTileW.value * zoom.scale * 2 * focus
                        val h = w * .5625f
                        val x = zoom.x(s.x + grid.shelfTileW / 2).value * 2 - w / 2
                        val y = zoom.y(s.y + grid.shelfTileH / 2 - if (active) FocusLift else 0.dp).value * 2 - h / 2
                        val unit = h / 61f
                        inset(x, y, size.width - x - w, size.height - y - h) {
                            TileFaceDrawing(null, w.toInt(), h.toInt(), icon, unit, res).draw(drawContext.canvas.nativeCanvas)
                            if (active) TileFocus(res, set.focus, icon, Rect(Offset.Zero, size), unit, set.accent).draw(this, .35f)
                            inset(w / 2 - h * .28f, h * .22f) { drawGlyph(glyph, Color.White) }
                        }
                    }
                }
                canvas.restore()
                frame.recycle()
            }
            if (output != null) File(output, "Scene-${index + 1}.png").outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            sheet.recycle()
        }
        dark.recycle()
        background.recycle()
    }
}
