package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.orchard.tv.ui.control.controlInk
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.PanelTone
import app.orchard.tv.wallpaper.Wallpapers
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LookLibraryTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val first = LookSelection(
        PlateOutline.Bamboo, PlateMaterial.Jade, IconStyle.Nacre,
        FocusStyle.TwinComet, AerialSettings.FOCUS_AURORA_FIRE, SofaSettings.DARK,
    )
    private val second = first.copy(material = PlateMaterial.Smoke, statusStyle = SofaSettings.MINIMAL)

    @Before
    fun reset() {
        context.getSharedPreferences("look_library", 0).edit().clear().commit()
        LookStudioState.dismiss()
    }

    @Test
    fun previewAndApplyKeepAllPanelSwatchesIndependent() {
        val prefs = context.getSharedPreferences("settings", 0)
        prefs.edit().putInt("panel_tint", 5).commit()
        AerialSettings.init(context)
        assertEquals(AerialSettings.ACCENT_ICE, AerialSettings.accentTheme)
        assertEquals(AerialSettings.ACCENT_ICE, prefs.getInt("panel_tint", -1))
        assertEquals(12, AerialSettings.accentThemes.count())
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
    fun rainbowHasSevenDistinctStopsAndReadableControlsInBothModes() {
        assertEquals(PanelTone.Rainbow, PanelTone.fromId(4))
        assertEquals(7, Palette.Rainbow.distinct().size)
        for (stop in Palette.Rainbow) assertTrue(contrast(Color(0xFF041429), stop) >= 4.5f)
        for (light in listOf(true, false)) {
            val glass = Palette.rainbowGlass(light)
            val ink = if (light) PanelTone.Rainbow.deep else Color.White
            assertEquals(7, glass.distinct().size)
            for (stop in glass) assertTrue(contrast(ink, stop) >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    @Test
    fun everyPanelToneHasDistinctStorageAndLegibleSelectionText() {
        assertEquals(AerialSettings.accentThemes.toList(), PanelTone.entries.map { it.id })
        assertEquals(PanelTone.Ice, PanelTone.fromId(5))
        for (tone in PanelTone.entries) {
            assertEquals(tone, PanelTone.fromId(tone.id))
            for (light in listOf(true, false)) {
                val accent = tone.accent(light)
                assertTrue(tone.name, contrast(accent, controlInk(accent)) >= 4.5f)
                assertTrue(tone.name, contrast(accent, tone.surface(light)) >= 4.5f)
                assertTrue(tone.name, contrast(accent, tone.card(light)) >= 4.5f)
            }
        }
    }

    @Test
    fun matchingSuggestionsStartWithTheOriginalRecipeAndStayDistinct() {
        for (outline in PlateOutline.entries) {
            val materials = outline.suggestedMaterials()
            assertEquals(outline.matchingMaterial, materials.first())
            assertEquals(4, materials.distinct().size)
            val focus = outline.suggestedFocus()
            assertEquals(4, focus.distinctBy { it.first }.size)
            assertTrue(focus.all { it.second in AerialSettings.focusAccents })
        }
        for (set in LookSet.entries) {
            assertEquals(set.focus to set.accent, set.outline.suggestedFocus().first())
        }
    }

    @Test
    fun automaticLooksAreOptInAndWallpaperWinsWithoutChangingManualSettings() {
        AerialSettings.init(context)
        val original = LookSelection.capture()
        val library = LookLibrary(context)
        assertNull(library.assignments("photo:a", 10).selection)
        library.bind(LookSlot.Day, "photo:a", first)
        assertNull(library.assignments("photo:a", 6).selection)
        library.bind(LookSlot.Night, "photo:a", second)
        for (hour in 0..23) {
            assertEquals(if (hour in 7..18) first else second, library.assignments("photo:b", hour).selection)
        }
        val pinned = LookSet.Frost.wearing(second)
        library.bind(LookSlot.Wallpaper, "photo:a", pinned)
        assertEquals(pinned, LookLibrary(context).assignments("photo:a", 7).selection)
        assertEquals(pinned, library.assignments("photo:a", 19).selection)
        assertEquals(second, library.assignments("photo:b", 19).selection)
        library.apply(first, library.assignments("photo:a", 19))
        assertEquals(first, library.assignments("photo:a", 19).selection)
        assertEquals(pinned, library.history.first())
        library.bind(LookSlot.Wallpaper, "photo:a", null)
        assertEquals(second, library.assignments("photo:a", 19).selection)
        library.bind(LookSlot.Night, "photo:a", null)
        assertNull(library.assignments("photo:a", 19).selection)
        assertEquals(original, LookSelection.capture())
    }

    @Test
    fun switchesPersistAndPreserveOnlyLockedParts() {
        val library = LookLibrary(context)
        assertEquals(StudioOptions(), library.options)
        val next = LookSet.Moon.wearing(first)
        for (material in listOf(true, false)) for (focus in listOf(true, false)) {
            val options = StudioOptions(grid = true, keepMaterial = material, keepFocus = focus)
            library.options = options
            assertEquals(options, LookLibrary(context).options)
            val mixed = options.combine(first, next)
            assertEquals(next.outline, mixed.outline)
            assertEquals(if (material) first.material else next.material, mixed.material)
            assertEquals(if (focus) first.focusStyle else next.focusStyle, mixed.focusStyle)
            assertEquals(if (focus) first.focusAccent else next.focusAccent, mixed.focusAccent)
        }
    }

    @Test
    fun historyIsUniqueAndBoundedAndNamesCannotCollide() {
        val library = LookLibrary(context)
        library.bind(LookSlot.Day, "screen", first)
        for (set in LookSet.entries) library.apply(set.wearing(first), library.assignments("screen", 7))
        assertEquals(12, library.history.distinct().size)
        assertEquals(LookSet.entries.dropLast(1).last().wearing(first), library.history.first())
        assertEquals(12, library.recent(LookKind.SET).size)
        library.toggleFavorite(LookKind.SET, LookSet.Moon.outline.id)
        assertTrue(library.favorites(LookKind.OUTLINE).isEmpty())
        assertTrue(library.save("A", first))
        assertTrue(library.save("B", second))
        assertFalse(library.rename("A", " B "))
        assertFalse(library.rename("A", " "))
        assertFalse(library.rename("A", "X".repeat(37)))
        assertTrue(library.rename("A", " Dawn "))
        assertEquals(listOf(LookScheme("Dawn", first), LookScheme("B", second)), library.schemes)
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
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun shelfSetsDoNotIncludeWallpapers() {
        val library = LookLibrary(context)
        val original = Wallpapers.selectedId
        for (set in LookSet.entries) {
            val complete = set.wearing(first)
            assertNull(complete.wallpaperId)
            assertEquals(complete, LookSelection.fromJson(complete.toJson()))
            library.bind(LookSlot.Day, "day", complete)
            assertEquals(set.wearing(first), library.assignments("day", 9).selection)
        }
        assertEquals(original, Wallpapers.selectedId)
        assertNull(first.withOutline(PlateOutline.Frost).wallpaperId)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    // Isolate the process-scoped wallpaper loader from the API 28 screensaver fixture.
    @Config(sdk = [33], application = android.app.Application::class)
    fun applyingASetAndUndoingItRestoresTheWallpaperWithoutRewritingBindings() {
        val original = "grad:hills_night"
        AerialSettings.init(context)
        Wallpapers.init(context)
        // The process may have initialized the wallpaper singleton in another test.
        Wallpapers.select(original)
        assertEquals(original, Wallpapers.selectedId)
        val library = LookLibrary(context)
        library.bind(LookSlot.Wallpaper, original, first)
        val next = LookSet.Butterfly.wearing(first).copy(wallpaperId = "set:wisteria")
        library.apply(next, library.assignments(original, 10))
        assertEquals(next.wallpaperId, Wallpapers.selectedId)
        assertEquals(next.copy(wallpaperId = null), LookSelection.capture())
        assertEquals(first.copy(wallpaperId = original), library.previous)
        assertTrue(library.restorePrevious())
        assertEquals(original, Wallpapers.selectedId)
        assertEquals(first, LookSelection.capture())
        SceneProfiles.setManual(null)
        assertEquals(first, library.assignments(original, 10).selection)
    }

    @Test
    fun retiredDesignKeepsSchemeAndRejectsMixedImports() {
        val old = first.toJson().put("outline", 40).put("material", 88).put("focusStyle", "underline")
            .put("wallpaper", "set:bamboo")
        val converted = requireNotNull(LookSelection.fromJson(old))
        assertEquals(first.copy(outline = PlateOutline.Chain, material = PlateMaterial.Smoke,
            focusStyle = FocusStyle.StarGlint, wallpaperId = "set:bamboo"), converted)
        assertNull(LookSelection.fromJson(old.put("material", PlateMaterial.Smoke.id)))
        assertNull(LookSelection.fromJson(old.put("material", 999)))
        assertNull(LookSet.Frost.wearing(converted).wallpaperId)
    }

    @Test
    fun onlyMatchingMaterialFollowsOutline() {
        val selected = PlateOutline.Lantern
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
