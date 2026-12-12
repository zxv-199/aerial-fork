package app.orchard.tv.ui.control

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.settings.LookKind
import app.orchard.tv.settings.LookLibrary
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.isStudio
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type

private enum class LookTab(val label: Int, val kind: LookKind? = null) {
    Sets(R.string.look_sets),
    Outline(R.string.look_outlines, LookKind.OUTLINE),
    Material(R.string.look_materials, LookKind.MATERIAL),
    Focus(R.string.look_focus),
    Schemes(R.string.look_schemes),
}

private enum class LookFilter(val label: Int) {
    All(R.string.look_all),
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
    LookFilter.All, LookFilter.Glass, LookFilter.Gradient, LookFilter.Texture, LookFilter.Favorite, LookFilter.Recent,
)
private val focusFilters = listOf(LookFilter.Marks, LookFilter.Colors, LookFilter.Icons, LookFilter.Status)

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

@Composable
internal fun LookStudio(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val library = remember(context) { LookLibrary(context) }
    val owner = remember { Any() }
    val firstFocus = remember { FocusRequester() }
    val base = remember { LookSelection.capture() }
    var draft by remember { mutableStateOf(base) }
    var outlineBase by remember { mutableStateOf(base) }
    var schemeName by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(LookTab.Sets) }
    var filter by remember { mutableStateOf(LookFilter.All) }
    var revision by remember { mutableIntStateOf(0) }
    var notice by remember { mutableIntStateOf(0) }

    DisposableEffect(owner) {
        LookStudioState.begin(owner)
        onDispose { LookStudioState.end(owner) }
    }
    LaunchedEffect(firstFocus) { firstFocus.requestFocus() }

    fun show(selection: LookSelection) {
        notice = 0
        draft = selection
        LookStudioState.update(owner, selection)
    }
    fun apply(selection: LookSelection) {
        library.apply(selection)
        LookStudioState.end(owner)
        onDismiss()
    }

    val schemes = remember(library, revision) { library.schemes }
    val previous = remember(library, revision) { library.previous }
    val kind = tab.kind
    val favorites = remember(library, kind, revision) { kind?.let(library::favorites).orEmpty() }
    val recent = remember(library, kind, revision) { kind?.let(library::recent).orEmpty() }
    val filters = when (tab) {
        LookTab.Outline -> outlineFilters
        LookTab.Material -> materialFilters
        LookTab.Focus -> focusFilters
        LookTab.Sets, LookTab.Schemes -> emptyList()
    }

    val cards = when (tab) {
        LookTab.Sets -> LookSet.entries.map { set ->
            LookCard(set.outline.id, set.wearing(draft), set.outline.label)
        }
        LookTab.Outline -> {
            val outlines = if (filter == LookFilter.Recent) recent.mapNotNull(PlateOutline::fromId)
            else PlateOutline.entries.filter { outline ->
                when (filter) {
                    LookFilter.Favorite -> outline.id in favorites
                    LookFilter.Colorful -> outline.artwork?.frameAspect?.let { it > 0f } == true
                    LookFilter.Luminous -> outline.id in 100..105 || outline == PlateOutline.CrystalWings ||
                        outline.isStudio
                    LookFilter.Engraved -> outline.id in 130..139
                    LookFilter.Classic -> outline.id in 80..87 || outline.id in 106..109
                    else -> true
                }
            }
            outlines.map { LookCard(it.id, outlineBase.withOutline(it), it.label, favorite = it.id in favorites) }
        }
        LookTab.Material -> {
            val materials = if (filter == LookFilter.Recent) recent.mapNotNull(PlateMaterial::fromId)
            else PlateMaterial.entries.filter { material ->
                when (filter) {
                    LookFilter.Favorite -> material.id in favorites
                    LookFilter.Glass -> material.texture == null && !material.horizontalGradient
                    LookFilter.Gradient -> material.horizontalGradient
                    LookFilter.Texture -> material.texture != null
                    else -> true
                }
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
            else -> FocusStyle.entries.map { LookCard(it.key, draft.copy(focusStyle = it), it.label) }
        }
        LookTab.Schemes -> listOfNotNull(previous?.let { LookCard(-1, it, R.string.look_previous) }) +
            schemes.map { LookCard(it.name, it.selection, name = it.name) }
    }

    Column(
        Modifier.fillMaxWidth().focusProperties { onExit = { cancelFocusChange() } }.focusGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LookTab.entries.forEach { value ->
                LookButton(
                    stringResource(value.label), Modifier.weight(1f),
                    active = value == tab,
                    focusRequester = firstFocus.takeIf { value == tab },
                ) {
                    if (tab != value) {
                        tab = value
                        outlineBase = draft
                        filter = if (value == LookTab.Focus) LookFilter.Marks else LookFilter.All
                        schemeName = null
                        notice = 0
                    }
                }
            }
        }
        if (filters.isNotEmpty()) {
            key(tab) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filters.forEach { value ->
                        LookButton(stringResource(value.label), active = value == filter) {
                            filter = value
                            notice = 0
                        }
                    }
                }
            }
        } else {
            Box(Modifier.fillMaxWidth().height(31.dp), contentAlignment = Alignment.CenterStart) {
                LookText(if (tab == LookTab.Sets) {
                    stringResource(R.string.look_set_detail, stringResource(draft.material.label), stringResource(draft.focusStyle.label))
                } else stringResource(R.string.look_saved_count, schemes.size, LookLibrary.MAX_SCHEMES))
            }
        }
        key(tab, filter) {
            if (cards.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(65.dp), contentAlignment = Alignment.Center) {
                    LookText(stringResource(if (tab == LookTab.Schemes) R.string.look_no_schemes else R.string.look_no_choices))
                }
            } else {
                LazyRow(
                    Modifier.fillMaxWidth().height(65.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(cards, key = { it.key }) { card ->
                        LookOption(
                            card, tab, filter,
                            onFocus = {
                                if (tab == LookTab.Schemes) schemeName = card.name
                                show(card.selection)
                            },
                            onClick = { apply(card.selection) },
                        )
                    }
                }
            }
        }
        LookPlatePreview(draft.outline, draft.material, Modifier.fillMaxWidth().height(70.dp), sample = draft)
        val favoriteId = when (kind) {
            LookKind.OUTLINE -> draft.outline.id
            LookKind.MATERIAL -> draft.material.id
            null -> null
        }
        val saveNameFormat = stringResource(R.string.look_new_name)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LookButton(stringResource(R.string.look_apply), Modifier.weight(1f)) { apply(draft) }
            LookButton(stringResource(R.string.look_save), Modifier.weight(1f)) {
                val existing = schemes.mapTo(hashSetOf()) { it.name }
                val name = (1..LookLibrary.MAX_SCHEMES + 1)
                    .map { saveNameFormat.format(it) }
                    .first { it !in existing }
                val saved = library.save(name, draft)
                if (saved) revision++
                notice = if (saved) R.string.look_saved else R.string.look_full
            }
            if (kind != null && favoriteId != null) {
                LookButton(
                    stringResource(if (favoriteId in favorites) R.string.look_unfavorite else R.string.look_favorite),
                    Modifier.weight(1f),
                ) {
                    library.toggleFavorite(kind, favoriteId)
                    revision++
                    notice = 0
                }
            } else if (tab == LookTab.Schemes) {
                val name = schemeName
                var confirming by remember(name) { mutableStateOf(false) }
                LookButton(
                    stringResource(if (confirming) R.string.look_confirm_delete else R.string.look_delete),
                    Modifier.weight(1f).onFocusChanged { if (!it.isFocused) confirming = false },
                    enabled = name != null,
                ) {
                    if (!confirming) {
                        confirming = true
                    } else if (name != null) {
                        library.remove(name)
                        firstFocus.requestFocus()
                        schemeName = null
                        revision++
                        notice = 0
                    }
                }
            }
        }
        if (notice != 0) LookText(stringResource(notice), Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun LookOption(
    card: LookCard,
    tab: LookTab,
    filter: LookFilter,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    val label = card.label?.let { stringResource(it) } ?: card.name.orEmpty()
    val selection = card.selection
    Pressable(
        onClick,
        Modifier.width(141.dp).height(63.dp).onFocusChanged { if (it.isFocused) onFocus() },
        focusedScale = 1.025f,
    ) { state ->
        val accent = controlAccent()
        val text = if (state.focused) controlInk(accent) else Palette.Label
        val shape = RoundedCornerShape(10.dp)
        Column(
            Modifier.fillMaxSize()
                .background(if (state.focused) accent else Palette.Card.copy(alpha = .68f), shape)
                .padding(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val preview = Modifier.fillMaxWidth().height(37.dp)
            when (tab) {
                LookTab.Sets, LookTab.Outline, LookTab.Schemes -> LookPlatePreview(selection.outline, selection.material, preview)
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
