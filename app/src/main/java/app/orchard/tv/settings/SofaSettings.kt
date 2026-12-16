package app.orchard.tv.settings

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

internal enum class PanelShortcut {
    Looks, Inputs, Network, Personalize;

    companion object {
        val defaults = listOf(Looks, Personalize, Inputs, Network)

        fun decode(value: String?): List<PanelShortcut> {
            val slots = value?.split(',') ?: return defaults
            if (slots.size != defaults.size || slots.distinct().size != slots.size) return defaults
            // Keep custom positions and only refill retired shortcuts.
            val order = slots.map { name ->
                when (name) {
                    "Device" -> Network
                    "Wallpaper", "System" -> null
                    else -> entries.firstOrNull { it.name == name } ?: return defaults
                }
            }
            val kept = order.filterNotNull()
            if (kept.distinct().size != kept.size) return defaults
            val missing = (defaults - kept.toSet()).iterator()
            return order.map { it ?: missing.next() }
        }

        fun replace(row: List<PanelShortcut>, slot: Int, next: PanelShortcut): List<PanelShortcut> =
            row.mapIndexed { i, item -> when {
                i == slot -> next
                item == next -> row[slot]
                else -> item
            } }
    }
}

internal enum class IdleDisplay {
    Wallpaper, Time, Info;

    fun readout(home: ClockDisplay): ClockDisplay? {
        if (this == Wallpaper) return null
        return home.copy(
            side = if (home.on) home.side else AerialSettings.CLOCK_LEFT,
            large = true,
            date = true,
            weather = when {
                this == Time -> WeatherMode.Off
                home.showWeather -> home.weather
                else -> WeatherMode.Temperature
            },
            shiftX = if (home.large) home.shiftX else 0,
            shiftY = if (home.large) home.shiftY else 0,
        )
    }
}

/** Home-only choices, kept separate from the wallpaper and screensaver lifetimes. */
internal object SofaSettings {
    const val SIZES = 1
    const val BRIGHTNESS = 2
    const val MEMORY = 4
    private const val ALL_ROWS = SIZES or BRIGHTNESS or MEMORY
    private var hidden by mutableIntStateOf(0)
    fun shows(row: Int) = hidden and row == 0

    fun toggleRow(row: Int) {
        hidden = hidden xor (row and ALL_ROWS)
        prefs.edit { putInt(Editions.key("hidden_rows"), hidden) }
    }

    const val ICE = 0
    const val DARK = 1
    const val MINIMAL = 2
    const val AUTO = 3
    val idleSeconds = listOf(0, 15, 30, 60, 120)
    private lateinit var prefs: SharedPreferences
    var statusStyle by mutableIntStateOf(AUTO); private set
    var idleDisplay by mutableStateOf(IdleDisplay.Time); private set
    var idle by mutableIntStateOf(0); private set
    var timedSkin by mutableStateOf(false); private set
    private var editionOrder by mutableStateOf<List<PanelShortcut>?>(null)
    var shortcuts by mutableStateOf(PanelShortcut.defaults); private set

    fun init(source: SharedPreferences) {
        Editions.init(source)
        loadPanel(source)
    }

    internal fun loadPanel(source: SharedPreferences) {
        prefs = source
        hidden = prefs.getInt(Editions.readKey("hidden_rows"), 0) and ALL_ROWS
        val defaultStyle = when (Editions.current) {
            Edition.Coast -> ICE
            Edition.Ocean -> DARK
            Edition.Pine -> MINIMAL
            else -> AUTO
        }
        statusStyle = prefs.getInt(Editions.readKey("pill_style"), defaultStyle).takeIf { it in ICE..AUTO } ?: AUTO
        idle = prefs.getInt(Editions.readKey("idle_wallpaper"), 0).takeIf { it in idleSeconds } ?: 0
        idleDisplay = IdleDisplay.entries.getOrNull(prefs.getInt(Editions.readKey("idle_display"), -1))
            ?: if (idle > 0) IdleDisplay.Wallpaper else IdleDisplay.Time
        timedSkin = prefs.getBoolean("timed_skin", false)
        editionOrder = prefs.getString(Editions.readKey("edition_shortcuts"), null)?.let(PanelShortcut::decode)
        shortcuts = PanelShortcut.decode(prefs.getString("control_shortcuts", null))
    }

    fun chooseStatusStyle(value: Int) {
        if (value !in ICE..AUTO) return
        statusStyle = value
        prefs.edit { putInt(Editions.key("pill_style"), value) }
    }

    fun chooseIdle(value: Int) {
        if (value !in idleSeconds) return
        idle = value
        prefs.edit {
            putInt(Editions.key("idle_wallpaper"), value)
            putInt(Editions.key("idle_display"), idleDisplay.ordinal)
        }
    }

    fun chooseIdleDisplay(value: IdleDisplay) {
        idleDisplay = value
        prefs.edit { putInt(Editions.key("idle_display"), value.ordinal) }
    }

    fun chooseTimedSkin(value: Boolean) {
        timedSkin = value
        prefs.edit { putBoolean("timed_skin", value) }
    }

    // All editions start on Try. An explicit shortcut order still belongs to its edition.
    val panelOrder get() = if (Editions.current.custom) editionOrder ?: shortcuts else shortcuts

    fun chooseShortcut(slot: Int, value: PanelShortcut) {
        val next = PanelShortcut.replace(panelOrder, slot, value)
        val themed = Editions.current.custom
        if (themed) editionOrder = next else shortcuts = next
        prefs.edit { putString(if (themed) Editions.key("edition_shortcuts") else "control_shortcuts", next.joinToString(",") { it.name }) }
    }

    fun panelSkin(hour: Int, manual: Int, automatic: Boolean = timedSkin): Int = when {
        !automatic -> manual
        hour in 7..18 -> AerialSettings.SURFACE_LIGHT
        else -> AerialSettings.SURFACE_DARK
    }
}
