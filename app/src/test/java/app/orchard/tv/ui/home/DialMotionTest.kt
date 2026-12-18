package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.DesktopSnapshot
import app.orchard.tv.settings.SkyMotion
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.weather.WeatherKind
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = android.app.Application::class)
class DialMotionTest {
    private val resources get() = RuntimeEnvironment.getApplication().resources

    @Test fun preferencesAreIndependentAndSurviveStyleChanges() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        assertEquals(SkyMotion.Continuous, AerialSettings.clockMotion)
        assertEquals(SkyMotion.Continuous, AerialSettings.weatherMotion)
        for (clock in SkyMotion.entries) for (weather in SkyMotion.entries) {
            AerialSettings.chooseClockMotion(clock)
            AerialSettings.chooseWeatherMotion(weather)
            AerialSettings.chooseClockStyle(SkyStyle.Butterfly.id)
            AerialSettings.reload(app)
            assertEquals(clock, AerialSettings.clockMotion)
            assertEquals(weather, AerialSettings.weatherMotion)
        }
        assertTrue(DesktopSnapshot.allowed("settings", "clock_motion_mode"))
        assertTrue(DesktopSnapshot.allowed("settings", "weather_motion_mode"))
    }

    @Test fun allThemesMoveAndLandOnTheOriginalFace() {
        val start = Bitmap.createBitmap(584, 168, Bitmap.Config.ARGB_8888)
        val frame = Bitmap.createBitmap(start.width, start.height, start.config!!)
        for (sky in SkyStyle.entries) {
            val dial = JewelDial(resources, "20:36", sky.id, false, false)
            fun render(bitmap: Bitmap, progress: Float) {
                bitmap.eraseColor(0)
                val c = Canvas(bitmap)
                c.translate(8f, 8f)
                c.scale(2f, 2f)
                dial.draw(c, 0, progress)
                assertEquals(sky.name, 1, c.saveCount)
            }
            render(start, 0f)
            var changed = 0
            for (i in 1..19) {
                render(frame, i / 20f)
                if (!frame.sameAs(start)) changed++
            }
            assertTrue(sky.name + " stays still", changed >= 10)
            render(frame, 1f)
            assertTrue(sky.name + " changed at rest", frame.sameAs(start))
        }
    }

    @Test fun butterflyVisitsBothEndsAndKeepsTimeLegible() {
        val dial = JewelDial(resources, "11:11", SkyStyle.Butterfly.id, true, false)
        val layer = Bitmap.createBitmap(284, 76, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(284 * 76)
        val visited = mutableSetOf<Int>()
        for (frame in 1..99) {
            layer.eraseColor(0)
            dial.drawAccent(Canvas(layer), frame / 100f)
            layer.getPixels(pixels, 0, 284, 0, 0, 284, 76)
            if (frame in 19..58) {
                for (y in listOf(27, 49)) assertTrue(pixels[284 * y + 142] ushr 24 > 120)
            }
            pixels.forEachIndexed { i, color ->
                if (color ushr 24 > 135) {
                    val x = i % 284
                    val y = i / 284
                    if (x < 26) visited.add(0)
                    if (x > 258) visited.add(1)
                    if (y < 10) visited.add(2)
                    if (y > 66) visited.add(3)
                }
            }
        }
        assertEquals(setOf(0, 1, 2, 3), visited)
    }

    @Test fun weatherMovesInBothDayAndNightAndResets() {
        val a = Bitmap.createBitmap(112, 64, Bitmap.Config.ARGB_8888)
        val b = Bitmap.createBitmap(a.width, a.height, a.config!!)
        for (sky in SkyStyle.entries) for (day in listOf(false, true)) for (kind in WeatherKind.entries) {
            val art = WeatherArt(kind, day, sky, resources)
            a.eraseColor(0)
            b.eraseColor(0)
            art.draw(Canvas(a), 0f)
            art.draw(Canvas(b), .19f)
            assertFalse(sky.name + kind.name + day, a.sameAs(b))
            b.eraseColor(0)
            art.draw(Canvas(b), 1f)
            assertTrue(sky.name + kind.name + day, a.sameAs(b))
        }
    }
}
