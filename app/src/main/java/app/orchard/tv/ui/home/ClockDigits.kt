package app.orchard.tv.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.SkyMotion
import app.orchard.tv.settings.AerialSettings as Settings
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion

/** The same dial is used on Home, in the edition header and in the sample cards. */
@Composable
internal fun ClockDigits(
    text: String, style: Int, base: TextStyle, modifier: Modifier = Modifier,
    sample: Boolean = false, active: () -> Boolean = { true }, saver: Boolean = false,
    scene: ThemeScene? = null,
    onLayout: (TextLayoutResult) -> Unit = {},
) {
    // The analogue second hand remains a live time reading.
    val hand = style == Settings.CLOCK_STYLE_SWISS || style == Settings.CLOCK_STYLE_ORBIT
    val still = LocalReducedMotion.current || sample || (!hand && Settings.clockMotion == SkyMotion.Off)
    if (style in Settings.CLOCK_STYLE_LIQUID..Settings.clockStyles.last) {
        DesignerClock(text, style, base, modifier, still, active, saver, scene)
        return
    }
    val face = when (style) {
        Settings.CLOCK_STYLE_MINIMAL -> base.copy(fontWeight = FontWeight.Light)
        Settings.CLOCK_STYLE_INK -> base.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal)
        Settings.CLOCK_STYLE_FLIP -> base.copy(color = Color.White, fontWeight = FontWeight.SemiBold, shadow = null)
        Settings.CLOCK_STYLE_NEON -> {
            // Animate only on a minute change. A static clock has no frame callback.
            val shift = remember(still) { Animatable(0f) }
            val last = remember { arrayOf(text) }
            LaunchedEffect(text, still) {
                if (!still && last[0] != text) {
                    last[0] = text
                    shift.snapTo(1f)
                    shift.animateTo(0f, tween(2100, easing = Motion.Glide))
                }
            }
            val dark = base.color.luminance() < .36f
            val cyan = if (dark) Color(0xff00635e) else Color(0xff86ffed)
            val violet = if (dark) Color(0xff68239c) else Color(0xffe9aaff)
            val gradient = Brush.linearGradient(listOf(lerp(cyan, violet, shift.value),
                if (dark) Color(0xff143f9a) else Color(0xffadd8ff), lerp(violet, cyan, shift.value)))
            base.copy(brush = gradient, shadow = Shadow(if (dark) Color.White.copy(.82f)
                else Color(0x993438ab), blurRadius = 8f))
        }
        else -> base
    }
    val accent = when (style) {
        Settings.CLOCK_STYLE_INK -> Modifier.drawBehind {
            val r = size.height * .075f
            drawRoundRect(Color(0xffc3482c), Offset(size.width - r, size.height * .18f),
                Size(r * 1.4f, r * 1.4f), CornerRadius(r * .35f))
        }
        Settings.CLOCK_STYLE_GLASS -> if (!sample) Modifier else Modifier.drawBehind {
            val p = 4.dp.toPx()
            val rect = Size(size.width + 2 * p, size.height + p)
            drawRoundRect(Color.White.copy(.22f), Offset(-p, -p / 2), rect, CornerRadius(p))
            drawRoundRect(Color.White.copy(.7f), Offset(-p, -p / 2), rect, CornerRadius(p), style = Stroke(1.dp.toPx()))
        }
        Settings.CLOCK_STYLE_FLIP -> Modifier.drawWithContent {
            val pad = size.height * .09f
            val edge = Color(0xff2e3643)
            val bottom = Color(0xff10141b)
            // Text includes ascender and descender space outside the cap-height layout.
            val inset = size.height * .125f
            drawRoundRect(Brush.verticalGradient(listOf(edge, bottom)), Offset(-pad, inset),
                Size(size.width + pad * 2, size.height - 2 * inset), CornerRadius(pad * 1.35f))
            drawContent()
            drawLine(Color.Black.copy(.78f), Offset(-pad, center.y), Offset(size.width + pad, center.y),
                maxOf(1f, size.height * .022f))
        }
        else -> Modifier
    }
    if (style == Settings.CLOCK_STYLE_FLIP && !still) {
        AnimatedContent(text, modifier.then(accent), transitionSpec = {
            (slideInVertically(tween(260)) { -it / 2 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(230)) { it / 2 } + fadeOut(tween(170)))
        }, label = "clock-flip") { value ->
            BasicText(value, style = face, maxLines = 1, onTextLayout = onLayout)
        }
    } else {
        BasicText(text, modifier.then(accent), style = face, maxLines = 1, onTextLayout = onLayout)
    }
}
