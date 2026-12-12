package app.orchard.tv.settings

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LookLibraryTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val first = LookSelection(
        PlateOutline.Peacock, PlateMaterial.PeacockJade, IconStyle.Nacre,
        FocusStyle.Aurora, AerialSettings.FOCUS_AURORA_FIRE, SofaSettings.DARK,
    )
    private val second = first.copy(material = PlateMaterial.CoolMist, statusStyle = SofaSettings.MINIMAL)

    @Before
    fun reset() {
        context.getSharedPreferences("look_library", 0).edit().clear().commit()
        LookStudioState.dismiss()
    }

    @Test
    fun previewAndApplyKeepAllFivePanelSwatchesIndependent() {
        val prefs = context.getSharedPreferences("settings", 0)
        prefs.edit().putInt("panel_tint", 5).commit()
        AerialSettings.init(context)
        assertEquals(AerialSettings.ACCENT_ICE, AerialSettings.accentTheme)
        assertEquals(AerialSettings.ACCENT_ICE, prefs.getInt("panel_tint", -1))
        assertEquals(5, AerialSettings.accentThemes.count())
        val owner = Any()
        for (tint in AerialSettings.accentThemes) {
            AerialSettings.chooseAccentTheme(tint)
            for (set in LookSet.entries) {
                val candidate = set.wearing(first)
                LookStudioState.begin(owner)
                LookStudioState.update(owner, candidate)
                assertEquals(tint, AerialSettings.accentTheme)
                candidate.apply()
                LookStudioState.end(owner)
                assertEquals(candidate, LookSelection.capture())
                assertEquals(tint, AerialSettings.accentTheme)
                assertEquals(tint, prefs.getInt("panel_tint", -1))
            }
        }
    }

    @Test
    fun selectionRoundTripsStableIdsAndRejectsUnknownValues() {
        val json = JSONObject(first.toJson().toString())
        assertEquals(first, LookSelection.fromJson(json))
        assertNull(LookSelection.fromJson(json.put("outline", 999)))
        assertNull(LookSelection.fromJson(first.toJson().put("statusStyle", "1")))
        assertNull(LookSelection.fromJson(first.toJson().put("focusStyle", "retired")))
    }

    @Test
    fun onlyMatchingMaterialFollowsOutline() {
        val selected = PlateOutline.PhoenixFlame
        assertEquals(selected.matchingMaterial, first.withOutline(selected).material)
        assertEquals(second.material, second.withOutline(selected).material)
    }

    @Test
    fun importMergesAndRejectsConflictsWithoutPartialWrites() {
        val library = LookLibrary(context)
        assertTrue(library.save("先前", first))
        fun entry(name: String, look: LookSelection) = JSONObject().put("name", name).put("selection", look.toJson())
        fun import(vararg items: JSONObject) = library.import(
            JSONObject().put("version", 1).put("schemes", JSONArray(items.toList())),
        )

        assertFalse(import(entry("另一套", second), entry("先前", second)))
        assertEquals(listOf(LookScheme("先前", first)), library.schemes)
        assertTrue(import(entry("先前", first), entry("另一套", second)))
        assertEquals(listOf(LookScheme("先前", first), LookScheme("另一套", second)), library.schemes)
        assertTrue(library.import(JSONObject(library.export().toString())))
        assertEquals(2, library.schemes.size)
    }

    @Test
    fun cancelDropsDraftAndAnOldOwnerCannotClearNewPreview() {
        val prior = LookSelection.capture()
        val owner = Any()
        val replacement = Any()
        val library = LookLibrary(context)
        LookStudioState.begin(owner)
        LookStudioState.update(owner, first)
        assertEquals(first, LookStudioState.preview)
        assertEquals(prior, LookSelection.capture())
        LookStudioState.begin(replacement)
        LookStudioState.update(replacement, second)
        LookStudioState.end(owner)
        assertEquals(second, LookStudioState.preview)
        LookStudioState.end(replacement)
        assertNull(LookStudioState.preview)
        assertEquals(prior, LookSelection.capture())
        assertTrue(library.recent(LookKind.OUTLINE).isEmpty())
        assertNull(library.previous)
    }

    @Test
    fun confirmAndRestoreKeepSeparateHistoryAndFavorites() {
        AerialSettings.init(context)
        val original = LookSelection.capture()
        val library = LookLibrary(context)
        try {
            library.toggleFavorite(LookKind.OUTLINE, first.outline.id)
            library.apply(first)
            library.apply(second)
            assertEquals(second, LookSelection.capture())
            assertEquals(first, library.previous)
            assertEquals(listOf(second.material.id, first.material.id), library.recent(LookKind.MATERIAL))
            assertEquals(listOf(first.outline.id), library.recent(LookKind.OUTLINE))
            assertTrue(library.restorePrevious())
            assertEquals(first, LookSelection.capture())
            assertEquals(second, library.previous)
            assertEquals(setOf(first.outline.id), library.favorites(LookKind.OUTLINE))
            assertTrue(library.favorites(LookKind.MATERIAL).isEmpty())
        } finally {
            original.apply()
        }
    }
}
