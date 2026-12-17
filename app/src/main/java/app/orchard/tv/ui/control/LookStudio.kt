package app.orchard.tv.ui.control

import android.view.KeyEvent as NativeKey
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookAssignments
import app.orchard.tv.settings.LookKind
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.LookSlot
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.StudioOptions
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.ui.home.ClockDigits
import app.orchard.tv.ui.home.WeatherIcon
import app.orchard.tv.ui.home.fitClock
import app.orchard.tv.ui.wallpaper.clockFaces
import app.orchard.tv.weather.WeatherKind
import app.orchard.tv.weather.WeatherNow
import app.orchard.tv.settings.suggestedFocus
import app.orchard.tv.settings.suggestedMaterials
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.home.LocalAssignedLook
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.delay

private enum class LookTab(val label: Int, val kind: LookKind? = null) {
    Sets(R.string.look_sets, LookKind.SET),
    Outline(R.string.look_outlines, LookKind.OUTLINE),
    Material(R.string.look_materials, LookKind.MATERIAL),
    Focus(R.string.st_group_focus),
    Clock(R.string.st_clock),
    Weather(R.string.wp_weather),
    Icons(R.string.look_icons),
    Schemes(R.string.atelier_mine),
}

private enum class LookFilter(val label: Int) {
    All(R.string.look_all),
    Saved(R.string.atelier_saved_tab),
    History(R.string.atelier_history),
    Pair(R.string.atelier_pair),
    Favorite(R.string.look_favorites),
    Recent(R.string.look_recent),
    Universal(R.string.glass_universal),
    Glass(R.string.look_glass),
    Gradient(R.string.look_gradient),
    Marks(R.string.look_marks),
    Colors(R.string.look_colors),
    Icons(R.string.look_icons),
    Status(R.string.look_status),
}

private val outlineFilters = listOf(LookFilter.All, LookFilter.Favorite, LookFilter.Recent)
private val materialFilters = listOf(
    LookFilter.All, LookFilter.Pair, LookFilter.Universal, LookFilter.Glass, LookFilter.Gradient,
    LookFilter.Favorite, LookFilter.Recent,
)
private val focusFilters = listOf(LookFilter.Marks, LookFilter.Pair, LookFilter.Colors, LookFilter.Status)

private val focusAccentLabels = listOf(
    R.string.st_focus_accent_pastel, R.string.st_focus_accent_ice, R.string.st_focus_accent_neon,
    R.string.st_focus_accent_sunset, R.string.st_focus_accent_mint, R.string.st_focus_accent_violet,
    R.string.st_focus_accent_rose, R.string.st_focus_accent_champagne, R.string.st_focus_accent_cyan,
    R.string.st_focus_accent_magenta, R.string.st_focus_accent_lime, R.string.st_focus_accent_blue,
    R.string.st_focus_accent_laser, R.string.st_focus_accent_lava, R.string.st_focus_accent_aurora,
    R.string.st_focus_accent_candy, R.string.st_focus_accent_rainbow, R.string.st_focus_accent_cyber,
    R.string.st_focus_accent_sakura, R.string.st_focus_accent_frost, R.string.st_focus_accent_galaxy,
    R.string.st_focus_accent_neon_pink, R.string.st_focus_accent_aurora_fire,
)
private val statusLabels = listOf(R.string.sofa_ice, R.string.sofa_dark, R.string.sofa_minimal, R.string.sofa_auto)

private data class LookCard(
    val key: Any,
    val selection: LookSelection,
    val label: Int? = null,
    val name: String? = null,
    val favorite: Boolean = false,
)

private fun filters(tab: LookTab) = when (tab) {
    LookTab.Sets, LookTab.Outline -> outlineFilters
    LookTab.Material -> materialFilters
    LookTab.Focus -> focusFilters
    LookTab.Clock, LookTab.Weather -> listOf(LookFilter.All)
    LookTab.Icons -> listOf(LookFilter.Icons)
    LookTab.Schemes -> listOf(LookFilter.Saved, LookFilter.History)
}

private fun LookSlot?.title() = when (this) {
    LookSlot.Wallpaper -> R.string.atelier_wall_only
    LookSlot.Day -> R.string.atelier_day
    LookSlot.Night -> R.string.atelier_night
    null -> R.string.atelier_common
}

private fun cardsFor(
    tab: LookTab, filter: LookFilter, draft: LookSelection, options: StudioOptions,
    library: LookLibrary, favorites: Set<Int>,
): List<LookCard> {
    val recent = if (filter == LookFilter.Recent) tab.kind?.let(library::recent).orEmpty() else emptyList()
    return when (tab) {
        LookTab.Sets -> {
            val sets = when (filter) {
                LookFilter.Favorite -> LookSet.entries.filter { it.outline.id in favorites }
                LookFilter.Recent -> recent.mapNotNull { id -> LookSet.entries.find { it.outline.id == id } }
                else -> LookSet.entries
            }
            sets.map { set ->
                LookCard(set.outline.id, options.combine(draft, set.wearing(draft)), set.outline.label,
                    favorite = set.outline.id in favorites)
            }
        }
        LookTab.Outline -> {
            val outlines = when (filter) {
                LookFilter.Recent -> recent.mapNotNull(PlateOutline::fromId)
                LookFilter.Favorite -> PlateOutline.entries.filter { it.id in favorites }
                else -> PlateOutline.entries
            }
            outlines.map { LookCard(it.id, options.combine(draft, draft.withOutline(it)), it.label, favorite = it.id in favorites) }
        }
        LookTab.Material -> {
            val materials = when (filter) {
                LookFilter.Recent -> recent.mapNotNull(PlateMaterial::fromId)
                LookFilter.Pair -> draft.outline.suggestedMaterials()
                LookFilter.Favorite -> PlateMaterial.entries.filter { it.id in favorites }
                LookFilter.Universal -> PlateMaterial.entries.filter { it.universal }
                LookFilter.Glass -> PlateMaterial.entries.filter { !it.horizontalGradient }
                LookFilter.Gradient -> PlateMaterial.entries.filter { it.horizontalGradient }
                else -> PlateMaterial.entries
            }
            materials.map { LookCard(it.id, draft.copy(material = it, dock = null), it.label, favorite = it.id in favorites) }
        }
        LookTab.Clock -> clockFaces.map { (id, title) -> LookCard(id, draft.copy(clockStyle = id), title) }
        LookTab.Weather -> listOf(LookCard(0, draft.copy(weatherStyle = 0), R.string.look_classic)) +
            SkyStyle.entries.map { LookCard(it.id, draft.copy(weatherStyle = it.id), it.outline.label) }
        LookTab.Icons -> IconStyle.entries.map { LookCard(it.id, draft.copy(iconStyle = it), it.label) }
        LookTab.Focus -> when (filter) {
            LookFilter.Colors -> focusAccentLabels.mapIndexed { index, label ->
                LookCard(index, draft.copy(focusAccent = index), label)
            }
            LookFilter.Status -> statusLabels.mapIndexed { index, label ->
                LookCard(index, draft.copy(statusStyle = index), label)
            }
            LookFilter.Pair -> draft.outline.suggestedFocus().map { (style, accent) ->
                LookCard(style.key, draft.copy(focusStyle = style, focusAccent = accent), style.label)
            }
            else -> FocusStyle.entries.map { LookCard(it.key, draft.copy(focusStyle = it), it.label) }
        }
        LookTab.Schemes -> if (filter == LookFilter.History) {
            library.history.mapIndexed { index, look -> LookCard(index, look, if (index == 0) R.string.look_previous else look.outline.label) }
        } else library.schemes.map { LookCard(it.name, it.selection, name = it.name) }
    }
}

private enum class StudioPage { Browse, Tools, Bindings, Rename }

/** Use the same page size for thumbnail prefetch, D-pad focus and rendering. */
private fun studioPageSize(design: Edition, grid: Boolean, count: Int): Int = when {
    design.side -> if (grid) 6 else 3
    grid -> 6
    design == Edition.Coast || count == 4 -> 4
    else -> 3
}

@Composable
private fun StudioLayoutButton(grid: Boolean, toggle: () -> Unit) {
    val label = stringResource(if (grid) R.string.atelier_row else R.string.atelier_grid)
    Pressable(toggle, label = label) { state ->
        val accent = controlAccent()
        val ink = if (state.focused) controlInk() else Palette.Label
        Box(Modifier.size(32.dp).focusFill(state.focused, if (state.focused) accent else ink.copy(.08f), CircleShape),
            contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(if (grid) 1 else 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(3) { Box(Modifier.size(4.dp, if (grid) 10.dp else 4.dp).background(ink, RoundedCornerShape(1.dp))) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LookStudio(
    full: Boolean, onFull: (Boolean) -> Unit, comparing: Boolean, onCompare: (Boolean) -> Unit,
    onTools: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val design = Editions.current
    val assigned = LocalAssignedLook.current
    val library = assigned.library
    val assignments = assigned.assignments
    val owner = remember { Any() }
    val firstFocus = remember { FocusRequester() }
    val base = remember { assignments.selection ?: LookSelection.capture() }
    // Only confirmed choices carry over to another category or a save action.
    var draft by remember { mutableStateOf(base) }
    var tab by remember { mutableStateOf(if (design.custom) LookTab.Sets else LookTab.Outline) }
    var filter by remember { mutableStateOf(LookFilter.All) }
    var page by remember { mutableStateOf(StudioPage.Browse) }
    var options by remember { mutableStateOf(library.options) }
    var revision by remember { mutableIntStateOf(0) }
    var notice by remember { mutableIntStateOf(0) }
    var schemeName by remember { mutableStateOf<String?>(null) }
    val lastKeys = remember { mutableMapOf<Pair<LookTab, LookFilter>, Any>() }

    DisposableEffect(owner) {
        LookStudioState.begin(owner, base)
        onDispose {
            LookStudioState.end(owner)
            trimLookPreviews()
            app.orchard.tv.ui.components.trimStudioSurfaces()
            app.orchard.tv.ui.home.TileFaces.dropPainters()
        }
    }
    LaunchedEffect(page) { onTools(page != StudioPage.Browse) }
    LaunchedEffect(page, tab) { firstFocus.requestFocus() }
    LaunchedEffect(notice) {
        if (notice != 0) {
            delay(2300)
            notice = 0
        }
    }
    fun update(next: StudioOptions) {
        options = next
        library.options = next
    }
    fun apply(selection: LookSelection) {
        library.apply(selection, assignments)
        LookStudioState.end(owner)
        onDismiss()
    }
    fun pick(next: LookTab, category: LookFilter) {
        tab = next
        filter = category
        schemeName = null
        notice = 0
    }
    val kind = tab.kind
    val favorites = remember(kind, revision) { kind?.let(library::favorites).orEmpty() }
    val choices = remember(tab) { filters(tab) }
    val schemeCount = remember(revision) { library.schemes.size }
    val cards = remember(tab, filter, draft, options.keepMaterial, options.keepFocus,
        options.keepClock, options.keepWeather, options.keepIcon, revision) {
        cardsFor(tab, filter, draft, options, library, favorites)
    }
    val checked = remember(cards, draft, schemeName) {
        cards.indexOfFirst { card ->
            if (card.name != null) card.name == schemeName else card.selection == draft
        }
    }
    var index by remember(cards, tab, filter, revision) {
        val last = cards.indexOfFirst { it.key == lastKeys[tab to filter] }
        val matched = cards.indexOfFirst { it.selection.outline == draft.outline }
        mutableIntStateOf(when {
            checked >= 0 -> checked
            last >= 0 -> last
            matched >= 0 -> matched
            else -> 0
        })
    }
    var browsing by remember(tab, filter) { mutableStateOf(false) }
    // Traversing the second row to reach the footer is not a confirmation.
    // Start full screen from the complete draft, even when a filter hides the check mark.
    fun openFull() {
        if (checked >= 0) index = checked
        browsing = false
        LookStudioState.update(owner, draft)
        onFull(true)
    }
    fun preview(i: Int) {
        val card = cards.getOrNull(i) ?: return
        index = i
        lastKeys[tab to filter] = card.key
        browsing = true
        notice = 0
    }
    fun select(i: Int) {
        val card = cards.getOrNull(i) ?: return
        preview(i)
        draft = card.selection
        schemeName = card.name
        browsing = false
    }
    val candidate = cards.getOrNull(index)?.selection ?: draft
    val shown = when {
        comparing -> base
        browsing && page == StudioPage.Browse -> candidate
        else -> draft
    }
    LaunchedEffect(shown, comparing, full) {
        // Skip intermediate full-sized renders during a burst of D-pad events.
        if (!comparing && !full) delay(32)
        LookStudioState.update(owner, shown)
    }
    // When leaving a preview for a commit action, show exactly what it will save.
    val showDraft = Modifier.onFocusChanged { if (it.isFocused) browsing = false }
    BackHandler(enabled = full || page != StudioPage.Browse) {
        browsing = false
        if (full) {
            if (checked >= 0) index = checked
            LookStudioState.update(owner, draft)
            onFull(false)
        } else page = StudioPage.Browse
    }
    var selectHeld by remember(full) { mutableStateOf(false) }
    val holdMillis = LocalViewConfiguration.current.longPressTimeoutMillis
    LaunchedEffect(selectHeld) {
        if (selectHeld) {
            delay(holdMillis)
            onCompare(true)
        }
    }
    val capacity = studioPageSize(design, options.grid, cards.size)
    // The hidden picker still owns remote focus. Hold its page while the live shelf changes,
    // then show the final page on return without decoding the intervening thumbnails.
    val pickerIndex = if (full) remember(cards, capacity) { index } else index
    // A short final page borrows the preceding cards. Keep that window in place when
    // returning to one of those cards, otherwise one D-pad step would flip the page.
    var windowStart by remember(tab, filter, capacity, cards.size) { mutableIntStateOf(0) }
    val aligned = pickerIndex / capacity * capacity
    val start = when {
        !options.grid -> aligned
        pickerIndex in windowStart until windowStart + capacity -> windowStart
        else -> minOf(aligned, (cards.size - capacity).coerceAtLeast(0))
    }
    if (windowStart != start) SideEffect { windowStart = start }
    val plateTab = tab == LookTab.Sets || tab == LookTab.Schemes || tab == LookTab.Outline || tab == LookTab.Material
    if (page == StudioPage.Browse && !full && plateTab && cards.isNotEmpty()) {
        val resources = LocalContext.current.resources
        LaunchedEffect(cards, start, capacity) {
            delay(220)
            for (i in listOf(start + capacity, start + capacity + 1, start - 1)) {
                val next = cards.getOrNull(i)?.selection ?: continue
                prepareLookPreview(resources, next.outline.takeUnless { tab == LookTab.Material }, next.material)
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            if (!full) return@onPreviewKeyEvent false
            val down = event.type == KeyEventType.KeyDown
            val code = event.nativeKeyEvent.keyCode
            when {
                event.isSelect() -> {
                    if (down) {
                        if (event.nativeKeyEvent.repeatCount == 0) selectHeld = true
                    } else if (selectHeld) {
                        selectHeld = false
                        if (comparing) onCompare(false)
                        else if (!event.nativeKeyEvent.isCanceled) {
                            if (browsing) select(index)
                            onFull(false)
                        }
                    }
                }
                code == NativeKey.KEYCODE_BACK || code == NativeKey.KEYCODE_ESCAPE -> return@onPreviewKeyEvent false
                down && !selectHeld && cards.isNotEmpty() && code == NativeKey.KEYCODE_DPAD_RIGHT ->
                    preview((index + 1) % cards.size)
                down && !selectHeld && cards.isNotEmpty() && code == NativeKey.KEYCODE_DPAD_LEFT ->
                    preview((index + cards.size - 1) % cards.size)
            }
            true
        }.focusProperties { onExit = { cancelFocusChange() } }.focusGroup(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (page == StudioPage.Rename) {
            val original = schemeName ?: return@Column
            RenameLook(original, firstFocus, { page = StudioPage.Browse }) { next ->
                library.rename(original, next).also { ok ->
                    if (ok) {
                        schemeName = next.trim()
                        revision++
                        notice = R.string.atelier_saved
                        page = StudioPage.Browse
                    }
                }
            }
            return@Column
        }
        if (page == StudioPage.Bindings) {
            LookButton(stringResource(R.string.atelier_edit), Modifier.fillMaxWidth(), focusRequester = firstFocus) {
                page = StudioPage.Browse
            }
            BindingRows(assignments, draft) { slot, value ->
                library.bind(slot, assignments.wallpaperId, value)
                notice = R.string.atelier_saved
            }
            if (notice != 0) LookText(stringResource(notice), Modifier.fillMaxWidth(), controlAccent())
            return@Column
        }
        if (page == StudioPage.Tools) {
            if (choices.size > 1) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    choices.forEach { value ->
                        LookButton(stringResource(value.label), active = value == filter) {
                            pick(tab, value)
                            page = StudioPage.Browse
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
                LookButton(stringResource(if (options.grid) R.string.atelier_row else R.string.atelier_grid),
                    Modifier.weight(1f)) {
                    update(options.copy(grid = !options.grid))
                    page = StudioPage.Browse
                }
                LookButton(stringResource(R.string.atelier_bind), Modifier.weight(1f)) { page = StudioPage.Bindings }
            }
            StudioTools(options, firstFocus, ::update, { page = StudioPage.Browse }, {
                val set = LookSet.entries.filterNot { it.outline == draft.outline }.random()
                draft = options.combine(draft, set.wearing(draft))
                pick(LookTab.Sets, LookFilter.All)
                revision++
                page = StudioPage.Browse
            }) { apply(LookSelection.defaults().copy(clockStyle = base.clockStyle, weatherStyle = base.weatherStyle)) }
            return@Column
        }
        @Composable
        fun Tabs(modifier: Modifier) {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LookTab.entries.forEach { value ->
                    LookButton(
                        stringResource(value.label), showDraft.weight(if (value == LookTab.Schemes) 1.35f else 1f),
                        active = value == tab, focusRequester = firstFocus.takeIf { value == tab }, quiet = true,
                    ) {
                        if (tab != value) pick(value, filters(value).firstOrNull() ?: LookFilter.All)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val heading = stringResource(R.string.sofa_try)
            EditionHeading(heading, if (design.side) Modifier.weight(1f) else Modifier)
            if (!design.side) Tabs(Modifier.weight(1f))
            StudioLayoutButton(options.grid) { update(options.copy(grid = !options.grid)) }
            Pressable(onClick = onDismiss, label = stringResource(R.string.wp_cancel)) { state ->
                val ink = if (state.focused) controlInk() else Palette.Label
                Box(Modifier.size(32.dp).focusFill(state.focused, if (state.focused) controlAccent() else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Close, ink, 19.dp)
                }
            }
        }
        if (design.side) Tabs(Modifier.fillMaxWidth())
        Spacer(Modifier.height(2.dp))
        if (cards.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(65.dp), contentAlignment = Alignment.Center) {
                LookText(stringResource(if (filter == LookFilter.Saved) R.string.look_no_schemes else R.string.look_no_choices))
            }
        } else {
            key(tab, filter, options.grid) {
                StudioCards(cards, tab, filter, pickerIndex, checked, start, capacity, options.grid,
                    { if (!full) preview(it) }, ::select)
            }
        }
        val name = schemeName
        val position = if (cards.isNotEmpty()) "${index + 1} / ${cards.size}" else ""
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Hairline))
        val format = stringResource(R.string.look_new_name)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap),
            verticalAlignment = Alignment.CenterVertically) {
            if (kind != null) {
                val id = if (kind == LookKind.MATERIAL) candidate.material.id else candidate.outline.id
                LookButton(
                    stringResource(if (id in favorites) R.string.look_unfavorite else R.string.look_favorites),
                    Modifier.width(if (design.side) 86.dp else 112.dp),
                    quiet = true, glyph = Glyph.Heart,
                ) {
                    library.toggleFavorite(kind, id)
                    revision++
                }
            } else if (filter == LookFilter.Saved) {
                LookButton(stringResource(R.string.atelier_rename), Modifier.weight(1f), enabled = name != null) {
                    page = StudioPage.Rename
                }
                var confirm by remember(name) { mutableStateOf(false) }
                LookButton(
                    stringResource(if (confirm) R.string.look_confirm_delete else R.string.look_delete),
                    Modifier.weight(1f).onFocusChanged { if (!it.isFocused) confirm = false }, enabled = name != null,
                ) {
                    if (!confirm) confirm = true else if (name != null) {
                        firstFocus.requestFocus()
                        library.remove(name)
                        schemeName = null
                        revision++
                    }
                }
            }
            val status = when {
                notice != 0 -> stringResource(notice)
                filter == LookFilter.Saved -> stringResource(R.string.look_saved_count, schemeCount, LookLibrary.MAX_SCHEMES)
                else -> listOfNotNull(position, filter.takeIf { it != choices.firstOrNull() }?.let { stringResource(it.label) },
                    assignments.active?.let { stringResource(it.title()) }).joinToString("  ·  ")
            }
            if (!design.side && (tab == LookTab.Sets || tab == LookTab.Clock || tab == LookTab.Weather)) {
                SkySample(shown, Modifier.width(118.dp).height(31.dp)
                    .background(Color(0xCC142137), RoundedCornerShape(10.dp)))
            }
            LookText(status, Modifier.weight(1.4f), if (notice != 0) controlAccent() else Palette.SecondaryLabel)
            LookButton(stringResource(R.string.atelier_more), showDraft.width(if (design.side) 62.dp else 82.dp), quiet = true) { page = StudioPage.Tools }
            LookButton(stringResource(R.string.atelier_full), showDraft.width(if (design.side) 92.dp else 112.dp)) { openFull() }
            LookButton(stringResource(R.string.look_save), showDraft.width(if (design.side) 92.dp else 112.dp)) {
                val existing = library.schemes.mapTo(hashSetOf()) { it.name }
                val title = (1..LookLibrary.MAX_SCHEMES + 1).map { format.format(it) }.first { it !in existing }
                val saved = library.save(title, draft.copy(wallpaperId = draft.wallpaperId ?: Wallpapers.selectedId))
                if (saved) {
                    if (filter == LookFilter.Saved) schemeName = title
                    revision++
                }
                notice = if (saved) R.string.look_saved else R.string.look_full
            }
            val applyLabel = when {
                tab == LookTab.Sets || draft.wallpaperId != null -> R.string.studio_apply_set
                tab == LookTab.Outline -> R.string.studio_apply_outline
                else -> R.string.look_apply
            }
            LookButton(stringResource(applyLabel), showDraft.width(if (design.side) 104.dp else 118.dp), active = true) { apply(draft) }
        }
    }
}

/** Keep a bounded number of focus nodes and thumbnails mounted, even for large catalogues. */
@Composable
private fun SilkCarousel(cards: List<LookCard>, index: Int, checked: Int, preview: (Int) -> Unit, select: (Int) -> Unit) {
    val targets = remember { List(3) { FocusRequester() } }
    Row(Modifier.fillMaxWidth().focusProperties { onEnter = { targets[1].requestFocus() } }
        .focusGroup().onPreviewKeyEvent { event ->
            val delta = when (event.nativeKeyEvent.keyCode) {
                NativeKey.KEYCODE_DPAD_LEFT -> -1
                NativeKey.KEYCODE_DPAD_RIGHT -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) preview((index + cards.size + delta) % cards.size)
            true
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TvUi.gutter)) {
        for (offset in -1..1) {
            val i = (index + cards.size + offset) % cards.size
            val center = offset == 0
            LookOption(cards[i], LookTab.Sets, LookFilter.All, null, targets[offset + 1], i == checked, false,
                Modifier.weight(if (center) 1.3f else 1f).height(if (center) 183.dp else 148.dp)
                    .graphicsLayer { rotationY = -offset * 16f; cameraDistance = 540f * density },
                onFocus = { if (center) preview(i) else targets[1].requestFocus() },
                onClick = { select(i) })
        }
    }
}

@Composable
private fun StudioCards(
    cards: List<LookCard>, tab: LookTab, filter: LookFilter, index: Int, checked: Int, start: Int, capacity: Int,
    grid: Boolean, preview: (Int) -> Unit, select: (Int) -> Unit,
) {
    val design = Editions.current
    val visible = minOf(capacity, cards.size - start)
    val columns = if (grid) capacity / 2 else capacity
    val cardHeight = studioCardHeight(design, grid, tab == LookTab.Sets)
    if (!grid && tab == LookTab.Sets && design == Edition.Silk && cards.size >= 3) {
        SilkCarousel(cards, index, checked, preview, select)
        return
    }
    val scenery = if (tab == LookTab.Outline || tab == LookTab.Sets || tab == LookTab.Schemes) {
        rememberStudioScenery((start until start + visible).any { slot ->
            val look = cards[slot].selection
            sceneryBand(look.outline) >= 0
        })
    } else null
    val slots = remember(capacity) { List(capacity) { FocusRequester() } }
    var jump by remember { mutableIntStateOf(-1) }
    LaunchedEffect(jump, start) {
        if (jump >= 0) {
            if (jump in start until start + visible) slots[jump - start].requestFocus()
            jump = -1
        }
    }
    // A short filtered collection still uses the same card size and shelf position.
    val height = if (grid) cardHeight * 2 + TvUi.gap else cardHeight
    Column(
        Modifier.fillMaxWidth().height(height).focusProperties {
            onEnter = { slots[index - start].requestFocus() }
        }.focusGroup(), verticalArrangement = Arrangement.spacedBy(TvUi.gap),
    ) {
        for (row in 0 until visible step columns) {
            val count = minOf(columns, visible - row)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                for (slot in row until row + count) {
                    val i = start + slot
                    val card = cards[i]
                    LookOption(
                        card, tab, filter, scenery, slots[slot], i == checked, grid, Modifier.weight(1f).onPreviewKeyEvent { event ->
                            val delta = when (event.nativeKeyEvent.keyCode) {
                                NativeKey.KEYCODE_DPAD_LEFT -> -1
                                NativeKey.KEYCODE_DPAD_RIGHT -> 1
                                else -> return@onPreviewKeyEvent false
                            }
                            if (event.type == KeyEventType.KeyDown) {
                                val next = (i + delta + cards.size) % cards.size
                                if (next !in start until start + visible) {
                                    preview(next)
                                    jump = next
                                } else slots[next - start].requestFocus()
                            }
                            true
                        },
                        onFocus = { preview(i) }, onClick = { select(i) },
                    )
                }
                repeat(columns - count) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BindingRows(
    assignments: LookAssignments, draft: LookSelection, bind: (LookSlot, LookSelection?) -> Unit,
) {
    LookText(listOf(draft.outline.label, draft.material.label, draft.focusStyle.label)
        .map { stringResource(it) }.joinToString("  ·  "), Modifier.fillMaxWidth(), controlAccent())
    LookSlot.entries.forEach { slot ->
        val saved = assignments.bySlot[slot]
        val target = remember { FocusRequester() }
        val action = when (slot) {
            LookSlot.Wallpaper -> R.string.atelier_pin_wall
            LookSlot.Day -> R.string.atelier_pin_day
            LookSlot.Night -> R.string.atelier_pin_night
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
            LookButton(stringResource(action), Modifier.weight(1.25f), active = assignments.active == slot, focusRequester = target) {
                bind(slot, draft)
            }
            LookText(
                if (saved == null) stringResource(R.string.atelier_empty)
                else stringResource(saved.outline.label) + " · " + stringResource(saved.material.label),
                Modifier.weight(1.6f),
            )
            LookButton(stringResource(R.string.atelier_clear), Modifier.weight(.8f), enabled = saved != null) {
                target.requestFocus()
                bind(slot, null)
            }
        }
    }
    BasicText(stringResource(R.string.atelier_schedule), Modifier.fillMaxWidth(),
        style = Type.Caption.copy(color = Palette.SecondaryLabel, textAlign = TextAlign.Center))
}

@Composable
private fun StudioTools(
    options: StudioOptions, first: FocusRequester, update: (StudioOptions) -> Unit,
    close: () -> Unit, inspire: () -> Unit, reset: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
        LookButton(stringResource(R.string.atelier_edit), Modifier.weight(1f), focusRequester = first, onClick = close)
        LookButton(stringResource(R.string.atelier_inspire), Modifier.weight(1f), onClick = inspire)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
        LookButton(stringResource(R.string.atelier_lock_fill) + " · " +
            stringResource(if (options.keepMaterial) R.string.st_on else R.string.st_off),
            Modifier.weight(1f), active = options.keepMaterial) {
            update(options.copy(keepMaterial = !options.keepMaterial))
        }
        LookButton(stringResource(R.string.atelier_lock_focus) + " · " +
            stringResource(if (options.keepFocus) R.string.st_on else R.string.st_off),
            Modifier.weight(1f), active = options.keepFocus) {
            update(options.copy(keepFocus = !options.keepFocus))
        }
        LookButton(stringResource(R.string.atelier_lock_icon) + " · " +
            stringResource(if (options.keepIcon) R.string.st_on else R.string.st_off),
            Modifier.weight(1f), active = options.keepIcon) {
            update(options.copy(keepIcon = !options.keepIcon))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
        LookButton(stringResource(R.string.atelier_lock_clock) + " · " +
            stringResource(if (options.keepClock) R.string.st_on else R.string.st_off),
            Modifier.weight(1f), active = options.keepClock) {
            update(options.copy(keepClock = !options.keepClock))
        }
        LookButton(stringResource(R.string.atelier_lock_weather) + " · " +
            stringResource(if (options.keepWeather) R.string.st_on else R.string.st_off),
            Modifier.weight(1f), active = options.keepWeather) {
            update(options.copy(keepWeather = !options.keepWeather))
        }
    }
    BasicText(stringResource(R.string.atelier_tools_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
    LookButton(stringResource(if (confirming) R.string.atelier_reset_ok else R.string.atelier_reset),
        Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) confirming = false }) {
        if (confirming) reset() else confirming = true
    }
    BasicText(stringResource(R.string.atelier_reset_hint), style = Type.Caption.copy(color = Palette.SecondaryLabel))
}

@Composable
private fun RenameLook(
    name: String, first: FocusRequester, close: () -> Unit, save: (String) -> Boolean,
) {
    var text by remember { mutableStateOf(name) }
    var invalid by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    LookText(stringResource(R.string.atelier_rename), Modifier.fillMaxWidth())
    BasicTextField(
        text, { text = it; invalid = false }, singleLine = true,
        modifier = Modifier.fillMaxWidth().onFocusChanged { editing = it.hasFocus }
            .onPreviewKeyEvent { event ->
                // Single-line fields otherwise consume Down as a cursor move on TV keyboards.
                if (event.nativeKeyEvent.keyCode != NativeKey.KEYCODE_DPAD_DOWN) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyDown) first.requestFocus()
                true
            }
            .border(1.dp, if (editing) controlAccent() else Palette.Hairline, RoundedCornerShape(8.dp))
            .padding(10.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { first.requestFocus() }),
        textStyle = Type.Body.copy(color = Palette.Label),
        cursorBrush = SolidColor(controlAccent()),
    )
    if (invalid) LookText(stringResource(R.string.atelier_name_error), Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
        LookButton(stringResource(R.string.look_save), Modifier.weight(1f), focusRequester = first) {
            invalid = !save(text)
        }
        LookButton(stringResource(R.string.wp_cancel), Modifier.weight(1f), onClick = close)
    }
}

private fun studioCardHeight(design: Edition, grid: Boolean, isSet: Boolean) = when {
    grid && design == Edition.Coast -> 81.dp
    design.side -> if (grid) 86.dp else 134.dp
    grid -> 97.dp
    design == Edition.Ocean -> 147.dp
    isSet && design == Edition.Coast -> 130.dp
    isSet && design == Edition.Silk -> 148.dp
    else -> 97.dp
}

@Composable
private fun LookOption(
    card: LookCard,
    tab: LookTab,
    filter: LookFilter,
    scenery: ImageBitmap?,
    requester: FocusRequester,
    selected: Boolean,
    grid: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val label = card.label?.let { stringResource(it) } ?: card.name.orEmpty()
    val selection = card.selection
    val design = Editions.current
    val isSet = tab == LookTab.Sets
    val height = studioCardHeight(design, grid, isSet)
    Pressable(
        onClick,
        modifier.height(height).semantics { this.selected = selected }.onFocusChanged { if (it.isFocused) onFocus() },
        focusRequester = requester,
        focusedScale = 1.012f,
    ) { state ->
        val accent = controlAccent()
        val focused = state.focused
        val ink = if (focused) controlInk() else Palette.Label
        val pine = design == Edition.Pine
        val ocean = design == Edition.Ocean
        val shape = when {
            pine -> RoundedCornerShape(22.dp, 6.dp, 22.dp, 6.dp)
            ocean -> RoundedCornerShape(TvUi.card)
            else -> RoundedCornerShape(TvUi.control)
        }
        val rim = when {
            focused -> accent
            selected -> accent.copy(.72f)
            else -> Palette.Hairline
        }
        Box(Modifier.fillMaxSize().focusFill(focused, if (focused) accent else Palette.Card.copy(.66f), shape)
            .border(if (focused || selected) 2.dp else 1.dp, rim, shape).padding(2.dp)) {
            val wallpaper = selection.wallpaperId.takeIf { tab == LookTab.Sets || tab == LookTab.Schemes }
            val preview = Modifier.fillMaxSize().padding(bottom = 25.dp).clip(RoundedCornerShape(10.dp))
                .studioBackdrop(scenery, selection.outline, wallpaper)
            when (tab) {
                LookTab.Sets, LookTab.Schemes -> Column(preview) {
                    SkySample(selection, Modifier.fillMaxWidth().weight(.43f))
                    LookPlatePreview(selection.outline, selection.material, Modifier.fillMaxWidth().weight(.57f), selection)
                }
                LookTab.Outline -> LookPlatePreview(selection.outline, selection.material, preview)
                LookTab.Clock -> Box(preview.padding(6.dp), contentAlignment = Alignment.Center) {
                    ClockDigits("20:36", selection.clockStyle, Type.Clock.copy(fontSize = 60.sp, color = Color.White),
                        Modifier.fitClock(), sample = true)
                }
                LookTab.Weather -> Box(preview.padding(4.dp), contentAlignment = Alignment.Center) {
                    Row(Modifier.fitClock(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        weatherSamples.forEach { reading ->
                            WeatherIcon(reading, 0, if (pine) 27.dp else 38.dp, { false }, style = selection.weatherStyle)
                        }
                    }
                }
                LookTab.Material -> LookPlatePreview(null, selection.material, preview)
                LookTab.Icons -> LookIconSample(selection.iconStyle, preview)
                LookTab.Focus -> if (filter == LookFilter.Status) {
                    Box(preview, contentAlignment = Alignment.Center) { LookStatus(selection.statusStyle) }
                } else {
                    LookTiles(selection.iconStyle, selection.focusStyle, selection.focusAccent, preview)
                }
            }
            if (selected && !ocean) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(21.dp)
                    .background(Palette.AccentBrush, CircleShape).border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Check, controlInk(), 15.dp)
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(25.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BasicText(if (card.favorite) "★ $label" else label, Modifier.weight(1f),
                    style = Type.Headline.copy(color = ink, textAlign = if (ocean) TextAlign.Start else TextAlign.Center),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (ocean && selected) GlyphIcon(Glyph.Check, if (focused) ink else accent, 15.dp)
            }
        }
    }
}

@Composable
private fun LookButton(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    quiet: Boolean = false,
    glyph: Glyph? = null,
    onClick: () -> Unit,
) {
    Pressable(onClick, modifier.height(31.dp), enabled, focusRequester, focusedScale = TvUi.buttonScale) { state ->
        val face = actionFace(state.focused, active, quiet = quiet, enabled = enabled,
            primary = active && !quiet && Editions.current.custom)
        Box(face.paint(Modifier.matchParentSize(), RoundedCornerShape(50)))
        val ink = face.ink
        val side = Editions.current.side
        Row(Modifier.align(Alignment.Center).padding(horizontal = if (side) 3.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (glyph != null) GlyphIcon(glyph, ink, 16.dp)
            BasicText(label, style = Type.Headline.copy(color = ink, fontSize = if (side) 14.sp else if (quiet) 15.sp else 14.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LookText(label: String, modifier: Modifier = Modifier, color: Color = Palette.Label) {
    BasicText(
        label, modifier,
        style = Type.Caption.copy(color = color, fontSize = TvUi.detail, textAlign = TextAlign.Center),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SkySample(selection: LookSelection, modifier: Modifier) {
    Box(modifier.specimenLayer(), contentAlignment = Alignment.Center) {
        Row(Modifier.padding(vertical = 1.dp, horizontal = 3.dp).fitClock(),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ClockDigits("20:36", selection.clockStyle, Type.Clock.copy(fontSize = 39.sp, color = Color.White), sample = true)
            WeatherIcon(weatherSamples[1], 0, 24.dp, { false }, style = selection.weatherStyle)
        }
    }
}

// Fixed catalogue specimens make comparisons possible even on a TV without a weather feed.
private val weatherSamples = listOf(WeatherNow(22, WeatherKind.Clear, true),
    WeatherNow(18, WeatherKind.PartlyCloudy, false), WeatherNow(10, WeatherKind.Rain, true))

@Composable
private fun LookStatus(style: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(11.dp)
    val fill = when (style) {
        0 -> Color(0xFFDBE6F4)
        1 -> Color(0xFF172133)
        2 -> Color.Transparent
        else -> Color(0xA0485268)
    }
    Row(
        modifier.background(fill, shape)
            .border(1.dp, Color.White.copy(alpha = if (style == 2) 0f else .24f), shape)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val ink = if (style == 0) Color(0xFF182436) else Color.White
        GlyphIcon(Glyph.Wifi, ink, 12.dp)
        GlyphIcon(Glyph.Switches, ink, 12.dp)
    }
}
