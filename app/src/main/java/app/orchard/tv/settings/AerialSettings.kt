package app.orchard.tv.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import android.os.SystemClock
import android.provider.Settings
import app.orchard.tv.apps.IconLibrary
import app.orchard.tv.guard.GuardSetup
import app.orchard.tv.system.DeviceClass
import app.orchard.tv.wallpaper.AerialQuality
import app.orchard.tv.wallpaper.Wallpapers
import java.security.MessageDigest

/**
 * How the focused app shows itself. D-pad remotes need a clear mark that survives every wallpaper.
 * Crystal and Particles are real procedural drawings, not image overlays.
 */
enum class FocusStyle(val key: String) {
    Underline("underline"), Sweep("sweep"), Crystal("crystal"), Particles("particles"),
    Neon("neon"), Aurora("aurora"), Pulse("pulse"), Corners("corners"),
    Comet("comet"), Ripple("ripple"), Prism("prism"), Wave("wave"),
    Nebula("nebula"), Halo("halo"), Sparkle("sparkle"), Voltage("voltage"),
    Bloom("bloom"), Spectrum("spectrum"), Holo("holo");

    companion object {
        // Sweep and Crystal were retired in 0.58; migrate their saved keys instead of leaving an
        // invisible selected row. Older white frames also fall back to the bright bottom bar.
        fun of(key: String?) = if (key == "sweep" || key == "crystal") Underline
        else entries.firstOrNull { it.key == key } ?: Underline
    }
}

/**
 * Where interface sounds come from. The TV's own are silent wherever its key sound setting is off,
 * which many TVs ship with (Sony, issue #160; #169), so that is not the default there.
 */
enum class UiSounds(val key: String) {
    Tv("tv"), Aerial("aerial"), Off("off");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/**
 * How much of the interface's light and motion to draw. Full is every effect — glass panels, a
 * focused tile's sheen, parallax, shadow — and the panel's highest refresh rate: effect first.
 * Lite draws every one of those too, and only changes how they are made: the plate's pane and
 * sheen are baked into one picture a frame instead of two shaders: performance first, none of the
 * picture given up (the owner, 2026-12-06). The plain-panel fallback of old Lite now belongs to
 * Auto on a low-end TV (DeviceClass) alone; Auto is Full elsewhere.
 */
enum class Effects(val key: String) {
    Auto("auto"), Full("full"), Lite("lite");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: Auto
    }
}

/**
 * 24- or 12-hour time. System follows the TV's own setting, and 24 hours where the TV has none: an
 * unset setting means the locale's habit, and zh_CN's is 12-hour, which TV clocks here never show
 * (TCL 65S515D, issue #15).
 */
enum class ClockHours(val key: String) {
    System("system"), H24("24"), H12("12");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: System
    }
}

/** Aerial's own preferences. Compose state, written on the main thread only. */
object AerialSettings {
    private const val PREFS = "settings"
    private var started = false
    private lateinit var app: Context

    private var chosenFocusStyle by mutableStateOf(FocusStyle.Underline)

    /** The style chosen; always the brightest bar in Elders mode (Restricted), where it is easiest to see (#969). */
    val focusStyle: FocusStyle get() = if (Restricted.active && Restricted.kind == RestrictedKind.Elders) FocusStyle.Underline else chosenFocusStyle


    /**
     * TV inputs the owner took out of the inputs list, by id: ports the firmware lists but the TV
     * does not have (TCL 75V2 lists four HDMI for its two, issue #279), or never uses (#744).
     */
    var hiddenSources by mutableStateOf<Set<String>>(emptySet()); private set

    /**
     * Switch to an input when the device on it switches itself on over HDMI-CEC (CecSwitch, issue
     * #1020). Off unless chosen: a console waking should not take the TV from everyone.
     */
    var cecSwitch by mutableStateOf(false); private set

    /** TV inputs pinned to Home as tiles, by TvInputInfo id. */
    var pinnedSources by mutableStateOf<Set<String>>(emptySet()); private set

    /**
     * The input to open when the TV is switched on (a set-top box, an Apple TV), by TvSource id;
     * null for none. Home still comes back to Aerial. Issue #25.
     */
    var bootSource by mutableStateOf<String?>(null); private set

    /**
     * An app to open when the TV is switched on instead of an input, by package name: a live TV
     * app that plays the last channel. Only one of this and [bootSource] is set.
     */
    var bootApp by mutableStateOf<String?>(null); private set

    /**
     * Only the top row on Home, low on the screen, so the wallpaper (a family photo) shows above it,
     * as tvOS does under a full-screen top shelf. The rest of the grid is one press down.
     */
    var oneRowHome by mutableStateOf(true); private set

    /**
     * Apps a row on Home: [HOME_COLUMNS], five by default as Aerial always had, six as tvOS 26 lays
     * them out, four for bigger tiles from the sofa. Folders follow it.
     */
    private var chosenColumns by mutableIntStateOf(DEFAULT_HOME_COLUMNS)

    /** The number chosen; [Restricted.COLUMNS] in Kids and Elders mode, for bigger tiles from the sofa. */
    val homeColumns: Int get() = if (Restricted.active) Restricted.COLUMNS else chosenColumns

    /**
     * Home shows only its first this many tiles, for trying a nearly empty Home on a TV that has
     * many apps (ConfigReceiver preview_apps). Kept in memory only: nothing is hidden or moved,
     * and the next start, or 0, shows them all again.
     */
    var previewApps by mutableIntStateOf(0)

    /** In one-row mode, the top of the second row peeking under the first; off hides it until you go down. */
    var peekNextRow by mutableStateOf(true); private set

    /** Interface sounds (system/Sounds), as tvOS plays them on every press. */
    var uiSounds by mutableStateOf(UiSounds.Tv); private set

    const val DAY_MINUTES = 1440
    /** The choices for [photoMinutes]: a day, an hour, 15, 5 and 1 minutes. */
    val PHOTO_MINUTES = listOf(DAY_MINUTES, 60, 15, 5, 1)

    /**
     * Home's apps stay where they are: holding OK or Menu on one opens no menu, so nothing gets
     * moved, hidden, put in a folder or uninstalled by a stray press (issues #717 #1013 #1106).
     * Unlocking asks for the parental PIN when one is set.
     */
    var homeLocked by mutableStateOf(false); private set

    /** The Liquid Glass plate under the top row; some prefer the apps straight on the wallpaper (#151). */
    var homePlate by mutableStateOf(true); private set

    /**
     * The plate narrowed to the row's middle, the first and last columns standing on the wallpaper
     * (the owner, 2026-12-02: as an iOS Home Screen, a shorter centred bar).
     */
    var plateNarrow by mutableStateOf(false); private set

    /**
     * The centred plate kept wider than [plateNarrow]: half a column off each end instead of a
     * whole one, so the bar and the apps on it both stand larger (the owner, 2026-12-02: "one more
     * scheme, the centred bar and the apps a bit bigger").
     */
    var plateWide by mutableStateOf(false); private set

    /** Additional top-row arrangements: docked left/right, enlarged cinema and staggered stage. */
    var plateArrangement by mutableIntStateOf(PLATE_GLASS); private set

    /**
     * The plate's material, a choice of its own (the owner, 2026-12-02): frosted glass that takes
     * the wallpaper's colours, or a pane of a fixed colour — cool white, near-black, or one of the
     * two half-way, the wallpaper still showing through (the owner, 2026-12-02: more of them).
     */
    var plateStyle by mutableIntStateOf(PLATE_STYLE_FROST); private set

    /** The plate's material. Only frost and smoke remain from the original fixed-colour panes. */
    const val PLATE_STYLE_GLASS = 0
    const val PLATE_STYLE_WHITE = 1
    const val PLATE_STYLE_BLACK = 2
    const val PLATE_STYLE_SMOKE = 3
    const val PLATE_STYLE_FROST = 4
    const val PLATE_STYLE_WARM = 5
    const val PLATE_STYLE_MIST = 6
    const val PLATE_STYLE_NAVY = 7
    const val PLATE_STYLE_GRAPHITE = 8
    const val PLATE_STYLE_AURORA = 9
    const val PLATE_STYLE_CANDY = 10
    const val PLATE_STYLE_SUNSET = 11
    const val PLATE_STYLE_GLACIER = 12
    const val PLATE_STYLE_GALAXY = 13
    const val PLATE_STYLE_RAINBOW = 14
    const val PLATE_STYLE_EMERALD = 15
    const val PLATE_STYLE_ROSE = 16
    const val PLATE_STYLE_OBSIDIAN = 17
    const val PLATE_STYLE_OCEAN = 18
    const val PLATE_STYLE_PEACH = 19
    const val PLATE_STYLE_NEON = 20
    const val PLATE_STYLE_VIOLET = 21
    const val PLATE_STYLE_ROSE_NEON = 22
    const val PLATE_STYLE_BUTTERFLY = 23
    const val PLATE_STYLE_WISTERIA = 24
    const val PLATE_STYLE_MIDNIGHT = 25
    const val PLATE_STYLE_AURORA_FIRE = 26

    val plateStyles = listOf(
        PLATE_STYLE_FROST, PLATE_STYLE_SMOKE, PLATE_STYLE_AURORA, PLATE_STYLE_CANDY,
        PLATE_STYLE_SUNSET, PLATE_STYLE_GLACIER, PLATE_STYLE_GALAXY, PLATE_STYLE_RAINBOW,
        PLATE_STYLE_EMERALD, PLATE_STYLE_ROSE, PLATE_STYLE_OBSIDIAN, PLATE_STYLE_OCEAN,
        PLATE_STYLE_PEACH, PLATE_STYLE_NEON, PLATE_STYLE_VIOLET, PLATE_STYLE_ROSE_NEON,
        PLATE_STYLE_BUTTERFLY, PLATE_STYLE_WISTERIA, PLATE_STYLE_MIDNIGHT, PLATE_STYLE_AURORA_FIRE,
    )

    /**
     * The colour of the glass frame around the focused app (the owner, 2026-12-02: "the white
     * frame, give it a few of those too — smoke and the like"). Shape, travel and settle stay as
     * they are; only the pane's colour moves.
     */
    var ringStyle by mutableIntStateOf(RING_ICE); private set

    /**
     * The colour of the focus marks on the apps themselves (the owner, 2026-12-03: "a focus colour of
     * its own, pastel and glowing and the like"). Kept apart from [accentTheme], which is the colour
     * of the bars around them: the status pill, the control centre, selection marks.
     */
    var focusAccent by mutableIntStateOf(FOCUS_PASTEL); private set

    const val FOCUS_PASTEL = 0
    const val FOCUS_ICE = 1
    const val FOCUS_NEON = 2
    const val FOCUS_SUNSET = 3
    const val FOCUS_MINT = 4
    const val FOCUS_VIOLET = 5
    const val FOCUS_ROSE = 6
    const val FOCUS_CHAMPAGNE = 7
    const val FOCUS_CYAN = 8
    const val FOCUS_MAGENTA = 9
    const val FOCUS_LIME = 10
    const val FOCUS_BLUE = 11
    const val FOCUS_LASER = 12
    const val FOCUS_LAVA = 13
    const val FOCUS_AURORA = 14
    const val FOCUS_CANDY = 15
    const val FOCUS_RAINBOW = 16
    const val FOCUS_CYBER = 17
    const val FOCUS_SAKURA = 18
    const val FOCUS_FROST = 19
    const val FOCUS_GALAXY = 20
    const val FOCUS_NEON_PINK = 21
    const val FOCUS_AURORA_FIRE = 22

    val focusAccents = FOCUS_PASTEL..FOCUS_AURORA_FIRE

    fun chooseFocusAccent(style: Int) {
        val chosen = style.takeIf { it in focusAccents } ?: FOCUS_PASTEL
        focusAccent = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("focus_accent", chosen) }
    }

    /** The frame's colour: cool white, or one of the panes, see [ringStyle]. */
    const val RING_ICE = 0
    const val RING_WHITE = 1
    const val RING_WARM = 2
    const val RING_GOLD = 3
    const val RING_MIST = 4
    const val RING_NAVY = 5
    const val RING_SMOKE = 6
    const val RING_GRAPHITE = 7
    const val RING_BLACK = 8

    val ringStyles = RING_ICE..RING_BLACK

    /** Glass across the row, a narrower bar centred on it, a wider one centred, or none (the "First row plate" row). */
    const val PLATE_GLASS = 0
    const val PLATE_NARROW = 1
    const val PLATE_NONE = 2
    const val PLATE_WIDE = 3
    const val PLATE_LEFT = 4
    const val PLATE_RIGHT = 5
    const val PLATE_CINEMA = 6
    const val PLATE_CASCADE = 7

    val plateMode: Int
        get() = when {
            !homePlate -> PLATE_NONE
            plateArrangement in PLATE_LEFT..PLATE_CASCADE -> plateArrangement
            plateNarrow -> PLATE_NARROW
            plateWide -> PLATE_WIDE
            else -> PLATE_GLASS
        }

    /**
     * The grid's background: the whole screen frosted, as on tvOS (false), or the wallpaper left
     * sharp behind the apps (true). Only the picture changes; the plate under the top row stays.
     */
    var sharpBackdrop by mutableStateOf(false); private set

    /** Where the clock sits on Home. */
    const val CLOCK_OFF = 0
    const val CLOCK_LEFT = 1
    const val CLOCK_RIGHT = 2

    /** Off, top left, or top right. */
    var clockSide by mutableStateOf(CLOCK_LEFT); private set

    /** The clock, with the date and weather, in the top right instead of the top left. */
    val clockRight: Boolean get() = clockSide == CLOCK_RIGHT

    /** False hides the clock on Home; the status pill carries the time instead. */
    val clockOn: Boolean get() = clockSide != CLOCK_OFF

    /** The date and weather over a big clock above the top row, instead of one small line in the corner. */
    var largeClock by mutableStateOf(false); private set

    /** How the big clock is set: white digits, a dark card behind them, light digits, or a glow. */
    const val CLOCK_STYLE_CLASSIC = 0
    const val CLOCK_STYLE_GLASS = 1
    const val CLOCK_STYLE_MINIMAL = 2
    const val CLOCK_STYLE_NEON = 3
    val clockStyles = CLOCK_STYLE_CLASSIC..CLOCK_STYLE_NEON
    var clockStyle by mutableIntStateOf(CLOCK_STYLE_CLASSIC); private set

    /**
     * How often "My Photos, in turn" moves to the next photo, in minutes; a day (1440) unless the
     * owner chose shorter, for a home that wants Home to be a slideshow (issue #1314).
     */
    var photoMinutes by mutableIntStateOf(DAY_MINUTES); private set

    /** 24- or 12-hour time, or as the TV is set (issues #1324 #1044). */
    var clockHours by mutableStateOf(ClockHours.System); private set

    /**
     * The moving wallpaper (aerial films, the owner's own videos) plays on the top row whatever the
     * keys do, under a little shade, rather than only once Home has sat still (issues #360, #456).
     * The grid below and panels still stop it: they cover it.
     */
    var wallpaperAlwaysMoves by mutableStateOf(false); private set

    /** The weather beside the clock; off for those who want the time alone (issue #472). */
    var showWeather by mutableStateOf(true); private set

    /**
     * The status pill in the top right (network, time, Control Center) on Home only while it holds
     * the focus, so the corner stays empty the rest of the time. Off keeps it always there.
     */
    var pillOnFocusOnly by mutableStateOf(true); private set

    /** Accent used by focused controls, selection marks and the memory meter. */
    const val ACCENT_GREEN = 0
    const val ACCENT_ICE = 1
    const val ACCENT_GOLD = 2
    const val ACCENT_VIOLET = 3
    const val ACCENT_RAINBOW = 4
    val accentThemes = ACCENT_GREEN..ACCENT_RAINBOW
    var accentTheme by mutableIntStateOf(ACCENT_GREEN); private set

    /** Opacity of the large Control Center and Personalize surfaces, not their text. */
    const val PANEL_CLEAR = 0
    const val PANEL_BALANCED = 1
    const val PANEL_SOLID = 2
    const val PANEL_OPAQUE = 3
    val panelStyles = PANEL_CLEAR..PANEL_OPAQUE
    var panelStyle by mutableIntStateOf(PANEL_BALANCED); private set
    val panelAlpha: Float
        get() = when (panelStyle) {
            PANEL_CLEAR -> 0.60f
            PANEL_SOLID -> 0.88f
            PANEL_OPAQUE -> 1.00f
            else -> 0.74f
        }

    /** The colour family of Control Center, Personalize and the status surfaces. */
    const val SURFACE_DARK = 0
    const val SURFACE_LIGHT = 1
    val surfaceStyles = SURFACE_DARK..SURFACE_LIGHT
    var surfaceStyle by mutableIntStateOf(SURFACE_DARK); private set

    /**
     * The page layout of the whole personalisation surface: the console rail it has always had, or
     * the light sidebar with a brand block. Colour stays with [surfaceStyle]. The tabs layout was
     * dropped with the third look (0.21): its page row put only the first tab on screen and hid the
     * way back to Appearance, which is worse than not offering it.
     */
    const val UI_CONSOLE = 0
    const val UI_SIDEBAR = 1
    /** Kept only so older saved values can be recognised; not offered in [uiStyles] any more. */
    const val UI_TABS = 2
    val uiStyles = UI_CONSOLE..UI_SIDEBAR
    var uiStyle by mutableIntStateOf(UI_SIDEBAR); private set

    /**
     * The two whole looks, each a dark or warm ground and an accent chosen together. Both default
     * to the brand sidebar; [uiStyle], [surfaceStyle] and [accentTheme] can still be changed after.
     */
    const val LOOK_CONSOLE = 0
    const val LOOK_NATURAL = 1
    val lookStyles = LOOK_CONSOLE..LOOK_NATURAL
    var lookStyle by mutableIntStateOf(LOOK_CONSOLE); private set

    /** A lit outline over the first-row plate, independent of its material. */
    const val PLATE_BORDER_NONE = 0
    const val PLATE_BORDER_ICE = 1
    const val PLATE_BORDER_AURORA = 2
    const val PLATE_BORDER_METAL = 3
    const val PLATE_BORDER_GOLD = 4
    const val PLATE_BORDER_ORBIT = 5
    // Persisted IDs: keep gaps left by retired outlines.
    const val PLATE_BORDER_CANOPY = 23
    const val PLATE_BORDER_PHOTON = 24
    const val PLATE_BORDER_CROWN = 25
    const val PLATE_BORDER_MIRAGE = 26
    const val PLATE_BORDER_RIPPLE = 27
    const val PLATE_BORDER_ORIGAMI = 28
    const val PLATE_BORDER_HALO = 29
    const val PLATE_BORDER_LOTUS = 30
    const val PLATE_BORDER_PRISM = 31
    const val PLATE_BORDER_AURA = 32
    const val PLATE_BORDER_NEXUS = 33
    const val PLATE_BORDER_TIDE = 38
    const val PLATE_BORDER_FIREFLY = 39
    const val PLATE_BORDER_CRYSTAL_WINGS = 40
    val plateBorders = listOf(
        PLATE_BORDER_NONE, PLATE_BORDER_CANOPY, PLATE_BORDER_PHOTON, PLATE_BORDER_CROWN,
        PLATE_BORDER_MIRAGE, PLATE_BORDER_RIPPLE, PLATE_BORDER_ORIGAMI, PLATE_BORDER_HALO,
        PLATE_BORDER_LOTUS, PLATE_BORDER_PRISM, PLATE_BORDER_AURA, PLATE_BORDER_NEXUS,
        PLATE_BORDER_TIDE, PLATE_BORDER_FIREFLY, PLATE_BORDER_CRYSTAL_WINGS,
    )
    var plateBorder by mutableIntStateOf(PLATE_BORDER_NONE); private set

    /** The silhouette and finish of every app tile, without changing the app's own artwork. */
    const val ICON_NATIVE = 0
    const val ICON_ROUNDED = 1
    const val ICON_GLASS = 2
    const val ICON_NEON = 3
    const val ICON_PORCELAIN = 4
    const val ICON_CARBON = 5
    const val ICON_CRYSTAL = 6
    const val ICON_FLOAT = 7
    val iconStyles = listOf(ICON_NATIVE, ICON_ROUNDED, ICON_NEON, ICON_PORCELAIN, ICON_CRYSTAL, ICON_FLOAT)
    var iconStyle by mutableIntStateOf(ICON_NATIVE); private set

    /** Compact status icons by default; Detailed brings back names, place and free memory. */
    var statusDetailed by mutableStateOf(false); private set

    /**
     * The time over Aerial's aerial and photo screensavers (issue #240: TCL's firmware puts its own
     * clock over the system screensaver). The clock screensaver is the clock and keeps it.
     */
    var screensaverClock by mutableStateOf(true); private set

    /** The place name (or the daily picture's title) bottom left over the aerial and photo screensavers. */
    var screensaverCaption by mutableStateOf(true); private set

    const val APP_NAMES_NONE = 0
    const val APP_NAMES_FOCUSED = 1
    const val APP_NAMES_ALL = 2

    /** Every app's name under its tile, only the focused one's, or none at all. */
    private var chosenAllNames by mutableStateOf(false)
    private var chosenShowNames by mutableStateOf(true)

    /** As chosen; always every name in Elders mode (Restricted). */
    private val elderNames get() = Restricted.active && Restricted.kind == RestrictedKind.Elders
    val showAllNames: Boolean get() = chosenAllNames || elderNames
    val showAppNames: Boolean get() = chosenShowNames || elderNames
    val appNameMode: Int get() = when {
        !showAppNames -> APP_NAMES_NONE
        showAllNames -> APP_NAMES_ALL
        else -> APP_NAMES_FOCUSED
    }

    /** Back on Home's top row starts the screensaver, as on tvOS. */
    const val BACK_STARTS_SCREENSAVER = 0
    /** Back on Home's top row does nothing, for homes where it gets pressed by accident. */
    const val BACK_DOES_NOTHING = 1
    /** Back on Home's top row puts focus on the row's first app. */
    const val BACK_FIRST_APP = 2

    /** What Back does on Home's top row (issue #94). */
    var backChoice by mutableStateOf(BACK_STARTS_SCREENSAVER); private set

    val backStartsScreensaver: Boolean get() = backChoice == BACK_STARTS_SCREENSAVER

    /**
     * Parental PIN (issue #10): asked before TV settings open and before hidden apps come back.
     * Kept as a SHA-256 hash. One right entry holds for a while, until Home is pressed, Aerial
     * leaves the screen or the screensaver starts.
     */
    var pinSet by mutableStateOf(false); private set

    /**
     * The PIN is four presses of the arrow keys rather than four digits: quicker on a remote with
     * no number keys, and a child watching sees nothing on screen to copy (issue #368).
     */
    var pinArrows by mutableStateOf(false); private set
    private var pinHash: String? = null
    private var unlockedUntil = 0L
    private const val UNLOCK_MS = 10 * 60 * 1000L

    /**
     * Minutes of no input on Home before Aerial's screensaver starts (issue #66). The firmware's own
     * screensaver still caps it: Aerial starts just ahead of that one, see MainActivity.
     * [NEVER] starts none, and switches off the system's while that is Aerial's (issue #333).
     */
    var screensaverMinutes by mutableStateOf(DEFAULT_SCREENSAVER_MINUTES); private set

    const val NEVER = 0

    val screensaverChoices = listOf(2, 5, 10, 20, NEVER)

    /** Which of Apple's files the aerial screensaver plays; Auto is the best this TV decodes (issues #198, #217). */
    var aerialQuality by mutableStateOf(AerialQuality.Auto); private set

    var effects by mutableStateOf(Effects.Auto); private set

    /** This TV counts as low-end for [Effects.Auto]; see DeviceClass. */
    var lowEnd = false; private set

    /**
     * Draw the lighter interface (see [Effects]). Only Auto on a low-end TV asks for it: Lite and
     * Full both keep every effect, as the owner asked (2026-12-06: "别的就不做弱处理").
     */
    val lite: Boolean get() = effects == Effects.Auto && lowEnd

    /**
     * The plate's pane and sheen baked into one picture a frame instead of drawn as two shaders:
     * the Fast path. Full keeps the shaders (effect first), Lite bakes them (performance first);
     * Auto bakes wherever baking is the same picture — a low-end TV, or a wallpaper that never
     * moves, where a baked plate and a live one show exactly the same thing. Only the cost differs.
     */
    val plateBaked: Boolean get() = effects == Effects.Lite ||
        (effects == Effects.Auto && (lowEnd || Wallpapers.still))
    private const val DEFAULT_SCREENSAVER_MINUTES = 5

    val HOME_COLUMNS = 3..7
    private const val DEFAULT_HOME_COLUMNS = 5

    fun init(context: Context) {
        if (started) return
        started = true
        app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        chosenFocusStyle = FocusStyle.of(prefs.getString("focus_style", null))
        focusAccent = prefs.getInt("focus_accent", FOCUS_PASTEL).takeIf { it in focusAccents } ?: FOCUS_PASTEL
        pinnedSources = prefs.getStringSet("pinned_sources", null)?.toSet() ?: emptySet()
        hiddenSources = prefs.getStringSet("hidden_sources", null)?.toSet() ?: emptySet()
        cecSwitch = prefs.getBoolean("cec_switch", false)
        bootSource = prefs.getString("boot_source", null)
        bootApp = prefs.getString("boot_app", null)
        pinHash = prefs.getString("pin_hash", null)
        pinSet = pinHash != null
        pinArrows = prefs.getBoolean("pin_arrows", false)
        oneRowHome = prefs.getBoolean("one_row_home", true)
        peekNextRow = prefs.getBoolean("peek_next_row", true)
        chosenColumns = prefs.getInt("home_columns", DEFAULT_HOME_COLUMNS).takeIf { it in HOME_COLUMNS } ?: DEFAULT_HOME_COLUMNS
        clockSide = prefs.getInt(
            "clock_side",
            if (prefs.getBoolean("clock_right", false)) CLOCK_RIGHT else CLOCK_LEFT,
        )
        largeClock = prefs.getBoolean("large_clock", false)
        clockStyle = prefs.getInt("clock_style", CLOCK_STYLE_CLASSIC)
            .takeIf { it in clockStyles } ?: CLOCK_STYLE_CLASSIC
        clockHours = ClockHours.of(prefs.getString("clock_hours", null))
        homeLocked = prefs.getBoolean("home_locked", false)
        photoMinutes = prefs.getInt("photo_minutes", DAY_MINUTES).takeIf { it in PHOTO_MINUTES } ?: DAY_MINUTES
        homePlate = prefs.getBoolean("home_plate", true)
        plateNarrow = prefs.getBoolean("plate_narrow", false)
        plateWide = prefs.getBoolean("plate_wide", false)
        plateArrangement = prefs.getInt("plate_arrangement", PLATE_GLASS)
            .takeIf { it in PLATE_LEFT..PLATE_CASCADE } ?: PLATE_GLASS
        plateStyle = prefs.getInt("plate_style", PLATE_STYLE_FROST)
            .takeIf { it in plateStyles } ?: PLATE_STYLE_FROST
        ringStyle = prefs.getInt("ring_style", RING_ICE).takeIf { it in ringStyles } ?: RING_ICE
        filmFrame = prefs.getInt("film_frame", FRAME_30).takeIf { it in filmFrames } ?: FRAME_30
        sharpBackdrop = prefs.getBoolean("sharp_backdrop", false)
        chosenAllNames = prefs.getBoolean("show_all_names", false)
        chosenShowNames = prefs.getBoolean("show_app_names", true)
        wallpaperAlwaysMoves = prefs.getBoolean("wallpaper_always_moves", false)
        showWeather = prefs.getBoolean("show_weather", true)
        pillOnFocusOnly = prefs.getBoolean("pill_on_focus_only", true)
        accentTheme = prefs.getInt("accent_theme", ACCENT_GREEN).takeIf { it in accentThemes } ?: ACCENT_GREEN
        panelStyle = prefs.getInt("panel_style", PANEL_BALANCED).takeIf { it in panelStyles } ?: PANEL_BALANCED
        // 0.20 removes the third (cosmic) look. A set that had it selected returns once to the
        // console, rather than keeping its tabs with a ground that no longer exists. The tabs
        // layout goes the same way in 0.21: anyone left on it falls back to the console rail.
        val savedLook = prefs.getInt("look_style", LOOK_CONSOLE)
        val savedUi = prefs.getInt("ui_style", UI_SIDEBAR)
        val keepLook = savedLook in lookStyles
        surfaceStyle = prefs.getInt("surface_style", SURFACE_DARK).takeIf { it in surfaceStyles } ?: SURFACE_DARK
        uiStyle = savedUi.takeIf { it in uiStyles } ?: UI_SIDEBAR
        lookStyle = if (keepLook) savedLook else LOOK_CONSOLE
        if (!keepLook || uiStyle != savedUi || surfaceStyle !in surfaceStyles) {
            prefs.edit {
                putInt("surface_style", surfaceStyle)
                putInt("ui_style", uiStyle)
                putInt("look_style", lookStyle)
            }
        }
        plateBorder = prefs.getInt("plate_border", PLATE_BORDER_NONE)
            .takeIf { it in plateBorders } ?: PLATE_BORDER_NONE
        iconStyle = prefs.getInt("icon_style", ICON_NATIVE).takeIf { it in iconStyles } ?: ICON_NATIVE
        statusDetailed = prefs.getBoolean("status_detailed_v2", true)
        screensaverClock = prefs.getBoolean("screensaver_clock", true)
        screensaverCaption = prefs.getBoolean("screensaver_caption", true)
        // Before 1.28 this was on or off; on meant whichever sounds Aerial played.
        uiSounds = UiSounds.of(prefs.getString("ui_sounds_kind", null)) ?: when {
            !prefs.getBoolean("ui_sounds", true) -> UiSounds.Off
            Settings.System.getInt(app.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1) == 1 -> UiSounds.Tv
            else -> UiSounds.Aerial
        }
        backChoice = prefs.getInt(
            "back_choice",
            if (prefs.getBoolean("back_starts_screensaver", true)) BACK_STARTS_SCREENSAVER else BACK_DOES_NOTHING,
        )
        screensaverMinutes = prefs.getInt("screensaver_minutes", DEFAULT_SCREENSAVER_MINUTES)
        aerialQuality = AerialQuality.of(prefs.getString("aerial_quality", null))
        effects = Effects.of(prefs.getString("effects", null))
        lowEnd = DeviceClass.lowEnd(app)
    }

    fun chooseBootSource(id: String?) {
        bootSource = id
        bootApp = null
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("boot_source", id).remove("boot_app") }
    }

    fun chooseBootApp(pkg: String?) {
        bootApp = pkg
        bootSource = null
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("boot_app", pkg).remove("boot_source") }
    }

    /** Something opens when the TV is switched on. */
    val hasBootTarget: Boolean get() = bootSource != null || bootApp != null

    val locked: Boolean get() = pinSet && SystemClock.elapsedRealtime() > unlockedUntil

    fun unlock(pin: String): Boolean {
        if (hash(pin) != pinHash) return false
        unlockedUntil = SystemClock.elapsedRealtime() + UNLOCK_MS
        return true
    }

    fun relock() { unlockedUntil = 0L }

    /** Whether [pin] is the PIN, without unlocking anything: for leaving Kids mode and its time limits. */
    fun pinMatches(pin: String): Boolean = pinHash != null && hash(pin) == pinHash

    /** Sets the PIN, digits or [arrows] (U, D, L, R), or turns it off with null. */
    fun choosePin(pin: String?, arrows: Boolean = false) {
        pinHash = pin?.let(::hash)
        pinSet = pinHash != null
        pinArrows = pin != null && arrows
        // Locked from the start: a parent who sets the PIN and hands the remote over expects it
        // to hold at once, not after the next Home press (issue #718).
        unlockedUntil = 0L
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("pin_hash", pinHash); putBoolean("pin_arrows", pinArrows) }
    }

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest("aerial:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

    fun chooseOneRowHome(on: Boolean) {
        oneRowHome = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("one_row_home", on) }
    }

    fun chooseHomeColumns(columns: Int) {
        if (columns !in HOME_COLUMNS) return
        chosenColumns = columns
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("home_columns", columns) }
    }

    fun choosePeekNextRow(on: Boolean) {
        peekNextRow = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("peek_next_row", on) }
    }

    fun chooseUiSounds(kind: UiSounds) {
        uiSounds = kind
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("ui_sounds_kind", kind.key) }
    }

    fun chooseHomePlate(on: Boolean) {
        homePlate = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("home_plate", on) }
    }

    /** The "First row plate" row: a narrower bar centred on the row, a wider one, or none. */
    fun choosePlateMode(mode: Int) {
        chooseHomePlate(mode != PLATE_NONE)
        plateNarrow = mode == PLATE_NARROW
        plateWide = mode == PLATE_WIDE
        plateArrangement = mode.takeIf { it in PLATE_LEFT..PLATE_CASCADE } ?: PLATE_GLASS
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean("plate_narrow", plateNarrow)
            putBoolean("plate_wide", plateWide)
            putInt("plate_arrangement", plateArrangement)
        }
    }

    /** The plate's material: frosted glass of the wallpaper, or one of the fixed-colour panes. */
    fun choosePlateStyle(style: Int) {
        val chosen = style.takeIf { it in plateStyles } ?: PLATE_STYLE_FROST
        plateStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("plate_style", chosen) }
    }

    /** The frame's colour: cool white, or one of the panes. */
    fun chooseRingStyle(style: Int) {
        val chosen = style.takeIf { it in ringStyles } ?: RING_ICE
        ringStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("ring_style", chosen) }
    }

    /**
     * The film's frames a second. The set's decoder cannot hold a 1080p60 film while Home is being
     * drawn, and starts black over a played film (the owner, 2026-12-03); at 30 the film is played
     * at half speed, so the decoder hands over half the frames — half the load, a slower wallpaper.
     */
    var filmFrame by mutableIntStateOf(FRAME_60); private set

    const val FRAME_30 = 30
    const val FRAME_60 = 60
    private val filmFrames = listOf(FRAME_30, FRAME_60)

    fun chooseFilmFrame(frames: Int) {
        val chosen = frames.takeIf { it in filmFrames } ?: FRAME_60
        filmFrame = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("film_frame", chosen) }
    }

    /** The wallpaper sharp behind the apps instead of the screen-wide frost. */
    fun chooseSharpBackdrop(on: Boolean) {
        sharpBackdrop = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("sharp_backdrop", on) }
    }

    fun chooseClockSide(side: Int) {
        clockSide = side
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("clock_side", side) }
    }

    /** The phone page's switch: top right or top left, as it was before the clock could be hidden. */
    fun chooseClockRight(on: Boolean) {
        chooseClockSide(if (on) CLOCK_RIGHT else CLOCK_LEFT)
    }

    fun chooseLargeClock(on: Boolean) {
        largeClock = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("large_clock", on) }
    }

    fun chooseClockStyle(style: Int) {
        if (style !in clockStyles) return
        clockStyle = style
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("clock_style", style) }
    }

    fun choosePhotoMinutes(minutes: Int) {
        if (minutes !in PHOTO_MINUTES) return
        photoMinutes = minutes
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("photo_minutes", minutes) }
    }

    fun chooseHomeLocked(on: Boolean) {
        homeLocked = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("home_locked", on) }
    }

    fun chooseClockHours(hours: ClockHours) {
        clockHours = hours
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("clock_hours", hours.key) }
    }

    fun chooseShowAllNames(on: Boolean) {
        chosenAllNames = on
        chosenShowNames = true
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean("show_all_names", on)
            putBoolean("show_app_names", true)
        }
    }

    fun chooseAppNameMode(mode: Int) {
        if (mode !in APP_NAMES_NONE..APP_NAMES_ALL) return
        chosenShowNames = mode != APP_NAMES_NONE
        chosenAllNames = mode == APP_NAMES_ALL
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean("show_app_names", chosenShowNames)
            putBoolean("show_all_names", chosenAllNames)
        }
    }

    fun chooseWallpaperAlwaysMoves(on: Boolean) {
        wallpaperAlwaysMoves = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("wallpaper_always_moves", on) }
    }

    fun chooseShowWeather(on: Boolean) {
        showWeather = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("show_weather", on) }
    }

    fun choosePillOnFocusOnly(on: Boolean) {
        pillOnFocusOnly = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("pill_on_focus_only", on) }
    }

    fun chooseAccentTheme(theme: Int) {
        val chosen = theme.takeIf { it in accentThemes } ?: ACCENT_GREEN
        accentTheme = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("accent_theme", chosen) }
    }

    fun choosePanelStyle(style: Int) {
        val chosen = style.takeIf { it in panelStyles } ?: PANEL_BALANCED
        panelStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("panel_style", chosen) }
    }

    fun chooseSurfaceStyle(style: Int) {
        val chosen = style.takeIf { it in surfaceStyles } ?: SURFACE_DARK
        surfaceStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("surface_style", chosen) }
    }

    fun chooseUiStyle(style: Int) {
        val chosen = style.takeIf { it in uiStyles } ?: UI_SIDEBAR
        uiStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("ui_style", chosen) }
    }

    /** Applies one of the two whole looks: layout, ground and accent together, then saved. */
    fun chooseLookStyle(look: Int) {
        val chosen = look.takeIf { it in lookStyles } ?: LOOK_CONSOLE
        lookStyle = chosen
        when (chosen) {
            LOOK_NATURAL -> {
                chooseUiStyle(UI_SIDEBAR)
                chooseSurfaceStyle(SURFACE_LIGHT)
                chooseAccentTheme(ACCENT_GREEN)
            }
            else -> {
                chooseUiStyle(UI_SIDEBAR)
                chooseSurfaceStyle(SURFACE_DARK)
            }
        }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("look_style", chosen) }
    }

    fun choosePlateBorder(style: Int) {
        val chosen = style.takeIf { it in plateBorders } ?: PLATE_BORDER_NONE
        plateBorder = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("plate_border", chosen) }
    }

    fun chooseIconStyle(style: Int) {
        val chosen = style.takeIf { it in iconStyles } ?: ICON_NATIVE
        iconStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("icon_style", chosen) }
    }

    fun chooseStatusDetailed(on: Boolean) {
        statusDetailed = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("status_detailed_v2", on) }
    }

    fun chooseScreensaverClock(on: Boolean) {
        screensaverClock = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("screensaver_clock", on) }
    }

    fun chooseScreensaverCaption(on: Boolean) {
        screensaverCaption = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("screensaver_caption", on) }
    }

    fun chooseBackChoice(choice: Int) {
        backChoice = choice
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("back_choice", choice) }
    }

    fun chooseAerialQuality(quality: AerialQuality) {
        aerialQuality = quality
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("aerial_quality", quality.key) }
    }

    fun chooseScreensaverMinutes(minutes: Int) {
        screensaverMinutes = minutes
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("screensaver_minutes", minutes) }
        GuardSetup.setSystemScreensaverOff(app, minutes == NEVER)
    }

    fun chooseCecSwitch(on: Boolean) {
        cecSwitch = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("cec_switch", on) }
    }

    fun setSourceHidden(inputId: String, hidden: Boolean) {
        hiddenSources = if (hidden) hiddenSources + inputId else hiddenSources - inputId
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putStringSet("hidden_sources", hiddenSources) }
    }

    fun setPinned(inputId: String, pinned: Boolean) {
        pinnedSources = if (pinned) pinnedSources + inputId else pinnedSources - inputId
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putStringSet("pinned_sources", pinnedSources) }
    }


    fun chooseEffects(choice: Effects) {
        effects = choice
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("effects", choice.key) }
    }

    fun chooseFocusStyle(style: FocusStyle) {
        val chosen = if (style == FocusStyle.Sweep || style == FocusStyle.Crystal) FocusStyle.Underline else style
        chosenFocusStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("focus_style", chosen.key) }
    }

}
