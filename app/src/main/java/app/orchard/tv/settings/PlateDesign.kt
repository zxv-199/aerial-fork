package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import app.orchard.tv.R

enum class PlateOutline(
    val id: Int, val label: Int, val matchingMaterial: PlateMaterial, val artwork: PlateArtwork,
) {
    Frost(301, R.string.jewel_frost, PlateMaterial.Snow,
        PlateArtwork(R.drawable.jewel_frost, 220, 244, 47, 173)),
    Lantern(302, R.string.jewel_lantern, PlateMaterial.Merlot,
        PlateArtwork(R.drawable.jewel_lantern, 254, 244, 74, 202)),
    Aurora(303, R.string.jewel_aurora, PlateMaterial.Polar,
        PlateArtwork(R.drawable.jewel_aurora, 253, 228, 61, 191)),
    Chain(304, R.string.jewel_chain, PlateMaterial.Smoke,
        PlateArtwork(R.drawable.jewel_chain, 290, 218, 101, 207)),
    Wings(305, R.string.jewel_wings, PlateMaterial.Halo,
        PlateArtwork(R.drawable.jewel_wings, 295, 218, 84, 212)),
    Veil(306, R.string.jewel_veil, PlateMaterial.Opal,
        PlateArtwork(R.drawable.jewel_veil, 302, 231, 88, 195)),
    Moon(307, R.string.jewel_moon, PlateMaterial.Dusk,
        PlateArtwork(R.drawable.jewel_moon, 264, 226, 83, 187)),
    Bamboo(308, R.string.jewel_bamboo, PlateMaterial.Jade,
        PlateArtwork(R.drawable.jewel_bamboo, 302, 228, 101, 200)),
    Butterfly(309, R.string.jewel_butterfly, PlateMaterial.Lilac,
        PlateArtwork(R.drawable.jewel_butterfly, 268, 223, 76, 192)),
    Crown(310, R.string.jewel_crown, PlateMaterial.Pearl,
        PlateArtwork(R.drawable.jewel_crown, 312, 219, 115, 231)),
    Sapphire(311, R.string.jewel_sapphire, PlateMaterial.Velvet,
        PlateArtwork(R.drawable.jewel_sapphire, 261, 217, 63, 200)),
    Rose(312, R.string.jewel_rose, PlateMaterial.Silk,
        PlateArtwork(R.drawable.jewel_rose, 277, 217, 78, 200));

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}

/** Native pixels in one 1536-wide band. Both bands use the same stretch seams. */
class PlateArtwork(val drawable: Int, height: Int, inset: Int, upper: Int, lower: Int) {
    val left = inset / 1536f
    val right = 1f - left
    val top = upper.toFloat() / height
    val bottom = lower.toFloat() / height
    val frameAspect = 1536f / height
}

enum class PlateMaterial(
    val id: Int, val label: Int, val colors: List<Color>, val opacity: Int, val frost: Float,
    val horizontalGradient: Boolean = false,
) {
    Snow(401, R.string.glass_snow,
        listOf(Color(0xFF235693), Color(0xFF10335E), Color(0xFF0B254A), Color(0xFF1D5086)), 222, 0.32f),
    Merlot(402, R.string.glass_merlot,
        listOf(Color(0xFF37020F), Color(0xFF5E0916), Color(0xFF270019), Color(0xFF4A0010)), 241, 0.24f),
    Polar(403, R.string.glass_polar,
        listOf(Color(0xFF113057), Color(0xFF161442), Color(0xFF07254C), Color(0xFF291349), Color(0xFF0C445E)), 214, 0.32f, horizontalGradient = true),
    Smoke(404, R.string.glass_smoke,
        listOf(Color(0xFF303D50), Color(0xFF1E293A), Color(0xFF273241)), 95, 0.24f),
    Halo(405, R.string.glass_halo,
        listOf(Color(0xFF495978), Color(0xFF222C41), Color(0xFF453B56)), 86, 0.26f),
    Opal(406, R.string.glass_opal,
        listOf(Color(0xFF6B637D), Color(0xFF263345), Color(0xFF354054), Color(0xFF2B3945), Color(0xFF785864)), 89, 0.22f, horizontalGradient = true),
    Dusk(407, R.string.glass_dusk,
        listOf(Color(0xFF232F46), Color(0xFF141C2B), Color(0xFF28364B)), 117, 0.32f),
    Jade(408, R.string.glass_jade,
        listOf(Color(0xFF364C4C), Color(0xFF172730), Color(0xFF1D3536)), 97, 0.23f),
    Lilac(409, R.string.glass_lilac,
        listOf(Color(0xFF514565), Color(0xFF262B43), Color(0xFF44395D)), 94, 0.33f),
    Pearl(410, R.string.glass_pearl,
        listOf(Color(0xFF45566D), Color(0xFF2D384E), Color(0xFF3F4962)), 108, 0.4f),
    Velvet(411, R.string.glass_velvet,
        listOf(Color(0xFF1A2A49), Color(0xFF1D293C), Color(0xFF151F38)), 144, 0.34f),
    Silk(412, R.string.glass_silk,
        listOf(Color(0xFF624346), Color(0xFF292D40), Color(0xFF523D42)), 102, 0.3f, horizontalGradient = true);

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}
