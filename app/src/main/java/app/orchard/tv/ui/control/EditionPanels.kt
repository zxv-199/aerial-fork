package app.orchard.tv.ui.control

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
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
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
        val color = if (state.focused) controlInk(fill) else Palette.Label
        Row(Modifier.height(27.dp).background(fill, CircleShape).padding(horizontal = 9.dp),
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
    val strength = Editions.opacity / 100f
    val light = Palette.lightPanels
    val surface = if (light) Color(0xfffcf8f0) else if (design == Edition.Silk) Color(0xff1a060b) else Color(0xff010811)
    val forced = solid || design.light != light
    val shown = LookStudioState.preview?.wallpaperId ?: Wallpapers.selectedId
    val paired = shown == design.covers.firstOrNull()?.id
    if (design.side) {
        val alpha = if (!forced && paired) strength * .24f else .68f + strength * .3f
        val left = if (design == Edition.Pine) alpha else alpha * .85f
        return background(Brush.horizontalGradient(listOf(surface.copy(left), surface.copy(alpha))),
            RoundedCornerShape(23.dp))
    }
    if (design == Edition.Silk) return if (forced || !paired) background(surface.copy(.76f + strength * .2f), RoundedCornerShape(23.dp))
        else background(Brush.verticalGradient(listOf(Color.Black.copy(.29f), Color.Black.copy(.1f),
            Color.Black.copy(.35f + .18f * strength))), RoundedCornerShape(23.dp))
    val shape = RoundedCornerShape(25.dp)
    val cool = if (light) Color(0xffd4effc) else Color(0xff0f304a)
    val warm = if (light) Color(0xffffe9d7) else Color(0xff372335)
    val opacity = .65f + strength * .35f
    val fill = Brush.linearGradient(listOf(warm.copy(opacity), surface.copy(opacity), cool.copy(opacity)))
    return clip(shape).background(fill).border(1.dp, Color.White.copy(.77f), shape)
}

@Composable
internal fun Modifier.satinBlock(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    val tint = if (Palette.lightPanels) Color.White else Color(0xff461419)
    return clip(shape).background(Brush.linearGradient(listOf(tint.copy(.40f + Editions.opacity / 220f),
        Palette.Panel.copy(.72f + Editions.opacity / 380f)))).border(1.dp, Palette.Label.copy(.18f), shape)
}

private val LocalArt = staticCompositionLocalOf<ImageBitmap?> { null }

@Composable
internal fun EditionArtHost(content: @Composable () -> Unit) {
    val res = LocalContext.current.resources
    val enabled = Editions.current.custom
    val atlas by produceState<ImageBitmap?>(null, res, enabled) {
        value = if (!enabled) null else withContext(Dispatchers.Default) { ImageBitmap.imageResource(res, R.drawable.edition_art) }
    }
    CompositionLocalProvider(LocalArt provides atlas, content = content)
}

/** Source cells have a two-pixel gutter for WebP interpolation. */
@Composable
internal fun Modifier.editionArt(cell: Int): Modifier {
    val art = LocalArt.current ?: return this
    return drawWithCache {
        val w = art.width / 4
        val h = art.height / 4
        val scale = maxOf(size.width / (w - 6), size.height / (h - 6))
        val sw = (size.width / scale).roundToInt().coerceIn(1, w - 6)
        val sh = (size.height / scale).roundToInt().coerceIn(1, h - 6)
        val start = IntOffset(cell % 4 * w + (w - sw) / 2, cell / 4 * h + (h - sh) / 2)
        val to = IntSize(size.width.roundToInt(), size.height.roundToInt())
        val from = IntSize(sw, sh)
        onDrawBehind { drawImage(art, start, from, IntOffset.Zero, to) }
    }
}

@Composable
internal fun EditionFeature(title: String, glyph: Glyph, modifier: Modifier, requester: FocusRequester?, open: () -> Unit) {
    val style = Editions.current
    val first = glyph != Glyph.Wand
    val shape = RoundedCornerShape(if (style == Edition.Pine) 34.dp else 15.dp)
    Pressable(open, modifier, focusRequester = requester, focusedScale = 1.035f) { state ->
        val focused = state.focused
        val accent = Palette.Accent
        val line = if (focused) 2.dp else 1.dp
        val rim = if (focused) Color.White else Palette.Label.copy(.22f)
        if (style.side) {
            val fill = if (focused) {
                if (style == Edition.Ocean && !Palette.lightPanels) Color(0xffe1f7ff) else accent
            } else Palette.Label.copy(.07f)
            val ink = if (focused) controlInk(fill) else Palette.Label
            Row(Modifier.fillMaxWidth().height(if (style == Edition.Pine) 45.dp else 49.dp)
                .clip(shape).background(fill).border(line, rim, shape).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyph, ink, 20.dp)
                BasicText(title, style = Type.Title.copy(fontSize = 17.sp, color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val silk = style == Edition.Silk
            val dark = if (silk) !first else first
            val cell = if (silk) { if (first) 12 else 13 } else { if (first) 0 else 1 }
            Box(Modifier.fillMaxSize().clip(shape).background(if (dark) Palette.Panel else Color.White)
                .editionArt(cell).background(if (focused) Color.Transparent else Color.Black.copy(.12f))
                .border(if (focused) 2.5.dp else 1.dp, rim, shape).padding(12.dp)) {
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
