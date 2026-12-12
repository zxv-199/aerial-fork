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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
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
    Focus(R.string.look_focus),
    Schemes(R.string.atelier_mine),
    Auto(R.string.atelier_bind),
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

private val outlineFilters = listOf(
    LookFilter.All, LookFilter.Colorful, LookFilter.Luminous, LookFilter.Engraved,
    LookFilter.Classic, LookFilter.Favorite, LookFilter.Recent,
)
private val materialFilters = listOf(
    LookFilter.All, LookFilter.Pair, LookFilter.Glass, LookFilter.Gradient, LookFilter.Texture, LookFilter.Favorite, LookFilter.Recent,
)
private val focusFilters = listOf(LookFilter.Marks, LookFilter.Pair, LookFilter.Colors, LookFilter.Icons, LookFilter.Status)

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
    LookTab.Schemes -> listOf(LookFilter.Saved, LookFilter.History)
    LookTab.Auto -> emptyList()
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
            sets.map { set ->
                LookCard(set.outline.id, options.combine(draft, set.wearing(draft)), set.outline.label,
                    favorite = set.outline.id in favorites)
            }
        }
        LookTab.Outline -> {
            val outlines = if (filter == LookFilter.Recent) recent.mapNotNull(PlateOutline::fromId)
            else PlateOutline.entries.filter { outline ->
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
            materials.map { LookCard(it.id, draft.copy(material = it), it.label, favorite = it.id in favorites) }
        }
        LookTab.Focus -> when (filter) {
            LookFilter.Colors -> focusAccentLabels.mapIndexed { index, label ->
                LookCard(index, draft.copy(focusAccent = index), label)
            }
            LookFilter.Icons -> IconStyle.entries.map { LookCard(it.id, draft.copy(iconStyle = it), it.label) }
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
        LookTab.Auto -> emptyList()
    }
}

private enum class StudioPage { Browse, Tools, Rename }

private const val COLUMNS = 4

@Composable
internal fun LookStudio(
    full: Boolean, onFull: (Boolean) -> Unit, comparing: Boolean, onCompare: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val assigned = LocalAssignedLook.current
    val library = assigned.library
    val assignments = assigned.assignments
    val owner = remember { Any() }
    val firstFocus = remember { FocusRequester() }
    val base = remember { assignments.selection ?: LookSelection.capture() }
    var draft by remember { mutableStateOf(base) }
    var tab by remember { mutableStateOf(LookTab.Sets) }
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
    LaunchedEffect(page) { firstFocus.requestFocus() }
    LaunchedEffect(draft, comparing) {
        // Skip intermediate full-sized renders during a burst of D-pad events.
        if (!comparing) delay(56)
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
        val matched = cards.indexOfFirst { it.selection.outline == draft.outline }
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
    val capacity = if (options.grid) COLUMNS * 2 else COLUMNS
    val start = index / capacity * capacity
    if (page == StudioPage.Browse && !full && tab != LookTab.Focus && cards.isNotEmpty()) {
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
        verticalArrangement = Arrangement.spacedBy(7.dp),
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
        if (page == StudioPage.Tools) {
            StudioTools(options, firstFocus, ::update, { page = StudioPage.Browse }, {
                val set = LookSet.entries.filterNot { it.outline == draft.outline }.random()
                draft = options.combine(draft, set.wearing(draft))
                pick(LookTab.Sets, LookFilter.All)
                revision++
                page = StudioPage.Browse
            }) { apply(LookSelection.defaults()) }
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LookTab.entries.forEach { value ->
                LookButton(
                    stringResource(value.label), Modifier.weight(1f), active = value == tab,
                    focusRequester = firstFocus.takeIf { value == tab },
                ) {
                    if (tab != value) pick(value, filters(value).firstOrNull() ?: LookFilter.All)
                }
            }
        }
        if (tab == LookTab.Auto) {
            BindingRows(assignments, draft) { slot, value ->
                library.bind(slot, assignments.wallpaperId, value)
                notice = R.string.atelier_saved
            }
            if (notice != 0) LookText(stringResource(notice), Modifier.fillMaxWidth(), controlAccent())
            return@Column
        }
        key(tab) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    choices.forEach { value ->
                        LookButton(stringResource(value.label), active = value == filter) {
                            if (filter != value) pick(tab, value)
                        }
                    }
                }
                LookButton(stringResource(if (options.grid) R.string.atelier_row else R.string.atelier_grid)) {
                    update(options.copy(grid = !options.grid))
                }
            }
        }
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
        Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            LookText(if (filter == LookFilter.Saved) stringResource(R.string.look_saved_count,
                schemeCount, LookLibrary.MAX_SCHEMES) else position, color = controlAccent())
            val line = if (notice != 0) stringResource(notice) else {
                listOf(draft.outline.label, draft.material.label, draft.focusStyle.label)
                    .map { stringResource(it) }.joinToString("  ·  ")
            }
            LookText(line, Modifier.weight(1f), if (notice != 0) controlAccent() else Palette.Label)
            LookText(stringResource(assignments.active.title()), color = controlAccent())
        }
        val format = stringResource(R.string.look_new_name)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LookButton(stringResource(R.string.look_apply), Modifier.weight(1f), active = true) { apply(draft) }
            LookButton(stringResource(R.string.atelier_full), Modifier.weight(1f)) { onFull(true) }
            LookButton(stringResource(R.string.look_save), Modifier.weight(1f)) {
                val existing = library.schemes.mapTo(hashSetOf()) { it.name }
                val title = (1..LookLibrary.MAX_SCHEMES + 1).map { format.format(it) }.first { it !in existing }
                val saved = library.save(title, draft)
                if (saved) {
                    if (filter == LookFilter.Saved) schemeName = title
                    revision++
                }
                notice = if (saved) R.string.look_saved else R.string.look_full
            }
            if (kind != null) {
                val id = if (kind == LookKind.MATERIAL) draft.material.id else draft.outline.id
                LookButton(
                    stringResource(if (id in favorites) R.string.look_unfavorite else R.string.look_favorite),
                    Modifier.weight(1f), enabled = tab != LookTab.Sets || draft.outline.isStudio,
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
            LookButton(stringResource(R.string.atelier_more), Modifier.weight(.75f)) { page = StudioPage.Tools }
        }
    }
}

/** Keep a bounded number of focus nodes and thumbnails mounted, even for large catalogues. */
@Composable
private fun StudioCards(
    cards: List<LookCard>, tab: LookTab, filter: LookFilter, index: Int, start: Int, capacity: Int,
    preview: (Int) -> Unit, apply: (LookCard) -> Unit,
) {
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
        }.focusGroup(), verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (row in 0 until capacity step COLUMNS) {
            if (row + start >= cards.size) break
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (slot in row until row + COLUMNS) {
                    val i = start + slot
                    if (i >= cards.size) {
                        Box(Modifier.weight(1f))
                        continue
                    }
                    val card = cards[i]
                    LookOption(
                        card, tab, filter, slots[slot], i == index, Modifier.weight(1f).onPreviewKeyEvent { event ->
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
    requester: FocusRequester,
    selected: Boolean,
    modifier: Modifier,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val label = card.label?.let { stringResource(it) } ?: card.name.orEmpty()
    val selection = card.selection
    Pressable(
        onClick,
        modifier.height(63.dp).onFocusChanged { if (it.isFocused) onFocus() },
        focusRequester = requester,
        focusedScale = 1.025f,
    ) { state ->
        val accent = controlAccent()
        val text = if (state.focused) controlInk(accent) else Palette.Label
        val shape = RoundedCornerShape(10.dp)
        Column(
            Modifier.fillMaxSize()
                .background(if (state.focused) accent else Palette.Card.copy(alpha = .68f), shape)
                .border(1.dp, if (selected) accent else Palette.Hairline, shape)
                .padding(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val preview = Modifier.fillMaxWidth().height(37.dp)
            when (tab) {
                LookTab.Sets, LookTab.Outline, LookTab.Schemes, LookTab.Auto -> LookPlatePreview(selection.outline, selection.material, preview)
                LookTab.Material -> LookPlatePreview(null, selection.material, preview)
                LookTab.Focus -> if (filter == LookFilter.Status) {
                    Box(preview, contentAlignment = Alignment.Center) { LookStatus(selection.statusStyle) }
                } else {
                    LookTiles(selection.iconStyle, selection.focusStyle, selection.focusAccent, preview)
                }
            }
            LookText(if (card.favorite) "★ $label" else label, color = text)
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
    onClick: () -> Unit,
) {
    Pressable(onClick, modifier.height(31.dp), enabled, focusRequester, focusedScale = 1.035f) { state ->
        val accent = controlAccent()
        val shape = RoundedCornerShape(8.dp)
        Box(
            Modifier.matchParentSize().background(
                when {
                    state.focused -> accent
                    active -> accent.copy(alpha = .16f)
                    else -> Palette.Card.copy(alpha = .65f)
                },
                shape,
            ),
        )
        LookText(
            label, Modifier.align(Alignment.Center).padding(horizontal = 7.dp),
            color = when {
                state.focused -> controlInk(accent)
                !enabled -> Palette.SecondaryLabel
                active -> accent
                else -> Palette.Label
            },
        )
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
