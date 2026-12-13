package app.orchard.tv.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** Interactive sets include a wallpaper. Scheduled scenes only borrow the coordinated finishes. */
internal enum class LookSet(
    val outline: PlateOutline, val wallpaperId: String, val focus: FocusStyle, val accent: Int = AerialSettings.FOCUS_PASTEL,
) {
    Ice(PlateOutline.Glacier, "grad:sea_clear", FocusStyle.Refraction),
    Gold(PlateOutline.Kintsugi, "grad:dunes_gold", FocusStyle.GiltThread),
    Jade(PlateOutline.Porcelain, "grad:hills_mist", FocusStyle.Dew),
    Silk(PlateOutline.Chiffon, "grad:glow_pink", FocusStyle.Ribbons),
    Space(PlateOutline.Gravity, "grad:dunes_moon", FocusStyle.Meteor),
    Sport(PlateOutline.Velocity, "grad:waves_coral", FocusStyle.Ignition),
    Moonbay(PlateOutline.Moonbay, "grad:waves_blue", FocusStyle.TidalAurora, AerialSettings.FOCUS_CYAN),
    Monarch(PlateOutline.Monarch, "grad:sea_sunset", FocusStyle.SolarCorona, AerialSettings.FOCUS_CHAMPAGNE),
    IceLace(PlateOutline.IceLace, "grad:aurora", FocusStyle.Rime, AerialSettings.FOCUS_FROST),
    Bamboo(PlateOutline.Bamboo, "set:bamboo", FocusStyle.FireflyArc, AerialSettings.FOCUS_MINT),
    Afterglow(PlateOutline.Afterglow, "grad:hills_dawn", FocusStyle.Shutter, AerialSettings.FOCUS_CYBER),
    Compass(PlateOutline.Compass, "grad:hills_night", FocusStyle.OrbitDial, AerialSettings.FOCUS_CHAMPAGNE),
    RoseWindow(PlateOutline.RoseWindow, "grad:waves_violet", FocusStyle.CrystalLoop, AerialSettings.FOCUS_SAKURA),
    Auspice(PlateOutline.Auspice, "grad:hills_dusk", FocusStyle.Fretwork, AerialSettings.FOCUS_CHAMPAGNE),
    Vinyl(PlateOutline.Vinyl, "grad:glow_lime", FocusStyle.TwinRail, AerialSettings.FOCUS_ICE),
    Wisteria(PlateOutline.Wisteria, "set:wisteria", FocusStyle.SilkLoop, AerialSettings.FOCUS_VIOLET);

    fun complete(base: LookSelection) = wearing(base).copy(wallpaperId = wallpaperId)

    fun wearing(base: LookSelection) = base.copy(
        outline = outline, material = outline.matchingMaterial, dock = null,
        focusStyle = focus, focusAccent = accent,
    )
}

internal val PlateOutline.isStudio: Boolean get() = LookSet.entries.any { it.outline == this }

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
) {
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
    }

    fun toJson() = JSONObject()
        .put("outline", outline.id)
        .put("material", material.id)
        .put("iconStyle", iconStyle.id)
        .put("focusStyle", focusStyle.key)
        .put("focusAccent", focusAccent)
        .put("statusStyle", statusStyle)
        .put("wallpaper", wallpaperId)
        .put("dock", dock?.code)

    companion object {
        fun defaults() = LookSelection(
            PlateOutline.CrystalWings, PlateMaterial.ClearGlass, IconStyle.Rounded,
            FocusStyle.Underline, AerialSettings.FOCUS_PASTEL, SofaSettings.AUTO,
        )

        fun capture() = LookSelection(
            AerialSettings.plateBorder,
            AerialSettings.plateStyle,
            Editions.nativeIcon ?: AerialSettings.iconStyle,
            AerialSettings.savedFocusStyle,
            AerialSettings.focusAccent,
            SofaSettings.statusStyle,
            dock = Editions.nativeDock,
        )

        fun fromJson(json: JSONObject): LookSelection? {
            val outline = (json.opt("outline") as? Int)?.let(PlateOutline::fromId) ?: return null
            val material = (json.opt("material") as? Int)?.let(PlateMaterial::fromId) ?: return null
            val icon = IconStyle.entries.firstOrNull { it.id == json.opt("iconStyle") } ?: return null
            val focus = FocusStyle.entries.firstOrNull { it.key == json.opt("focusStyle") } ?: return null
            val accent = (json.opt("focusAccent") as? Int)?.takeIf { it in AerialSettings.focusAccents } ?: return null
            val status = (json.opt("statusStyle") as? Int)?.takeIf { it in SofaSettings.ICE..SofaSettings.AUTO }
                ?: return null
            return LookSelection(outline, material, icon, focus, accent, status, json.opt("wallpaper") as? String,
                Edition.from(json.opt("dock") as? String).takeIf { it.custom })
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
