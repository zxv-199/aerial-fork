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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import app.orchard.tv.settings.Cover
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.wallpaper.Wallpapers
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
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
import app.orchard.tv.settings.isStudio
import app.orchard.tv.settings.suggestedFocus
import app.orchard.tv.settings.suggestedMaterials
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.home.LocalAssignedLook
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import kotlinx.coroutines.delay

private enum class LookTab(val label: Int, val kind: LookKind? = null) {
    Sets(R.string.look_sets, LookKind.SET),
    Outline(R.string.look_outlines, LookKind.OUTLINE),
    Material(R.string.look_materials, LookKind.MATERIAL),
    Focus(R.string.st_group_focus),
    Icons(R.string.look_icons),
    Schemes(R.string.atelier_mine),
}

private enum class LookFilter(val label: Int) {
    All(R.string.look_all),
    Saved(R.string.atelier_saved_tab),
    History(R.string.atelier_history),
    Nature(R.string.atelier_nature),
    East(R.string.atelier_east),
    Luxe(R.string.atelier_luxe),
    Motion(R.string.atelier_space),
    Pair(R.string.atelier_pair),
    Favorite(R.string.look_favorites),
    Recent(R.string.look_recent),
    Colorful(R.string.look_colorful),
    Luminous(R.string.look_luminous),
    Engraved(R.string.look_engraved),
    Classic(R.string.look_classic),
    Glass(R.string.look_glass),
    Gradient(R.string.look_gradient),
    Texture(R.string.look_texture),
    Marks(R.string.look_marks),
    Colors(R.string.look_colors),
    Icons(R.string.look_icons),
    Status(R.string.look_status),
}

// The featured row order is independent of persisted IDs and favorite/history ordering.
private val studioOutlines = listOf(
    PlateOutline.WhaleTide, PlateOutline.CrystalWings, PlateOutline.Cloud,
    PlateOutline.Wisteria, PlateOutline.NeonPrism, PlateOutline.LunarCrescent,
).let { featured -> featured + PlateOutline.entries.filterNot { it in featured } }

private val outlineFilters = listOf(
    LookFilter.All, LookFilter.Colorful, LookFilter.Luminous, LookFilter.Engraved,
    LookFilter.Classic, LookFilter.Favorite, LookFilter.Recent,
)
private val materialFilters = listOf(
    LookFilter.All, LookFilter.Pair, LookFilter.Glass, LookFilter.Gradient, LookFilter.Texture, LookFilter.Favorite, LookFilter.Recent,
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

private fun LookSet.family() = when (this) {
    LookSet.Ice, LookSet.Moonbay, LookSet.IceLace, LookSet.Wisteria -> LookFilter.Nature
    LookSet.Gold, LookSet.Jade, LookSet.Bamboo, LookSet.Auspice -> LookFilter.East
    LookSet.Silk, LookSet.Monarch, LookSet.Compass, LookSet.RoseWindow -> LookFilter.Luxe
    LookSet.Space, LookSet.Afterglow, LookSet.Sport, LookSet.Vinyl -> LookFilter.Motion
}

private fun filters(tab: LookTab) = when (tab) {
    LookTab.Sets -> listOf(LookFilter.All, LookFilter.Nature, LookFilter.East, LookFilter.Luxe,
        LookFilter.Motion, LookFilter.Favorite, LookFilter.Recent)
    LookTab.Outline -> outlineFilters
    LookTab.Material -> materialFilters
    LookTab.Focus -> focusFilters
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
                LookFilter.All -> LookSet.entries
                LookFilter.Favorite -> LookSet.entries.filter { it.outline.id in favorites }
                LookFilter.Recent -> recent.mapNotNull { id -> LookSet.entries.find { it.outline.id == id } }
                else -> LookSet.entries.filter { it.family() == filter }
            }
            val style = Editions.current
            val featured = style.covers.filter { cover ->
                when (filter) {
                    LookFilter.All -> true
                    LookFilter.Favorite -> cover.setId in favorites
                    LookFilter.Recent -> cover.setId in recent
                    else -> false
                }
            }.map { cover ->
                val set = when (style) {
                    Edition.Pine -> LookSet.Bamboo
                    Edition.Silk -> LookSet.Silk
                    Edition.Ocean -> LookSet.Moonbay
                    else -> LookSet.Ice
                }
                val look = set.complete(draft).copy(wallpaperId = cover.id, dock = style, iconStyle = IconStyle.SoftGlass)
                LookCard(cover.setId, options.combine(draft, look), cover.label, favorite = cover.setId in favorites)
            }
            val regular = sets.map { set ->
                LookCard(set.outline.id, options.combine(draft, set.complete(draft)), set.outline.label,
                    favorite = set.outline.id in favorites)
            }
            when {
                filter == LookFilter.Recent -> (featured + regular).sortedBy { recent.indexOf(it.key) }
                style == Edition.Silk && filter == LookFilter.All -> featured.take(2) + regular + featured.drop(2)
                else -> featured + regular
            }
        }
        LookTab.Outline -> {
            val outlines = if (filter == LookFilter.Recent) recent.mapNotNull(PlateOutline::fromId)
            else studioOutlines.filter { outline ->
                when (filter) {
                    LookFilter.Favorite -> outline.id in favorites
                    LookFilter.Colorful -> outline.artwork?.frameAspect?.let { it > 0f } == true
                    LookFilter.Luminous -> outline.id in 100..105 || outline == PlateOutline.CrystalWings || outline.isStudio
                    LookFilter.Engraved -> outline.id in 130..139
                    LookFilter.Classic -> outline.id in 80..87 || outline.id in 106..109
                    else -> true
                }
            }
            outlines.map { LookCard(it.id, options.combine(draft, draft.withOutline(it)), it.label, favorite = it.id in favorites) }
        }
        LookTab.Material -> {
            val materials = when (filter) {
                LookFilter.Recent -> recent.mapNotNull(PlateMaterial::fromId)
                LookFilter.Pair -> draft.outline.suggestedMaterials()
                LookFilter.Favorite -> PlateMaterial.entries.filter { it.id in favorites }
                LookFilter.Glass -> PlateMaterial.entries.filter { it.texture == null && !it.horizontalGradient }
                LookFilter.Gradient -> PlateMaterial.entries.filter { it.horizontalGradient }
                LookFilter.Texture -> PlateMaterial.entries.filter { it.texture != null }
                else -> PlateMaterial.entries
            }
            materials.map { LookCard(it.id, draft.copy(material = it, dock = null), it.label, favorite = it.id in favorites) }
        }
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

private const val COLUMNS = 3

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
    var draft by remember { mutableStateOf(base) }
    var priorToSet by remember { mutableStateOf(base) }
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
        }
    }
    LaunchedEffect(page) { onTools(page != StudioPage.Browse) }
    LaunchedEffect(page, tab) { firstFocus.requestFocus() }
    LaunchedEffect(draft, comparing) {
        // Skip intermediate full-sized renders during a burst of D-pad events.
        if (!comparing) delay(32)
        LookStudioState.update(owner, if (comparing) base else draft)
    }
    LaunchedEffect(notice) {
        if (notice != 0) {
            delay(2300)
            notice = 0
        }
    }
    BackHandler(enabled = full || page != StudioPage.Browse) {
        if (full) onFull(false) else page = StudioPage.Browse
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
        if (next == LookTab.Sets && tab != next) priorToSet = draft
        if (next == LookTab.Outline && tab != next) {
            draft = (if (tab == LookTab.Sets) priorToSet else draft).copy(wallpaperId = null)
        }
        tab = next
        filter = category
        schemeName = null
        notice = 0
    }
    val kind = tab.kind
    val favorites = remember(kind, revision) { kind?.let(library::favorites).orEmpty() }
    val choices = remember(tab) { filters(tab) }
    val schemeCount = remember(revision) { library.schemes.size }
    // Capture the other pieces once per category, so hovering cannot modify the next card.
    val cards = remember(tab, filter, options, revision) {
        cardsFor(tab, filter, draft, options, library, favorites)
    }
    var index by remember(cards, tab, filter, revision) {
        val selected = cards.indexOfFirst { it.selection == draft && (schemeName == null || it.name == schemeName) }
        val last = cards.indexOfFirst { it.key == lastKeys[tab to filter] }
        val matched = if (design.custom && tab == LookTab.Sets) {
            cards.indexOfFirst { it.selection.wallpaperId == Wallpapers.selectedId }
        } else cards.indexOfFirst { it.selection.outline == draft.outline }
        mutableIntStateOf(when {
            selected >= 0 -> selected
            last >= 0 -> last
            matched >= 0 -> matched
            else -> 0
        })
    }
    fun preview(i: Int) {
        val card = cards.getOrNull(i) ?: return
        index = i
        lastKeys[tab to filter] = card.key
        draft = card.selection
        schemeName = card.name
        notice = 0
    }
    // The checked set and footer action must agree even before focus leaves the tab.
    LaunchedEffect(tab, filter) {
        if (tab == LookTab.Sets) preview(index)
    }
    val capacity = when {
        design.side -> if (options.grid || tab == LookTab.Sets) 4 else 2
        design == Edition.Coast -> 4
        design == Edition.Silk -> 3
        options.grid -> COLUMNS * 2
        else -> COLUMNS
    }
    val start = index / capacity * capacity
    if (page == StudioPage.Browse && !full && tab != LookTab.Focus && tab != LookTab.Icons && cards.isNotEmpty()) {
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
                event.isSelect() -> onCompare(down)
                code == NativeKey.KEYCODE_BACK || code == NativeKey.KEYCODE_ESCAPE -> return@onPreviewKeyEvent false
                down && !comparing && cards.isNotEmpty() && code == NativeKey.KEYCODE_DPAD_RIGHT ->
                    preview((index + 1) % cards.size)
                down && !comparing && cards.isNotEmpty() && code == NativeKey.KEYCODE_DPAD_LEFT ->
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LookButton(stringResource(if (options.grid) R.string.atelier_row else R.string.atelier_grid),
                    Modifier.weight(1f)) {
                    update(options.copy(grid = !options.grid))
                    page = StudioPage.Browse
                }
                LookButton(stringResource(R.string.atelier_bind), Modifier.weight(1f)) { page = StudioPage.Bindings }
            }
            StudioTools(options, firstFocus, ::update, { page = StudioPage.Browse }, {
                val set = LookSet.entries.filterNot { it.outline == draft.outline }.random()
                draft = options.combine(draft, set.complete(draft))
                pick(LookTab.Sets, LookFilter.All)
                revision++
                page = StudioPage.Browse
            }) { apply(LookSelection.defaults()) }
            return@Column
        }
        @Composable
        fun Tabs(modifier: Modifier) {
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (design.side) 1.dp else 5.dp)) {
                LookTab.entries.forEach { value ->
                    LookButton(
                        stringResource(value.label), Modifier.weight(if (value == LookTab.Schemes) 1.35f else 1f),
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
            Pressable(onClick = onDismiss, label = stringResource(R.string.wp_cancel)) { state ->
                val ink = if (state.focused) controlInk(controlAccent()) else Palette.Label
                Box(Modifier.size(32.dp).background(if (state.focused) controlAccent() else Color.Transparent, CircleShape),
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
            key(tab, filter) {
                StudioCards(cards, tab, filter, index, start, capacity, ::preview) { apply(it.selection) }
            }
        }
        val name = schemeName
        val position = if (cards.isNotEmpty()) "${index + 1} / ${cards.size}" else ""
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Hairline))
        val format = stringResource(R.string.look_new_name)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (kind != null) {
                val id = when (kind) {
                    LookKind.SET -> Cover.find(draft.wallpaperId)?.setId ?: draft.outline.id
                    LookKind.MATERIAL -> draft.material.id
                    else -> draft.outline.id
                }
                LookButton(
                    stringResource(if (id in favorites) R.string.look_unfavorite else R.string.look_favorites),
                    Modifier.width(if (design.side) 61.dp else 112.dp), enabled = tab != LookTab.Sets || id < 0 || draft.outline.isStudio,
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
            if (!design.side) LookText(status, Modifier.weight(1.4f), if (notice != 0) controlAccent() else Palette.SecondaryLabel)
            LookButton(stringResource(R.string.atelier_more), Modifier.width(if (design.side) 44.dp else 82.dp), quiet = true) { page = StudioPage.Tools }
            LookButton(stringResource(R.string.atelier_full), Modifier.width(if (design.side) 65.dp else 112.dp)) { onFull(true) }
            LookButton(stringResource(R.string.look_save), Modifier.width(if (design.side) 65.dp else 112.dp)) {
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
                draft.wallpaperId != null -> R.string.studio_apply_set
                tab == LookTab.Outline -> R.string.studio_apply_outline
                else -> R.string.look_apply
            }
            LookButton(stringResource(applyLabel), Modifier.width(if (design.side) 74.dp else 118.dp), active = true) { apply(draft) }
        }
        if (design.side && notice != 0) LookText(stringResource(notice), color = controlAccent())
    }
}

/** Keep a bounded number of focus nodes and thumbnails mounted, even for large catalogues. */
@Composable
private fun SilkCarousel(cards: List<LookCard>, index: Int, preview: (Int) -> Unit, apply: (LookCard) -> Unit) {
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
        }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (offset in -1..1) {
            val i = (index + cards.size + offset) % cards.size
            val center = offset == 0
            LookOption(cards[i], LookTab.Sets, LookFilter.All, null, targets[offset + 1], center,
                Modifier.weight(if (center) 1.3f else 1f).height(if (center) 183.dp else 148.dp)
                    .graphicsLayer { rotationY = -offset * 16f; cameraDistance = 540f * density },
                onFocus = { if (!center) targets[1].requestFocus() },
                onClick = { if (center) apply(cards[i]) else preview(i) })
        }
    }
}

@Composable
private fun StudioCards(
    cards: List<LookCard>, tab: LookTab, filter: LookFilter, index: Int, start: Int, capacity: Int,
    preview: (Int) -> Unit, apply: (LookCard) -> Unit,
) {
    val design = Editions.current
    val columns = when {
        design.side -> 2
        design == Edition.Coast -> 4
        else -> COLUMNS
    }
    if (tab == LookTab.Sets && design == Edition.Silk && cards.size >= 3) {
        SilkCarousel(cards, index, preview, apply)
        return
    }
    val scenery = if (tab == LookTab.Outline || tab == LookTab.Sets || tab == LookTab.Schemes) {
        rememberStudioScenery()
    } else null
    val slots = remember(capacity) { List(capacity) { FocusRequester() } }
    var jump by remember { mutableIntStateOf(-1) }
    LaunchedEffect(jump) {
        if (jump >= 0) {
            slots[jump % capacity].requestFocus()
            jump = -1
        }
    }
    Column(
        Modifier.fillMaxWidth().focusProperties {
            onEnter = { slots[index % capacity].requestFocus() }
        }.focusGroup(), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in 0 until capacity step columns) {
            if (row + start >= cards.size) break
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                for (slot in row until row + columns) {
                    val i = start + slot
                    if (i >= cards.size) {
                        Box(Modifier.weight(1f))
                        continue
                    }
                    val card = cards[i]
                    LookOption(
                        card, tab, filter, scenery, slots[slot], i == index, Modifier.weight(1f).onPreviewKeyEvent { event ->
                            val delta = when (event.nativeKeyEvent.keyCode) {
                                NativeKey.KEYCODE_DPAD_LEFT -> -1
                                NativeKey.KEYCODE_DPAD_RIGHT -> 1
                                else -> return@onPreviewKeyEvent false
                            }
                            if (event.type == KeyEventType.KeyDown) {
                                val next = (i + delta + cards.size) % cards.size
                                if (next / capacity != i / capacity) {
                                    preview(next)
                                    jump = next
                                } else slots[next % capacity].requestFocus()
                            }
                            true
                        },
                        onFocus = { preview(i) }, onClick = { apply(card) },
                    )
                }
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LookButton(stringResource(R.string.atelier_edit), Modifier.weight(1f), focusRequester = first, onClick = close)
        LookButton(stringResource(R.string.atelier_inspire), Modifier.weight(1f), onClick = inspire)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LookButton(stringResource(R.string.look_save), Modifier.weight(1f), focusRequester = first) {
            invalid = !save(text)
        }
        LookButton(stringResource(R.string.wp_cancel), Modifier.weight(1f), onClick = close)
    }
}

@Composable
private fun LookOption(
    card: LookCard,
    tab: LookTab,
    filter: LookFilter,
    scenery: ImageBitmap?,
    requester: FocusRequester,
    selected: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val label = card.label?.let { stringResource(it) } ?: card.name.orEmpty()
    val selection = card.selection
    val design = Editions.current
    val photo = tab == LookTab.Sets && design.custom
    val height = when {
        !photo -> 97.dp
        design.side -> 101.dp
        design == Edition.Silk -> 175.dp
        else -> 130.dp
    }
    Pressable(
        onClick,
        modifier.height(height).onFocusChanged { if (it.isFocused) onFocus() },
        focusRequester = requester,
        focusedScale = 1.012f,
    ) { state ->
        val accent = controlAccent()
        val focused = state.focused
        val ink = if (focused) controlInk(accent) else Palette.Label
        val pine = photo && design == Edition.Pine
        val shape = if (pine) RoundedCornerShape(22.dp, 6.dp, 22.dp, 6.dp) else RoundedCornerShape(12.dp)
        val rim = when {
            focused -> accent
            selected -> accent.copy(.72f)
            else -> Palette.Hairline
        }
        if (photo) {
            val cover = Cover.find(selection.wallpaperId)
            val backdrop = if (cover != null && cover.cell >= 0) Modifier.editionArt(cover.cell)
                else Modifier.studioBackdrop(scenery, selection.outline, selection.wallpaperId)
            Box(Modifier.fillMaxSize().clip(shape).then(backdrop)
                .background(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color(0xbd05091a)))
                .border(if (focused) 3.dp else 1.dp, if (selected && !focused) Color.White else rim, shape)
                .padding(10.dp)) {
                if (selected) Box(Modifier.align(Alignment.TopEnd).size(21.dp).background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Check, if (Palette.lightPanels) accent else Color.Black, 14.dp)
                }
                if (pine) {
                    Row(Modifier.align(Alignment.BottomStart).background(Color(0xeefbf5e8), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(5.dp, 10.dp).background(Color(0xffab452c), RoundedCornerShape(1.dp)))
                        BasicText(label, style = Type.Title.copy(color = Color(0xff18372b), fontSize = 14.sp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    return@Box
                }
                BasicText(label, Modifier.align(Alignment.BottomStart).padding(end = 70.dp), style = Type.Title.copy(
                    color = Color.White, fontSize = if (design.side) 15.sp else 18.sp), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Row(Modifier.align(Alignment.BottomEnd).background(Color.White.copy(.17f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (glyph in listOf(Glyph.ShelfSize, Glyph.Wand, Glyph.Photo))
                        GlyphIcon(glyph, Color.White, 11.dp)
                }
            }
            return@Pressable
        }
        Box(Modifier.fillMaxSize().background(if (focused) accent else Palette.Card.copy(.66f), shape)
            .border(if (focused || selected) 2.dp else 1.dp, rim, shape).padding(2.dp)) {
            val wallpaper = selection.wallpaperId.takeIf { tab == LookTab.Sets || tab == LookTab.Schemes }
            val preview = Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(10.dp))
                .studioBackdrop(scenery, selection.outline, wallpaper)
            when (tab) {
                LookTab.Sets, LookTab.Outline, LookTab.Schemes -> LookPlatePreview(selection.outline, selection.material, preview)
                LookTab.Material -> LookPlatePreview(null, selection.material, preview)
                LookTab.Focus, LookTab.Icons -> if (filter == LookFilter.Status) {
                    Box(preview, contentAlignment = Alignment.Center) { LookStatus(selection.statusStyle) }
                } else {
                    LookTiles(selection.iconStyle, selection.focusStyle, selection.focusAccent, preview)
                }
            }
            if (selected) {
                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(21.dp)
                    .background(accent, CircleShape).border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Check, controlInk(accent), 15.dp)
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).height(25.dp), contentAlignment = Alignment.Center) {
                BasicText(if (card.favorite) "★ $label" else label, style = Type.Headline.copy(color = ink),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Pressable(onClick, modifier.height(31.dp), enabled, focusRequester, focusedScale = 1.035f) { state ->
        val accent = controlAccent()
        val shape = RoundedCornerShape(50)
        val primary = active && !quiet && Editions.current.custom && enabled
        Box(
            Modifier.matchParentSize().background(
                when {
                    state.focused -> accent
                    primary -> accent.copy(.9f)
                    active -> accent.copy(alpha = .19f)
                    quiet -> Color.Transparent
                    else -> Palette.Label.copy(alpha = .075f)
                },
                shape,
            ).then(if (state.focused && primary) Modifier.border(2.dp, controlInk(accent), shape) else Modifier),
        )
        val ink = when {
            state.focused || primary -> controlInk(accent)
            !enabled -> Palette.SecondaryLabel
            active -> accent
            else -> Palette.Label
        }
        val side = Editions.current.side
        Row(Modifier.align(Alignment.Center).padding(horizontal = if (side) 3.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (glyph != null) GlyphIcon(glyph, ink, 16.dp)
            BasicText(label, style = Type.Headline.copy(color = ink, fontSize = if (side) 12.sp else if (quiet) 15.sp else 14.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LookText(label: String, modifier: Modifier = Modifier, color: Color = Palette.Label) {
    BasicText(
        label, modifier,
        style = Type.Caption.copy(color = color, fontSize = 13.sp, textAlign = TextAlign.Center),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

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
