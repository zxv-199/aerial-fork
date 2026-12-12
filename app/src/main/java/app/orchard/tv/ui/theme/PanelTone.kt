package app.orchard.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.orchard.tv.R

/** Persist explicit IDs. The first five swatches predate the tonal surfaces. */
internal enum class PanelTone(
    val id: Int, val label: Int, val bright: Color, val deep: Color, val base: Color,
) {
    Green(0, R.string.st_accent_green, Color(0xFF48E58A), Color(0xFF12613B), Color(0xFF102B23)),
    Ice(1, R.string.st_accent_ice, Color(0xFF67CFFF), Color(0xFF075877), Color(0xFF102740)),
    Gold(2, R.string.st_accent_gold, Color(0xFFFFC66E), Color(0xFF814505), Color(0xFF382718)),
    Violet(3, R.string.st_accent_violet, Color(0xFFC7A0FF), Color(0xFF643693), Color(0xFF281D41)),
    Rainbow(4, R.string.st_accent_rainbow, Color(0xFFE8C8FF), Color(0xFF6C3873), Color(0xFF28233E)),
    Lagoon(6, R.string.tone_lagoon, Color(0xFF51E6DA), Color(0xFF005D5D), Color(0xFF082E34)),
    Coral(7, R.string.tone_coral, Color(0xFFFFA089), Color(0xFF933924), Color(0xFF3B2121)),
    Rose(8, R.string.tone_rose, Color(0xFFFFABCB), Color(0xFF8B2954), Color(0xFF381E32)),
    Indigo(9, R.string.tone_indigo, Color(0xFF9DAFFF), Color(0xFF35469B), Color(0xFF18224A)),
    Lime(10, R.string.tone_olive, Color(0xFFD0EB8C), Color(0xFF49601B), Color(0xFF242F19)),
    Pearl(11, R.string.tone_pearl, Color(0xFFE3ECF3), Color(0xFF3E5061), Color(0xFF222B35)),
    Oat(12, R.string.tone_sand, Color(0xFFEFD1AE), Color(0xFF6C4C34), Color(0xFF352A21));

    fun accent(light: Boolean) = if (light) deep else bright
    fun surface(light: Boolean) = if (light) lerp(Color.White, deep, .092f) else base
    fun card(light: Boolean) = if (light) lerp(Color.White, deep, .04f) else lerp(base, bright, .08f)

    companion object {
        fun fromId(id: Int) = entries.firstOrNull { it.id == id } ?: Ice
    }
}
