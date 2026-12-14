package app.orchard.tv.ui.wallpaper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.components.consumeTaps
import app.orchard.tv.ui.control.*
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.PanelTone
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type

/** The pages keep one set of settings controls. Each edition owns the surrounding navigation. */
@Composable
internal fun EditionAppearance(
    page: SheetSection,
    targets: Map<SheetSection, FocusRequester>,
    first: FocusRequester,
    track: Modifier,
    studioFocus: FocusRequester,
    studio: () -> Unit,
    dismiss: () -> Unit,
    enter: (SheetSection) -> Unit,
    directory: () -> Unit,
    settings: @Composable () -> Unit,
) {
    val design = Editions.current
    val overview = page == SheetSection.Appearance
    val title = stringResource(R.string.wp_title)
    val nav: @Composable (SheetSection, Modifier) -> Unit = { entry, modifier ->
        val active = entry == page
        val vertical = design == Edition.Ocean || design == Edition.Silk
        val pine = design == Edition.Pine
        val coast = design == Edition.Coast
        val target = if (pine) modifier else modifier.enterSectionOnArrow(horizontalTabs = coast) { enter(entry) }
        Pressable({ enter(entry) }, target, focusRequester = targets.getValue(entry), focusedScale = 1f) { state ->
            val accent = Palette.Accent
            val ink = when {
                state.focused -> controlInk(accent)
                active -> accent
                else -> Palette.Label
            }
            val fill = when {
                state.focused -> accent
                active && vertical -> accent.copy(.14f)
                pine -> Palette.Label.copy(.055f)
                else -> Color.Transparent
            }
            val shape = RoundedCornerShape(if (pine || coast) 22.dp else 12.dp)
            val width = if (coast) Modifier else Modifier.fillMaxWidth()
            Box(width.height(if (pine) 33.dp else 35.dp).background(fill, shape)) {
                Row(Modifier.align(if (coast) Alignment.Center else Alignment.CenterStart).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TvUi.gap)) {
                    if (!coast) GlyphIcon(entry.glyph, ink, 15.dp)
                    val name = if (entry == SheetSection.Appearance) R.string.edition_interface else entry.title
                    BasicText(stringResource(name), style = Type.Headline.copy(color = ink,
                        fontSize = if (coast) 15.sp else 14.sp,
                        fontFamily = if (pine) FontFamily.Serif else Type.Headline.fontFamily),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (active && coast) Box(Modifier.align(Alignment.BottomCenter).size(20.dp, 2.dp).background(ink, CircleShape))
                if (active && vertical) Box(Modifier.align(Alignment.CenterStart).size(3.dp, 16.dp).background(ink, CircleShape))
            }
        }
    }
    @Composable
    fun Close() {
        DashboardButton(stringResource(R.string.sofa_back), Glyph.Close, Modifier.width(35.dp),
            compact = true, iconOnly = true, click = dismiss)
    }
    @Composable
    fun Heading() {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EditionHeading(title, Modifier.weight(1f))
            Close()
        }
    }
    @Composable
    fun Menu(modifier: Modifier) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (entry in SheetSection.entries) nav(entry, Modifier.fillMaxWidth())
        }
    }
    @Composable
    fun Content(modifier: Modifier) {
        Box(modifier.then(track)) { settings() }
    }

    when (design) {
        Edition.Coast -> {
            Box(Modifier.fillMaxSize().padding(top = if (overview) 160.dp else 126.dp),
                contentAlignment = Alignment.TopCenter) {
                Column(Modifier.width(854.dp).consumeTaps().editionPanel(design).padding(TvUi.inset),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditionHeading(title)
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (entry in SheetSection.entries) nav(entry, Modifier)
                        }
                        Close()
                    }
                    if (overview) {
                        Row(track, horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Banner(design, Modifier.width(294.dp).height(147.dp).focusRequester(studioFocus), studio)
                            PanelPreferences(Modifier.weight(1f), first)
                        }
                    } else Content(Modifier.fillMaxWidth().height(196.dp))
                }
            }
        }
        Edition.Ocean -> {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.width(742.dp).consumeTaps().editionPanel(design).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading()
                    Row(horizontalArrangement = Arrangement.spacedBy(TvUi.inset)) {
                        Menu(Modifier.width(174.dp).oceanInset().padding(10.dp))
                        if (overview) {
                            Column(Modifier.weight(1f).then(track), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Banner(design, Modifier.fillMaxWidth().height(115.dp).focusRequester(studioFocus), studio)
                                PanelPreferences(Modifier.fillMaxWidth(), first)
                            }
                        } else Content(Modifier.weight(1f).height(283.dp))
                    }
                }
            }
        }
        Edition.Pine -> {
            Box(Modifier.fillMaxSize().padding(start = 20.dp, top = 14.dp), contentAlignment = Alignment.TopStart) {
                Column(Modifier.width(452.dp).consumeTaps().editionPanel(design).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (overview) {
                        Heading()
                        val all = SheetSection.entries
                        for (i in all.indices step 2) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                nav(all[i], Modifier.weight(1f))
                                val partner = all.getOrNull(i + 1)
                                if (partner != null) nav(partner, Modifier.weight(1f))
                                else Pressable(studio, Modifier.weight(1f), focusRequester = studioFocus, focusedScale = 1.02f) { state ->
                                    Row(Modifier.fillMaxWidth().height(33.dp).clip(CircleShape).editionArt(PanelArt.Bamboo)
                                        .background(if (state.focused) Palette.Accent else Color.White.copy(.48f))
                                        .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val ink = if (state.focused) controlInk(Palette.Accent) else Color(0xff123829)
                                        BasicText(stringResource(R.string.edition_try), Modifier.weight(1f),
                                            style = Type.Headline.copy(color = ink, fontSize = TvUi.body), maxLines = 1)
                                        GlyphIcon(Glyph.ChevronRight, ink, 13.dp)
                                    }
                                }
                            }
                        }
                        PanelPreferences(Modifier.fillMaxWidth().then(track), first)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Pressable(directory, focusRequester = targets.getValue(page), label = title) { state ->
                                val accent = Palette.Accent
                                Box(Modifier.size(32.dp).background(if (state.focused) accent else Palette.Label.copy(.08f), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    GlyphIcon(Glyph.ChevronLeft, if (state.focused) controlInk(accent) else Palette.Label, 16.dp)
                                }
                            }
                            EditionHeading(stringResource(page.title), Modifier.weight(1f))
                            Close()
                        }
                        Content(Modifier.fillMaxWidth().height(288.dp))
                    }
                }
            }
        }
        Edition.Silk -> {
            Box(Modifier.fillMaxSize().padding(top = 46.dp), contentAlignment = Alignment.TopCenter) {
                Row(Modifier.width(916.dp).consumeTaps().editionPanel(design).padding(TvUi.gutter),
                    horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    Column(Modifier.width(229.dp).height(326.dp).clip(RoundedCornerShape(19.dp))
                        .editionArt(PanelArt.SilkRed).background(Brush.verticalGradient(listOf(Color.Black.copy(.15f), Color.Black.copy(.83f))))
                        .padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.fillMaxWidth().then(if (Palette.lightPanels) Modifier.background(
                            Color.White.copy(.88f), RoundedCornerShape(TvUi.control)) else Modifier)) {
                            EditionHeading(title, Modifier.padding(start = 6.dp))
                        }
                        val layer = if (Palette.lightPanels) Modifier.background(Color.White.copy(.89f), RoundedCornerShape(TvUi.control)) else Modifier
                        Menu(Modifier.fillMaxWidth().then(layer))
                    }
                    Column(Modifier.weight(1f).height(326.dp).satinBlock().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(TvUi.gap)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val label = if (overview) design.label else page.title
                            BasicText(stringResource(label), Modifier.weight(1f),
                                style = Type.Title.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Close()
                        }
                        if (overview) {
                            Column(Modifier.fillMaxWidth().then(track), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Banner(design, Modifier.fillMaxWidth().height(85.dp).focusRequester(studioFocus), studio)
                                PanelPreferences(Modifier.fillMaxWidth(), first)
                            }
                        } else Content(Modifier.fillMaxSize())
                    }
                }
            }
        }
        Edition.Classic -> error("Classic uses the settings rail")
    }
}

@Composable
private fun Banner(design: Edition, modifier: Modifier, open: () -> Unit) {
    Pressable(open, modifier, focusedScale = 1.02f) { state ->
        val shape = RoundedCornerShape(TvUi.card)
        val art = Modifier.editionArt(when (design) {
            Edition.Ocean -> PanelArt.Aurora
            Edition.Silk -> PanelArt.SilkRed
            else -> PanelArt.CoastBanner
        })
        Column(Modifier.fillMaxSize().clip(shape).then(art)
            .background(Brush.horizontalGradient(listOf(Color.Black.copy(.58f), Color.Transparent)))
            .border(if (state.focused) 3.dp else 1.dp, if (state.focused) Palette.Accent else Color.White.copy(.38f), shape)
            .padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            if (design != Edition.Silk) BasicText(stringResource(design.label),
                style = Type.Title.copy(color = Color.White, fontSize = 23.sp))
            Row(Modifier.background(Color.White.copy(.86f), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(stringResource(R.string.edition_try), style = Type.Headline.copy(color = Color.Black, fontSize = TvUi.detail))
                GlyphIcon(Glyph.ChevronRight, Color.Black, 11.dp)
            }
        }
    }
}

@Composable
private fun PanelPreferences(modifier: Modifier, first: FocusRequester) {
    val compact = Editions.current.side
    @Composable
    fun Setting(label: Int, content: @Composable RowScope.() -> Unit) {
        Row(Modifier.fillMaxWidth().height(if (compact) 47.dp else 49.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(stringResource(label), Modifier.width(if (compact) 100.dp else 127.dp),
                style = Type.Headline.copy(fontSize = TvUi.body), maxLines = 1, overflow = TextOverflow.Ellipsis)
            content()
        }
    }
    Column(modifier) {
        Setting(R.string.look_panels) {
            listOf(1 to R.string.look_light, 0 to R.string.look_night, 2 to R.string.look_auto).forEach { (mode, label) ->
                val chosen = Editions.mode == mode
                Pressable({ Editions.chooseMode(mode) }, Modifier.weight(1f), focusRequester = first.takeIf { chosen }) { state ->
                    val fill = if (state.focused) Palette.Accent else if (chosen) Palette.Accent.copy(.16f) else Color.Transparent
                    val ink = if (state.focused) controlInk(fill) else if (chosen) Palette.Accent else Palette.Label
                    Row(Modifier.fillMaxWidth().height(33.dp).background(fill, CircleShape),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (chosen) GlyphIcon(Glyph.Check, ink, 13.dp)
                        BasicText(stringResource(label), style = Type.Headline.copy(fontSize = TvUi.body, color = ink),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Hairline))
        Setting(R.string.look_tint) {
            for (tone in PanelTone.entries) {
                val active = Editions.tint == tone.id
                val colors = if (tone == PanelTone.Rainbow) Palette.Rainbow else listOf(tone.bright, tone.deep)
                Pressable({ Editions.chooseTint(tone.id) }, Modifier.weight(1f), label = stringResource(tone.label)) { state ->
                    val color = if (state.focused) Palette.Label else Color.Transparent
                    Box(Modifier.align(Alignment.Center).size(if (compact) 24.dp else 30.dp)
                        .border(2.dp, color, CircleShape).padding(3.dp).background(Brush.linearGradient(colors), CircleShape),
                        contentAlignment = Alignment.Center) {
                        if (active) GlyphIcon(Glyph.Check, Color.White, 13.dp)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Hairline))
        Setting(R.string.scene_opacity) {
            SliderRow(Glyph.Sun, stringResource(R.string.scene_opacity), Editions.opacity / 100f,
                stringResource(R.string.cc_scale_value, Editions.opacity), 20,
                { Editions.chooseOpacity(Editions.opacity + it * 5) }, showLabel = false) { Editions.chooseOpacity(70) }
        }
    }
}
