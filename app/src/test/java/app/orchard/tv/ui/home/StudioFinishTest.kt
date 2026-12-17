package app.orchard.tv.ui.home

import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.settings.StudioOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudioFinishTest {
    @Test fun setRoundTripsWithMatchedOrLockedIconAndKeepsStatus() {
        val base = LookSelection(PlateOutline.Aurora, PlateMaterial.Polar, IconStyle.Obsidian,
            FocusStyle.StarGlint, AerialSettings.FOCUS_CHAMPAGNE, SofaSettings.MINIMAL)
        assertEquals(44, LookSet.entries.size)
        assertEquals(FocusStyle.entries.toSet(), LookSet.entries.map { it.focus }.toSet())
        assertEquals(PlateOutline.entries.toSet(), LookSet.entries.map { it.outline }.toSet())
        assertEquals(44, LookSet.entries.map { it.outline.matchingMaterial }.distinct().size)
        assertEquals(24, PlateMaterial.entries.count { it.universal })
        assertEquals((401..468).toList(), PlateMaterial.entries.map { it.id }.sorted())
        for (material in PlateMaterial.entries) assertEquals(material, PlateMaterial.fromId(material.id))
        for (set in LookSet.entries) {
            val look = set.wearing(base)
            assertEquals(set.outline, look.iconStyle.pairedOutline)
            assertEquals(base.iconStyle, StudioOptions(keepIcon = true).combine(base, look).iconStyle)
            assertEquals(base.statusStyle, look.statusStyle)
            assertEquals(look.outline.matchingMaterial, look.material)
            assertEquals(look.outline, PlateOutline.fromId(look.outline.id))
            assertEquals(look.material, PlateMaterial.fromId(look.material.id))
            assertEquals(look, LookSelection.fromJson(look.toJson()))
            assertTrue(look.focusStyle.periodMs > 0)
        }
    }
}
