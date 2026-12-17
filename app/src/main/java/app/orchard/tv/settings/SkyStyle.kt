package app.orchard.tv.settings

/** Persistent face IDs are independent of both the order of the catalogue and drawable IDs. */
internal enum class SkyStyle(
    val id: Int, val outline: PlateOutline, val light: Long, val body: Long, val edge: Long,
) {
    Frost(19, PlateOutline.Frost, 0xFFE8FFFF, 0xFF81D4FF, 0xFF3765BF),
    Lantern(20, PlateOutline.Lantern, 0xFFFFEFBF, 0xFFFFAD53, 0xFF9E1830),
    Aurora(21, PlateOutline.Aurora, 0xFFC1FFF8, 0xFF35EEDC, 0xFFA553FC),
    Chain(15, PlateOutline.Chain, 0xFFFCF7FF, 0xFFC8D9F8, 0xFF8167BE),
    Wings(22, PlateOutline.Wings, 0xFFF3FAFF, 0xFFACC3FB, 0xFF7955B6),
    Veil(14, PlateOutline.Veil, 0xFFFEF6DB, 0xFFFFB9EE, 0xFF54CCFF),
    Moon(16, PlateOutline.Moon, 0xFFF7F6FF, 0xFFBCCDF9, 0xFF776ABA),
    Bamboo(23, PlateOutline.Bamboo, 0xFFFCFFDE, 0xFFADD87C, 0xFF1E6048),
    Butterfly(17, PlateOutline.Butterfly, 0xFFFFF4FF, 0xFFD691FA, 0xFF7262D1),
    Crown(24, PlateOutline.Crown, 0xFFFEFFFF, 0xFFCBF0FF, 0xFF7299BA),
    Sapphire(25, PlateOutline.Sapphire, 0xFFF1F6FF, 0xFF76AFFB, 0xFF12338B),
    Rose(26, PlateOutline.Rose, 0xFFFFF0EE, 0xFFF6BAAC, 0xFFB46562),
    Ruby(27, PlateOutline.Ruby, 0xFFFFEDFA, 0xFFFF4B71, 0xFF89062C),
    Aqua(28, PlateOutline.Aqua, 0xFFEDFFFF, 0xFF69E3FF, 0xFF146CAF),
    Onyx(29, PlateOutline.Onyx, 0xFFFFE4AE, 0xFFD59F65, 0xFF202332),
    Tide(30, PlateOutline.Tide, 0xFFFFF4ED, 0xFFB2EEFA, 0xFFB084BE),
    Wisteria(31, PlateOutline.Wisteria, 0xFFFFF3FF, 0xFFC393FF, 0xFF762DBD),
    Ginkgo(32, PlateOutline.Ginkgo, 0xFFFFF9D4, 0xFFFFBD37, 0xFFAC5406),
    Orbit(33, PlateOutline.Orbit, 0xFFF6FDFF, 0xFF99AAFC, 0xFF4956CA),
    Nebula(34, PlateOutline.Nebula, 0xFFF9DFFF, 0xFFE18AFC, 0xFF5951C5),
    Plum(35, PlateOutline.Plum, 0xFFFFF8FA, 0xFFFA8384, 0xFFA4234C),
    Surge(36, PlateOutline.Surge, 0xFFDCFBFF, 0xFF48E8D5, 0xFF005876),
    Manta(37, PlateOutline.Manta, 0xFFBCFFFF, 0xFF40CFFB, 0xFF2240AA),
    Peacock(38, PlateOutline.Peacock, 0xFFFFE9AD, 0xFF39D8B5, 0xFF0D6473),
    Fan(39, PlateOutline.Fan, 0xFFFFF4CA, 0xFFE8B779, 0xFF934031),
    Magnolia(40, PlateOutline.Magnolia, 0xFFFFFCF3, 0xFFF5D1DE, 0xFF927DB1),
    Speedway(41, PlateOutline.Speedway, 0xFFFAD4FC, 0xFFFF5E9C, 0xFF00D1FF),
    Delft(42, PlateOutline.Delft, 0xFFF6FFFF, 0xFF99BFFE, 0xFF153F97),
    Koi(43, PlateOutline.Koi, 0xFFFFF4C3, 0xFFFF936D, 0xFFB03221),
    Vinyl(44, PlateOutline.Vinyl, 0xFFFFD497, 0xFFDA9268, 0xFF452431),
    SilverArc(45, PlateOutline.SilverArc, 0xFFFFF4EA, 0xFFDADFED, 0xFFE48848),
    Crane(18, PlateOutline.Crane, 0xFFF7FBFF, 0xFFD4DCE4, 0xFFCC1931),
    Filament(46, PlateOutline.Filament, 0xFFEDFFFF, 0xFF58F6FF, 0xFF207AC9),
    Celadon(47, PlateOutline.Celadon, 0xFFFFF1D0, 0xFFB4F0E4, 0xFF478478),
    Gravity(48, PlateOutline.Gravity, 0xFFFFF1D3, 0xFFFF9E49, 0xFF497DDE),
    Whale(49, PlateOutline.Whale, 0xFFDBFFFF, 0xFF2BD8FF, 0xFF12479C),
    Alpine(50, PlateOutline.Alpine, 0xFFFFF1D9, 0xFFFFA564, 0xFF294675),
    Phoenix(51, PlateOutline.Phoenix, 0xFFFFF4C0, 0xFFFF932E, 0xFFC20D27),
    Transit(52, PlateOutline.Transit, 0xFFE4F4FF, 0xFF56BEFF, 0xFF6336DB),
    Grove(53, PlateOutline.Grove, 0xFFFBFFD1, 0xFF8ADE94, 0xFF08736B),
    Metropolis(54, PlateOutline.Metropolis, 0xFFFFEAD8, 0xFFFF6287, 0xFF3737B7),
    Shatter(55, PlateOutline.Shatter, 0xFFF1FDFF, 0xFF76BEFF, 0xFF305DCB),
    Hanabi(56, PlateOutline.Hanabi, 0xFFFFF3DA, 0xFFFFAA65, 0xFFAB2747),
    Dragons(57, PlateOutline.Dragons, 0xFFFFFADB, 0xFFFFBD49, 0xFF279BFF);

    companion object {
        fun of(id: Int) = entries.firstOrNull { it.id == id }
        fun forOutline(outline: PlateOutline) = entries.first { it.outline == outline }
    }
}
