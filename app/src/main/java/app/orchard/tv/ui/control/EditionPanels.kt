package app.orchard.tv.ui.control

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun switchEdition(style: Edition) {
    if (style == Editions.current) return
    Editions.choose(style)
    Wallpapers.rebuildBackdrop()
}

@Composable
internal fun EditionSwitch(requester: FocusRequester, onFocus: (Boolean) -> Unit) {
    val style = Editions.current
    val name = stringResource(style.label)
    val action = stringResource(R.string.edition_switch)
    Pressable({ switchEdition(style.next()) }, Modifier.onFocusChanged { onFocus(it.isFocused) },
        label = "$action · $name", focusRequester = requester) { state ->
        val fill = if (state.focused) Palette.Accent else Palette.Label.copy(.09f)
        val color = if (state.focused) controlInk() else Palette.Label
        Row(Modifier.height(27.dp).focusFill(state.focused, fill, CircleShape).padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            GlyphIcon(Glyph.Palette, color, 14.dp)
            BasicText(if (style.custom) style.code else action, Modifier.widthIn(max = 75.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = Type.Headline.copy(color = color, fontSize = 12.sp))
        }
    }
}

@Composable
internal fun EditionHeading(title: String, modifier: Modifier = Modifier) {
    val style = Editions.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        if (style == Edition.Ocean) GlyphIcon(Glyph.Moon, Palette.Accent, 22.dp)
        if (style == Edition.Pine) Box(Modifier.size(8.dp).background(Color(0xffbd451b), CircleShape))
        val text = Type.Title.copy(fontSize = when (style) {
            Edition.Pine -> 31.sp
            Edition.Silk -> 34.sp
            else -> 25.sp
        })
        BasicText(title, style = if (style == Edition.Pine) text.copy(fontFamily = FontFamily.Serif) else text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (style == Edition.Pine) Box(Modifier.weight(.6f).height(1.dp).background(Palette.Label.copy(.25f)))
        if (style == Edition.Silk) Box(Modifier.size(28.dp, 4.dp).background(Color(0xfffe7c67), CircleShape))
    }
}

@Composable
internal fun Modifier.editionPanel(design: Edition, solid: Boolean = false): Modifier {
    if (design == Edition.Ocean) return oceanSurface(solid)
    val strength = Editions.opacity / 100f
    val light = Palette.lightPanels
    val surface = if (light) Color(0xfffcf8f0) else if (design == Edition.Silk) Color(0xff1a060b) else Color(0xff010811)
    val forced = solid || design.light != light
    val shown = LookStudioState.preview?.wallpaperId ?: Wallpapers.selectedId
    val paired = shown == design.covers.firstOrNull()?.id
    if (design.side) {
        val jade = if (light) Color(0xffc4e3d6) else Color(0xff103e37)
        val paper = if (light) Color(0xfffffbef) else Color(0xff0b2024)
        val gold = if (light) Color(0xfff4e7cd) else Color(0xff39342c)
        val alpha = if (!forced && paired) .46f + strength * .35f else .63f + strength * .32f
        return panelGlass(Brush.linearGradient(listOf(paper, jade, paper, gold)), alpha)
    }
    if (design == Edition.Silk) {
        if (forced || !paired) return panelGlass(SolidColor(surface), .68f + strength * .26f)
        val satin = Brush.verticalGradient(listOf(surface, Color(0xff321225), Color.Black))
        return panelGlass(satin, .24f + strength * .32f)
    }
    val cool = if (light) Color(0xffd4effc) else Color(0xff0f304a)
    val warm = if (light) Color(0xffffe9d7) else Color(0xff372335)
    return panelGlass(Brush.linearGradient(listOf(warm, surface, cool)), .5f + strength * .42f)
}

@Composable
internal fun Modifier.satinBlock(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    if (Palette.accentIsRainbow) {
        val shade = if (Palette.lightPanels) Color.White else Color(0xff040a1a)
        return clip(shape).background(shade.copy(.24f)).border(1.dp, Palette.Label.copy(.18f), shape)
    }
    val tint = if (Palette.lightPanels) Color.White else Color(0xff461419)
    return clip(shape).background(Brush.linearGradient(listOf(tint.copy(.40f + Editions.opacity / 220f),
        Palette.Panel.copy(.72f + Editions.opacity / 380f)))).border(1.dp, Palette.Label.copy(.18f), shape)
}

internal enum class PanelArt(val cell: Int, val edition: Edition) {
    CoastLight(0, Edition.Coast), CoastBlue(1, Edition.Coast), CoastBanner(2, Edition.Coast),
    Bamboo(4, Edition.Pine),
    Aurora(5, Edition.Ocean), Stars(8, Edition.Ocean), OceanNetwork(9, Edition.Ocean), OceanInput(14, Edition.Ocean),
    SilkLight(12, Edition.Silk), SilkRed(13, Edition.Silk),
}

/** Edition switching is cyclic. Keep the next panel ready without pinning every other skin. */
internal fun panelArt(
    resources: Resources, edition: Edition, previous: Map<PanelArt, ImageBitmap> = emptyMap(),
): Map<PanelArt, ImageBitmap> {
    if (!edition.custom) return emptyMap()
    val next = edition.next()
    val needed = PanelArt.entries.filter { it.edition == edition || it.edition == next }
    if (needed.all { it in previous }) return needed.associateWith(previous::getValue)
    val atlas = BitmapFactory.decodeResource(resources, R.drawable.edition_art)
    val w = atlas.width / 4
    val h = atlas.height / 4
    return try {
        needed.associateWith { tile ->
            previous[tile] ?: Bitmap.createBitmap(atlas, tile.cell % 4 * w, tile.cell / 4 * h, w, h).asImageBitmap()
        }
    } finally {
        atlas.recycle()
    }
}

private val LocalArt = compositionLocalOf<Map<PanelArt, ImageBitmap>> { emptyMap() }

@Composable
internal fun EditionArtHost(content: @Composable () -> Unit) {
    val res = LocalContext.current.resources
    val edition = Editions.current
    val atlas by produceState<Map<PanelArt, ImageBitmap>>(emptyMap(), res, edition) {
        val loaded = value
        value = if (!edition.custom) emptyMap() else withContext(Dispatchers.Default) {
            panelArt(res, edition, loaded)
        }
    }
    CompositionLocalProvider(LocalArt provides atlas, content = content)
}

/** Source cells have a two-pixel gutter for WebP interpolation. */
@Composable
internal fun Modifier.editionArt(cell: PanelArt): Modifier {
    val art = LocalArt.current[cell]
    // A cold switch from Classic decodes the atlas off the UI thread. Put the text on
    // its final colour family immediately, even when the previous theme was light.
    val reveal by animateFloatAsState(if (art == null) 0f else 1f,
        tween(if (LocalReducedMotion.current) 0 else 150, easing = Motion.EaseOut), label = "edition-art")
    return drawWithCache {
        val base = when (cell) {
            PanelArt.CoastLight, PanelArt.SilkLight -> listOf(Color(0xffffecd7), Color(0xffe4b497))
            PanelArt.SilkRed -> listOf(Color(0xff91352c), Color(0xff26080f))
            PanelArt.Bamboo -> listOf(Color(0xffaab482), Color(0xff455e42))
            else -> listOf(Color(0xff165890), Color(0xff071430))
        }
        val gradient = Brush.linearGradient(base)
        if (art == null) return@drawWithCache onDrawBehind { drawRect(gradient) }
        val w = art.width
        val h = art.height
        val scale = maxOf(size.width / (w - 6), size.height / (h - 6))
        val sw = (size.width / scale).roundToInt().coerceIn(1, w - 6)
        val sh = (size.height / scale).roundToInt().coerceIn(1, h - 6)
        val start = IntOffset((w - sw) / 2, (h - sh) / 2)
        val to = IntSize(size.width.roundToInt(), size.height.roundToInt())
        val from = IntSize(sw, sh)
        onDrawBehind {
            if (reveal < 1f) drawRect(gradient)
            drawImage(art, start, from, IntOffset.Zero, to, alpha = reveal)
        }
    }
}

@Composable
internal fun EditionFeature(title: String, glyph: Glyph, modifier: Modifier, requester: FocusRequester?, open: () -> Unit) {
    val style = Editions.current
    val first = glyph != Glyph.Wand
    val shape = RoundedCornerShape(if (style == Edition.Pine) 18.dp else 15.dp)
    Pressable(open, modifier, focusRequester = requester, focusedScale = TvUi.buttonScale) { state ->
        val focused = state.focused
        val accent = Palette.Accent
        val line = if (focused) 2.dp else 1.dp
        val rim = if (focused) Color.White else Palette.Label.copy(.22f)
        if (style == Edition.Ocean) {
            OceanFeature(title, glyph, focused)
        } else if (style.side) {
            val ink = if (focused) controlInk() else Palette.Label
            val fill = if (focused) accent else Palette.Panel.copy(.83f)
            Row(Modifier.fillMaxWidth().height(58.dp)
                .clip(shape).editionArt(PanelArt.Bamboo)
                .background(if (focused && Palette.accentIsRainbow) Palette.AccentBrush
                    else Brush.horizontalGradient(listOf(fill, fill, fill.copy(.52f))))
                .border(line, if (focused) rim else Color(0xffc6a36a).copy(.48f), shape).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyph, ink, 23.dp)
                BasicText(title, style = Type.Title.copy(fontSize = 19.sp, color = ink, fontFamily = FontFamily.Serif), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val silk = style == Edition.Silk
            val dark = if (silk) !first else first
            val cell = if (silk) {
                if (first) PanelArt.SilkLight else PanelArt.SilkRed
            } else {
                if (first) PanelArt.CoastLight else PanelArt.CoastBlue
            }
            Box(Modifier.fillMaxSize().clip(shape).background(if (dark) Palette.Panel else Color.White)
                .editionArt(cell).background(if (focused) Color.Transparent else Color.Black.copy(.12f))
                .then(if (focused && Palette.accentIsRainbow) Modifier.border(2.5.dp, Palette.AccentBrush, shape)
                    else Modifier.border(if (focused) 2.5.dp else 1.dp, rim, shape)).padding(TvUi.gutter)) {
                BasicText(title, Modifier.align(Alignment.BottomStart), style = Type.Title.copy(
                    color = if (dark) Color.White else Color(0xff161317), fontSize = if (silk) 22.sp else 17.sp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (focused) Box(Modifier.size(21.dp).align(Alignment.TopEnd)
                    .background(if (dark) Color.White else Color.Black, CircleShape), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Check, if (dark) Color.Black else Color.White, 14.dp)
                }
            }
        }
    }
}
