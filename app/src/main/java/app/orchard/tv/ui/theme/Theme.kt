package app.orchard.tv.ui.theme

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.orchard.tv.R

/**
 * Pixels per dp of Aerial's 960×540 design canvas on this screen: 2 for a 1080p UI, 4 for a TV
 * that draws its UI at 4K. Anything rasterized ahead of time (tile art, wallpapers) is sized from
 * this too, so it stays as sharp as the text drawn live.
 */
fun canvasDensity(metrics: android.util.DisplayMetrics): Float =
    minOf(metrics.widthPixels, metrics.heightPixels * 16 / 9) / 960f

/** tvOS dark appearance. Values follow Apple's system colors for the dark, elevated context. */
object Palette {
    val Background = Color(0xFF000000)
    // fastTv's panel colours are state: the Appearance page can swap the whole surface family
    // without restarting Home. The wallpaper and app artwork keep their own colours.
    private val skinState = mutableIntStateOf(0)
    val lightPanels: Boolean get() = skinState.value == 1
    /** The cosmic skin: deep navy panels, cool labels, for the tabs look. */
    val cosmicPanels: Boolean get() = skinState.value == 2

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

    /** Applied from MainActivity; reading Accent remains ordinary Compose state everywhere. */
    fun applyAccent(theme: Int) {
        currentAccent = theme
        val dark = skinState.value == 0
        val (accent, dim) = when (theme) {
            1 -> if (dark) Color(0xFF67CFFF) to Color(0xFF24465A) else Color(0xFF087EA4) to Color(0xFFDCEBF2)
            2 -> if (dark) Color(0xFFFFC66E) to Color(0xFF5C4728) else Color(0xFF9A5B00) to Color(0xFFF3E8D6)
            3 -> if (dark) Color(0xFFC7A0FF) to Color(0xFF483A5E) else Color(0xFF7450A6) to Color(0xFFEAE2F3)
            else -> if (dark) Color(0xFF48E58A) to Color(0xFF244D34) else Color(0xFF16714A) to Color(0xFFDCE9DF)
        }
        accentState.value = accent
        accentDimState.value = dim
    }

    /**
     * 0 is the dark console; 1 is warm white glass with forest-green selection; 2 is the cosmic
     * skin the third reference draws — near-black navy, cool hairlines, panels that read as glass
     * over a star field.
     */
    fun applyPanelSkin(skin: Int) {
        val light = skin == 1
        val cosmic = skin == 2
        skinState.value = when {
            light -> 1
            cosmic -> 2
            else -> 0
        }
        inkState.value = when {
            light -> Color(0xFFF4F2EC)
            cosmic -> Color(0xFF06070E)
            else -> Color(0xFF080B09)
        }
        panelState.value = when {
            light -> Color(0xFFE8E6DF)
            cosmic -> Color(0xFF0B0F1B)
            else -> Color(0xFF101511)
        }
        cardState.value = when {
            light -> Color(0xFFFFFFFF)
            cosmic -> Color(0xFF151B2C)
            else -> Color(0xFF191F1B)
        }
        cardFocusedState.value = when {
            light -> Color(0xFFE2EEE5)
            cosmic -> Color(0xFF222A44)
            else -> Color(0xFF202A22)
        }
        labelState.value = when {
            light -> Color(0xFF17251C)
            cosmic -> Color(0xFFF3F5FF)
            else -> Color(0xFFFFFFFF)
        }
        secondaryLabelState.value = when {
            light -> Color(0xA64B463D)
            cosmic -> Color(0xB3C9D2F2)
            else -> Color(0x99EBEBF5)
        }
        tertiaryLabelState.value = when {
            light -> Color(0x735B554A)
            cosmic -> Color(0x66AEB9DC)
            else -> Color(0x4DEBEBF5)
        }
        hairlineState.value = when {
            light -> Color(0x24000000)
            cosmic -> Color(0x1FF2F5FF)
            else -> Color(0x1AFFFFFF)
        }
        glassState.value = when {
            light -> Color(0xF2F4F2EC)
            cosmic -> Color(0xD90A0E1A)
            else -> Color(0xE6202022)
        }
        // The cosmic set keeps the reference's white primary button rather than the near-white plate
        // the light sets use, so a focused control still reads as the brightest thing on screen.
        focusState.value = if (cosmic) Color(0xFFFFFFFF) else Color(0xFFF5F5F7)
        onFocusState.value = when {
            light -> Color(0xFF1D1D1F)
            cosmic -> Color(0xFF0A0E18)
            else -> Color(0xFF1D1D1F)
        }
        applyAccent(currentAccent)
    }

    /** tvOS draws a focused control as a near-white plate with dark content. */
    private val focusState = mutableStateOf(Color(0xFFF5F5F7))
    private val onFocusState = mutableStateOf(Color(0xFF1D1D1F))
    val Focus: Color get() = focusState.value
    val OnFocus: Color get() = onFocusState.value
}

object Motion {
    /** Strong ease-out: entrances, anything that answers the user. */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** On-screen movement between two resting places. */
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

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
        fontSize = 19.sp, letterSpacing = (-0.005).em, color = Palette.Label,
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
        fontSize = 19.sp, letterSpacing = (-0.01).em, color = Palette.Label,
    )
    val Headline : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W600,
        fontSize = 15.sp, letterSpacing = (-0.005).em, color = Palette.Label,
    )
    val Body : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 14.sp, color = Palette.Label,
    )
    val Callout : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 13.sp, color = Palette.SecondaryLabel,
    )
    val Caption : TextStyle get() = TextStyle(
        fontFamily = InterText, fontWeight = FontWeight.W500,
        fontSize = 11.sp, letterSpacing = 0.01.em, color = Palette.SecondaryLabel,
    )
}
