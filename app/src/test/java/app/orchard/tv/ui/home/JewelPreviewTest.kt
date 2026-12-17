package app.orchard.tv.ui.home

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.drawGlyph
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Render with the same nine-slice, material shader and animated perimeter as the launcher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JewelPreviewTest {
    @Test fun threeRowsPerSheetWithLiveFocusAndNoBakedIcons() {
        val resources = RuntimeEnvironment.getApplication().resources
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val glyphs = listOf(Glyph.Speaker, Glyph.Mic, Glyph.Folder, Glyph.Hdmi, Glyph.Play, Glyph.Photo)
        LookSet.entries.filterNot { it.outline.artwork.scene }.chunked(3).forEachIndexed { page, sets ->
            val sheet = Bitmap.createBitmap(1536, 1024, Bitmap.Config.ARGB_8888)
            val scope = CanvasDrawScope()
            val canvas = Canvas(sheet.asImageBitmap())
            val area = Size(1536f, 1024f)
            scope.draw(Density(2f), LayoutDirection.Ltr, canvas, area) {
                val ground = if (page == 0) listOf(Color(0xff081325), Color(0xff040c1b))
                else listOf(Color(0xff435165), Color(0xff18202f))
                drawRect(Brush.radialGradient(ground, Offset(900f, 348f), 970f))
            }
            sets.forEachIndexed { row, set ->
                val art = set.outline.artwork
                val inner = Size(1536f * (art.right - art.left), 1536f / art.frameAspect * (art.bottom - art.top))
                val gap = PlateClearance(0f, 0f)
                val (side, top, bottom) = art.frameOutsets(inner.width, gap)
                val height = top + inner.height + bottom
                val origin = Offset(0f, row * 340f + (340f - height) / 2f)
                val frame = bakePlateArtwork(resources, art, set.outline.matchingMaterial,
                    Rect(Offset.Zero, inner), gap, side, top, bottom, null)
                assertTrue(frame.width == 1536 && frame.height == kotlin.math.round(height).toInt())
                scope.draw(Density(2f), LayoutDirection.Ltr, canvas, area) {
                    drawImage(frame, origin)
                    glyphs.forEachIndexed { i, glyph ->
                        val active = i == 2
                        val winter = page == 0
                        val w = inner.width / 6 * (if (active && winter) .99f else .86f)
                        val h = if (winter) inner.height * (if (active) .93f else .82f) else minOf(w * .51f, inner.height * .81f)
                        val center = Offset(
                            side + inner.width * (i + .5f) / 6 + (if (winter && i > 2) 9f else 0f),
                            origin.y + top + inner.height / 2,
                        )
                        val box = Rect(center - Offset(w / 2, h / 2), Size(w, h))
                        val dp = if (winter) 2.1f else 1.55f
                        val path = tileContour(box, IconStyle.SoftGlass, dp)
                        drawPath(path, Brush.verticalGradient(listOf(Color(0x88344054), Color(0xb0131825)), box.top, box.bottom))
                        if (active) focusGlass(set.focus, box)?.let { drawPath(path, it) }
                        drawPath(path, Color.White.copy(.19f), style = Stroke(1f))
                        if (active) inset(box.left, box.top, size.width - box.right, size.height - box.bottom) {
                            TileFocus(resources, set.focus, IconStyle.SoftGlass, Rect(Offset.Zero, size), dp, set.accent)
                                .draw(this, .22f)
                        }
                        val r = h * .29f
                        inset(center.x - r, center.y - r, size.width - center.x - r, size.height - center.y - r) {
                            if (active) drawSampleFolder() else drawGlyph(glyph, Color.White.copy(.84f))
                        }
                    }
                }
                frame.asAndroidBitmap().recycle()
            }
            if (output != null) File(output, "Sheet-" + (page + 1) + ".png").outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            sheet.recycle()
        }
    }

    @Test fun generalGlassKeepsTheRimIndependentOnLightBackgrounds() {
        val resources = RuntimeEnvironment.getApplication().resources
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val designs = listOf(LookSet.Ruby, LookSet.Aqua, LookSet.Onyx, LookSet.Tide, LookSet.Wisteria, LookSet.Ginkgo)
        val sheet = Bitmap.createBitmap(1280, 280 * designs.size, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(sheet)
        sheet.eraseColor(0xffe4eaf4.toInt())
        designs.forEachIndexed { i, set ->
            val shelf = Rect(0f, 0f, 900f, 94f)
            val gap = PlateClearance(0f, 0f)
            val (side, top, bottom) = set.outline.outsets(shelf.width, gap)
            val frame = bakePlateArtwork(resources, set.outline.artwork, PlateMaterial.Clear, shelf,
                gap, side, top, bottom, null).asAndroidBitmap()
            assertTrue(set.name, (frame.getPixel(frame.width / 2, (top + shelf.height / 2).toInt()) ushr 24) < 45)
            canvas.drawBitmap(frame, (sheet.width - frame.width) / 2f, i * 280 + (280 - frame.height) / 2f, null)
            frame.recycle()
        }
        if (output != null) File(output, "Glass.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        sheet.recycle()
    }

    @Test fun universalFinishesPickUpBothBrightAndDarkBackdrops() {
        val resources = RuntimeEnvironment.getApplication().resources
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val mixes = listOf(
            LookSet.Surge to PlateMaterial.Dew, LookSet.Peacock to PlateMaterial.Porcelain,
            LookSet.Plum to PlateMaterial.Sundown, LookSet.Orbit to PlateMaterial.Ink,
            LookSet.Nebula to PlateMaterial.Iris, LookSet.Manta to PlateMaterial.Whisky,
            LookSet.Magnolia to PlateMaterial.Quartz, LookSet.Speedway to PlateMaterial.Petrol,
            LookSet.Fan to PlateMaterial.Linen, LookSet.Koi to PlateMaterial.Sorbet,
            LookSet.Vinyl to PlateMaterial.Obsidian, LookSet.Delft to PlateMaterial.Rain,
        )
        mixes.chunked(6).forEachIndexed { page, batch ->
            val sheet = Bitmap.createBitmap(1920, 200 * batch.size, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(sheet)
            val wallpaper = Bitmap.createBitmap(24, 16, Bitmap.Config.ARGB_8888)
            val shelf = Rect(0f, 0f, 640f, 84f)
            val gap = PlateClearance(0f, 0f)
            for ((i, mix) in batch.withIndex()) {
                val (set, material) = mix
                val (side, top, bottom) = set.outline.outsets(shelf.width, gap)
                val samples = mutableSetOf<Int>()
                for ((column, color) in listOf(0xff132032, 0xffe6edf5).withIndex()) {
                    wallpaper.eraseColor(color.toInt())
                    val sample = PlateSample(wallpaper, IntSize(640, 84), shelf)
                    val frame = bakePlateArtwork(resources, set.outline.artwork, material, shelf,
                        gap, side, top, bottom, sample).asAndroidBitmap()
                    val center = frame.getPixel(frame.width / 2, (top + shelf.height / 2).toInt())
                    assertTrue(material.name, (center ushr 24) in material.opacity..254)
                    assertTrue(material.name, samples.add(center))
                    canvas.save()
                    canvas.translate(column * 960f, i * 200f)
                    canvas.clipRect(0, 0, 960, 200)
                    canvas.drawColor(color.toInt())
                    canvas.drawBitmap(frame, (960 - frame.width) / 2f, (200 - frame.height) / 2f, null)
                    canvas.restore()
                    frame.recycle()
                }
            }
            val name = if (page == 0) "Universal.png" else "Universal-${page + 1}.png"
            if (output != null) File(output, name).outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            wallpaper.recycle()
            sheet.recycle()
        }
    }

    // Keep the design's example glyph independent of the focus, like an installed app.
    private fun DrawScope.drawSampleFolder() {
        val d = size.minDimension / 72f
        val folder = Path().apply {
            moveTo(4*d, 52*d)
            lineTo(4*d, 20*d)
            quadraticTo(4*d, 14*d, 10*d, 14*d)
            lineTo(25*d, 14*d)
            lineTo(32*d, 21*d)
            lineTo(62*d, 21*d)
            quadraticTo(68*d, 21*d, 68*d, 27*d)
            lineTo(68*d, 52*d)
            quadraticTo(68*d, 59*d, 61*d, 59*d)
            lineTo(11*d, 59*d)
            quadraticTo(4*d, 59*d, 4*d, 52*d)
            close()
        }
        drawPath(folder, Color.White, style = Stroke(4.5f*d, join = StrokeJoin.Round))
    }

    @Test fun ornamentsProtectTheAppAndStayInTheFocusBudgetForEveryIcon() {
        val resources = RuntimeEnvironment.getApplication().resources
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val styles = listOf(IconStyle.SoftGlass, IconStyle.Rounded, IconStyle.Obsidian)
        val ornaments = LookSet.entries.filter { it.focus.ornament != 0 }
        val sheet = Bitmap.createBitmap(3 * 250, ornaments.size * 160, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(sheet)
        sheet.eraseColor(0xff111c30.toInt())
        for ((row, set) in ornaments.withIndex()) {
            for (icon in IconStyle.entries) for (width in listOf(104, 208, 352)) {
                val height = width * 9 / 16
                val w = width + 48
                val h = height + 48
                val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, Canvas(out.asImageBitmap()), Size(w.toFloat(), h.toFloat())) {
                    inset(24f) {
                        TileFocus(resources, set.focus, icon, Rect(Offset.Zero, size), 2f, set.accent).draw(this, .24f)
                    }
                }
                val label = "$set / $icon / $width"
                val pad = 24 - (2 * FocusFrameOutset.value).toInt()
                for (y in 0 until h) for (x in 0 until w) {
                    val core = kotlin.math.abs(x - w/2) < width/6 && kotlin.math.abs(y - h/2) < height/7
                    if (core || x < pad || y < pad || x >= w - pad || y >= h - pad) {
                        if (out.getPixel(x, y) != 0) throw AssertionError("$label at ($x, $y)")
                    }
                }
                assertTrue(label, (16..26).any { (out.getPixel(w/2, it) ushr 24) > 190 })
                if (width == 208 && icon in styles) {
                    canvas.drawBitmap(out, styles.indexOf(icon) * 250f - 3f, row * 160f - 2f, null)
                }
                out.recycle()
            }
        }
        if (output != null) File(output, "Focus-shapes.png").outputStream().use {
            sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        sheet.recycle()
    }

    @Test fun eachFocusStyleLoopsAndChangesAcrossItsCycle() {
        val resources = RuntimeEnvironment.getApplication().resources
        fun sample(set: LookSet, phase: Float): Bitmap {
            val out = Bitmap.createBitmap(230, 150, Bitmap.Config.ARGB_8888)
            CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, Canvas(out.asImageBitmap()), Size(230f, 150f)) {
                inset(20f) {
                    TileFocus(resources, set.focus, IconStyle.Rounded, Rect(Offset.Zero, size), 2f, set.accent).draw(this, phase)
                }
            }
            return out
        }
        for (set in LookSet.entries.distinctBy { it.focus }) {
            val start = sample(set, 0f)
            assertFalse(set.name, start.sameAs(sample(set, .43f)))
            assertTrue(set.name, start.sameAs(sample(set, 1f)))
        }
    }
}
