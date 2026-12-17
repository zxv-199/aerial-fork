package app.orchard.tv.settings

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.orchard.tv.settings.AerialSettings as Settings

internal enum class StatusMode { Minimal, Standard, Detailed, Custom }
internal enum class WeatherMode { Off, Icon, Temperature, Detail }

/** One snapshot for Home, the live preview and the edition-specific preferences. */
internal data class ClockDisplay(
    val side: Int = Settings.CLOCK_LEFT,
    val large: Boolean = false,
    val style: Int = Settings.CLOCK_STYLE_CLASSIC,
    val hours: ClockHours = ClockHours.System,
    val opacity: Int = 100,
    val date: Boolean = true,
    val weather: WeatherMode = WeatherMode.Temperature,
    val status: StatusMode = StatusMode.Standard,
    val autoHide: Boolean = true,
    val memory: Boolean = false,
    val speed: Boolean = false,
    val accessories: Boolean = false,
    val scale: Int = 100,
    val shiftX: Int = 0,
    val shiftY: Int = 0,
    val weatherStyle: Int = 0,
) {
    val on get() = side != Settings.CLOCK_OFF
    val right get() = side == Settings.CLOCK_RIGHT
    val centered get() = side == Settings.CLOCK_CENTER
    fun anchored(anchor: Int) = copy(side = anchor, shiftX = 0, shiftY = 0)
    fun withOffsetsFrom(other: ClockDisplay) = copy(shiftX = other.shiftX, shiftY = other.shiftY)
    val showWeather get() = weather != WeatherMode.Off
    val pillInfo get() = status != StatusMode.Minimal
    fun detail(custom: Boolean) = status == StatusMode.Detailed || (status == StatusMode.Custom && custom)

    fun write(prefs: SharedPreferences) {
        prefs.edit {
            // Preserve inherited choices once, before a Classic edit can change other editions.
            if (!Editions.current.custom && !prefs.contains("status_mode")) {
                val saved = prefs.all
                for (edition in Edition.entries.filter { it.custom }) {
                    val prefix = "design_" + edition.code + "_"
                    for (key in legacyKeys) {
                        if (prefs.contains(prefix + key)) continue
                        when (val value = saved[key]) {
                            is Boolean -> putBoolean(prefix + key, value)
                            is Int -> putInt(prefix + key, value)
                            is String -> putString(prefix + key, value)
                        }
                    }
                }
            }
            putInt(Editions.key("clock_scale"), scale)
            putInt(Editions.key("clock_dx"), shiftX)
            putInt(Editions.key("clock_dy"), shiftY)
            putInt(Editions.key("clock_side"), side)
            putBoolean(Editions.key("large_clock"), large)
            putInt(Editions.key("clock_style"), style)
            putInt(Editions.key("weather_style"), weatherStyle)
            putString(Editions.key("clock_hours"), hours.key)
            putInt(Editions.key("clock_opacity"), opacity)
            putBoolean(Editions.key("clock_date"), date)
            putBoolean(Editions.key("show_weather"), showWeather)
            putString(Editions.key("weather_mode"), weather.name)
            putString(Editions.key("status_mode"), status.name)
            putBoolean(Editions.key("pill_on_focus_only"), autoHide)
            putBoolean(Editions.key("status_detailed_v2"), memory)
            putBoolean(Editions.key("show_rate"), speed)
            putBoolean(Editions.key("show_accessories"), accessories)
        }
    }

    companion object {
        const val MIN_SCALE = 60
        const val MAX_SCALE = 200
        private val legacyKeys = listOf("clock_side", "clock_right", "large_clock", "clock_style", "clock_hours",
            "show_weather", "pill_on_focus_only", "status_detailed_v2", "show_rate", "show_accessories")

        fun defaults(edition: Edition) = when (edition) {
            Edition.Coast -> ClockDisplay(large = true, style = Settings.CLOCK_STYLE_MINIMAL)
            Edition.Ocean -> ClockDisplay(style = Settings.CLOCK_STYLE_GLASS, status = StatusMode.Detailed)
            Edition.Pine -> ClockDisplay(Settings.CLOCK_RIGHT, true, Settings.CLOCK_STYLE_INK, status = StatusMode.Minimal)
            Edition.Silk -> ClockDisplay(Settings.CLOCK_RIGHT, style = Settings.CLOCK_STYLE_NEON)
            Edition.Classic -> ClockDisplay(status = StatusMode.Custom, memory = true)
        }

        fun read(prefs: SharedPreferences): ClockDisplay {
            val base = defaults(Editions.current)
            val independent = prefs.contains("status_mode")
            fun key(name: String) = if (independent) Editions.key(name) else Editions.readKey(name)
            fun flag(name: String, fallback: Boolean) = prefs.getBoolean(key(name), fallback)
            fun text(name: String) = prefs.getString(key(name), null)
            fun int(name: String, fallback: Int) = prefs.getInt(key(name), fallback)
            val legacy = listOf("status_detailed_v2", "show_rate", "show_accessories")
                .any { prefs.contains(key(it)) }
            val right = flag("clock_right", base.right)
            val large = flag("large_clock", base.large)
            return ClockDisplay(
                side = int("clock_side", if (right) Settings.CLOCK_RIGHT else Settings.CLOCK_LEFT)
                    .takeIf { it in Settings.CLOCK_OFF..Settings.CLOCK_CENTER } ?: base.side,
                scale = prefs.getInt(Editions.key("clock_scale"), 100).coerceIn(MIN_SCALE, MAX_SCALE),
                shiftX = prefs.getInt(Editions.key("clock_dx"), 0).coerceIn(-1200, 1200),
                shiftY = prefs.getInt(Editions.key("clock_dy"), 0).coerceIn(-800, 800),
                large = large,
                style = int("clock_style", base.style).takeIf { it in Settings.clockStyles } ?: base.style,
                weatherStyle = SkyStyle.of(prefs.getInt(Editions.key("weather_style"),
                    int("clock_style", base.style)))?.id ?: 0,
                hours = ClockHours.of(text("clock_hours")),
                opacity = int("clock_opacity", 100).coerceIn(40, 100),
                date = flag("clock_date", true),
                weather = if (!flag("show_weather", true)) WeatherMode.Off else
                    WeatherMode.entries.find { it.name == text("weather_mode") && it != WeatherMode.Off }
                        ?: if (large) WeatherMode.Detail else WeatherMode.Temperature,
                status = StatusMode.entries.find { it.name == text("status_mode") }
                    ?: if (legacy) StatusMode.Custom else base.status,
                autoHide = flag("pill_on_focus_only", true),
                memory = flag("status_detailed_v2", legacy || base.memory),
                speed = flag("show_rate", false),
                accessories = flag("show_accessories", false),
            )
        }
    }
}

internal enum class ClockAdjustment { Size, Move }

/** Allowed offsets from the preset, measured in the desktop's density, not the panel's. */
internal data class ClockTravel(
    val horizontal: IntRange,
    val vertical: IntRange,
    val stops: List<Int> = emptyList(),
) {
    // Stop once on a crossed alignment, but always allow the next step away from it.
    fun horizontalStep(value: Int, by: Int): Int {
        val from = value.coerceIn(horizontal)
        val to = (from + by).coerceIn(horizontal)
        return if (by > 0) stops.firstOrNull { it > from && it <= to } ?: to
            else stops.lastOrNull { it < from && it >= to } ?: to
    }
}

/** Focus only previews. OK stages a choice. Only the Apply action persists it. */
internal class ClockSession(initial: ClockDisplay) {
    var selected by mutableStateOf(initial)
        private set
    var preview by mutableStateOf(initial)
        private set

    var adjusting by mutableStateOf<ClockAdjustment?>(null)
        private set
    var travel = ClockTravel(-960..960, -540..540)

    fun adjust(mode: ClockAdjustment?) {
        preview = selected
        adjusting = mode
    }

    fun resize(by: Int) = select(selected.copy(scale = (selected.scale + by).coerceIn(ClockDisplay.MIN_SCALE, ClockDisplay.MAX_SCALE)))

    fun move(dx: Int, dy: Int) {
        val range = travel.vertical
        select(selected.copy(
            shiftX = if (dx == 0) selected.shiftX else travel.horizontalStep(selected.shiftX, dx),
            shiftY = if (dy == 0) selected.shiftY else (selected.shiftY.coerceIn(range) + dy).coerceIn(range),
        ))
    }

    fun resetPosition() = select(selected.anchored(selected.side))

    fun resetGeometry() {
        val defaults = ClockDisplay.defaults(Editions.current)
        select(selected.anchored(defaults.side).copy(scale = defaults.scale))
    }

    fun browse(candidate: ClockDisplay = selected) { preview = candidate }

    fun select(candidate: ClockDisplay) {
        selected = candidate
        preview = candidate
    }
}
