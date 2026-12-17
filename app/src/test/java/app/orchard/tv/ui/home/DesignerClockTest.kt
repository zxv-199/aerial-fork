package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.Cover
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.wallpaper.clockFaces
import app.orchard.tv.wallpaper.Wallpapers
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi", application = android.app.Application::class)
class DesignerClockTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun inlaysMatchTheirShelfAndTimeChangesWithoutLosingTheMaterial() {
        val res = RuntimeEnvironment.getApplication().resources
        val faces = clockFaces.filter { it.first >= AerialSettings.CLOCK_STYLE_VEIL }
        val sheet = Bitmap.createBitmap(1640, faces.size * 262, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val clearance = PlateClearance(0f, 0f)
        faces.forEachIndexed { row, (style, label) ->
            val outline = PlateOutline.entries.single { it.label == label }
            val material = outline.matchingMaterial
            val art = outline.artwork
            val band = Rect(0f, 0f, 992f * (art.right - art.left), 96f)
            val (side, top, bottom) = outline.outsets(band.width, clearance)
            val rim = bakePlateArtwork(res, outline.artwork, material, band, clearance, side, top, bottom, null)
                .asAndroidBitmap()
            val y = row * 262f
            paint.shader = LinearGradient(0f, y, 0f, y + 262f, 0xFF253247.toInt(), 0xFF0E1521.toInt(),
                Shader.TileMode.CLAMP)
            canvas.drawRect(0f, y, sheet.width.toFloat(), y + 262f, paint)
            paint.shader = null
            paint.textSize = 32f
            paint.color = 0xFFD3DEEE.toInt()
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(res.getString(label), 294f, y + 223f, paint)
            canvas.drawBitmap(rim, 1090f - rim.width / 2, y + 131f - rim.height / 2, paint)
            rim.recycle()
            fun stamp(text: String): Bitmap {
                val bitmap = Bitmap.createBitmap(480, 130, Bitmap.Config.ARGB_8888)
                val face = JewelDial(res, text, style, dark = false, compact = false)
                val target = Canvas(bitmap)
                target.scale(480 / face.width, 130 / face.height)
                face.draw(target, 0, 1f)
                return bitmap
            }
            val morning = stamp("09:41")
            val evening = stamp("18:29")
            assertFalse(morning.sameAs(evening))
            // The centre ornament is independent of the hour and minute.
            val center = Bitmap.createBitmap(morning, 209, 0, 62, 130)
            val repeated = Bitmap.createBitmap(evening, 209, 0, 62, 130)
            assertTrue(outline.name, center.sameAs(repeated))
            assertTrue(outline.name, (0 until 130).any { center.getPixel(30, it) ushr 24 > 100 })
            center.recycle()
            repeated.recycle()
            canvas.drawBitmap(morning, 54f, y + 39f, paint)
            morning.recycle()
            evening.recycle()
        }
        System.getenv("FASTTV_PLATE_PREVIEWS")?.let { dir ->
            File(dir, "Matching-Clocks.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        sheet.recycle()
    }

    @Test fun everyNewDialRendersOnLightAndDarkPicturesAndHasAccessibleTime() {
        val app = RuntimeEnvironment.getApplication()
        assertEquals(AerialSettings.clockStyles.toList(), clockFaces.map { it.first }.sorted())
        val output = System.getenv("FASTTV_PLATE_PREVIEWS")
        val pages = clockFaces.filter { it.first >= AerialSettings.CLOCK_STYLE_LIQUID }.chunked(8)
        for ((page, faces) in pages.withIndex()) for (light in listOf(false, true)) {
            val cover = if (light) Cover.Coast else Cover.Ocean
            val picture = requireNotNull(Wallpapers.builtinPicture(app.resources, cover.id, 480, 270))
            val host = compose.runOnUiThread {
                Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                    activity.get().setContent {
                        Column {
                            faces.chunked(4).forEach { row ->
                                Row {
                                    row.forEach { (face, label) ->
                                        key(face) {
                                            Box(Modifier.size(240.dp, 270.dp), contentAlignment = Alignment.Center) {
                                                Image(picture.asImageBitmap(), null, Modifier.fillMaxSize(),
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                                Box(Modifier.fillMaxSize().background(
                                                    if (light) Color.White.copy(.65f) else Color.Black.copy(.36f)))
                                                val color = if (light) Color.Black else Color.White
                                                ClockDigits("09:41", face, Type.Clock.copy(fontSize = 73.sp, color = color), sample = true)
                                                ClockDigits("23:58", face, Type.Title.copy(fontSize = 21.sp, color = color),
                                                    Modifier.align(Alignment.TopCenter).padding(top = 24.dp), sample = true)
                                                BasicText(stringResource(label), Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                                                    style = Type.Title.copy(color = color))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    activity.windowFocusChanged(true)
                }
            }
            try {
                compose.mainClock.advanceTimeBy(400)
                compose.onAllNodesWithContentDescription("09:41").assertCountEquals(faces.size)
                compose.onAllNodesWithContentDescription("23:58").assertCountEquals(faces.size)
                compose.runOnIdle {
                    val root = host.get().findViewById<android.view.View>(android.R.id.content)
                    val frame = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                    root.draw(Canvas(frame))
                    val regions = faces.indices.map { index ->
                        Bitmap.createBitmap(frame, index % 4 * frame.width / 4, index / 4 * frame.height / 2 + frame.height / 6,
                            frame.width / 4, frame.height / 6)
                    }
                    for (i in regions.indices) for (k in 0 until i) assertFalse(regions[i].sameAs(regions[k]))
                    if (output != null) File(output, "Dials-" + cover.name + "-$page.png").outputStream().use {
                        frame.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                    regions.forEach { it.recycle() }
                    frame.recycle()
                }
            } finally {
                compose.runOnUiThread { host.close() }
                picture.recycle()
            }
        }
    }
}
