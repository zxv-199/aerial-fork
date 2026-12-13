package app.orchard.tv.settings

/** These are suggestions only. A manual choice always has the full catalogue available. */
internal enum class Harmony(
    val accent: Int, val effect: FocusStyle, val glass: PlateMaterial, val solid: PlateMaterial,
) {
    Frost(AerialSettings.FOCUS_FROST, FocusStyle.Rime, PlateMaterial.CoolMist, PlateMaterial.BlueIce),
    Gold(AerialSettings.FOCUS_CHAMPAGNE, FocusStyle.GiltThread, PlateMaterial.Champagne, PlateMaterial.MidnightGold),
    Fire(AerialSettings.FOCUS_SUNSET, FocusStyle.Ignition, PlateMaterial.AmberDusk, PlateMaterial.Carbon),
    Leaf(AerialSettings.FOCUS_MINT, FocusStyle.FireflyArc, PlateMaterial.Celadon, PlateMaterial.JadeGrove),
    Sea(AerialSettings.FOCUS_CYAN, FocusStyle.Caustics, PlateMaterial.WaterRipple, PlateMaterial.PolarBlue),
    Bloom(AerialSettings.FOCUS_SAKURA, FocusStyle.Ribbons, PlateMaterial.IvoryGlaze, PlateMaterial.RoseVelvet),
    Orbit(AerialSettings.FOCUS_GALAXY, FocusStyle.Meteor, PlateMaterial.SmokeMirror, PlateMaterial.Nebula),
    Prism(AerialSettings.FOCUS_CYBER, FocusStyle.Shutter, PlateMaterial.IridescentFilm, PlateMaterial.VioletNeon),
}

internal fun PlateOutline.harmony() = when (this) {
    PlateOutline.Glacier, PlateOutline.IceLace, PlateOutline.CrystalWings, PlateOutline.SilverRime,
    PlateOutline.SnowIce, PlateOutline.DecoGallery -> Harmony.Frost
    PlateOutline.Kintsugi, PlateOutline.Monarch, PlateOutline.Compass, PlateOutline.Auspice, PlateOutline.Eclipse,
    PlateOutline.GiltFan, PlateOutline.Wheat, PlateOutline.Laurel, PlateOutline.Palace, PlateOutline.Cloud -> Harmony.Gold
    PlateOutline.PhoenixFlame, PlateOutline.Velocity, PlateOutline.AmberStrings, PlateOutline.Foundry -> Harmony.Fire
    PlateOutline.Bamboo, PlateOutline.Porcelain, PlateOutline.Peacock, PlateOutline.JadeBi, PlateOutline.CeladonScroll,
    PlateOutline.Forest, PlateOutline.Ribbon, PlateOutline.Brocade -> Harmony.Leaf
    PlateOutline.Moonbay, PlateOutline.WhaleTide, PlateOutline.SilverTide, PlateOutline.Swift, PlateOutline.Mariner -> Harmony.Sea
    PlateOutline.Chiffon, PlateOutline.RoseWindow, PlateOutline.Wisteria, PlateOutline.ButterflyBloom,
    PlateOutline.ShellBloom, PlateOutline.Rosette -> Harmony.Bloom
    PlateOutline.Gravity, PlateOutline.LunarCrescent, PlateOutline.StardustStream, PlateOutline.Vinyl,
    PlateOutline.Iris, PlateOutline.Truss -> Harmony.Orbit
    PlateOutline.Afterglow, PlateOutline.PrismLoop, PlateOutline.NeonPrism, PlateOutline.ArcTraces -> Harmony.Prism
}

internal fun PlateOutline.suggestedMaterials() = harmony().let {
    listOf(matchingMaterial, it.glass, it.solid, PlateMaterial.ClearGlass,
        PlateMaterial.SmokeMirror, PlateMaterial.SatinSilver).distinct().take(4)
}

internal fun PlateOutline.suggestedFocus(): List<Pair<FocusStyle, Int>> {
    val set = LookSet.entries.find { it.outline == this }
    val hue = harmony()
    return listOfNotNull(
        set?.let { it.focus to it.accent },
        hue.effect to hue.accent,
        FocusStyle.Aurora to hue.accent,
        FocusStyle.Underline to hue.accent,
        FocusStyle.Refraction to hue.accent,
    ).distinctBy { it.first }.take(4)
}
