package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import app.orchard.tv.R

enum class PlateOutline(
    val id: Int, val label: Int, val matchingMaterial: PlateMaterial, val artwork: PlateArtwork?,
) {
    NeonPrism(
        100, R.string.plate_frame_neon_prism, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_neon_prism, .123f, .205f, .876f, .885f, compactRim = true),
    ),
    ArcTraces(
        101, R.string.plate_frame_arc_traces, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_arc_traces, .142f, .135f, .858f, .869f, compactRim = true),
    ),
    LunarCrescent(
        102, R.string.plate_frame_lunar_crescent, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_lunar_crescent, .169f, .115f, .879f, .856f, compactRim = true),
    ),
    StardustStream(
        103, R.string.plate_frame_stardust_stream, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_stardust_stream, .127f, .124f, .832f, .736f, compactRim = true),
    ),
    SilverRime(
        104, R.string.plate_frame_silver_rime, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_silver_rime, .179f, .094f, .821f, .900f, compactRim = true),
    ),
    SnowIce(
        105, R.string.plate_frame_snow_ice, PlateMaterial.ClearGlass,
        PlateArtwork(R.drawable.plate_frame_snow_ice, .146f, .188f, .854f, .823f, compactRim = true),
    ),
    CrystalWings(40, R.string.plate_frame_crystal_wings, PlateMaterial.ClearGlass, null),
    Palace(
        80, R.string.plate_frame_palace, PlateMaterial.Palace,
        PlateArtwork(R.drawable.plate_frame_palace, 0.1097f, 0.4798f, 0.8889f, 0.8439f),
    ),
    Ribbon(
        81, R.string.plate_frame_ribbon, PlateMaterial.Ribbon,
        PlateArtwork(R.drawable.plate_frame_ribbon, 0.1014f, 0.3759f, 0.8972f, 0.9197f),
    ),
    Brocade(
        82, R.string.plate_frame_brocade, PlateMaterial.Brocade,
        PlateArtwork(R.drawable.plate_frame_brocade, 0.0868f, 0.3203f, 0.9111f, 0.8516f),
    ),
    Forest(
        83, R.string.plate_frame_forest, PlateMaterial.Forest,
        PlateArtwork(R.drawable.plate_frame_forest, 0.0924f, 0.3203f, 0.8958f, 0.8203f),
    ),
    Foundry(
        85, R.string.plate_frame_foundry, PlateMaterial.Foundry,
        PlateArtwork(R.drawable.plate_frame_foundry, 0.1583f, 0.4668f, 0.8410f, 0.7798f),
    ),
    Cloud(
        87, R.string.plate_frame_cloud, PlateMaterial.Cloud,
        PlateArtwork(R.drawable.plate_frame_cloud, 0.1090f, 0.3723f, 0.8903f, 0.8577f),
    );

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}

/** The frame bitmap and its central opening, in fractional image coordinates. */
data class PlateArtwork(
    val drawable: Int, val left: Float, val top: Float, val right: Float, val bottom: Float,
    val compactRim: Boolean = false,
)

enum class PlateMaterial(
    val id: Int, val label: Int, val texture: Int?, val colors: List<Color>, val opacity: Int = 255,
    val frost: Float = 0f,
) {
    ClearGlass(
        88, R.string.plate_finish_clear_glass, null,
        listOf(Color(0x36D9EDFA), Color(0x0EBCD7E7), Color(0x36172230), Color(0x50A0B7CB)),
    ),
    CoolMist(
        89, R.string.plate_finish_cool_mist, null,
        listOf(Color(0x5CD0DCE4), Color(0x399CABB8), Color(0x486B7D8C), Color(0x696E879B)), frost = .58f,
    ),
    SmokeMirror(
        90, R.string.plate_finish_smoke_mirror, null,
        listOf(Color(0x74404C59), Color(0x74232B35), Color(0x8A111721), Color(0x68556575)), frost = .28f,
    ),
    IvoryGlaze(
        91, R.string.plate_finish_ivory_glaze, null,
        listOf(Color(0x94F2E9DB), Color(0x67DAD2C4), Color(0x66A7A097), Color(0x8DE8D7BD)), frost = .48f,
    ),
    Glacier(
        92, R.string.plate_finish_glacier, null,
        listOf(Color(0x68C9EDFF), Color(0x27358DC0), Color(0x42204B72), Color(0x8A7BCFED)),
    ),
    Champagne(
        93, R.string.plate_finish_champagne, null,
        listOf(Color(0x62FFE5C5), Color(0x2FE2C5A3), Color(0x3B55412C), Color(0x7AD9B38B)),
    ),
    WaterRipple(
        94, R.string.plate_finish_water_ripple, null,
        listOf(Color(0x41D7F1FF), Color(0x179ECADA), Color(0x332D5465), Color(0x5CA3D3E5)),
    ),
    IridescentFilm(
        95, R.string.plate_finish_iridescent_film, null,
        listOf(Color(0x52DDD9FD), Color(0x196C9FAF), Color(0x254E536A), Color(0x5AA7B4DA)),
    ),
    Palace(
        80, R.string.plate_finish_palace, R.drawable.plate_finish_palace,
        listOf(Color(0xFF1C1717), Color(0xFF70513B)), 255,
    ),
    Ribbon(
        81, R.string.plate_finish_ribbon, R.drawable.plate_finish_ribbon,
        listOf(Color(0xFF255446), Color(0xFF89CDC0)), 249,
    ),
    Brocade(
        82, R.string.plate_finish_brocade, R.drawable.plate_finish_brocade,
        listOf(Color(0xFF163D3E), Color(0xFF6DA797)), 248,
    ),
    Forest(
        83, R.string.plate_finish_forest, R.drawable.plate_finish_forest,
        listOf(Color(0xFF123C22), Color(0xFF6C914C)), 251,
    ),
    Foundry(
        85, R.string.plate_finish_foundry, R.drawable.plate_finish_foundry,
        listOf(Color(0xFF37231C), Color(0xFF87664C)), 255,
    ),
    Cloud(
        87, R.string.plate_finish_cloud, R.drawable.plate_finish_cloud,
        listOf(Color(0xFF242425), Color(0xFF655547)), 251,
    );

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}
