package app.orchard.tv.settings

import app.orchard.tv.weather.WeatherKind

enum class Atmosphere(val key: String) {
    Off("off"), Weather("weather"), Breeze("breeze"), Stars("stars"),
    Rain("rain"), Snow("snow"), Rays("rays"), Storm("storm");

    fun resolve(kind: WeatherKind?, day: Boolean): Atmosphere {
        if (this != Weather) return this
        return when (kind) {
            null -> Off
            WeatherKind.Clear -> if (day) Rays else Stars
            WeatherKind.PartlyCloudy, WeatherKind.Cloudy, WeatherKind.Fog -> Breeze
            WeatherKind.Rain -> Rain
            WeatherKind.Thunder -> Storm
            WeatherKind.Snow -> Snow
        }
    }

    companion object {
        fun of(key: String?) = entries.find { it.key == key } ?: Off
        fun power(value: Int) = when (value) {
            25, 50, 75, 100 -> value
            else -> 50
        }
    }
}
