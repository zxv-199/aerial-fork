package app.orchard.tv.settings

import app.orchard.tv.R

enum class IconStyle(val id: Int, val label: Int, val cornerDp: Float) {
    Rounded(1, R.string.st_icon_rounded, 25f),
    Obsidian(8, R.string.st_icon_obsidian, 12f),
    Enamel(9, R.string.st_icon_enamel, 20f),
    Laminate(10, R.string.st_icon_laminate, 9f),
    Nacre(11, R.string.st_icon_nacre, 16f),
    Porcelain(12, R.string.st_icon_porcelain, 23f),
    Titanium(13, R.string.st_icon_titanium, 8f),
    AmberLens(14, R.string.st_icon_amber_lens, 29f),
    SoftGlass(15, R.string.edition_icon_glass, 11f);

    companion object {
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
