package app.orchard.tv.settings

import app.orchard.tv.R

enum class IconStyle(val id: Int, val label: Int, val cornerDp: Float, val pairedOutline: PlateOutline? = null) {
    Rounded(1, R.string.st_icon_rounded, 25f),
    Obsidian(8, R.string.st_icon_obsidian, 12f),
    Enamel(9, R.string.st_icon_enamel, 20f),
    Laminate(10, R.string.st_icon_laminate, 9f),
    Nacre(11, R.string.st_icon_nacre, 16f),
    Porcelain(12, R.string.st_icon_porcelain, 23f),
    Titanium(13, R.string.st_icon_titanium, 8f),
    AmberLens(14, R.string.st_icon_amber_lens, 29f),
    SoftGlass(15, R.string.edition_icon_glass, 11f),
    Frost(PlateOutline.Frost, 12f),
    Lantern(PlateOutline.Lantern, 18f),
    Aurora(PlateOutline.Aurora, 21f),
    Chain(PlateOutline.Chain, 12f),
    Wings(PlateOutline.Wings, 11f),
    Veil(PlateOutline.Veil, 18f),
    Moon(PlateOutline.Moon, 16f),
    Bamboo(PlateOutline.Bamboo, 13f),
    Butterfly(PlateOutline.Butterfly, 17f),
    Crown(PlateOutline.Crown, 15f),
    Sapphire(PlateOutline.Sapphire, 8f),
    Rose(PlateOutline.Rose, 19f),
    Ruby(PlateOutline.Ruby, 13f),
    Aqua(PlateOutline.Aqua, 18f),
    Onyx(PlateOutline.Onyx, 9f),
    Tide(PlateOutline.Tide, 20f),
    Wisteria(PlateOutline.Wisteria, 16f),
    Ginkgo(PlateOutline.Ginkgo, 14f),
    Orbit(PlateOutline.Orbit, 18f),
    Nebula(PlateOutline.Nebula, 16f),
    Plum(PlateOutline.Plum, 18f),
    Surge(PlateOutline.Surge, 17f),
    Manta(PlateOutline.Manta, 12f),
    Peacock(PlateOutline.Peacock, 16f),
    Fan(PlateOutline.Fan, 12f),
    Magnolia(PlateOutline.Magnolia, 19f),
    Speedway(PlateOutline.Speedway, 10f),
    Delft(PlateOutline.Delft, 13f),
    Koi(PlateOutline.Koi, 17f),
    Vinyl(PlateOutline.Vinyl, 23f),
    SilverArc(PlateOutline.SilverArc, 12f),
    Crane(PlateOutline.Crane, 8f),
    Filament(PlateOutline.Filament, 16f),
    Celadon(PlateOutline.Celadon, 17f),
    Gravity(PlateOutline.Gravity, 17f),
    Whale(PlateOutline.Whale, 16f),
    Alpine(PlateOutline.Alpine, 12f),
    Phoenix(PlateOutline.Phoenix, 12f),
    Transit(PlateOutline.Transit, 9f),
    Grove(PlateOutline.Grove, 19f),
    Metropolis(PlateOutline.Metropolis, 9f),
    Shatter(PlateOutline.Shatter, 10f),
    Hanabi(PlateOutline.Hanabi, 15f),
    Dragons(PlateOutline.Dragons, 13f);

    constructor(outline: PlateOutline, corner: Float) : this(1000 + outline.id, outline.label, corner, outline)

    companion object {
        fun paired(outline: PlateOutline) = entries.first { it.pairedOutline == outline }
        fun of(id: Int) = entries.firstOrNull { it.id == id } ?: Rounded
    }
}

enum class FocusStyle(
    val key: String, val label: Int, val hint: Int, val periodMs: Int,
    val ornament: Int = 0, val sourceRadius: Float = 22f,
) {
    FrostBloom("frostbloom", R.string.spark_frostbloom, R.string.spark_frostbloom_hint, 3900, R.drawable.focus_frost, 34f),
    Lantern("lantern", R.string.spark_lantern, R.string.spark_lantern_hint, 4200, R.drawable.focus_lantern, 30f),
    TwinComet("twincomet", R.string.spark_twincomet, R.string.spark_twincomet_hint, 2700),
    StarGlint("starglint", R.string.spark_starglint, R.string.spark_starglint_hint, 3600),
    Ruby("ruby", R.string.spark_ruby, R.string.spark_ruby_hint, 3200, R.drawable.focus_ruby),
    Aqua("aqua", R.string.spark_aqua, R.string.spark_aqua_hint, 3800, R.drawable.focus_aqua),
    Onyx("onyx", R.string.spark_onyx, R.string.spark_onyx_hint, 3500, R.drawable.focus_onyx),
    Tide("tide", R.string.spark_tide, R.string.spark_tide_hint, 4100, R.drawable.focus_tide),
    Wisteria("wisteria", R.string.spark_wisteria, R.string.spark_wisteria_hint, 3700, R.drawable.focus_wisteria),
    Ginkgo("ginkgo", R.string.spark_ginkgo, R.string.spark_ginkgo_hint, 3300, R.drawable.focus_ginkgo),
    Ember("ember", R.string.spark_ember, R.string.spark_ember_hint, 3800),
    Clasp("clasp", R.string.spark_clasp, R.string.spark_clasp_hint, 3200),
    Pulse("pulse", R.string.spark_pulse, R.string.spark_pulse_hint, 3600),
    Gilt("gilt", R.string.spark_gilt, R.string.spark_gilt_hint, 4300);

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: StarGlint
    }
}
