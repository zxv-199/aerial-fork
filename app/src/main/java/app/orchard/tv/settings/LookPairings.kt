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
    PlateOutline.Frost, PlateOutline.Chain, PlateOutline.Crown, PlateOutline.Aqua -> Harmony.Frost
    PlateOutline.Lantern, PlateOutline.Onyx, PlateOutline.Ginkgo -> Harmony.Gold
    PlateOutline.Aurora, PlateOutline.Wings, PlateOutline.Veil, PlateOutline.Tide -> Harmony.Prism
    PlateOutline.Moon, PlateOutline.Sapphire, PlateOutline.Wisteria -> Harmony.Orbit
    PlateOutline.Bamboo, PlateOutline.Peacock -> Harmony.Leaf
    PlateOutline.Orbit, PlateOutline.Nebula -> Harmony.Orbit
    PlateOutline.Surge, PlateOutline.Manta -> Harmony.Frost
    PlateOutline.Plum -> Harmony.Bloom
    PlateOutline.Fan -> Harmony.Gold
    PlateOutline.Magnolia -> Harmony.Bloom
    PlateOutline.Speedway -> Harmony.Prism
    PlateOutline.Delft -> Harmony.Frost
    PlateOutline.Koi -> Harmony.Leaf
    PlateOutline.Vinyl, PlateOutline.SilverArc -> Harmony.Gold
    PlateOutline.Crane, PlateOutline.Filament -> Harmony.Frost
    PlateOutline.Celadon, PlateOutline.Grove -> Harmony.Leaf
    PlateOutline.Gravity -> Harmony.Orbit
    PlateOutline.Alpine, PlateOutline.Phoenix -> Harmony.Gold
    PlateOutline.Whale, PlateOutline.Shatter -> Harmony.Frost
    PlateOutline.Hanabi -> Harmony.Bloom
    PlateOutline.Transit, PlateOutline.Metropolis, PlateOutline.Dragons -> Harmony.Prism
    PlateOutline.Butterfly, PlateOutline.Rose, PlateOutline.Ruby -> Harmony.Bloom
}

internal fun PlateOutline.suggestedMaterials(): List<PlateMaterial> {
    val alternatives = when (harmony()) {
        Harmony.Frost -> listOf(PlateMaterial.Glacier, PlateMaterial.Dew, PlateMaterial.Clear)
        Harmony.Gold -> listOf(PlateMaterial.Whisky, PlateMaterial.Graphite, PlateMaterial.Oyster)
        Harmony.Leaf -> listOf(PlateMaterial.Seafoam, PlateMaterial.Porcelain, PlateMaterial.Mist)
        Harmony.Bloom -> listOf(PlateMaterial.Blush, PlateMaterial.Sundown, PlateMaterial.Graphite)
        Harmony.Orbit -> listOf(PlateMaterial.Twilight, PlateMaterial.Ink, PlateMaterial.Aurora)
        Harmony.Prism -> listOf(PlateMaterial.Iris, PlateMaterial.Clear, PlateMaterial.Aurora)
    }
    return listOf(matchingMaterial) + alternatives
}

internal fun PlateOutline.suggestedFocus(): List<Pair<FocusStyle, Int>> {
    val pair = LookSet.entries.first { it.outline == this }
    val family = harmony()
    val alternatives = when (family) {
        Harmony.Frost -> listOf(FocusStyle.Aqua, FocusStyle.FrostBloom, FocusStyle.Tide)
        Harmony.Gold -> listOf(FocusStyle.Onyx, FocusStyle.Ginkgo, FocusStyle.Lantern)
        Harmony.Leaf -> listOf(FocusStyle.Ginkgo, FocusStyle.Tide, FocusStyle.TwinComet)
        Harmony.Bloom -> listOf(FocusStyle.Ruby, FocusStyle.Wisteria, FocusStyle.Tide)
        Harmony.Orbit -> listOf(FocusStyle.Wisteria, FocusStyle.Aqua, FocusStyle.TwinComet)
        Harmony.Prism -> listOf(FocusStyle.Tide, FocusStyle.TwinComet, FocusStyle.FrostBloom)
    }
    val other = (alternatives + FocusStyle.StarGlint).filterNot { it == pair.focus }.take(3)
    return listOf(pair.focus to pair.accent) + other.map { it to family.accent }
}
