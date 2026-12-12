package app.orchard.tv.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** A set changes only the coordinated pieces. Icon masks, status and wallpaper stay personal. */
internal enum class LookSet(
    val outline: PlateOutline, val focus: FocusStyle, val accent: Int = AerialSettings.FOCUS_PASTEL,
) {
    Ice(PlateOutline.Glacier, FocusStyle.Refraction),
    Gold(PlateOutline.Kintsugi, FocusStyle.GiltThread),
    Jade(PlateOutline.Porcelain, FocusStyle.Dew),
    Silk(PlateOutline.Chiffon, FocusStyle.Ribbons),
    Space(PlateOutline.Gravity, FocusStyle.Meteor),
    Sport(PlateOutline.Velocity, FocusStyle.Ignition),
    Moonbay(PlateOutline.Moonbay, FocusStyle.TidalAurora, AerialSettings.FOCUS_CYAN),
    Monarch(PlateOutline.Monarch, FocusStyle.SolarCorona, AerialSettings.FOCUS_CHAMPAGNE),
    IceLace(PlateOutline.IceLace, FocusStyle.Rime, AerialSettings.FOCUS_FROST),
    Bamboo(PlateOutline.Bamboo, FocusStyle.FireflyArc, AerialSettings.FOCUS_MINT),
    Afterglow(PlateOutline.Afterglow, FocusStyle.Shutter, AerialSettings.FOCUS_CYBER),
    Compass(PlateOutline.Compass, FocusStyle.OrbitDial, AerialSettings.FOCUS_CHAMPAGNE),
    RoseWindow(PlateOutline.RoseWindow, FocusStyle.CrystalLoop, AerialSettings.FOCUS_SAKURA),
    Auspice(PlateOutline.Auspice, FocusStyle.Fretwork, AerialSettings.FOCUS_CHAMPAGNE),
    Vinyl(PlateOutline.Vinyl, FocusStyle.TwinRail, AerialSettings.FOCUS_ICE),
    Wisteria(PlateOutline.Wisteria, FocusStyle.SilkLoop, AerialSettings.FOCUS_VIOLET);

    fun wearing(base: LookSelection) = base.copy(
        outline = outline, material = outline.matchingMaterial,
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
) {
    fun withOutline(value: PlateOutline) = copy(
        outline = value,
        material = if (material == outline.matchingMaterial) value.matchingMaterial else material,
    )

    /** Settings setters run on the main thread. */
    fun apply() {
        if (AerialSettings.plateBorder != outline) AerialSettings.choosePlateBorder(outline)
        if (AerialSettings.plateStyle != material) AerialSettings.choosePlateStyle(material)
        if (AerialSettings.iconStyle != iconStyle) AerialSettings.chooseIconStyle(iconStyle)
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

    companion object {
        fun defaults() = LookSelection(
            PlateOutline.CrystalWings, PlateMaterial.ClearGlass, IconStyle.Rounded,
            FocusStyle.Underline, AerialSettings.FOCUS_PASTEL, SofaSettings.AUTO,
        )

        fun capture() = LookSelection(
            AerialSettings.plateBorder,
            AerialSettings.plateStyle,
            AerialSettings.iconStyle,
            AerialSettings.savedFocusStyle,
            AerialSettings.focusAccent,
            SofaSettings.statusStyle,
        )

        fun fromJson(json: JSONObject): LookSelection? {
            val outline = (json.opt("outline") as? Int)?.let(PlateOutline::fromId) ?: return null
            val material = (json.opt("material") as? Int)?.let(PlateMaterial::fromId) ?: return null
            val icon = IconStyle.entries.firstOrNull { it.id == json.opt("iconStyle") } ?: return null
            val focus = FocusStyle.entries.firstOrNull { it.key == json.opt("focusStyle") } ?: return null
            val accent = (json.opt("focusAccent") as? Int)?.takeIf { it in AerialSettings.focusAccents } ?: return null
            val status = (json.opt("statusStyle") as? Int)?.takeIf { it in SofaSettings.ICE..SofaSettings.AUTO }
                ?: return null
            return LookSelection(outline, material, icon, focus, accent, status)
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
