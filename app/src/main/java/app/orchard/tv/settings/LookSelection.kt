package app.orchard.tv.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** A set coordinates the shelf, clock and weather. Wallpaper and layout stay independent. */
internal enum class LookSet(
    val outline: PlateOutline, val focus: FocusStyle = FocusStyle.StarGlint,
    val accent: Int = AerialSettings.FOCUS_PASTEL,
) {
    Frost(PlateOutline.Frost, FocusStyle.FrostBloom),
    Lantern(PlateOutline.Lantern, FocusStyle.Lantern),
    Aurora(PlateOutline.Aurora, FocusStyle.TwinComet),
    Chain(PlateOutline.Chain),
    Wings(PlateOutline.Wings),
    Veil(PlateOutline.Veil),
    Moon(PlateOutline.Moon),
    Bamboo(PlateOutline.Bamboo),
    Butterfly(PlateOutline.Butterfly),
    Crown(PlateOutline.Crown),
    Sapphire(PlateOutline.Sapphire),
    Rose(PlateOutline.Rose),
    Ruby(PlateOutline.Ruby, FocusStyle.Ruby),
    Aqua(PlateOutline.Aqua, FocusStyle.Aqua),
    Onyx(PlateOutline.Onyx, FocusStyle.Onyx),
    Tide(PlateOutline.Tide, FocusStyle.Tide),
    Wisteria(PlateOutline.Wisteria, FocusStyle.Wisteria),
    Ginkgo(PlateOutline.Ginkgo, FocusStyle.Ginkgo),
    Orbit(PlateOutline.Orbit, accent = AerialSettings.FOCUS_FROST),
    Nebula(PlateOutline.Nebula, accent = AerialSettings.FOCUS_SAKURA),
    Plum(PlateOutline.Plum, accent = AerialSettings.FOCUS_SUNSET),
    Surge(PlateOutline.Surge, accent = AerialSettings.FOCUS_MINT),
    Manta(PlateOutline.Manta, accent = AerialSettings.FOCUS_CYAN),
    Peacock(PlateOutline.Peacock, accent = AerialSettings.FOCUS_MINT),
    Fan(PlateOutline.Fan, FocusStyle.Onyx, AerialSettings.FOCUS_CHAMPAGNE),
    Magnolia(PlateOutline.Magnolia, FocusStyle.Tide, AerialSettings.FOCUS_SAKURA),
    Speedway(PlateOutline.Speedway, FocusStyle.TwinComet, AerialSettings.FOCUS_CYBER),
    Delft(PlateOutline.Delft, FocusStyle.StarGlint, AerialSettings.FOCUS_BLUE),
    Koi(PlateOutline.Koi, FocusStyle.Ginkgo, AerialSettings.FOCUS_SUNSET),
    Vinyl(PlateOutline.Vinyl, FocusStyle.StarGlint, AerialSettings.FOCUS_CHAMPAGNE),
    SilverArc(PlateOutline.SilverArc, FocusStyle.Ember),
    Crane(PlateOutline.Crane, FocusStyle.Clasp),
    Filament(PlateOutline.Filament, FocusStyle.Pulse),
    Celadon(PlateOutline.Celadon, FocusStyle.Gilt),
    Gravity(PlateOutline.Gravity, FocusStyle.Ember, AerialSettings.FOCUS_SUNSET),
    Whale(PlateOutline.Whale, FocusStyle.Aqua, AerialSettings.FOCUS_CYAN),
    Alpine(PlateOutline.Alpine, FocusStyle.Gilt, AerialSettings.FOCUS_CHAMPAGNE),
    Phoenix(PlateOutline.Phoenix, FocusStyle.Ember, AerialSettings.FOCUS_SUNSET),
    Transit(PlateOutline.Transit, FocusStyle.Pulse, AerialSettings.FOCUS_CYBER),
    Grove(PlateOutline.Grove, FocusStyle.Ginkgo, AerialSettings.FOCUS_MINT),
    Metropolis(PlateOutline.Metropolis, FocusStyle.TwinComet, AerialSettings.FOCUS_CYBER),
    Shatter(PlateOutline.Shatter, FocusStyle.FrostBloom, AerialSettings.FOCUS_FROST),
    Hanabi(PlateOutline.Hanabi, FocusStyle.Lantern, AerialSettings.FOCUS_SUNSET),
    Dragons(PlateOutline.Dragons, FocusStyle.TwinComet, AerialSettings.FOCUS_CYAN);

    val sky get() = SkyStyle.forOutline(outline)

    fun wearing(base: LookSelection) = base.copy(
        outline = outline, material = outline.matchingMaterial, wallpaperId = null, dock = null,
        focusStyle = focus, focusAccent = accent,
        clockStyle = sky.id, weatherStyle = sky.id,
        iconStyle = IconStyle.paired(outline),
    )
}

/** The appearance controls that can be tried together and shared as a look. */
internal data class LookSelection(
    val outline: PlateOutline,
    val material: PlateMaterial,
    val iconStyle: IconStyle,
    val focusStyle: FocusStyle,
    val focusAccent: Int,
    val statusStyle: Int,
    // Absent in older schemes and single-piece edits. Never infer a wallpaper from an outline.
    val wallpaperId: String? = null,
    val dock: Edition? = null,
    val clockStyle: Int = AerialSettings.CLOCK_STYLE_CLASSIC,
    val weatherStyle: Int = 0,
) {
    fun display(base: ClockDisplay) = if (clockStyle == base.style && weatherStyle == base.weatherStyle) base
        else base.copy(style = clockStyle, weatherStyle = weatherStyle)

    fun withOutline(value: PlateOutline) = copy(
        outline = value, dock = null,
        material = if (material == outline.matchingMaterial) value.matchingMaterial else material,
    )

    /** Settings setters run on the main thread. */
    fun apply() {
        Editions.chooseDock(dock, iconStyle)
        if (AerialSettings.plateBorder != outline) AerialSettings.choosePlateBorder(outline)
        if (AerialSettings.plateStyle != material) AerialSettings.choosePlateStyle(material)
        if (Editions.nativeIcon == null && AerialSettings.iconStyle != iconStyle) AerialSettings.chooseIconStyle(iconStyle)
        if (AerialSettings.savedFocusStyle != focusStyle) AerialSettings.chooseFocusStyle(focusStyle)
        if (AerialSettings.focusAccent != focusAccent) AerialSettings.chooseFocusAccent(focusAccent)
        if (SofaSettings.statusStyle != statusStyle) SofaSettings.chooseStatusStyle(statusStyle)
        AerialSettings.applyDisplay(display(AerialSettings.display))
    }

    fun toJson() = JSONObject()
        .put("outline", outline.id)
        .put("material", material.id)
        .put("iconStyle", iconStyle.id)
        .put("focusStyle", focusStyle.key)
        .put("focusAccent", focusAccent)
        .put("statusStyle", statusStyle)
        .put("clockStyle", clockStyle)
        .put("weatherStyle", weatherStyle)
        .put("wallpaper", wallpaperId)
        .put("dock", dock?.code)

    companion object {
        fun defaults() = LookSelection(
            PlateOutline.Chain, PlateMaterial.Smoke, IconStyle.Rounded,
            FocusStyle.StarGlint, AerialSettings.FOCUS_PASTEL, SofaSettings.AUTO,
        )

        fun capture() = LookSelection(
            AerialSettings.plateBorder,
            AerialSettings.plateStyle,
            Editions.nativeIcon ?: AerialSettings.iconStyle,
            AerialSettings.savedFocusStyle,
            AerialSettings.focusAccent,
            SofaSettings.statusStyle,
            dock = Editions.nativeDock,
            clockStyle = AerialSettings.display.style, weatherStyle = AerialSettings.display.weatherStyle,
        )

        // Recognize complete pre-jewel triples only. Keep named schemes, app styling and
        // schedule bindings usable without silently accepting corrupt IDs in new imports.
        private val retiredFocus = setOf(
            "underline", "aurora", "twin_rail", "crystal_loop", "orbit_dial", "silk_loop", "shutter",
            "rime", "caustics", "fretwork", "tidal_aurora", "solar_corona", "firefly_arc", "refraction",
            "gilt_thread", "dew", "ribbons", "meteor", "ignition",
        )

        private fun retiredPair(frame: Int, fill: Int): Boolean {
            fun shared(id: Int) = id in 80..83 || id == 85 || id == 87 || id in 130..145 || id in 150..165
            return (shared(frame) || frame == 40 || frame in 100..109) &&
                (shared(fill) || fill in 88..95 || fill in 110..119)
        }

        fun fromJson(json: JSONObject): LookSelection? {
            val frame = json.opt("outline") as? Int ?: return null
            val fill = json.opt("material") as? Int ?: return null
            val key = json.opt("focusStyle") as? String ?: return null
            val retired = retiredPair(frame, fill) && key in retiredFocus
            val outline = if (retired) PlateOutline.Chain else PlateOutline.fromId(frame) ?: return null
            val material = if (retired) outline.matchingMaterial else PlateMaterial.fromId(fill) ?: return null
            val focus = if (retired) FocusStyle.StarGlint else FocusStyle.entries.find { it.key == key } ?: return null
            val icon = IconStyle.entries.firstOrNull { it.id == json.opt("iconStyle") } ?: return null
            val accent = (json.opt("focusAccent") as? Int)?.takeIf { it in AerialSettings.focusAccents } ?: return null
            val status = (json.opt("statusStyle") as? Int)?.takeIf { it in SofaSettings.ICE..SofaSettings.AUTO }
                ?: return null
            // Older schemes only described the shelf. Keep the current clock and weather.
            val current = AerialSettings.display
            val clock = if (!json.has("clockStyle")) current.style else
                (json.opt("clockStyle") as? Int)?.takeIf { it in AerialSettings.clockStyles } ?: return null
            val weather = if (!json.has("weatherStyle")) current.weatherStyle else
                (json.opt("weatherStyle") as? Int)?.takeIf { it == 0 || SkyStyle.of(it) != null } ?: return null
            return LookSelection(outline, material, icon, focus, accent, status, json.opt("wallpaper") as? String,
                Edition.from(json.opt("dock") as? String).takeIf { it.custom }, clock, weather)
        }
    }
}

/** Main-thread preview state. A dismissed or replaced studio cannot leave a look active. */
internal object LookStudioState {
    var preview by mutableStateOf<LookSelection?>(null)
        private set

    private var session: Any? = null

    fun begin(owner: Any, initial: LookSelection = LookSelection.capture()) {
        session = owner
        preview = initial
    }

    fun update(owner: Any, value: LookSelection) {
        if (session === owner) preview = value
    }

    fun end(owner: Any) {
        if (session === owner) dismiss()
    }

    fun dismiss() {
        session = null
        preview = null
    }
}
