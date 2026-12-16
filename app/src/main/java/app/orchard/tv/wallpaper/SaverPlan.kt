package app.orchard.tv.wallpaper

import android.content.SharedPreferences
import app.orchard.tv.settings.AerialSettings

internal enum class ClockGround { Horizon, Wallpaper, Black }

internal enum class NightHours(val start: Int, val end: Int) {
    Off(0, 0), Evening(21, 7), Late(23, 6), Midnight(0, 8);

    fun active(hour: Int) = if (start > end) hour >= start || hour < end else hour in start until end
}

/** Screensaver preferences never select a desktop wallpaper or change its playback quality. */
internal data class SaverOptions(
    val face: Int = AerialSettings.CLOCK_STYLE_MINIMAL,
    val ground: ClockGround = ClockGround.Horizon,
    val night: NightHours = NightHours.Off,
    val shuffle: Boolean = true,
    val scale: Int = 100,
    val drift: Boolean = true,
    val light: Int = 100,
    val blur: Int = 0,
    val favorites: Set<String> = emptySet(),
) {
    fun write(out: SharedPreferences.Editor) = with(out) {
        putInt("saver_face", face)
        putString("saver_ground", ground.name)
        putString("saver_night", night.name)
        putInt("saver_scale", scale)
        putBoolean("saver_drift", drift)
        putInt("saver_light", light)
        putInt("saver_blur", blur)
        putBoolean("saver_shuffle", shuffle)
        putStringSet("saver_favorites", favorites)
    }

    companion object {
        fun read(p: SharedPreferences) = SaverOptions(
            face = p.getInt("saver_face", AerialSettings.display.style)
                .takeIf { it in AerialSettings.clockStyles } ?: AerialSettings.CLOCK_STYLE_MINIMAL,
            ground = ClockGround.entries.find { it.name == p.getString("saver_ground", null) }
                ?: if (AerialSettings.horizonClock) ClockGround.Horizon else ClockGround.Wallpaper,
            night = NightHours.entries.find { it.name == p.getString("saver_night", null) } ?: NightHours.Off,
            scale = p.getInt("saver_scale", 100).coerceIn(60, 200),
            drift = p.getBoolean("saver_drift", true),
            light = p.getInt("saver_light", 100).coerceIn(10, 100),
            blur = p.getInt("saver_blur", 0).coerceIn(0, 100),
            shuffle = p.getBoolean("saver_shuffle", true),
            favorites = p.getStringSet("saver_favorites", null).orEmpty().toSet(),
        )
    }
}

/** An uncommitted gallery session. Null mode means following the desktop. */
internal data class SaverPlan(
    val mode: ScreensaverMode?,
    val picks: Set<String>,
    val options: SaverOptions,
    val minutes: Int = AerialSettings.screensaverMinutes,
    val seconds: Int = AerialSettings.slideDuration,
    val time: Boolean = AerialSettings.screensaverClock,
    val caption: Boolean = AerialSettings.screensaverCaption,
) {
    fun toggleMedia(media: Wallpaper): SaverPlan {
        val target = when (media.kind) {
            WallpaperKind.Photo, WallpaperKind.Builtin -> ScreensaverMode.Photos
            WallpaperKind.Video -> ScreensaverMode.Videos
            else -> return this
        }
        val remove = target == mode && media.id in picks
        return copy(mode = target, picks = if (remove) picks - media.id else picks + media.id)
    }

    fun favorite(id: String): SaverPlan {
        val old = options.favorites
        return copy(options = options.copy(favorites = if (id in old) old - id else old + id))
    }

    fun retained(library: List<Wallpaper>): SaverPlan {
        val valid = library.asSequence().filter { it.isSaverMedia }.map { it.id }.toSet()
        val stars = library.asSequence().filter { it.isCollectible }.map { it.id }.toSet()
        return copy(picks = picks.intersect(valid), options = options.copy(favorites = options.favorites.intersect(stars)))
    }

    companion object {
        fun current() = SaverPlan(
            Wallpapers.screensaver.takeUnless { Wallpapers.screensaverFollows },
            Wallpapers.saverPicks, Wallpapers.saverOptions,
        )
    }
}

internal val Wallpaper.isSaverMedia: Boolean get() = !wallpaperOnly && kind != WallpaperKind.Daily && isCollectible

internal val Wallpaper.isCollectible: Boolean get() =
    kind == WallpaperKind.Daily || kind == WallpaperKind.Photo || kind == WallpaperKind.Video && id != Wallpapers.VIDEOS ||
        kind == WallpaperKind.Builtin && (id in Wallpapers.FEATURED_BUILTINS || id.startsWith("edition:"))

internal fun <T> List<T>.inPlayOrder(shuffle: Boolean): List<T> = if (shuffle) shuffled() else this
