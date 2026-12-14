package app.orchard.tv.ui.control

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orchard.tv.ui.components.Pressable
import app.orchard.tv.ui.theme.Glyph
import app.orchard.tv.ui.theme.GlyphIcon
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.TvUi
import app.orchard.tv.ui.theme.Type

/** The two large shortcuts keep their artwork when the user swaps the actions. */
@Composable
internal fun FeatureTile(
    title: String, glyph: Glyph, level: Float, first: Boolean, modifier: Modifier,
    requester: FocusRequester?, onClick: () -> Unit,
) {
    val accent = Palette.Accent
    val light = Palette.lightPanels
    val hue = lerp(accent, if (first) Color(0xFF26CBFF) else Color(0xFFAB82FF), .68f)
    val glass = remember(hue, light) {
        val base = if (light) Color.White else Color(0xFF091833)
        Brush.linearGradient(listOf(lerp(base, hue, .22f), lerp(base, hue, .49f)))
    }
    Pressable(onClick, modifier, focusRequester = requester, focusedScale = 1.04f) { state ->
        val shape = RoundedCornerShape(15.dp)
        val ink = if (state.focused) controlInk() else Palette.Label
        val surface = if (state.focused) Modifier.background(Palette.AccentBrush) else Modifier.background(glass)
        val rim = if (state.focused) Color.White else Palette.Label.copy(.15f)
        Column(
            Modifier.fillMaxWidth().height(65.dp).clip(shape).then(surface)
                .border(if (state.focused) 2.dp else 1.dp, rim, shape)
                .glassMotif(first, hue).padding(horizontal = 13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            GlyphIcon(glyph, ink, 21.dp, level = level)
            BasicText(title, style = Type.Headline.copy(color = ink, fontSize = TvUi.heading),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// Curved facets stay inside the glass. Only the rim and base change on focus.
private fun Modifier.glassMotif(wave: Boolean, hue: Color) = drawWithCache {
    val w = size.width
    val h = size.height
    val glint = Brush.linearGradient(
        listOf(Color.White.copy(.92f), hue.copy(.30f), Color.White.copy(.08f)),
        Offset(w, 0f), Offset(w * .5f, h),
    )
    val edge = Stroke(.75.dp.toPx())
    val wash = Brush.linearGradient(
        listOf(Color.White.copy(.48f), hue.copy(.24f), Color.Transparent),
        Offset(w * .9f, 0f), Offset(w * .55f, h),
    )
    val pivot = Offset(w * .82f, h * .59f)
    val facet = Path().apply {
        if (wave) {
            moveTo(w * .29f, h * 1.1f)
            cubicTo(w * .78f, h, w * .71f, -h * .18f, w * 1.16f, -h * .19f)
            cubicTo(w * .86f, h * .11f, w * .86f, h * 1.31f, w * .29f, h * 1.1f)
        } else {
            moveTo(pivot.x, pivot.y)
            relativeCubicTo(-h * .43f, -h * .53f, h * .43f, -h * .78f, h * .17f, -h * .16f)
            close()
        }
    }
    onDrawBehind {
        repeat(if (wave) 5 else 8) { i ->
            rotate(if (wave) i * 12f else i * 45f, pivot) {
                drawPath(facet, wash)
                drawPath(facet, glint, style = edge)
            }
        }
    }
}
