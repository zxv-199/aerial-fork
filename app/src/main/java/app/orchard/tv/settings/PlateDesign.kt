package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import app.orchard.tv.R

enum class PlateOutline(
    val id: Int, val label: Int, val matchingMaterial: PlateMaterial, val artwork: PlateArtwork,
) {
    Frost(301, R.string.jewel_frost, PlateMaterial.Snow,
        PlateArtwork(R.drawable.jewel_frost, R.drawable.mask_frost, 220, 244, 41, 179, 8, rimScaleY = 1.15f)),
    Lantern(302, R.string.jewel_lantern, PlateMaterial.Merlot,
        PlateArtwork(R.drawable.jewel_lantern, R.drawable.mask_lantern, 254, 244, 68, 208, 13)),
    Aurora(303, R.string.jewel_aurora, PlateMaterial.Polar,
        PlateArtwork(R.drawable.jewel_aurora, R.drawable.mask_aurora, 253, 228, 53, 199, 22)),
    Chain(304, R.string.jewel_chain, PlateMaterial.Smoke,
        PlateArtwork(R.drawable.jewel_chain, R.drawable.mask_chain, 290, 218, 101, 207, 78, rimScaleY = .57f)),
    Wings(305, R.string.jewel_wings, PlateMaterial.Halo,
        PlateArtwork(R.drawable.jewel_wings, R.drawable.mask_wings, 295, 218, 83, 213, 4, rimScaleY = .75f)),
    Veil(306, R.string.jewel_veil, PlateMaterial.Opal,
        PlateArtwork(R.drawable.jewel_veil, R.drawable.mask_veil, 302, 231, 82, 201, 21, rimScaleY = .66f)),
    Moon(307, R.string.jewel_moon, PlateMaterial.Dusk,
        PlateArtwork(R.drawable.jewel_moon, R.drawable.mask_moon, 264, 226, 83, 187, 46, rimScaleY = .65f)),
    Bamboo(308, R.string.jewel_bamboo, PlateMaterial.Jade,
        PlateArtwork(R.drawable.jewel_bamboo, R.drawable.mask_bamboo, 302, 228, 100, 201, 13, rimScaleY = .63f)),
    Butterfly(309, R.string.jewel_butterfly, PlateMaterial.Lilac,
        PlateArtwork(R.drawable.jewel_butterfly, R.drawable.mask_butterfly, 268, 223, 71, 197, 31, rimScaleY = .84f)),
    Crown(310, R.string.jewel_crown, PlateMaterial.Pearl,
        PlateArtwork(R.drawable.jewel_crown, R.drawable.mask_crown, 312, 219, 112, 234, 47, rimScaleY = .67f)),
    Sapphire(311, R.string.jewel_sapphire, PlateMaterial.Velvet,
        PlateArtwork(R.drawable.jewel_sapphire, R.drawable.mask_sapphire, 261, 217, 57, 206, 66, rimScaleY = .92f)),
    Rose(312, R.string.jewel_rose, PlateMaterial.Silk,
        PlateArtwork(R.drawable.jewel_rose, R.drawable.mask_rose, 277, 217, 72, 206, 75, rimScaleY = .72f)),
    Ruby(313, R.string.jewel_ruby, PlateMaterial.Garnet,
        PlateArtwork(R.drawable.jewel_ruby, R.drawable.mask_ruby, 296, 220, 60, 200, 32, rimScaleY = .81f)),
    Aqua(314, R.string.jewel_aqua, PlateMaterial.Lagoon,
        PlateArtwork(R.drawable.jewel_aqua, R.drawable.mask_aqua, 260, 220, 78, 196, 15, rimScaleY = .86f)),
    Onyx(315, R.string.jewel_onyx, PlateMaterial.Bronze,
        PlateArtwork(R.drawable.jewel_onyx, R.drawable.mask_onyx, 274, 220, 76, 206, 29, rimScaleY = .70f)),
    Tide(316, R.string.jewel_tide, PlateMaterial.Moonstone,
        PlateArtwork(R.drawable.jewel_tide, R.drawable.mask_tide, 261, 220, 77, 195, 10, rimScaleY = .84f)),
    Wisteria(317, R.string.jewel_wisteria, PlateMaterial.Amethyst,
        PlateArtwork(R.drawable.jewel_wisteria, R.drawable.mask_wisteria, 273, 220, 83, 207, 10, rimScaleY = .80f)),
    Ginkgo(318, R.string.jewel_ginkgo, PlateMaterial.Honey,
        PlateArtwork(R.drawable.jewel_ginkgo, R.drawable.mask_ginkgo, 320, 220, 108, 232, 10, rimScaleY = .65f)),
    // 419–430 already identify universal glass. Paired material IDs stay outline ID + 100.
    Orbit(331, R.string.jewel_orbit, PlateMaterial.Stardust,
        PlateArtwork(R.drawable.jewel_orbit, R.drawable.mask_orbit, 209, 228, 50, 160, 0)),
    Nebula(332, R.string.jewel_nebula, PlateMaterial.Cosmos,
        PlateArtwork(R.drawable.jewel_nebula, R.drawable.mask_nebula, 214, 216, 50, 167, 81)),
    Plum(333, R.string.jewel_plum, PlateMaterial.Lacquer,
        PlateArtwork(R.drawable.jewel_plum, R.drawable.mask_plum, 264, 216, 95, 216, 71, rimScaleY = .82f)),
    Surge(334, R.string.jewel_surge, PlateMaterial.Ripple,
        PlateArtwork(R.drawable.jewel_surge, R.drawable.mask_surge, 239, 220, 79, 190, 34, rimScaleY = .91f)),
    Manta(335, R.string.jewel_manta, PlateMaterial.Plankton,
        PlateArtwork(R.drawable.jewel_manta, R.drawable.mask_manta, 219, 217, 47, 174, 68)),
    Peacock(336, R.string.jewel_peacock, PlateMaterial.Beryl,
        PlateArtwork(R.drawable.jewel_peacock, R.drawable.mask_peacock, 225, 220, 48, 177, 30));

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}

/** Native pixels in one 1536-wide band. Both bands use the same stretch seams. */
class PlateArtwork(
    val drawable: Int, val mask: Int, height: Int, inset: Int, upper: Int, lower: Int, sideRoom: Int,
    // Scale just the ornament above and below the protected app row. Keep the atlas seams fixed.
    val rimScaleY: Float = 1f,
) {
    // Use the clear part of each end for spacing, without changing the outer width.
    // The artwork and fill both stretch from the new edge of the unobstructed opening.
    val extraSide = sideRoom.toFloat() / (1536 - 2 * inset)
    val left = (inset - sideRoom) / 1536f
    val right = 1f - left
    val top = upper.toFloat() / height
    val bottom = lower.toFloat() / height
    val frameAspect = 1536f / height
}

enum class PlateMaterial(
    val id: Int, val label: Int, val colors: List<Color>, val opacity: Int, val frost: Float,
    val horizontalGradient: Boolean = false, val universal: Boolean = false,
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
        listOf(Color(0xFF624346), Color(0xFF292D40), Color(0xFF523D42)), 102, 0.3f, horizontalGradient = true),
    Garnet(413, R.string.glass_garnet,
        listOf(Color(0xFF600A27), Color(0xFF260916), Color(0xFF3B1023), Color(0xFF250710), Color(0xFF640824)), 218, 0.26f, horizontalGradient = true),
    Lagoon(414, R.string.glass_lagoon,
        listOf(Color(0xFF093150), Color(0xFF132B3D), Color(0xFF0E3148), Color(0xFF086898)), 204, 0.28f),
    Bronze(415, R.string.glass_bronze,
        listOf(Color(0xFF392D27), Color(0xFF181519), Color(0xFF302729), Color(0xFF1C1818), Color(0xFF493324)), 215, 0.26f, horizontalGradient = true),
    Moonstone(416, R.string.glass_moonstone,
        listOf(Color(0xFF2E5365), Color(0xFF192D3E), Color(0xFF172A3A), Color(0xFF395368)), 177, 0.28f),
    Amethyst(417, R.string.glass_amethyst,
        listOf(Color(0xFF412556), Color(0xFF221936), Color(0xFF272038), Color(0xFF532965)), 189, 0.30f),
    Honey(418, R.string.glass_honey,
        listOf(Color(0xFF684016), Color(0xFF291D17), Color(0xFF291B16), Color(0xFF67431B)), 207, 0.28f),
    Stardust(431, R.string.glass_stardust,
        listOf(Color(0xFF0E2745), Color(0xFF081322), Color(0xFF051224), Color(0xFF0D2F50)), 205, 0.27f),
    Cosmos(432, R.string.glass_cosmos,
        listOf(Color(0xFF471746), Color(0xFF290F2D), Color(0xFF1D1029), Color(0xFF4B165C)), 207, 0.23f),
    Lacquer(433, R.string.glass_lacquer,
        listOf(Color(0xFF51191D), Color(0xFF291015), Color(0xFF2B0E12), Color(0xFF60181F)), 221, 0.29f),
    Ripple(434, R.string.glass_ripple,
        listOf(Color(0xFF0A3F45), Color(0xFF04242A), Color(0xFF013539), Color(0xFF006465)), 206, 0.28f),
    Plankton(435, R.string.glass_plankton,
        listOf(Color(0xFF041329), Color(0xFF06121F), Color(0xFF031327), Color(0xFF042D47)), 218, 0.20f),
    Beryl(436, R.string.glass_beryl,
        listOf(Color(0xFF062F2B), Color(0xFF051C21), Color(0xFF082421), Color(0xFF052F2A), Color(0xFF061923)), 211, 0.27f, horizontalGradient = true),
    Clear(419, R.string.glass_clear,
        listOf(Color(0xFFE0F7FF), Color(0xFFC9E9FF), Color(0xFFB8DBFF)), 22, 0.04f, universal = true),
    Mist(420, R.string.glass_mist,
        listOf(Color(0xFFE4F0FF), Color(0xFFC6D4E3), Color(0xFFA4B6CC)), 102, 0.70f, universal = true),
    Graphite(421, R.string.glass_graphite,
        listOf(Color(0xFF323640), Color(0xFF111520), Color(0xFF202531)), 174, 0.39f, universal = true),
    Oyster(422, R.string.glass_oyster,
        listOf(Color(0xFFFEF8EC), Color(0xFFE0E1EB), Color(0xFFF1ECEC), Color(0xFFDED3DB)), 160, 0.48f, horizontalGradient = true, universal = true),
    Glacier(423, R.string.glass_glacier,
        listOf(Color(0xFFA6E8FF), Color(0xFF528DCB), Color(0xFF37558F)), 119, 0.42f, universal = true),
    Seafoam(424, R.string.glass_seafoam,
        listOf(Color(0xFF58DAD5), Color(0xFF2A656C), Color(0xFF308985), Color(0xFF8AEBC8)), 128, 0.33f, horizontalGradient = true, universal = true),
    Blush(425, R.string.glass_blush,
        listOf(Color(0xFFFFCDC6), Color(0xFFD3839F), Color(0xFFB9769D)), 117, 0.40f, universal = true),
    Lavender(426, R.string.glass_lavender,
        listOf(Color(0xFFBAABFF), Color(0xFF8170C0), Color(0xFF564999)), 125, 0.44f, universal = true),
    Peach(427, R.string.glass_peach,
        listOf(Color(0xFFFFDEB4), Color(0xFFAE8158), Color(0xFF94614D), Color(0xFFEBB48B)), 138, 0.36f, horizontalGradient = true, universal = true),
    Twilight(428, R.string.glass_twilight,
        listOf(Color(0xFF101E55), Color(0xFF343176), Color(0xFF72458B), Color(0xFFC95279)), 207, 0.31f, horizontalGradient = true, universal = true),
    Spectrum(429, R.string.glass_spectrum,
        listOf(Color(0xFF56DCE4), Color(0xFF7698FF), Color(0xFFC3A1FF), Color(0xFFFFACD6), Color(0xFFFFE1AE)), 127, 0.30f, horizontalGradient = true, universal = true),
    Aurora(430, R.string.glass_aurora,
        listOf(Color(0xFF10234D), Color(0xFF085466), Color(0xFF267280), Color(0xFF554180), Color(0xFF221940)), 184, 0.32f, horizontalGradient = true, universal = true),
    Dew(437, R.string.glass_dew,
        listOf(Color(0xFFF4FEFF), Color(0xFFB0E9EA), Color(0xFFBDFDFA), Color(0xFF9FD1F7)), 55, 0.17f, universal = true),
    Porcelain(438, R.string.glass_porcelain,
        listOf(Color(0xFFD4E2D1), Color(0xFFFBF6DF), Color(0xFFB2D8D2), Color(0xFF95BDCA)), 143, 0.58f, horizontalGradient = true, universal = true),
    Sundown(439, R.string.glass_sundown,
        listOf(Color(0xFFA84589), Color(0xFFFA887E), Color(0xFFFFC591), Color(0xFFC56A89), Color(0xFF7A538E)), 162, 0.32f, horizontalGradient = true, universal = true),
    Ink(440, R.string.glass_ink,
        listOf(Color(0xFF1B2D37), Color(0xFF0B1524), Color(0xFF080E15), Color(0xFF263047)), 177, 0.23f, universal = true),
    Iris(441, R.string.glass_iris,
        listOf(Color(0xFF9D89EE), Color(0xFF5599E0), Color(0xFF70E7F0), Color(0xFFB2ACFC), Color(0xFFFCA6D1)), 92, 0.21f, horizontalGradient = true, universal = true),
    Whisky(442, R.string.glass_whisky,
        listOf(Color(0xFF4B3021), Color(0xFF805028), Color(0xFF35241E), Color(0xFF533428)), 173, 0.35f, universal = true);

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id }
    }
}
