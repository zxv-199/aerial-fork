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
    Underline("underline", R.string.st_focus_underline, R.string.st_focus_underline_hint, 0),
    Aurora("aurora", R.string.st_focus_aurora, R.string.st_focus_aurora_hint, 4200),
    TwinRail("twin_rail", R.string.st_focus_twin_rail, R.string.st_focus_twin_rail_hint),
    CrystalLoop("crystal_loop", R.string.st_focus_crystal_loop, R.string.st_focus_crystal_loop_hint),
    OrbitDial("orbit_dial", R.string.st_focus_orbit_dial, R.string.st_focus_orbit_dial_hint),
    SilkLoop("silk_loop", R.string.st_focus_silk_loop, R.string.st_focus_silk_loop_hint),
    Shutter("shutter", R.string.st_focus_shutter, R.string.st_focus_shutter_hint),
    Rime("rime", R.string.st_focus_rime, R.string.st_focus_rime_hint),
    Caustics("caustics", R.string.st_focus_caustics, R.string.st_focus_caustics_hint),
    Fretwork("fretwork", R.string.st_focus_fretwork, R.string.st_focus_fretwork_hint),
    TidalAurora("tidal_aurora", R.string.st_focus_tidal_aurora, R.string.st_focus_tidal_aurora_hint, 4600),
    SolarCorona("solar_corona", R.string.st_focus_solar_corona, R.string.st_focus_solar_corona_hint, 3800),
    FireflyArc("firefly_arc", R.string.st_focus_firefly_arc, R.string.st_focus_firefly_arc_hint, 3500),
    Refraction("refraction", R.string.glow_refraction, R.string.glow_refraction_hint, 3600),
    GiltThread("gilt_thread", R.string.glow_gilt, R.string.glow_gilt_hint, 4300),
    Dew("dew", R.string.glow_dew, R.string.glow_dew_hint, 4600),
    Ribbons("ribbons", R.string.glow_ribbons, R.string.glow_ribbons_hint, 4200),
    Meteor("meteor", R.string.glow_meteor, R.string.glow_meteor_hint, 3900),
    Ignition("ignition", R.string.glow_ignition, R.string.glow_ignition_hint, 3000);

    companion object {
        /** Retired effects and unset preferences use the bottom light bar. */
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: Underline
    }
}
