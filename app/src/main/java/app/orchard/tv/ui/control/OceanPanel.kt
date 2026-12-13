package app.orchard.tv.ui.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orchard.tv.settings.Editions
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type

/** A translucent, rim-lit surround shared by the B dashboard, gallery and settings. */
@Composable
internal fun Modifier.oceanSurface(solid: Boolean): Modifier {
    val shape = RoundedCornerShape(26.dp)
    val light = Palette.lightPanels
    val depth = if (light) Color(0xffedf5ff) else Color(0xff071426)
    val base = lerp(depth, Palette.Panel, .26f)
    val accent = Palette.Accent
    val opacity = if (solid) .97f else .71f + Editions.opacity * .0028f
    val glass = Brush.linearGradient(listOf(
        lerp(base, accent, if (light) .10f else .16f).copy(opacity),
        base.copy(opacity),
        lerp(base, if (light) Color.White else Color(0xff473976), .27f).copy(opacity),
    ))
    val edge = Brush.linearGradient(listOf(Color.White.copy(.76f), accent.copy(.18f), accent.copy(.54f)))
    return clip(shape).background(glass).border(1.dp, edge, shape)
}

@Composable
internal fun Modifier.oceanInset(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    val fill = if (Palette.lightPanels) Color.White.copy(.53f) else Color(0xff010a1b).copy(.39f)
    return background(fill, shape).border(1.dp, Palette.Label.copy(.12f), shape)
}

@Composable
internal fun OceanFeature(title: String, glyph: Glyph, focused: Boolean) {
    val shape = RoundedCornerShape(18.dp)
    val cell = when (glyph) {
        Glyph.Wand -> 5
        Glyph.Palette -> 8
        Glyph.Input -> 14
        else -> 9
    }
    val rim = if (focused) Palette.Accent else Color.White.copy(.28f)
    val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.07f), Color(0xe802091b)))
    Box(Modifier.fillMaxSize().clip(shape).background(Color(0xff0b2036)).editionArt(cell)
        .background(shade).border(if (focused) 3.dp else 1.dp, rim, shape).padding(14.dp)) {
        val fill = if (focused) rim else Color(0x880b1b30)
        Box(Modifier.size(33.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, if (focused) controlInk(fill) else Color.White, 18.dp)
        }
        Row(Modifier.align(Alignment.BottomStart), verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, Modifier.weight(1f), style = Type.Title.copy(fontSize = 20.sp, color = Color.White),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (focused) GlyphIcon(Glyph.ChevronRight, Color.White, 16.dp)
        }
    }
}
