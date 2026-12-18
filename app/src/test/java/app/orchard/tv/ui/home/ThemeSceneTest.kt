package app.orchard.tv.ui.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.Atmosphere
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
class ThemeSceneTest {
    @Test fun manualAndForecastAreIndependent() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        assertEquals(Atmosphere.Off, AerialSettings.atmosphere)
        assertTrue(AerialSettings.themeLink)
        assertEquals(50, Atmosphere.power(110))
        assertEquals(Atmosphere.Off, Atmosphere.of("future"))
        for (mode in Atmosphere.entries) {
            AerialSettings.chooseAtmosphere(mode)
            AerialSettings.chooseAtmospherePower(75)
            AerialSettings.chooseThemeLink(false)
            AerialSettings.reload(app)
            assertFalse(AerialSettings.themeLink)
            assertEquals(mode, AerialSettings.atmosphere)
            assertEquals(75, AerialSettings.atmospherePower)
            if (mode != Atmosphere.Weather) for (kind in WeatherKind.entries) assertEquals(mode, mode.resolve(kind, true))
        }
        with(Atmosphere.Weather) {
            assertEquals(Atmosphere.Off, resolve(null, false))
            assertEquals(Atmosphere.Rays, resolve(WeatherKind.Clear, true))
            assertEquals(Atmosphere.Stars, resolve(WeatherKind.Clear, false))
            assertEquals(Atmosphere.Breeze, resolve(WeatherKind.Cloudy, true))
            assertEquals(Atmosphere.Breeze, resolve(WeatherKind.Fog, true))
            assertEquals(Atmosphere.Rain, resolve(WeatherKind.Rain, true))
            assertEquals(Atmosphere.Storm, resolve(WeatherKind.Thunder, true))
            assertEquals(Atmosphere.Off, Atmosphere.of("water"))
            assertEquals(8, Atmosphere.entries.size)
            assertEquals(Atmosphere.Snow, resolve(WeatherKind.Snow, true))
        }
        for (key in listOf("theme_link", "atmosphere", "atmosphere_power")) assertTrue(DesktopSnapshot.allowed("settings", key))
    }

    @Test fun snowIntensityChangesSizeAsWellAsDensity() {
        for (depth in listOf(0f, .18f, .45f, .73f, 1f)) {
            val sizes = (1..4).map { snowRadius(depth, smooth((depth - .68f) / .31f), it / 4f) }
            assertTrue(sizes.zipWithNext().all { (small, large) -> large > small })
            assertTrue(sizes.last() < 15f)
        }
    }

    @Test fun sixLiveWallpapersAtAllStrengths() {
        val a = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val b = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        for (mode in Atmosphere.entries.drop(2)) for (level in 25..100 step 25) {
            val layer = AtmospherePainter(mode, level, null)
            a.eraseColor(0); b.eraseColor(0)
            layer.render(Canvas(a), 960f, 540f, 3780000000L)
            layer.render(Canvas(b), 960f, 540f, 4570000000L)
            assertFalse("$mode $level", a.sameAs(b))
            val photo = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
            val wash = android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, 130f, 80f, 0xFF213650.toInt(),
                    0xFF95A1B5.toInt(), android.graphics.Shader.TileMode.MIRROR)
            }
            Canvas(photo).drawPaint(wash)
            val original = photo.copy(Bitmap.Config.ARGB_8888, false)
            val still = AtmospherePainter(mode, level, photo.asImageBitmap())
            val out = Canvas(a)
            out.drawBitmap(photo, 0f, 0f, null)
            still.render(out, 960f, 540f, 42_000_000_000_000L)
            assertTrue(photo.sameAs(original))
            assertFalse(a.sameAs(original))
            assertEquals(1, out.saveCount)
            System.getenv("FASTTV_SCENE_TEST_DIR")?.let { dir ->
                java.io.File(dir, "weather-${mode.name}-$level.png").outputStream().use {
                    a.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        }
    }

    @Test fun gentleRainHasSeparateQuietLoopsWithNoThunder() {
        val app = RuntimeEnvironment.getApplication()
        val ids = mutableSetOf<Int>()
        for (storm in listOf(false, true)) {
            var lastGain = 0f
            for (level in RainLevel.entries) {
                val id = level.rainLoop(storm)
                assertTrue(ids.add(id))
                app.resources.openRawResource(id).use {
                    val header = ByteArray(4)
                    assertEquals(4, it.read(header))
                    assertEquals("OggS", String(header, Charsets.US_ASCII))
                }
                assertTrue(level.rainGain(storm) > lastGain)
                lastGain = level.rainGain(storm)
                assertTrue(level.rainGain(false) < level.rainGain(true))
                assertTrue(level.rainGain(true) <= .25f)
            }
        }
    }

    @Test fun fourRainLevelsSeparateMotionDensityAndAudio() {
        var previous: RainLevel? = null
        for (percent in 25..100 step 25) {
            val level = RainLevel.at(percent / 100f)
            assertSame(level, AtmospherePainter(Atmosphere.Rain, percent, null).rainLevel)
            assertSame(level, AtmospherePainter(Atmosphere.Storm, percent, null).rainLevel)
            assertNull(AtmospherePainter(Atmosphere.Snow, percent, null).rainLevel)
            previous?.let {
                assertTrue(level.density > it.density && level.velocity > it.velocity)
                assertTrue(level.tracks > it.tracks && level.quietGain > it.quietGain && level.stormGain > it.stormGain)
            }
            assertTrue(level.tracks > 12 + 43 * percent / 100)
            assertTrue(level.density < .22f + .78f * percent / 100 && level.velocity < 1f)
            previous = level
        }
    }

    @Test fun lightningPrecedesOneThunderAndStopsAfterMissedFrames() {
        val a = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val sky = StormSky(.75f)
        val c = Canvas(a)
        sky.draw(c, 2000, 1f)
        assertEquals(0, a.getPixel(480, 20))
        sky.draw(c, 2880, 1f)
        assertTrue((20..930 step 10).any { a.getPixel(it, 20) != 0 })
        val sound = (0L..11000L step 16L).filter { sky.tick(it) }
        assertEquals(1, sound.size)
        assertTrue(sound.first() in 3770L..5450L)
        assertFalse(sky.tick(sound.first()))
        assertFalse(sky.tick(600_000L))
        assertFalse(sky.tick(600_016L))
        assertTrue((601_800L..604_500L step 16L).count { sky.tick(it) } == 1)
        assertTrue(AtmospherePainter(Atmosphere.Rain, 100, null).storm == null)
        assertTrue(AtmospherePainter(Atmosphere.Storm, 100, null).precipitation)
    }

    @Test fun largeRainBatchesKeepTheirCoverageAcrossBufferBoundaries() {
        val out = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val lines = RainStreaks()
        repeat(1025) { i ->
            val x = when (i) { 0 -> 10f; 512 -> 20f; 1024 -> 30f; else -> 50f }
            lines.add(c, x, 10f, x, 50f, 3f, 0x80C0E0FF.toInt(), 1f)
        }
        lines.flush(c)
        for (x in listOf(10, 20, 30)) {
            val pixel = out.getPixel(x, 20)
            assertTrue((pixel ushr 24) in 125..131)
            assertTrue((pixel and 255) > 245)
        }
        val atlas = Bitmap.createBitmap(192, 64, Bitmap.Config.ARGB_8888)
        atlas.eraseColor(0xFF31BAE0.toInt())
        val beads = RainSprites(atlas)
        repeat(577) { beads.add(c, if (it == 576) 50f else 10f, 75f, 4f, 4f, 255, it % 3) }
        beads.flush(c)
        assertEquals(atlas.getPixel(4, 4), out.getPixel(50, 75))
        out.eraseColor(0)
        beads.flush(c)
        lines.flush(c)
        assertEquals(0, out.getPixel(50, 75))
        assertEquals(0, out.getPixel(20, 20))
    }

    @Test fun snowCannotGrowWithoutLandings() {
        val track = RimTrack(IntArray(80 * 20) { -1 }, 80, 20, 0, Rect(.2f, .1f, .8f, .9f))
        val surface = WeatherSurface(Rect(100f, 410f, 860f, 480f), IntSize(960, 540), track, PlateOutline.Chain)
        for (level in 1..4) {
            val snow = SnowPack(surface, level / 4f)
            fun total() = (100..860).sumOf { snow.depth(it.toFloat()).toDouble() }
            repeat(600) { snow.advance(.05f) }
            assertEquals(0.0, total(), 0.0)
            snow.settle(480f, 2.5f, .1f)
            val first = total()
            assertTrue(first > 0.0)
            assertTrue(snow.depth(480f) > 0f)
            assertEquals(0f, snow.depth(460f), 0f)
            repeat(400) { snow.advance(.05f) }
            assertTrue(total() <= first + .01)
            val before = snow.depth(480f)
            snow.settle(480f, 1.5f, -.22f)
            assertTrue(snow.depth(480f) > before)
            repeat(50) { snow.settle(480f, 6f, -.22f) }
            assertTrue(snow.depth(480f) < 18f)
        }
    }

    @Test fun precipitationHitsOnceAndPassesThroughGaps() {
        val pixels = IntArray(100 * 50)
        for (y in 10..35) for (x in 10..90) pixels[y * 100 + x] = -1
        pixels[155] = 0x0AFFFFFF
        val track = RimTrack(pixels, 100, 50, 0, Rect(.1f, .3f, .9f, .6f))
        val edge = WeatherSurface(Rect(300f, 800f, 1500f, 1000f), IntSize(1920, 1080), track, PlateOutline.Chain)
        assertEquals(420f, edge.y(480f), 1f)
        assertEquals(472f, edge.y(480f, true), 1f)
        assertTrue(edge.y(165f).isNaN())
        for (rain in listOf(null, RainGlass(.5f, null, 100))) {
            val physics = RimPrecipitation(edge, .5f, rain, 3)
            val c = Canvas(Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888))
            fun hit(y: Float, x: Float = 480f) = physics.intercept(0, x, y, 2f, .2f)
            physics.advance(0L, 1f)
            assertFalse(hit(400f))
            physics.advance(16_000_000L, 1f)
            assertTrue(hit(421f))
            assertTrue(hit(516f))
            assertFalse(hit(35f))
            assertFalse(hit(428f, 165f))
            assertFalse(hit(500f))
            for (i in 1..120) {
                physics.advance(i * 65_000_000L, 1f)
                if (i % 9 == 0) physics.draw(c)
            }
            assertEquals(1, c.saveCount)
        }
    }

    @Test fun allOutlinesCollectWeatherAtTheActualDockScale() {
        val resources = RuntimeEnvironment.getApplication().resources
        val canvasSize = IntSize(960, 540)
        val picture = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val c = Canvas(picture)
        for (outline in PlateOutline.entries) {
            val m = GridMetrics(960.dp, 540.dp, 6, false, false, true, 6, outline)
            val row = m.shelfPlate
            val zoom = m.shelfZoom(100)
            val shelf = Rect(zoom.x(row.left).value, zoom.y(row.top).value, zoom.x(row.right).value, zoom.y(row.bottom).value)
            val pad = PlateClearance(m.clearanceH.value * zoom.scale, m.clearanceV.value * zoom.scale)
            val (dx, up, down) = outline.outsets(shelf.width, pad, shelf.height)
            val frame = Rect(shelf.left - dx, shelf.top - up, shelf.right + dx, shelf.bottom + down)
            val image = bakePlateArtwork(resources, outline.artwork, outline.matchingMaterial, shelf, pad, dx, up, down, null)
            val inset = (dx + pad.horizontal) / frame.width
            val shift = outline.artwork.shift * (1 - 2 * inset)
            val track = plateSpill(image, Rect(inset + shift, (up + pad.vertical) / frame.height,
                1f - inset + shift, 1 - (down + pad.vertical) / frame.height), .5f).second
            val live = outline.artwork.rail?.let {
                LiveRail(it, outline.matchingMaterial, Finish(), RailRow.sample(shelf.width, shelf.height), dx / shelf.width)
            }
            val surface = WeatherSurface(if (live == null) frame else shelf, canvasSize, track, outline, live)
            val valid = (100..900 step 10).count {
                val x = frame.left + it * .001f * frame.width
                val y = surface.y(x)
                y in (frame.top - 16f)..(frame.bottom + 16f) && surface.y(x, true) >= y
            }
            assertTrue("$outline: $valid", valid > 58)
            for (mode in listOf(Atmosphere.Snow, Atmosphere.Rain, Atmosphere.Storm)) {
                val layer = AtmospherePainter(mode, 75, null)
                layer.surface = surface
                for (i in 0..5) {
                    picture.eraseColor(0xFF32384C.toInt())
                    if (live == null) c.drawBitmap(image.asAndroidBitmap(), frame.left, frame.top, null)
                    else live.draw(c, shelf, 1, 0f, 1f)
                    layer.render(c, 960f, 540f, i * 950_000_000L)
                }
                assertEquals(1, c.saveCount)
                System.getenv("FASTTV_SCENE_TEST_DIR")?.let { dir ->
                    java.io.File(dir, "rim-$mode-$outline.png").outputStream().use {
                        picture.compress(Bitmap.CompressFormat.PNG, 95, it)
                    }
                }
            }
            image.asAndroidBitmap().recycle()
        }
    }

    @Test fun allTenScenesMoveWithoutChangingTheirRestingImage() {
        val resources = RuntimeEnvironment.getApplication().resources
        val targets = SkyStyle.entries.filter { it.sceneMs > 0 }
        assertEquals(10, targets.size)
        val bitmap = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        val start = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
        for (sky in targets) {
            val m = GridMetrics(960.dp, 540.dp, 6, false, false, true, 6, sky.outline)
            val r = m.shelfPlate
            val zoom = m.shelfZoom(100)
            val shelf = Rect(zoom.x(r.left).value, zoom.y(r.top).value, zoom.x(r.right).value, zoom.y(r.bottom).value)
            val pad = PlateClearance(m.clearanceH.value * zoom.scale, m.clearanceV.value * zoom.scale)
            val (dx, up, down) = sky.outline.outsets(shelf.width, pad, shelf.height)
            val frame = Rect(shelf.left - dx, shelf.top - up, shelf.right + dx, shelf.bottom + down)
            val image = bakePlateArtwork(resources, sky.outline.artwork, sky.outline.matchingMaterial,
                shelf, pad, dx, up, down, null)
            val track = plateSpill(image, Rect(.12f, (up + pad.vertical) / frame.height, .88f,
                1 - (down + pad.vertical) / frame.height), .5f).second
            val phase = mutableStateOf(0f)
            val scene = ThemeScene(SkyCraft(resources, sky), phase, 1, FloatArray(6) { (it + .5f) / 6 })
            scene.place(Rect(38f, 58f, 322f, 134f))
            val actor = SceneActor(scene, image, track, frame, shelf)
            val painter = JewelDial(resources, "20:36", sky.id, false, false)
            fun render(target: Bitmap, t: Float) {
                phase.value = t
                target.eraseColor(0xFF32384C.toInt())
                val canvas = Canvas(target)
                actor.drawBase(canvas) {
                    canvas.drawBitmap(image.asAndroidBitmap(), frame.left, frame.top, null)
                }
                actor.paint(canvas)
                canvas.save()
                canvas.translate(38f, 58f)
                painter.drawFace(canvas)
                scene.dial(canvas, painter)
                canvas.restore()
                assertEquals(1, canvas.saveCount)
            }
            render(start, 0f)
            var changes = 0
            for (i in 1..19) {
                render(bitmap, i / 20f)
                if (!start.sameAs(bitmap)) changes++
                System.getenv("FASTTV_SCENE_TEST_DIR")?.let { dir ->
                    java.io.File(dir, "motion-${sky.name}-$i.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
            }
            assertTrue(sky.name, changes > 9)
            render(bitmap, 1f)
            assertTrue(sky.name, start.sameAs(bitmap))
        }
    }
}
