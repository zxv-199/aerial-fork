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
        prefs.edit { putInt("hidden_rows", hidden) }
    }

    const val ICE = 0
    const val DARK = 1
    const val MINIMAL = 2
    const val AUTO = 3
    val idleSeconds = listOf(0, 15, 30, 60, 120)
    private lateinit var prefs: SharedPreferences
    var statusStyle by mutableIntStateOf(AUTO); private set
    var idle by mutableIntStateOf(0); private set
    var timedSkin by mutableStateOf(false); private set
    var showRate by mutableStateOf(false); private set
    var showAccessories by mutableStateOf(false); private set
    var shortcuts by mutableStateOf(PanelShortcut.defaults); private set

    fun init(source: SharedPreferences) {
        prefs = source
        hidden = prefs.getInt("hidden_rows", 0) and ALL_ROWS
        statusStyle = prefs.getInt("pill_style", AUTO).takeIf { it in ICE..AUTO } ?: AUTO
        idle = prefs.getInt("idle_wallpaper", 0).takeIf { it in idleSeconds } ?: 0
        timedSkin = prefs.getBoolean("timed_skin", false)
        showRate = prefs.getBoolean("show_rate", false)
        showAccessories = prefs.getBoolean("show_accessories", false)
        shortcuts = PanelShortcut.decode(prefs.getString("control_shortcuts", null))
    }

    fun chooseStatusStyle(value: Int) {
        if (value !in ICE..AUTO) return
        statusStyle = value
        prefs.edit { putInt("pill_style", value) }
    }

    fun chooseIdle(value: Int) {
        if (value !in idleSeconds) return
        idle = value
        prefs.edit { putInt("idle_wallpaper", value) }
    }

    fun chooseTimedSkin(value: Boolean) {
        timedSkin = value
        prefs.edit { putBoolean("timed_skin", value) }
    }

    fun chooseRate(value: Boolean) {
        showRate = value
        prefs.edit { putBoolean("show_rate", value) }
    }

    fun chooseAccessories(value: Boolean) {
        showAccessories = value
        prefs.edit { putBoolean("show_accessories", value) }
    }

    fun chooseShortcut(slot: Int, value: PanelShortcut) {
        shortcuts = PanelShortcut.replace(shortcuts, slot, value)
        prefs.edit { putString("control_shortcuts", shortcuts.joinToString(",") { it.name }) }
    }

    fun panelSkin(hour: Int, manual: Int, automatic: Boolean = timedSkin): Int = when {
        !automatic -> manual
        hour in 7..18 -> AerialSettings.SURFACE_LIGHT
        else -> AerialSettings.SURFACE_DARK
    }
}
