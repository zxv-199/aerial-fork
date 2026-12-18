package app.orchard.tv.settings

import android.content.Context
import android.content.SharedPreferences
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
 * Where interface sounds come from. The TV's own are silent wherever its key sound setting is off,
 * which many TVs ship with (Sony, issue #160; #169), so that is not the default there.
 */
enum class UiSounds(val key: String) {
    Tv("tv"), Aerial("aerial"), Off("off");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

enum class SkyMotion(val key: String) {
    Off("off"), Minute("minute"), Continuous("continuous");

    companion object {
        fun of(value: String?) = entries.firstOrNull { it.key == value } ?: Continuous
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
    private lateinit var app: Context

    private var chosenFocusStyle by mutableStateOf(FocusStyle.StarGlint)
    val savedFocusStyle: FocusStyle get() = chosenFocusStyle

    /** The style chosen; always the brightest bar in Elders mode (Restricted), where it is easiest to see (#969). */
    val focusStyle: FocusStyle get() = if (Restricted.active && Restricted.kind == RestrictedKind.Elders) FocusStyle.StarGlint else chosenFocusStyle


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
     * Apps a row on Home: [HOME_COLUMNS], five by default as Aerial always had, six as tvOS 26 lays
     * them out, four for bigger tiles from the sofa. Folders follow it.
     */
    private var chosenColumns by mutableIntStateOf(DEFAULT_HOME_COLUMNS)

    /** The number chosen; [Restricted.COLUMNS] in Kids and Elders mode, for bigger tiles from the sofa. */
    val homeColumns: Int get() = if (Restricted.active) Restricted.COLUMNS else chosenColumns

    const val DEFAULT_SCALE_PERCENT = 100
    const val APP_ICON_SIZE_MIN = 60
    const val APP_ICON_SIZE_MAX = 150
    const val SHELF_SIZE_MIN = 70
    const val SHELF_SIZE_MAX = 150
    private var chosenIconSize by mutableIntStateOf(DEFAULT_SCALE_PERCENT)
    val iconSizePercent: Int get() = if (Restricted.active) DEFAULT_SCALE_PERCENT else chosenIconSize
    private var chosenShelfSize by mutableIntStateOf(DEFAULT_SCALE_PERCENT)
    val shelfSizePercent: Int get() = if (Restricted.active) DEFAULT_SCALE_PERCENT else chosenShelfSize

    /**
     * Home shows only its first this many tiles, for trying a nearly empty Home on a TV that has
     * many apps (ConfigReceiver preview_apps). Kept in memory only: nothing is hidden or moved,
     * and the next start, or 0, shows them all again.
     */
    var previewApps by mutableIntStateOf(0)

    /** Preview the top of the next row until the user moves down. */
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

    var plateStyle by mutableStateOf(PlateMaterial.Smoke); private set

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
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("focus_accent"), chosen) }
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

    internal var wallpaperLight by mutableIntStateOf(100); private set
    internal var wallpaperBlur by mutableIntStateOf(0); private set

    internal fun wallpaperTone(light: Int, blur: Int) {
        wallpaperLight = light.coerceIn(10, 100)
        wallpaperBlur = blur.coerceIn(0, 100)
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putInt(Editions.key("wall_light"), wallpaperLight)
            putInt(Editions.key("wall_blur"), wallpaperBlur)
        }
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
    const val CLOCK_CENTER = 3

    internal var display by mutableStateOf(ClockDisplay())
        private set
    val clockRight get() = display.right
    val clockOn get() = display.on
    val largeClock get() = display.large
    val clockStyle get() = display.style
    val clockHours get() = display.hours
    val showWeather get() = display.showWeather

    const val CLOCK_STYLE_CLASSIC = 0
    const val CLOCK_STYLE_GLASS = 1
    const val CLOCK_STYLE_MINIMAL = 2
    const val CLOCK_STYLE_NEON = 3
    const val CLOCK_STYLE_INK = 4
    const val CLOCK_STYLE_FLIP = 5
    const val CLOCK_STYLE_LIQUID = 6
    const val CLOCK_STYLE_SWISS = 7
    const val CLOCK_STYLE_SPLIT = 8
    const val CLOCK_STYLE_HAIRLINE = 9
    const val CLOCK_STYLE_GOLD = 10
    const val CLOCK_STYLE_BRUSH = 11
    const val CLOCK_STYLE_PRISM = 12
    const val CLOCK_STYLE_ORBIT = 13
    const val CLOCK_STYLE_VEIL = 14
    const val CLOCK_STYLE_CHAIN = 15
    const val CLOCK_STYLE_MOON = 16
    const val CLOCK_STYLE_BUTTERFLY = 17
    const val CLOCK_STYLE_CRANE = 18
    val clockStyles = CLOCK_STYLE_CLASSIC..57

    /**
     * How often "My Photos, in turn" moves to the next photo, in minutes; a day (1440) unless the
     * owner chose shorter, for a home that wants Home to be a slideshow (issue #1314).
     */
    var photoMinutes by mutableIntStateOf(DAY_MINUTES); private set

    /**
     * The moving wallpaper (aerial films, the owner's own videos) plays on the top row whatever the
     * keys do, under a little shade, rather than only once Home has sat still (issues #360, #456).
     * The grid below and panels still stop it: they cover it.
     */
    var wallpaperAlwaysMoves by mutableStateOf(false); private set

    /** Accent used by focused controls, selection marks and the memory meter. */
    const val ACCENT_GREEN = 0
    const val ACCENT_ICE = 1
    const val ACCENT_GOLD = 2
    const val ACCENT_VIOLET = 3
    const val ACCENT_RAINBOW = 4
    // ID 5 was "follow dock" in development builds. Do not reuse a retired preference.
    val accentThemes = (ACCENT_GREEN..ACCENT_RAINBOW) + (6..12)
    var accentTheme by mutableIntStateOf(ACCENT_ICE); private set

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

    var plateBorder by mutableStateOf(PlateOutline.Chain); private set

    var iconStyle by mutableStateOf(IconStyle.Rounded); private set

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
    const val APP_NAMES_GRID = 3

    /** The old two flags still describe the grid for backups and older builds. */
    private var chosenAllNames by mutableStateOf(false)
    private var chosenShowNames by mutableStateOf(true)
    private var gridNamesOnly by mutableStateOf(false)

    /** As chosen; always every name in Elders mode (Restricted). */
    private val elderNames get() = Restricted.active && Restricted.kind == RestrictedKind.Elders
    val showAllNames: Boolean get() = chosenAllNames || elderNames
    val showAppNames: Boolean get() = chosenShowNames || elderNames
    val appNameMode: Int get() = when {
        !showAppNames -> APP_NAMES_NONE
        gridNamesOnly && !elderNames -> APP_NAMES_GRID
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
    var horizonClock by mutableStateOf(true); private set
    val slideSeconds = listOf(10, 18, 30, 60)
    var slideDuration by mutableIntStateOf(18); private set

    const val NEVER = 0

    val screensaverChoices = listOf(2, 5, 10, 20, NEVER)

    /** Which of Apple's files the aerial screensaver plays; Auto is the best this TV decodes (issues #198, #217). */
    var aerialQuality by mutableStateOf(AerialQuality.Auto); private set

    var themeLink by mutableStateOf(true)
        private set
    var atmosphere by mutableStateOf(Atmosphere.Off)
        private set
    var atmospherePower by mutableIntStateOf(50)
        private set
    var clockMotion by mutableStateOf(SkyMotion.Continuous)
        private set
    var weatherMotion by mutableStateOf(SkyMotion.Continuous)
        private set
    var effects by mutableStateOf(Effects.Auto); private set

    /** This TV counts as low-end for [Effects.Auto]; see DeviceClass. */
    var lowEnd = false; private set

    /**
     * Draw the lighter interface (see [Effects]). Only Auto on a low-end TV asks for it: Lite and
     * Full both keep every effect, as the owner asked (2026-12-06: "别的就不做弱处理").
     */
    val lite: Boolean get() = effects == Effects.Auto && lowEnd

    private const val DEFAULT_SCREENSAVER_MINUTES = 5

    val HOME_COLUMNS = 3..7
    private const val DEFAULT_HOME_COLUMNS = 5

    fun init(context: Context) {
        if (::app.isInitialized && app === context.applicationContext) return
        reload(context)
    }

    internal fun reload(context: Context) {
        app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        SofaSettings.init(prefs)
        SceneProfiles.init(prefs)
        loadAppearance(prefs)
        pinnedSources = prefs.getStringSet("pinned_sources", null)?.toSet() ?: emptySet()
        hiddenSources = prefs.getStringSet("hidden_sources", null)?.toSet() ?: emptySet()
        cecSwitch = prefs.getBoolean("cec_switch", false)
        bootSource = prefs.getString("boot_source", null)
        bootApp = prefs.getString("boot_app", null)
        pinHash = prefs.getString("pin_hash", null)
        pinSet = pinHash != null
        pinArrows = prefs.getBoolean("pin_arrows", false)
        homeLocked = prefs.getBoolean("home_locked", false)
        photoMinutes = prefs.getInt("photo_minutes", DAY_MINUTES).takeIf { it in PHOTO_MINUTES } ?: DAY_MINUTES
        filmFrame = prefs.getInt("film_frame", FRAME_30).takeIf { it in filmFrames } ?: FRAME_30
        wallpaperAlwaysMoves = prefs.getBoolean("wallpaper_always_moves", false)
        // Migrate the retired dock-following value once, preserving explicit swatches.
        val tint = prefs.getInt("panel_tint", prefs.getInt("accent_theme", ACCENT_ICE))
        accentTheme = tint.takeIf { it in accentThemes } ?: ACCENT_ICE
        if (!prefs.contains("panel_tint") || tint != accentTheme) prefs.edit { putInt("panel_tint", accentTheme) }
        panelStyle = prefs.getInt("panel_style", PANEL_BALANCED).takeIf { it in panelStyles } ?: PANEL_BALANCED
        surfaceStyle = prefs.getInt("surface_style", SURFACE_DARK).takeIf { it in surfaceStyles } ?: SURFACE_DARK
        screensaverClock = prefs.getBoolean("screensaver_clock", true)
        horizonClock = prefs.getBoolean("horizon_clock", true)
        slideDuration = prefs.getInt("saver_slide", 18).takeIf { it in slideSeconds } ?: 18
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
        themeLink = prefs.getBoolean("theme_link", true)
        atmosphere = Atmosphere.of(prefs.getString("atmosphere", null))
        atmospherePower = Atmosphere.power(prefs.getInt("atmosphere_power", 50))
        clockMotion = SkyMotion.of(prefs.getString("clock_motion_mode", null))
        weatherMotion = SkyMotion.of(prefs.getString("weather_motion_mode", null))
        effects = Effects.of(prefs.getString("effects", null))
        lowEnd = DeviceClass.lowEnd(app)
    }

    internal fun loadAppearance(prefs: SharedPreferences) {
        chosenFocusStyle = FocusStyle.of(prefs.getString(Editions.readKey("focus_style"), null))
        focusAccent = prefs.getInt(Editions.readKey("focus_accent"), FOCUS_PASTEL).takeIf { it in focusAccents } ?: FOCUS_PASTEL
        peekNextRow = prefs.getBoolean(Editions.readKey("peek_next_row"), true)
        chosenColumns = prefs.getInt(Editions.readKey("home_columns"), DEFAULT_HOME_COLUMNS).takeIf { it in HOME_COLUMNS } ?: DEFAULT_HOME_COLUMNS
        chosenIconSize = prefs.getInt(Editions.readKey("home_icon_size"), DEFAULT_SCALE_PERCENT)
            .coerceIn(APP_ICON_SIZE_MIN, APP_ICON_SIZE_MAX)
        chosenShelfSize = prefs.getInt(Editions.readKey("home_shelf_size"), DEFAULT_SCALE_PERCENT)
            .coerceIn(SHELF_SIZE_MIN, SHELF_SIZE_MAX)
        display = ClockDisplay.read(prefs)
        val savedOutline = prefs.getInt(Editions.readKey("plate_border"), PlateOutline.Chain.id)
        val savedMaterial = prefs.getInt(Editions.readKey("plate_style"), -1)
        plateBorder = PlateOutline.fromId(savedOutline) ?: PlateOutline.Chain
        plateStyle = PlateMaterial.fromId(savedMaterial) ?: plateBorder.matchingMaterial
        if (plateBorder.id != savedOutline || plateStyle.id != savedMaterial) {
            prefs.edit {
                putInt(Editions.key("plate_border"), plateBorder.id)
                putInt(Editions.key("plate_style"), plateStyle.id)
            }
        }
        ringStyle = prefs.getInt(Editions.readKey("ring_style"), RING_ICE).takeIf { it in ringStyles } ?: RING_ICE
        wallpaperLight = prefs.getInt(Editions.key("wall_light"), 100).coerceIn(10, 100)
        wallpaperBlur = prefs.getInt(Editions.key("wall_blur"), 0).coerceIn(0, 100)
        sharpBackdrop = prefs.getBoolean(Editions.readKey("sharp_backdrop"), false)
        chosenShowNames = prefs.getBoolean(Editions.readKey("show_app_names"), true)
        val scopedNames = prefs.contains(Editions.key("show_all_names"))
        gridNamesOnly = prefs.getBoolean(if (scopedNames) Editions.key("grid_names_only") else "grid_names_only", false)
        chosenAllNames = !gridNamesOnly && prefs.getBoolean(Editions.readKey("show_all_names"), false)
        iconStyle = IconStyle.of(prefs.getInt(Editions.readKey("icon_style"), IconStyle.Rounded.id))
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

    fun chooseHomeColumns(columns: Int) {
        if (columns !in HOME_COLUMNS) return
        chosenColumns = columns
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("home_columns"), columns) }
    }

    fun chooseIconSize(percent: Int) {
        val size = percent.coerceIn(APP_ICON_SIZE_MIN, APP_ICON_SIZE_MAX)
        if (size == chosenIconSize) return
        chosenIconSize = size
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("home_icon_size"), size) }
    }

    fun chooseShelfSize(percent: Int) {
        val size = percent.coerceIn(SHELF_SIZE_MIN, SHELF_SIZE_MAX)
        if (size == chosenShelfSize) return
        chosenShelfSize = size
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("home_shelf_size"), size) }
    }

    fun choosePeekNextRow(on: Boolean) {
        peekNextRow = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(Editions.key("peek_next_row"), on) }
    }

    fun chooseUiSounds(kind: UiSounds) {
        uiSounds = kind
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("ui_sounds_kind", kind.key) }
    }

    fun choosePlateStyle(style: PlateMaterial) {
        plateStyle = style
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("plate_style"), style.id) }
    }

    /** The frame's colour: cool white, or one of the panes. */
    fun chooseRingStyle(style: Int) {
        val chosen = style.takeIf { it in ringStyles } ?: RING_ICE
        ringStyle = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("ring_style"), chosen) }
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
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(Editions.key("sharp_backdrop"), on) }
    }

    internal fun applyDisplay(next: ClockDisplay) {
        if (next == display) return
        next.write(app.getSharedPreferences(PREFS, Context.MODE_PRIVATE))
        display = next
    }

    fun chooseClockRight(on: Boolean) = applyDisplay(display.anchored(if (on) CLOCK_RIGHT else CLOCK_LEFT))
    fun chooseLargeClock(on: Boolean) = applyDisplay(display.copy(large = on))

    fun chooseClockStyle(style: Int) {
        if (style in clockStyles) applyDisplay(display.copy(style = style))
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

    fun chooseShowAllNames(on: Boolean) = chooseAppNameMode(if (on) APP_NAMES_ALL else APP_NAMES_FOCUSED)

    fun chooseAppNameMode(mode: Int) {
        if (mode !in APP_NAMES_NONE..APP_NAMES_GRID) return
        chosenShowNames = mode != APP_NAMES_NONE
        gridNamesOnly = mode == APP_NAMES_GRID
        chosenAllNames = mode == APP_NAMES_ALL
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(Editions.key("grid_names_only"), gridNamesOnly)
            putBoolean(Editions.key("show_app_names"), chosenShowNames)
            putBoolean(Editions.key("show_all_names"), chosenAllNames)
        }
    }

    fun chooseWallpaperAlwaysMoves(on: Boolean) {
        wallpaperAlwaysMoves = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("wallpaper_always_moves", on) }
    }

    fun chooseShowWeather(on: Boolean) {
        if (showWeather != on) applyDisplay(display.copy(weather = when {
            !on -> WeatherMode.Off
            largeClock -> WeatherMode.Detail
            else -> WeatherMode.Temperature
        }))
    }

    fun chooseAccentTheme(theme: Int) {
        val chosen = theme.takeIf { it in accentThemes } ?: ACCENT_ICE
        accentTheme = chosen
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("panel_tint", chosen) }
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

    fun choosePlateBorder(style: PlateOutline) {
        if (plateStyle == plateBorder.matchingMaterial) plateStyle = style.matchingMaterial
        plateBorder = style
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putInt(Editions.key("plate_border"), style.id)
            putInt(Editions.key("plate_style"), plateStyle.id)
        }
    }

    fun chooseIconStyle(style: IconStyle) {
        iconStyle = style
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(Editions.key("icon_style"), style.id) }
    }

    fun chooseHorizonClock(on: Boolean) {
        horizonClock = on
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("horizon_clock", on) }
    }

    fun chooseSlideDuration(seconds: Int) {
        if (seconds !in slideSeconds) return
        slideDuration = seconds
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("saver_slide", seconds) }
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


    fun chooseThemeLink(enabled: Boolean) {
        themeLink = enabled
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("theme_link", enabled) }
    }

    fun chooseAtmosphere(effect: Atmosphere) {
        atmosphere = effect
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("atmosphere", effect.key) }
    }

    fun chooseAtmospherePower(value: Int) {
        atmospherePower = Atmosphere.power(value)
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt("atmosphere_power", atmospherePower) }
    }

    fun chooseClockMotion(mode: SkyMotion) {
        clockMotion = mode
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("clock_motion_mode", mode.key) }
    }

    fun chooseWeatherMotion(mode: SkyMotion) {
        weatherMotion = mode
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("weather_motion_mode", mode.key) }
    }

    fun chooseEffects(choice: Effects) {
        effects = choice
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("effects", choice.key) }
    }

    fun chooseFocusStyle(style: FocusStyle) {
        chosenFocusStyle = style
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(Editions.key("focus_style"), style.key) }
    }

}
