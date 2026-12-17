package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.unit.sp
import app.orchard.tv.settings.*
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.weather.WeatherKind
import app.orchard.tv.weather.WeatherNow
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.*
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
class SkyStyleTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun eachRecipePairsAndPersistsWithIndependentLocks() {
        val base = LookSelection.defaults().copy(clockStyle = 7, weatherStyle = 0)
        val original = ClockDisplay(large = true, date = false, scale = 183, shiftX = -30, shiftY = 19,
            weather = WeatherMode.Off)
        assertEquals(44, LookSet.entries.size)
        assertEquals(IconStyle.entries.size, IconStyle.entries.map { it.id }.distinct().size)
        val library = LookLibrary(RuntimeEnvironment.getApplication())
        library.options = StudioOptions(keepIcon = true)
        assertTrue(LookLibrary(RuntimeEnvironment.getApplication()).options.keepIcon)
        assertEquals(PlateOutline.entries.toSet(), SkyStyle.entries.map { it.outline }.toSet())
        assertEquals((14..57).toSet(), SkyStyle.entries.map { it.id }.toSet())
        for (set in LookSet.entries) {
            val paired = set.wearing(base)
            assertEquals(set.outline, paired.iconStyle.pairedOutline)
            assertEquals(paired.iconStyle, IconStyle.of(paired.iconStyle.id))
            assertEquals(base.iconStyle, library.options.combine(base, paired).iconStyle)
            assertEquals(paired.iconStyle, StudioOptions().combine(base, paired).iconStyle)
            assertEquals(set.sky.id, paired.clockStyle)
            assertEquals(set.sky.id, paired.weatherStyle)
            assertEquals(original.copy(style = set.sky.id, weatherStyle = set.sky.id), paired.display(original))
            assertEquals(paired, LookSelection.fromJson(paired.toJson()))
            assertEquals(7, StudioOptions(keepClock = true).combine(base, paired).clockStyle)
            assertEquals(0, StudioOptions(keepWeather = true).combine(base, paired).weatherStyle)
            assertEquals(7, base.withOutline(set.outline).clockStyle)
            assertEquals(0, base.withOutline(set.outline).weatherStyle)
        }
        assertNull(LookSelection.fromJson(base.toJson().put("weatherStyle", 8)))
        assertNull(LookSelection.fromJson(base.toJson().put("clockStyle", 58)))
        val legacy = base.toJson().apply { remove("clockStyle"); remove("weatherStyle") }
        val restored = requireNotNull(LookSelection.fromJson(legacy))
        assertEquals(AerialSettings.display.style, restored.clockStyle)
        assertEquals(AerialSettings.display.weatherStyle, restored.weatherStyle)
    }

    @Test fun railUsesCurrentTemperatureAndHandlesUnavailableRanges() {
        val now = WeatherNow(-3, WeatherKind.Clear, false, high = 1, low = -4)
        assertEquals(.2f, now.positionInDay()!!, .0001f)
        assertEquals(0f, now.copy(celsius = -7).positionInDay())
        assertEquals(1f, now.copy(celsius = 4).positionInDay())
        assertNull(now.copy(high = null).positionInDay())
        assertNull(now.copy(low = 1).positionInDay())
        assertNull(now.copy(low = 4).positionInDay())
    }

    @Test fun bannerExtractionKeepsLightLogoCentersAndRejectsBusyImages() {
        val source = Bitmap.createBitmap(240, 135, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        val paint = android.graphics.Paint()
        canvas.drawColor(-1)
        paint.color = 0xff751080.toInt()
        canvas.drawRect(65f, 12f, 175f, 122f, paint)
        paint.color = -1
        canvas.drawRect(72f, 19f, 168f, 115f, paint)
        val mark = checkNotNull(BannerMarks.isolate(source))
        assertEquals(0, mark.getPixel(15,50) ushr 24)
        assertEquals(-1, mark.getPixel(110,60))
        assertEquals(source.getPixel(68,60), mark.getPixel(68,60))
        canvas.drawColor(0xff20232d.toInt())
        canvas.drawRect(20f, 39f, 220f, 92f, paint)
        val dark = checkNotNull(BannerMarks.isolate(source))
        assertEquals(0, dark.getPixel(4,5) ushr 24)
        assertEquals(-1, dark.getPixel(45,60))
        canvas.drawRect(0f, 6f, 54f, 127f, paint)
        assertNull(BannerMarks.isolate(source))
    }

    @Test fun themedFacesHaveUniqueSurfacesAndClearCorners() {
        val rendered = mutableSetOf<Int>()
        val sheet = Bitmap.createBitmap(6 * 248, 6 * 150, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff263046.toInt())
        for ((index, set) in LookSet.entries.withIndex()) {
            val tile = Bitmap.createBitmap(220, 124, Bitmap.Config.ARGB_8888)
            TileFaceDrawing(null, 220, 124, IconStyle.paired(set.outline), 2f,
                RuntimeEnvironment.getApplication().resources).draw(Canvas(tile))
            val pixels = IntArray(220 * 124)
            tile.getPixels(pixels, 0, 220, 0, 0, 220, 124)
            assertEquals(0, pixels.first() ushr 24)
            assertEquals(255, tile.getPixel(110, 62) ushr 24)
            assertTrue(set.name, rendered.add(pixels.contentHashCode()))
            canvas.drawBitmap(tile, (index%6)*248f+14, (index/6)*150f+13, null)
            tile.recycle()
        }
        save(sheet, "Shells")
        sheet.recycle()
    }

    @Test fun detailAtDefaultScale() {
        val time = LocalDateTime.of(2026, 12, 16, 21, 37)
        val at = time.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val reading = WeatherNow(-3, WeatherKind.Clear, false, high = 1, low = -4, readAt = at)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                activity.get().setContent {
                    Column(Modifier.fillMaxSize().background(Brush.linearGradient(
                        listOf(Color(0xFF9FAEC9), Color(0xFFA6AEC3), Color(0xFF313F59)))),
                        verticalArrangement = Arrangement.SpaceEvenly) {
                        for (row in listOf(listOf(SkyStyle.Ruby, SkyStyle.Moon, SkyStyle.Crane),
                            listOf(SkyStyle.Chain, SkyStyle.Vinyl, SkyStyle.Plum),
                            listOf(SkyStyle.Koi, SkyStyle.Speedway, SkyStyle.Delft))) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                for (sky in row) {
                                    val display = ClockDisplay(style = sky.id, weatherStyle = sky.id, large = true,
                                        weather = WeatherMode.Detail)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        ClockDigits("21:37", sky.id, Type.Clock, sample = true)
                                        SkyReadout(display, time, Type.Clock.fontSize, true, { false },
                                            reading = reading, place = "石家庄")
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
            compose.mainClock.advanceTimeBy(350)
            for (text in listOf("-4°", "1°", "-3°", "12月16日  周三")) compose.onAllNodesWithText(text).assertCountEquals(9)
            compose.runOnIdle {
                val root = host.get().findViewById<android.view.View>(android.R.id.content)
                val frame = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(frame))
                save(frame, "Weather-100")
                frame.recycle()
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun realReadoutAtReferenceTime() {
        val time = LocalDateTime.of(2026, 12, 18, 20, 36)
        val reading = WeatherNow(18, WeatherKind.PartlyCloudy, false)
        val display = ClockDisplay(style = SkyStyle.Moon.id, weatherStyle = SkyStyle.Moon.id, large = true)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { activity ->
                activity.get().setContent {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(
                        listOf(Color(0xFF142657), Color(0xFF5066A0), Color(0xFF273569)))),
                        contentAlignment = Alignment.Center) {
                        Column {
                            ClockDigits("20:36", display.style, Type.Clock.copy(fontSize = 252.sp, color = Color.White), sample = true)
                            SkyReadout(display, time, 252.sp, false, { false }, reading = reading)
                        }
                    }
                }
                activity.windowFocusChanged(true)
            }
        }
        try {
            compose.mainClock.advanceTimeBy(350)
            compose.onAllNodesWithContentDescription("20:36").assertCountEquals(1)
            compose.onAllNodesWithText("18°").assertCountEquals(1)
            compose.onAllNodesWithText("12月18日  周五").assertCountEquals(1)
            compose.runOnIdle {
                val root = host.get().findViewById<android.view.View>(android.R.id.content)
                val frame = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(frame))
                save(frame, "Moon-2036")
                frame.recycle()
            }
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }

    @Test fun allWeatherConditionsRenderAndReturnToRest() {
        val res = RuntimeEnvironment.getApplication().resources
        val rows = (SkyStyle.entries.size + 1) / 2
        val sheet = Bitmap.createBitmap(1880, rows * 142, Bitmap.Config.ARGB_8888)
        val all = Canvas(sheet)
        all.drawColor(0xFF192844.toInt())
        val styleKeys = mutableSetOf<Int>()
        val silhouettes = mutableSetOf<Int>()
        for ((index, sky) in SkyStyle.entries.withIndex()) {
            val x = (index / rows) * 940f
            val y = (index % rows) * 142f
            all.save()
            all.translate(x + 12f, y + 27f)
            all.scale(1.18f, 1.18f)
            JewelDial(res, "20:36", sky.id, false, false).draw(all, 0, 1f)
            all.restore()
            val pen = android.graphics.Paint(1).apply {
                textSize = 24f
                color = 0xFFD4E0FF.toInt()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            all.drawText(res.getString(sky.outline.label), x + 445f, y + 79f, pen)
            for (kind in WeatherKind.entries) for (day in listOf(true, false)) {
                val art = WeatherArt(kind, day, sky, res)
                fun frame(phase: Float) = Bitmap.createBitmap((64 * art.aspect).toInt(), 64, Bitmap.Config.ARGB_8888)
                    .apply { art.draw(Canvas(this), phase) }
                val still = frame(0f)
                val end = frame(1f)
                assertTrue(sky.name + kind.name, still.sameAs(end))
                assertTrue((0 until still.width).any { still.getPixel(it, 32) ushr 24 > 100 })
                if (kind == WeatherKind.Clear && day) {
                    val pixels = IntArray(still.width * still.height)
                    still.getPixels(pixels, 0, still.width, 0, 0, still.width, still.height)
                    styleKeys.add(pixels.contentHashCode())
                    // Compare opaque silhouettes too. Changing the fill alone must not pass.
                    silhouettes.add(ByteArray(pixels.size) { if (pixels[it] ushr 24 > 100) 1 else 0 }.contentHashCode())
                }
                val column = when {
                    kind == WeatherKind.Clear && day -> 0
                    kind == WeatherKind.PartlyCloudy && !day -> 1
                    kind == WeatherKind.Rain && day -> 2
                    kind == WeatherKind.Snow && day -> 3
                    else -> -1
                }
                if (column >= 0) all.drawBitmap(still, x + 568 + 99 * column - still.width / 2, y + 39f, null)
                still.recycle()
                end.recycle()
            }
        }
        save(sheet, "Sky-${SkyStyle.entries.size}")
        assertEquals(44, styleKeys.size)
        assertTrue("Only ${silhouettes.size} distinct weather shapes", silhouettes.size >= 40)
        sheet.recycle()
    }

    private fun save(bitmap: Bitmap, name: String) {
        System.getenv("FASTTV_PLATE_PREVIEWS")?.let { folder ->
            File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
