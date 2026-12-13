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

enum class FocusStyle(val key: String, val label: Int, val hint: Int, val periodMs: Int = 3200) {
    FrostBloom("frostbloom", R.string.spark_frostbloom, R.string.spark_frostbloom_hint, 3900),
    Lantern("lantern", R.string.spark_lantern, R.string.spark_lantern_hint, 4200),
    TwinComet("twincomet", R.string.spark_twincomet, R.string.spark_twincomet_hint, 2700),
    StarGlint("starglint", R.string.spark_starglint, R.string.spark_starglint_hint, 3600);

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: StarGlint
    }
}
