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
            assertEquals(style.covers.first().id, Wallpapers.selectedId)
            assertEquals(style.tint, Editions.tint)
            assertEquals(if (style.light) 1 else 0, Editions.mode)
            val live = LookSelection.capture()
            assertEquals(live, LookSelection.fromJson(live.toJson()))
            assertNull(live.withOutline(PlateOutline.Glacier).dock)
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
        assertEquals(PanelShortcut.Personalize, SofaSettings.panelOrder.first())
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
        val lake = LookSelection.capture().withOutline(PlateOutline.Wisteria)
            .copy(focusStyle = FocusStyle.Ribbons, iconStyle = IconStyle.Enamel)
        lake.apply()
        Editions.chooseWallpaper(Cover.Dawn.id)
        AerialSettings.chooseIconSize(83)
        SofaSettings.chooseShortcut(0, PanelShortcut.Network)
        for (style in listOf(Edition.Ocean, Edition.Pine, Edition.Silk)) {
            Editions.choose(style)
            assertEquals(style.covers.first().id, Wallpapers.selectedId)
            assertEquals(style, LookSelection.capture().dock)
            assertEquals(size, AerialSettings.iconSizePercent)
            assertEquals(PanelShortcut.Personalize, SofaSettings.panelOrder.first())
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
    @Test fun featuredSetsHaveStableDistinctKeysAndResolvableArt() {
        val covers = Edition.entries.flatMap { it.covers }.distinct()
        assertEquals(Cover.entries.size, covers.size)
        assertEquals(covers.size, covers.map { it.setId }.toSet().size)
        for (cover in covers) {
            assertEquals(cover, Cover.find(cover.id))
            assertTrue(cover.setId < 0)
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
