package app.orchard.tv.settings

import androidx.compose.ui.graphics.Color
import app.orchard.tv.R

enum class PlateOutline(
    val id: Int, val label: Int, val matchingMaterial: PlateMaterial, val artwork: PlateArtwork?,
    val illustrated: Boolean = false,
) {
    Glacier(150, R.string.rim_glacier, PlateMaterial.BlueIce, null),
    Kintsugi(151, R.string.rim_kintsugi, PlateMaterial.Lacquer, null),
    Porcelain(152, R.string.rim_porcelain, PlateMaterial.MistJade, null),
    Chiffon(153, R.string.rim_chiffon, PlateMaterial.RoseSatin, null),
    Gravity(154, R.string.rim_gravity, PlateMaterial.Nebula, null),
    Velocity(155, R.string.rim_velocity, PlateMaterial.Carbon, null),
    Moonbay(156, R.string.rim_moonbay, PlateMaterial.Tide, null, illustrated = true),
    Monarch(157, R.string.rim_monarch, PlateMaterial.Sunstone, null, illustrated = true),
    IceLace(158, R.string.rim_ice_lace, PlateMaterial.Hoarfrost, null, illustrated = true),
    Bamboo(159, R.string.rim_bamboo, PlateMaterial.Tea, null, illustrated = true),
    Afterglow(160, R.string.rim_afterglow, PlateMaterial.Horizon, null, illustrated = true),
    Compass(161, R.string.rim_compass, PlateMaterial.Chart, null, illustrated = true),
    RoseWindow(162, R.string.rim_rose_window, PlateMaterial.Glasswork, null, illustrated = true),
    Auspice(163, R.string.rim_auspice, PlateMaterial.Vermilion, null, illustrated = true),
    Vinyl(164, R.string.rim_vinyl, PlateMaterial.Grooves, null, illustrated = true),
    Wisteria(165, R.string.rim_wisteria, PlateMaterial.Lilac, null, illustrated = true),
    PrismLoop(
        140, R.string.plate_frame_prism_loop, PlateMaterial.PrismGlass,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_prism_loop, 358, 345, 87, 272),
    ),
    PhoenixFlame(
        141, R.string.plate_frame_phoenix_flame, PlateMaterial.EmberGold,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_phoenix_flame, 557, 191, 242, 422),
    ),
    WhaleTide(
        142, R.string.plate_frame_whale_tide, PlateMaterial.AbyssBlue,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_whale_tide, 529, 264, 236, 401),
    ),
    ButterflyBloom(
        143, R.string.plate_frame_butterfly_bloom, PlateMaterial.PetalSilk,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_butterfly_bloom, 542, 311, 210, 403),
    ),
    Eclipse(
        144, R.string.plate_frame_eclipse, PlateMaterial.EclipseGold,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_eclipse, 686, 224, 266, 463),
    ),
    Peacock(
        145, R.string.plate_frame_peacock, PlateMaterial.PeacockJade,
        PlateArtwork.colorfulFrame(R.drawable.plate_frame_peacock, 545, 282, 178, 356),
    ),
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
    DecoGallery(106, R.string.plate_frame_deco_gallery, PlateMaterial.SatinSilver, null),
    SilverTide(107, R.string.plate_frame_silver_tide, PlateMaterial.PolarBlue, null),
    AmberStrings(108, R.string.plate_frame_amber_strings, PlateMaterial.DarkWalnut, null),
    CeladonScroll(109, R.string.plate_frame_celadon_scroll, PlateMaterial.Celadon, null),
    Iris(130, R.string.plate_frame_iris, PlateMaterial.CatsEye,
        PlateArtwork.ornament(R.drawable.plate_frame_iris)),
    Laurel(131, R.string.plate_frame_laurel, PlateMaterial.MoonSilk,
        PlateArtwork.ornament(R.drawable.plate_frame_laurel)),
    ShellBloom(132, R.string.plate_frame_shell_bloom, PlateMaterial.Abalone,
        PlateArtwork.ornament(R.drawable.plate_frame_shell_bloom)),
    GiltFan(133, R.string.plate_frame_gilt_fan, PlateMaterial.GoldLacquer,
        PlateArtwork.ornament(R.drawable.plate_frame_gilt_fan)),
    Swift(134, R.string.plate_frame_swift, PlateMaterial.GlacialLake,
        PlateArtwork.ornament(R.drawable.plate_frame_swift)),
    Mariner(135, R.string.plate_frame_mariner, PlateMaterial.MidnightGold,
        PlateArtwork.ornament(R.drawable.plate_frame_mariner)),
    Wheat(136, R.string.plate_frame_wheat, PlateMaterial.HoneyAmber,
        PlateArtwork.ornament(R.drawable.plate_frame_wheat)),
    Truss(137, R.string.plate_frame_truss, PlateMaterial.ForgedTitanium,
        PlateArtwork.ornament(R.drawable.plate_frame_truss)),
    Rosette(138, R.string.plate_frame_rosette, PlateMaterial.RoseCrepe,
        PlateArtwork.ornament(R.drawable.plate_frame_rosette)),
    JadeBi(139, R.string.plate_frame_jade_bi, PlateMaterial.Malachite,
        PlateArtwork.ornament(R.drawable.plate_frame_jade_bi)),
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

/**
 * The frame bitmap and its central opening, in fractional image coordinates.
 * A positive [frameAspect] preserves the proportions of the decorative ends.
 */
data class PlateArtwork(
    val drawable: Int, val left: Float, val top: Float, val right: Float, val bottom: Float,
    val compactRim: Boolean = false,
    val frameAspect: Float = 0f,
) {
    companion object {
        /** All engraved frames share the same 1000 × 144 design grid and icon-safe opening. */
        fun ornament(drawable: Int) = PlateArtwork(drawable, .110f, .125f, .890f, .875f, compactRim = true)

        /** Each colorful frame band is 2172 px wide, with a centered opening. */
        fun colorfulFrame(drawable: Int, bandHeight: Int, insetX: Int, top: Int, bottom: Int): PlateArtwork {
            val width = 2172f
            return PlateArtwork(
                drawable, insetX / width, top.toFloat() / bandHeight,
                (width - insetX) / width, bottom.toFloat() / bandHeight,
                frameAspect = width / bandHeight,
            )
        }
    }
}

enum class PlateMaterial(
    val id: Int, val label: Int, val texture: Int?, val colors: List<Color>, val opacity: Int = 255,
    val frost: Float = 0f, val horizontalGradient: Boolean = false,
) {
    BlueIce(150, R.string.fill_blue_ice, null,
        listOf(Color(0xB139BCE4), Color(0xA22E639B), Color(0xA71D3966), Color(0xAB6451CA), Color(0xB02DB7C9)),
        horizontalGradient = true),
    Lacquer(151, R.string.fill_lacquer, null,
        listOf(Color(0xFA362822), Color(0xF00F1018), Color(0xFC231C1A), Color(0xED151218)),
        horizontalGradient = true),
    MistJade(152, R.string.fill_mist_jade, null,
        listOf(Color(0xC7266B67), Color(0xAB5CACA1), Color(0xCD326368), Color(0xAD99C8AB), Color(0xC5165454)),
        horizontalGradient = true),
    RoseSatin(153, R.string.fill_rose_satin, null,
        listOf(Color(0xD693375D), Color(0xB0CD8693), Color(0xCC622963), Color(0xA0C87372), Color(0xCC8C335F)),
        horizontalGradient = true),
    Nebula(154, R.string.fill_nebula, null,
        listOf(Color(0xE716184E), Color(0xBC452387), Color(0xDC131539), Color(0xD21C3567), Color(0xD75E326D)),
        horizontalGradient = true),
    Carbon(155, R.string.fill_carbon, null,
        listOf(Color(0xF3331C21), Color(0xFB17191F), Color(0xF7313742), Color(0xF40D0F14), Color(0xED481B22)),
        horizontalGradient = true),
    Tide(156, R.string.fill_tide, null,
        listOf(Color(0xD207253F), Color(0xBF0E627C), Color(0xC009354E), Color(0xCA147481), Color(0xDE102D50)),
        horizontalGradient = true),
    Sunstone(157, R.string.fill_sunstone, null,
        listOf(Color(0xE1431A23), Color(0xCD9E4317), Color(0xBBD57429), Color(0xD2833019), Color(0xEF421322)),
        horizontalGradient = true),
    Hoarfrost(158, R.string.fill_hoarfrost, null,
        listOf(Color(0xC589A8E8), Color(0xAA5489BF), Color(0xBC354F99), Color(0xAE5398CF), Color(0xC39CB8EA)),
        horizontalGradient = true),
    Tea(159, R.string.fill_tea, null,
        listOf(Color(0xE2254630), Color(0xC2457956), Color(0xB0859C5B), Color(0xC2366C49), Color(0xDE102E25)),
        horizontalGradient = true),
    Horizon(160, R.string.fill_horizon, null,
        listOf(Color(0xE3281047), Color(0xD368247F), Color(0xD021204D), Color(0xDA562666), Color(0xEF151C44)),
        horizontalGradient = true),
    Chart(161, R.string.fill_chart, null,
        listOf(Color(0xEF072C3C), Color(0xDE115567), Color(0xE21B324B), Color(0xDC0A4A54), Color(0xEE072739)),
        horizontalGradient = true),
    Glasswork(162, R.string.fill_glasswork, null,
        listOf(Color(0xDD45194B), Color(0xC1792052), Color(0xC638215F), Color(0xC07C2545), Color(0xE1242455)),
        horizontalGradient = true),
    Vermilion(163, R.string.fill_vermilion, null,
        listOf(Color(0xF0570E1F), Color(0xE49F1E21), Color(0xEC650E19), Color(0xE4AA3320), Color(0xF3510715)),
        horizontalGradient = true),
    Grooves(164, R.string.fill_grooves, null,
        listOf(Color(0xEF13161D), Color(0xDB43495A), Color(0xED101219), Color(0xE0333843), Color(0xF10C0F1A)),
        horizontalGradient = true),
    Lilac(165, R.string.fill_lilac, null,
        listOf(Color(0xCD211F50), Color(0xBF533878), Color(0xB77964A5), Color(0xBD57366C), Color(0xDB241F51)),
        horizontalGradient = true),
    PrismGlass(
        140, R.string.plate_finish_prism_glass, null,
        listOf(Color(0xAE104668), Color(0xBF201951), Color(0xA856174F)),
        horizontalGradient = true,
    ),
    EmberGold(
        141, R.string.plate_finish_ember_gold, null,
        listOf(Color(0xBC711811), Color(0xCF331525), Color(0xC429111D), Color(0xBC781D0C)),
        horizontalGradient = true,
    ),
    AbyssBlue(
        142, R.string.plate_finish_abyss_blue, null,
        listOf(Color(0xA50A5374), Color(0xBE082746), Color(0xC20B2351), Color(0xA108577A)),
        horizontalGradient = true,
    ),
    PetalSilk(
        143, R.string.plate_finish_petal_silk, null,
        listOf(Color(0xA54D2459), Color(0xAD382049), Color(0xA450214D), Color(0xA9562A5C)),
        horizontalGradient = true,
    ),
    EclipseGold(
        144, R.string.plate_finish_eclipse_gold, null,
        listOf(Color(0xC638231A), Color(0xE010111C), Color(0xD91C1418), Color(0xC538241E)),
        horizontalGradient = true,
    ),
    PeacockJade(
        145, R.string.plate_finish_peacock_jade, null,
        listOf(Color(0xB0064349), Color(0xBA05352F), Color(0xC00A243A), Color(0xAD074746)),
        horizontalGradient = true,
    ),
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
    VioletNeon(
        110, R.string.plate_finish_violet_neon, null,
        listOf(Color(0xFF3039C6), Color(0xFF872BE8), Color(0xFFF34DC5)), horizontalGradient = true,
    ),
    Lagoon(
        111, R.string.plate_finish_lagoon, null,
        listOf(Color(0xFF113F78), Color(0xFF068998), Color(0xFF4AD7B6)), horizontalGradient = true,
    ),
    AmberDusk(
        112, R.string.plate_finish_amber_dusk, null,
        listOf(Color(0xFF843864), Color(0xFFD26A52), Color(0xFFF5B467)), horizontalGradient = true,
    ),
    JadeGrove(
        113, R.string.plate_finish_jade_grove, null,
        listOf(Color(0xFF174850), Color(0xFF31856D), Color(0xFFAACE84)), horizontalGradient = true,
    ),
    PolarBlue(
        114, R.string.plate_finish_polar_blue, null,
        listOf(Color(0xFF273A87), Color(0xFF3972CB), Color(0xFF80D9EA)), horizontalGradient = true,
    ),
    RoseVelvet(
        115, R.string.plate_finish_rose_velvet, null,
        listOf(Color(0xFF642F5F), Color(0xFFAE4474), Color(0xFFE994A1)), horizontalGradient = true,
    ),
    SatinSilver(
        116, R.string.plate_finish_satin_silver, null,
        listOf(Color(0xFF77848D), Color(0xFFD0D6D8), Color(0xFFA1ABB2), Color(0xFF67757F)),
    ),
    DarkWalnut(
        117, R.string.plate_finish_dark_walnut, null,
        listOf(Color(0xFF422D2B), Color(0xFF81553C), Color(0xFF593D32), Color(0xFF33272B)), horizontalGradient = true,
    ),
    Celadon(
        118, R.string.plate_finish_celadon, null,
        listOf(Color(0xFFBCD3C2), Color(0xFF96B6AB), Color(0xFF688D83), Color(0xFF799F90)),
    ),
    Burgundy(
        119, R.string.plate_finish_burgundy, null,
        listOf(Color(0xFF431E32), Color(0xFF843951), Color(0xFF984853), Color(0xFF542738)), horizontalGradient = true,
    ),
    CatsEye(130, R.string.plate_finish_cats_eye, R.drawable.plate_finish_cats_eye,
        listOf(Color(0xFF165B65), Color(0xFF91DDC3))),
    MoonSilk(131, R.string.plate_finish_moon_silk, R.drawable.plate_finish_moon_silk,
        listOf(Color(0xFF7D859C), Color(0xFFDED9D1))),
    Abalone(132, R.string.plate_finish_abalone, R.drawable.plate_finish_abalone,
        listOf(Color(0xFF1C686E), Color(0xFFB9A1CC))),
    GoldLacquer(133, R.string.plate_finish_gold_lacquer, R.drawable.plate_finish_gold_lacquer,
        listOf(Color(0xFF632A31), Color(0xFFCE8952))),
    GlacialLake(134, R.string.plate_finish_glacial_lake, R.drawable.plate_finish_glacial_lake,
        listOf(Color(0xFF226080), Color(0xFF9BD7D8))),
    MidnightGold(135, R.string.plate_finish_midnight_gold, R.drawable.plate_finish_midnight_gold,
        listOf(Color(0xFF172539), Color(0xFFB49865))),
    HoneyAmber(136, R.string.plate_finish_honey_amber, R.drawable.plate_finish_honey_amber,
        listOf(Color(0xFF834B2A), Color(0xFFEDBD71))),
    ForgedTitanium(137, R.string.plate_finish_forged_titanium, R.drawable.plate_finish_forged_titanium,
        listOf(Color(0xFF384351), Color(0xFF9BA8B4))),
    RoseCrepe(138, R.string.plate_finish_rose_crepe, R.drawable.plate_finish_rose_crepe,
        listOf(Color(0xFF793E58), Color(0xFFD9A1A1))),
    Malachite(139, R.string.plate_finish_malachite, R.drawable.plate_finish_malachite,
        listOf(Color(0xFF0D463E), Color(0xFF58AA85))),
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
