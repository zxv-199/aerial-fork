package app.orchard.tv.ui.theme

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.orchard.tv.R
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions

/**
 * Pixels per dp of Aerial's 960×540 design canvas on this screen: 2 for a 1080p UI, 4 for a TV
 * that draws its UI at 4K. Anything rasterized ahead of time (tile art, wallpapers) is sized from
 * this too, so it stays as sharp as the text drawn live.
 */
fun canvasDensity(metrics: android.util.DisplayMetrics): Float =
    if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
        minOf(metrics.widthPixels, metrics.heightPixels * 16 / 9) / 960f
    } else metrics.density.takeIf { it.isFinite() && it > 0f } ?: 1f

/** tvOS dark appearance. Values follow Apple's system colors for the dark, elevated context. */
object Palette {
    val Background = Color(0xFF000000)
    // fastTv's panel colours are state: the Appearance page can swap the whole surface family
    // without restarting Home. The wallpaper and app artwork keep their own colours.
    private val skinState = mutableIntStateOf(0)
    val lightPanels: Boolean get() = skinState.value == 1

    private val glassState = mutableStateOf(Color(0xE6202022))
    val Glass: Color get() = glassState.value
    val Fill = Color(0x2E787880)
    val FillStrong = Color(0x52787880)
    private val hairlineState = mutableStateOf(Color(0x1AFFFFFF))
    val Hairline: Color get() = hairlineState.value
    val Green = Color(0xFF30D158)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Blue = Color(0xFF0A84FF)

    private val inkState = mutableStateOf(Color(0xFF080B09))
    private val panelState = mutableStateOf(Color(0xFF101511))
    private val cardState = mutableStateOf(Color(0xFF191F1B))
    private val cardFocusedState = mutableStateOf(Color(0xFF202A22))
    private val labelState = mutableStateOf(Color(0xFFFFFFFF))
    private val secondaryLabelState = mutableStateOf(Color(0x99EBEBF5))
    private val tertiaryLabelState = mutableStateOf(Color(0x4DEBEBF5))
    val Ink: Color get() = inkState.value
    val Panel: Color get() = panelState.value
    val Card: Color get() = cardState.value
    val CardFocused: Color get() = cardFocusedState.value
    val Label: Color get() = labelState.value
    val SecondaryLabel: Color get() = secondaryLabelState.value
    val TertiaryLabel: Color get() = tertiaryLabelState.value
    private val accentState = mutableStateOf(Color(0xFF48E58A))
    private val accentDimState = mutableStateOf(Color(0xFF244D34))
    val Accent: Color get() = accentState.value
    val AccentDim: Color get() = accentDimState.value
    private var currentAccent = 0
    private val rainbowState = mutableStateOf(false)

    /** Seven clearly separated hues, shared by the swatch, borders and progress lights. */
    val Rainbow = listOf(
        Color(0xFFFF5F6D), Color(0xFFFF9F43), Color(0xFFFFD93D), Color(0xFF4FE38A),
        Color(0xFF45DDF5), Color(0xFF5B8CFF), Color(0xFFC77DFF),
    )
    val accentIsRainbow: Boolean get() = rainbowState.value
    // Match the swatch across both skins. Darken or lighten only the glass behind the labels.
    internal fun rainbowGlass(light: Boolean) = Rainbow.map {
        lerp(PanelTone.Rainbow.surface(light), it, if (light) .31f else .37f)
    }

    val AccentBrush: Brush get() = if (accentIsRainbow) Brush.horizontalGradient(Rainbow) else SolidColor(Accent)

    /** Applied from MainActivity; reading Accent remains ordinary Compose state everywhere. */
    fun applyAccent(theme: Int) {
        currentAccent = theme
        val tone = PanelTone.fromId(theme)
        val light = lightPanels
        val design = Editions.current
        val accent = if (design.custom && theme == design.tint && light == design.light) {
            when (design) {
                Edition.Coast -> Color(0xFF073EE7)
                Edition.Ocean -> Color(0xFF84EAFF)
                Edition.Pine -> Color(0xFF13482F)
                Edition.Silk -> Color(0xFFFFDEC5)
                else -> tone.accent(light)
            }
        } else tone.accent(light)
        val panel = tone.surface(light)
        rainbowState.value = tone == PanelTone.Rainbow
        accentState.value = accent
        accentDimState.value = lerp(panel, accent, if (light) .12f else .24f)
        panelState.value = panel
        cardState.value = tone.card(light)
        cardFocusedState.value = lerp(panel, accent, .13f)
        inkState.value = if (light) Color.White else lerp(tone.base, Color.Black, .6f)
        labelState.value = if (light) lerp(tone.base, Color.Black, .23f) else Color.White
        secondaryLabelState.value = labelState.value.copy(.78f)
        tertiaryLabelState.value = labelState.value.copy(.64f)
        hairlineState.value = accent.copy(.18f)
        glassState.value = panel.copy(if (light) .95f else .91f)
    }

    fun applyPanelSkin(skin: Int) {
        skinState.value = if (skin == 1) 1 else 0
        applyAccent(currentAccent)
    }
}

/** Shared measurements on the 960 x 540 TV canvas. Artwork and edition layouts keep their own geometry. */
internal object TvUi {
    val panel = 24.dp
    val card = 16.dp
    val control = 12.dp
    val elevation = 9.dp
    val dialogInset = 24.dp
    val hairline = 1.dp
    val inset = 16.dp
    val gutter = 12.dp
    val gap = 8.dp
    val rowHeight = 44.dp
    val chipHeight = 36.dp
    val actionHeight = 40.dp
    val title = 19.sp
    val heading = 15.sp
    val body = 14.sp
    val detail = 13.sp
    val caption = 11.sp
    const val buttonScale = 1.035f
    const val rowScale = 1.025f
}

object Motion {
    const val PanelEnterMs = 240
    const val PanelExitMs = 175
    const val WallpaperMs = 450
    const val PlateMs = 215

    private val PanelIn = CubicBezierEasing(.22f, .54f, .28f, 1f)
    private val PanelOut = CubicBezierEasing(.26f, .16f, .38f, 1f)

    // Signed opacity: +1 Control Center, 0 desktop, -1 Personalize. Opposite signs
    // cannot paint two sets of text at once, even if Back interrupts a handoff.
    internal fun controlAlpha(value: Float) = value.coerceIn(0f, 1f)
    internal fun sheetAlpha(value: Float) = (-value).coerceIn(0f, 1f)

    internal fun panelTiming(from: Float, to: Float): Int {
        val distance = kotlin.math.abs(to - from)
        val duration = when {
            from * to < 0f -> 110f * kotlin.math.abs(from) + 155f
            kotlin.math.abs(to) > kotlin.math.abs(from) -> PanelEnterMs * distance
            else -> PanelExitMs * distance
        }
        return duration.toInt()
    }

    internal fun handoff(from: Float, to: Float) = tween<Float>(
        panelTiming(from, to), easing = when {
            from * to < 0f -> Glide
            to == 0f -> PanelOut
            else -> PanelIn
        },
    )

    /** The panel and the wallpaper behind it must settle on the same frame. */
    fun panel(opening: Boolean, reduced: Boolean) = tween<Float>(
        if (reduced) 0 else if (opening) PanelEnterMs else PanelExitMs,
        easing = if (opening) PanelIn else PanelOut,
    )

    /** Strong ease-out: entrances, anything that answers the user. */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** On-screen movement between two resting places. */
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    /** Gentle symmetric glide: focus growing or shrinking a tile. Shallower than EaseInOut. */
    val Glide = CubicBezierEasing(0.42f, 0f, 0.2f, 1f)

    /** iOS sheet curve, for panels sliding in. */
    val Drawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
}

/** True when the TV's animator scale is 0 ("remove animations"). Motion collapses to fades. */
val LocalReducedMotion = staticCompositionLocalOf { false }

// Inter has an optical size axis. Text sizes get the 14pt master, display sizes the 32pt master,
// the way SF Pro switches between Text and Display. Font variations need Android 8.0; before that
// every weight would come out as Inter Regular, so those TVs use the system's Roboto instead.
@OptIn(ExperimentalTextApi::class)
private fun inter(opticalSize: Float) = if (Build.VERSION.SDK_INT < 26) FontFamily.SansSerif else FontFamily(
    (1..9).map { i ->
        val w = i * 100
        Font(
            R.font.inter,
            FontWeight(w),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

val InterText = inter(14f)
val InterDisplay = inter(32f)

object Type {
    val Clock: TextStyle get() = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W700,
        fontSize = 104.sp, letterSpacing = (-0.04).em, color = Palette.Label,
    )
    /** Over and under the large clock: the date, and the weather. */
    val ClockDate : TextStyle get() = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W600,
        fontSize = TvUi.title, letterSpacing = (-0.005).em, color = Palette.Label,
    )
    val ClockDetail : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W600,
        fontSize = 16.sp, color = Palette.Label,
    )
    /**
     * The smaller clocks (Home's small clock, Control Center, the screensaver). Display cuts and
     * negative tracking made their digits run together at these sizes (#494), so they take the
     * text cut and open tracking. Size is set where used.
     */
    val SmallClock : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W600,
        letterSpacing = 0.05.em, color = Palette.Label,
    )
    val LargeTitle : TextStyle get() = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W600,
        fontSize = 26.sp, letterSpacing = (-0.015).em, color = Palette.Label,
    )
    val Title : TextStyle get() = TextStyle(
        fontFamily = InterDisplay, fontWeight = FontWeight.W600,
        fontSize = TvUi.title, letterSpacing = (-0.01).em, color = Palette.Label,
    )
    val Headline : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W600,
        fontSize = TvUi.heading, letterSpacing = (-0.005).em, color = Palette.Label,
    )
    val Body : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = TvUi.body, color = Palette.Label,
    )
    val Callout : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = TvUi.detail, color = Palette.SecondaryLabel,
    )
    val Caption : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = TvUi.caption, letterSpacing = 0.01.em, color = Palette.SecondaryLabel,
    )
}
