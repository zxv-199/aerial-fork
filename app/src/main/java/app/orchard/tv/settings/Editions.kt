package app.orchard.tv.settings

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.orchard.tv.R

/** Featured cover art also provides the real wallpaper for full-screen previews. */
internal enum class Cover(val label: Int, val drawable: Int = R.drawable.edition_art, val cell: Int = -1) {
    Coast(R.string.edition_coast, R.drawable.edition_coast),
    Ocean(R.string.edition_ocean, R.drawable.edition_ocean),
    Pine(R.string.edition_pine, R.drawable.edition_pine),
    Silk(R.string.edition_silk, R.drawable.edition_silk),
    Dawn(R.string.edition_dawn, cell = 3),
    Bamboo(R.string.edition_bamboo, cell = 4),
    Aurora(R.string.edition_aurora, cell = 5),
    Sand(R.string.edition_desert, cell = 6),
    Forest(R.string.edition_forest, cell = 7),
    Stars(R.string.edition_stars, cell = 8),
    Maple(R.string.edition_maple, cell = 10),
    Snow(R.string.edition_snow, cell = 11),
    Blue(R.string.edition_blue, cell = 14),
    Gold(R.string.edition_gold, cell = 15);

    val id = "edition:" + name.lowercase()
    companion object {
        // Keep older artwork resolvable for saved looks and the screensaver.
        val desktop = setOf(Coast.id, Ocean.id, Pine.id)
        fun find(id: String?) = entries.firstOrNull { it.id == id }
    }
}

internal enum class Edition(
    val code: String, val light: Boolean, val tint: Int, private val theme: Cover?,
) {
    Classic("", false, 1, null),
    Coast("A", true, 9, Cover.Coast),
    Ocean("B", false, 1, Cover.Ocean),
    Pine("C", true, 0, Cover.Pine),
    Silk("D", false, 7, Cover.Silk);

    val label get() = theme?.label ?: R.string.edition_classic
    val defaultWallpaper get() = if (this == Silk) Cover.Ocean.id else theme?.id
    val side get() = this == Pine
    val custom get() = this != Classic
    fun next() = entries[(ordinal + 1) % entries.size]

    companion object {
        fun from(code: String?) = entries.firstOrNull { it.code == code } ?: Classic
    }
}

/** A skin never rewrites the user's underlying wallpaper, layout or panel colour. */
internal object Editions {
    private lateinit var prefs: SharedPreferences
    var current by mutableStateOf(Edition.Classic)
        private set
    var mode by mutableIntStateOf(0)
        private set
    var tint by mutableIntStateOf(1)
        private set
    var opacity by mutableIntStateOf(70)
        private set
    private var selectedWallpaper by mutableStateOf<String?>(null)
    private var dock by mutableStateOf<Edition?>(null)
    private var icon by mutableStateOf(IconStyle.SoftGlass)
    val nativeIcon get() = icon.takeIf { nativeDock != null }
    val wallpaper get() = selectedWallpaper
    val nativeDock get() = dock?.takeIf { current.custom }
    fun key(field: String) = if (current.custom) "design_" + current.code + "_" + field else field

    // Existing settings remain the initial values until the owner customises this edition.
    fun readKey(field: String): String {
        val scoped = key(field)
        return if (current.custom && prefs.contains(scoped)) scoped else field
    }

    fun init(source: SharedPreferences) {
        prefs = source
        load(Edition.from(source.getString("design", null)))
    }

    private fun load(style: Edition) {
        current = style
        mode = prefs.getInt(key("mode"), if (style.light) 1 else 0).coerceIn(0, 2)
        tint = prefs.getInt(key("tint"), style.tint).takeIf { it in AerialSettings.accentThemes } ?: style.tint
        opacity = prefs.getInt(key("opacity"), if (style == Edition.Coast) 60 else 70).coerceIn(0, 100)
        icon = IconStyle.of(prefs.getInt(key("icon"), IconStyle.SoftGlass.id))
        selectedWallpaper = if (style.custom) prefs.getString(key("wallpaper"), null)
            ?: style.defaultWallpaper.takeIf { prefs.getBoolean(key("paired"), true) } else null
        dock = Edition.from(prefs.getString(key("dock"), style.code)).takeIf { it.custom }
    }

    fun choose(style: Edition) {
        if (style == current) return
        prefs.edit { putString("design", style.code) }
        load(style)
        AerialSettings.loadAppearance(prefs)
        SofaSettings.loadPanel(prefs)
        SceneProfiles.init(prefs)
    }

    fun chooseWallpaper(id: String?) {
        if (!current.custom) return
        selectedWallpaper = id
        prefs.edit {
            putString(key("wallpaper"), id)
            putBoolean(key("paired"), id != null)
        }
    }

    internal fun usesWallpaper(id: String): Boolean = ::prefs.isInitialized && Edition.entries.any {
        it.custom && prefs.getString("design_" + it.code + "_wallpaper", null) == id
    }

    fun forgetWallpaper(id: String) {
        if (!::prefs.isInitialized) return
        for (style in Edition.entries) {
            if (!style.custom) continue
            val stored = "design_" + style.code + "_wallpaper"
            if (prefs.getString(stored, null) != id) continue
            prefs.edit { remove(stored) }
            if (style == current) selectedWallpaper = style.defaultWallpaper
        }
    }

    fun chooseDock(style: Edition?, tile: IconStyle = IconStyle.SoftGlass) {
        if (!current.custom || style == dock && (style == null || tile == icon)) return
        dock = style
        icon = tile
        prefs.edit {
            putString(key("dock"), style?.code.orEmpty())
            putInt(key("icon"), tile.id)
        }
    }

    fun chooseMode(value: Int) {
        mode = value.coerceIn(0, 2)
        prefs.edit { putInt(key("mode"), mode) }
    }
    fun chooseTint(value: Int) {
        if (value !in AerialSettings.accentThemes) return
        tint = value
        prefs.edit { putInt(key("tint"), value) }
    }
    fun chooseOpacity(value: Int) {
        opacity = value.coerceIn(0, 100)
        prefs.edit { putInt(key("opacity"), opacity) }
    }
}
