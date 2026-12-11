package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import app.orchard.tv.R

enum class PlateOutline(
    val id: Int, val label: Int, val matchingMaterial: PlateMaterial, val artwork: PlateArtwork?,
) {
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
data class PlateArtwork(val drawable: Int, val left: Float, val top: Float, val right: Float, val bottom: Float)

enum class PlateMaterial(
    val id: Int, val label: Int, val texture: Int?, val colors: List<Color>, val opacity: Int = 255,
) {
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
    ),
    ClearGlass(88, R.string.plate_finish_clear_glass, null, listOf(Color(0x44B9CDDE), Color(0x20D9E8F8), Color(0x322C4256))),
    CoolMist(89, R.string.plate_finish_cool_mist, null, listOf(Color(0xAD637682), Color(0xA9A2B6C1), Color(0xA1536574))),
    SmokeMirror(90, R.string.plate_finish_smoke_mirror, null, listOf(Color(0xD7161C24), Color(0xB9454D55), Color(0xD3272B31))),
    IvoryGlaze(91, R.string.plate_finish_ivory_glaze, null, listOf(Color(0xD7BFB1A2), Color(0xC9F4E6D1), Color(0xD4B5A392)));

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}
