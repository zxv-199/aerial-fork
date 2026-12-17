package app.orchard.tv.settings

import app.orchard.tv.CcPage
import app.orchard.tv.ui.control.DockScale
import app.orchard.tv.ui.theme.Glyph
import org.junit.Assert.*
import org.junit.Test

class SofaSettingsTest {
    @Test fun networkOccupiesTheFormerStatusSlotWithoutReorderingOtherActions() {
        assertEquals(
            listOf(PanelShortcut.Inputs, PanelShortcut.Personalize, PanelShortcut.Looks, PanelShortcut.Network),
            PanelShortcut.decode("Inputs,Personalize,Looks,Device"),
        )
        assertEquals(PanelShortcut.defaults, PanelShortcut.decode("Device,Network,Looks,Inputs"))
    }

    @Test fun retiredShortcutsAreReplacedInPlace() {
        assertEquals(PanelShortcut.defaults, PanelShortcut.decode("Looks,Personalize,Wallpaper,System"))
        assertEquals(
            listOf(PanelShortcut.Inputs, PanelShortcut.Looks, PanelShortcut.Network, PanelShortcut.Personalize),
            PanelShortcut.decode("Inputs,Wallpaper,Network,System"),
        )
        assertEquals(PanelShortcut.defaults, PanelShortcut.decode("Looks,Personalize,System,System"))
        assertEquals(PanelShortcut.entries.toSet(), PanelShortcut.defaults.toSet())
    }

    @Test fun clockDoesNotOverwriteManualChoice() {
        for (hour in 0..23) {
            for (manual in AerialSettings.surfaceStyles) {
                assertEquals(manual, SofaSettings.panelSkin(hour, manual, false))
                assertEquals(if (hour in 7..18) AerialSettings.SURFACE_LIGHT else AerialSettings.SURFACE_DARK,
                    SofaSettings.panelSkin(hour, manual, true))
            }
        }
    }

    @Test fun anyShortcutOrderRetainsAllActions() {
        val defaults = PanelShortcut.defaults
        for (slot in defaults.indices) for (item in defaults) {
            val row = PanelShortcut.replace(defaults, slot, item)
            assertEquals(item, row[slot])
            assertEquals(defaults.toSet(), row.toSet())
            assertEquals(row, PanelShortcut.decode(row.joinToString(",") { it.name }))
        }
        for (broken in listOf(null, "Unknown", "Device,Device,Device,Inputs", "Looks,Inputs,Device")) {
            assertEquals(defaults, PanelShortcut.decode(broken))
        }
    }

    @Test fun scaleHasBothEndpointsAndExactlyCenteredDefault() {
        for (min in listOf(60, 70)) for (max in 100..150) {
            var current = 100
            val control = DockScale(min, max, 0, Glyph.Move, { current }, { current = it })
            assertEquals(.5f, control.fraction(), .001f)
            repeat(100) { control.adjust(-1) }
            assertEquals(min, current)
            assertEquals(0f, control.fraction(), .001f)
            repeat(100) { control.adjust(1) }
            assertEquals(max, current)
            assertEquals(if (max == 100) .5f else 1f, control.fraction(), .001f)
            current = 101
            control.adjust(-1)
            if (max > 100) assertEquals(100, current)
        }
    }

    @Test fun onlyEditingPagesNeedLiveHome() {
        assertEquals(setOf(CcPage.IconSize, CcPage.ShelfSize, CcPage.ClockSize, CcPage.Looks, CcPage.Scenes),
            CcPage.entries.filter { it.livePreview }.toSet())
    }
}
