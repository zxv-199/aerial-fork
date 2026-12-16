package app.orchard.tv.settings

import android.content.Context
import app.orchard.tv.wallpaper.Wallpapers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class EditionsTest {
    @Test fun dockLabelsAreIndependentByEditionAndSurviveReload() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        for (mode in 0..3) {
            Editions.choose(Edition.Coast)
            AerialSettings.chooseAppNameMode(mode)
            Editions.choose(Edition.Pine)
            AerialSettings.chooseShowAllNames(true)
            assertEquals(AerialSettings.APP_NAMES_ALL, AerialSettings.appNameMode)
            Editions.choose(Edition.Coast)
            AerialSettings.reload(app)
            assertEquals(mode, AerialSettings.appNameMode)
            assertEquals(mode == AerialSettings.APP_NAMES_ALL, AerialSettings.showAllNames)
        }
    }

    @Test fun idleContentAndTimerStayTogetherAcrossSwitchesAndRestart() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        Editions.choose(Edition.Coast)
        SofaSettings.chooseIdle(30)
        SofaSettings.chooseIdleDisplay(IdleDisplay.Info)
        Editions.choose(Edition.Pine)
        assertEquals(IdleDisplay.Time, SofaSettings.idleDisplay)
        SofaSettings.chooseIdleDisplay(IdleDisplay.Wallpaper)
        Editions.choose(Edition.Coast)
        AerialSettings.reload(app)
        assertEquals(30, SofaSettings.idle)
        assertEquals(IdleDisplay.Info, SofaSettings.idleDisplay)
    }

    @Test fun previousWallpaperOnlyTimersSurviveUpgradeAndReactivation() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        val prefs = app.getSharedPreferences("idle_legacy_test", Context.MODE_PRIVATE)
        prefs.edit().putInt("idle_wallpaper", 60).apply()
        SofaSettings.init(prefs)
        assertEquals(IdleDisplay.Wallpaper, SofaSettings.idleDisplay)
        SofaSettings.chooseIdle(0)
        SofaSettings.init(prefs)
        SofaSettings.chooseIdle(15)
        assertEquals(IdleDisplay.Wallpaper, SofaSettings.idleDisplay)
    }

    @Test fun idleClockRespectsPlacementAndNeverMutatesHome() {
        val home = ClockDisplay(side = AerialSettings.CLOCK_RIGHT, large = true, shiftY = 32,
            date = false, weather = WeatherMode.Detail, scale = 134)
        assertNull(IdleDisplay.Wallpaper.readout(home))
        assertEquals(home.copy(date = true, weather = WeatherMode.Off), IdleDisplay.Time.readout(home))
        assertEquals(home.copy(date = true), IdleDisplay.Info.readout(home))
        val hidden = ClockDisplay(side = AerialSettings.CLOCK_OFF, weather = WeatherMode.Off)
        val readout = requireNotNull(IdleDisplay.Info.readout(hidden))
        assertTrue(readout.on && readout.large && readout.showWeather)
        assertTrue(!hidden.on && !hidden.showWeather)
    }

    @Test fun clockPreviewDoesNotWriteUntilApplyAndIsScopedToOneEdition() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        Editions.choose(Edition.Pine)
        val initial = AerialSettings.display
        val session = ClockSession(initial)
        val chosen = initial.copy(date = false, opacity = 60, status = StatusMode.Custom,
            speed = true, weather = WeatherMode.Icon, style = AerialSettings.CLOCK_STYLE_FLIP)
        session.browse(chosen)
        assertEquals(initial, session.selected)
        session.select(chosen)
        session.browse(initial)
        assertEquals(initial, AerialSettings.display)
        AerialSettings.applyDisplay(session.selected)
        Editions.choose(Edition.Coast)
        assertEquals(ClockDisplay.defaults(Edition.Coast).style, AerialSettings.clockStyle)
        Editions.choose(Edition.Pine)
        AerialSettings.reload(app)
        assertEquals(chosen, AerialSettings.display)
    }

    @Test fun clockGeometryClampsResetsAndRestoresForItsEdition() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        Editions.choose(Edition.Coast)
        val initial = AerialSettings.display
        val session = ClockSession(initial.anchored(AerialSettings.CLOCK_CENTER))
        session.adjust(ClockAdjustment.Size)
        session.resize(-400)
        assertEquals(60, session.preview.scale)
        session.resize(400)
        assertEquals(200, session.preview.scale)
        session.adjust(ClockAdjustment.Move)
        session.travel = ClockTravel(-80..100, -15..42)
        session.move(120, -16)
        assertEquals(100, session.preview.shiftX)
        assertEquals(-15, session.preview.shiftY)
        session.adjust(null)
        assertEquals(initial, AerialSettings.display)
        AerialSettings.applyDisplay(session.selected)
        Editions.choose(Edition.Pine)
        assertEquals(0, AerialSettings.display.shiftX)
        Editions.choose(Edition.Coast)
        AerialSettings.reload(app)
        assertEquals(session.selected, AerialSettings.display)
        session.resetGeometry()
        assertEquals(initial, session.selected)
    }

    @Test fun classicChangesDoNotOverrideTheOtherEditionDefaults() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        Editions.choose(Edition.Classic)
        AerialSettings.applyDisplay(AerialSettings.display.copy(style = AerialSettings.CLOCK_STYLE_FLIP, date = false))
        Editions.choose(Edition.Pine)
        assertEquals(AerialSettings.CLOCK_STYLE_INK, AerialSettings.clockStyle)
        assertTrue(AerialSettings.display.date)
    }

    @Test fun legacyWeatherAndStatusAreRetainedAndUnknownModesFallBack() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("legacy_clock", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("show_weather", false).putBoolean("show_rate", true)
            .putBoolean("status_detailed_v2", false).putInt("clock_opacity", 500)
            .putString("status_mode", "future").putInt("clock_side", AerialSettings.CLOCK_OFF).commit()
        Editions.init(prefs)
        val display = ClockDisplay.read(prefs)
        assertEquals(StatusMode.Custom, display.status)
        assertEquals(WeatherMode.Off, display.weather)
        assertEquals(100, display.opacity)
        assertTrue(!display.on && display.detail(display.speed) && !display.detail(display.memory))
    }

    @Test fun cycleRestoresClassicAndEachStyleKeepsItsOwnPreferences() {
        val context = RuntimeEnvironment.getApplication()
        AerialSettings.init(context)
        val original = LookSelection.capture()
        val background = Wallpapers.selectedId
        val prefs = context.getSharedPreferences("design_test", Context.MODE_PRIVATE)
        Editions.init(prefs)
        assertEquals(Edition.Classic, Editions.current)
        for (style in listOf(Edition.Coast, Edition.Ocean, Edition.Pine, Edition.Silk)) {
            Editions.choose(Editions.current.next())
            assertEquals(style, Editions.current)
            assertEquals(style, Editions.nativeDock)
            assertEquals(style.defaultWallpaper, Wallpapers.selectedId)
            assertEquals(style.tint, Editions.tint)
            assertEquals(if (style.light) 1 else 0, Editions.mode)
            val live = LookSelection.capture()
            assertEquals(live, LookSelection.fromJson(live.toJson()))
            assertNull(live.withOutline(PlateOutline.Frost).dock)
            Editions.chooseOpacity(40 + style.ordinal)
            Editions.chooseMode(2)
        }
        Editions.init(prefs)
        assertEquals(Edition.Silk, Editions.current)
        Editions.choose(Editions.current.next())
        assertEquals(Edition.Classic, Editions.current)
        assertEquals(original, LookSelection.capture())
        assertEquals(background, Wallpapers.selectedId)
        Editions.choose(Edition.Coast)
        Editions.chooseDock(Edition.Coast, IconStyle.Rounded)
        Editions.init(prefs)
        assertEquals(IconStyle.Rounded, LookSelection.capture().iconStyle)
        Editions.chooseDock(null)
        Editions.chooseWallpaper(null)
        Editions.init(prefs)
        assertNull(Editions.nativeDock)
        assertEquals(background, Wallpapers.selectedId)
        assertEquals(41, Editions.opacity)
        assertEquals(2, Editions.mode)
        Editions.choose(Edition.Pine)
        assertEquals(43, Editions.opacity)
        assertEquals(Edition.Pine, Editions.nativeDock)
        assertEquals(Cover.Pine.id, Wallpapers.selectedId)
    }

    @Test fun themedOrderAndRoundCornersDoNotRewriteTheClassicLayout() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("design_order", Context.MODE_PRIVATE)
        prefs.edit().putString("control_shortcuts", PanelShortcut.defaults.joinToString(",") { it.name }).commit()
        SofaSettings.init(prefs)
        Editions.choose(Edition.Coast)
        assertEquals(PanelShortcut.Looks, SofaSettings.panelOrder.first())
        assertEquals(IconStyle.SoftGlass, Editions.nativeIcon)
        SofaSettings.chooseShortcut(0, PanelShortcut.Network)
        SofaSettings.init(prefs)
        assertEquals(PanelShortcut.Network, SofaSettings.panelOrder.first())
        Editions.choose(Edition.Classic)
        assertEquals(PanelShortcut.defaults, SofaSettings.panelOrder)
        assertNull(Editions.nativeIcon)
    }

    @Test fun changesStayInTheirEditionAcrossSwitchesAndRestart() {
        val app = RuntimeEnvironment.getApplication()
        AerialSettings.init(app)
        val classic = LookSelection.capture()
        val original = Wallpapers.selectedId
        val size = AerialSettings.iconSizePercent
        Editions.choose(Edition.Coast)
        val lake = LookSelection.capture().withOutline(PlateOutline.Butterfly)
            .copy(focusStyle = FocusStyle.TwinComet, iconStyle = IconStyle.Enamel)
        lake.apply()
        Editions.chooseWallpaper(Cover.Dawn.id)
        AerialSettings.chooseIconSize(83)
        SofaSettings.chooseShortcut(0, PanelShortcut.Network)
        for (style in listOf(Edition.Ocean, Edition.Pine, Edition.Silk)) {
            Editions.choose(style)
            assertEquals(style.defaultWallpaper, Wallpapers.selectedId)
            assertEquals(style, LookSelection.capture().dock)
            assertEquals(size, AerialSettings.iconSizePercent)
            assertEquals(PanelShortcut.Looks, SofaSettings.panelOrder.first())
        }
        Editions.choose(Edition.Coast)
        AerialSettings.reload(app)
        assertEquals(lake, LookSelection.capture())
        assertEquals(Cover.Dawn.id, Wallpapers.selectedId)
        assertEquals(83, AerialSettings.iconSizePercent)
        assertEquals(PanelShortcut.Network, SofaSettings.panelOrder.first())
        Editions.choose(Edition.Classic)
        assertEquals(size, AerialSettings.iconSizePercent)
        assertEquals(original, Wallpapers.selectedId)
        assertEquals(classic, LookSelection.capture())
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun wallpaperCoversHaveStableDistinctKeysAndResolvableArt() {
        val covers = Cover.entries
        assertEquals(covers.size, covers.map { it.id }.toSet().size)
        assertEquals(Cover.desktop, Edition.entries.mapNotNull { it.defaultWallpaper }.toSet())
        for (cover in covers) {
            assertEquals(cover, Cover.find(cover.id))
            assertTrue(cover.cell in -1..15)
            val resources = RuntimeEnvironment.getApplication().resources
            val bitmap = requireNotNull(Wallpapers.builtinPicture(resources, cover.id, 320, 180))
            assertEquals(320, bitmap.width)
            assertEquals(180, bitmap.height)
            bitmap.recycle()
        }
        assertEquals(Edition.Classic, Edition.from("unknown"))
    }
}
