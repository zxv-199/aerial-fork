package app.orchard.tv.settings

internal enum class Harmony(val accent: Int) {
    Frost(AerialSettings.FOCUS_FROST),
    Gold(AerialSettings.FOCUS_CHAMPAGNE),
    Leaf(AerialSettings.FOCUS_MINT),
    Bloom(AerialSettings.FOCUS_SAKURA),
    Orbit(AerialSettings.FOCUS_GALAXY),
    Prism(AerialSettings.FOCUS_CYBER),
}

internal fun PlateOutline.harmony() = when (this) {
    PlateOutline.Frost -> Harmony.Frost
    PlateOutline.Lantern -> Harmony.Gold
    PlateOutline.Aurora -> Harmony.Prism
    PlateOutline.Chain -> Harmony.Frost
    PlateOutline.Wings -> Harmony.Prism
    PlateOutline.Veil -> Harmony.Prism
    PlateOutline.Moon -> Harmony.Orbit
    PlateOutline.Bamboo -> Harmony.Leaf
    PlateOutline.Butterfly -> Harmony.Bloom
    PlateOutline.Crown -> Harmony.Frost
    PlateOutline.Sapphire -> Harmony.Orbit
    PlateOutline.Rose -> Harmony.Bloom
}

internal fun PlateOutline.suggestedMaterials() =
    listOf(matchingMaterial, PlateMaterial.Smoke, PlateMaterial.Halo, PlateMaterial.Opal, PlateMaterial.Dusk)
        .distinct().take(4)

internal fun PlateOutline.suggestedFocus(): List<Pair<FocusStyle, Int>> {
    val pair = LookSet.entries.first { it.outline == this }
    return listOf(pair.focus to pair.accent) +
        FocusStyle.entries.filterNot { it == pair.focus }.map { it to harmony().accent }
}
