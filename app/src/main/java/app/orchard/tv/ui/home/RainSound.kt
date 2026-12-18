package app.orchard.tv.ui.home

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import app.orchard.tv.R

/** Each decoded mono loop fits SoundPool's 1 MiB sample limit. */
internal fun RainLevel.rainLoop(storm: Boolean) = when (this) {
    RainLevel.Drizzle -> if (storm) R.raw.weather_rain_1 else R.raw.weather_soft_1
    RainLevel.Steady -> if (storm) R.raw.weather_rain_2 else R.raw.weather_soft_2
    RainLevel.Shower -> if (storm) R.raw.weather_rain_3 else R.raw.weather_soft_3
    RainLevel.Heavy -> if (storm) R.raw.weather_rain_4 else R.raw.weather_soft_4
}

internal fun RainLevel.rainGain(storm: Boolean) = if (storm) stormGain else quietGain

/** Only the selected loop is decoded (813 KiB). The thunder
 * channel is independent, so a strike never cuts off or restarts rain. */
internal class RainSound(context: Context, level: RainLevel, storm: Boolean, start: Long) {
    private var pool: SoundPool? = null
    private var rain = 0
    private var thunder = 0
    private var stream = 0
    private var ready = false
    private var thunderReady = false
    private var fadeStart = start
    private var nextStep = start

    private val gain = level.rainGain(storm)
    private val fadeMs = if (storm) 1850f else 2350f

    init {
        val resource = level.rainLoop(storm)
        // Construct on the main thread. SoundPool posts its load callback
        // there too. A late callback must never revive a released stream.
        try {
            val player = SoundPool.Builder().setMaxStreams(if (storm) 2 else 1).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            ).build()
            pool = player
            player.setOnLoadCompleteListener { source, id, status ->
                if (source === pool && status == 0) {
                    if (id == rain) ready = true
                    if (id == thunder) thunderReady = true
                }
            }
            rain = player.load(context, resource, 1)
            if (storm) thunder = player.load(context, R.raw.weather_thunder, 1)
        } catch (_: RuntimeException) {
            close()
        }
    }

    fun tick(ms: Long, strike: StormSky?) {
        val player = pool ?: return
        if (ready && ms >= nextStep) {
            if (stream == 0) {
                stream = player.play(rain, 0f, 0f, 2, -1, 1f)
                fadeStart = ms
            }
            val t = smooth((ms - fadeStart) / fadeMs)
            val volume = gain * t
            if (stream != 0) player.setVolume(stream, volume, volume)
            nextStep = when {
                stream == 0 -> ms + 1000L
                t >= 1f -> Long.MAX_VALUE
                else -> ms + 40L
            }
        }
        if (strike != null && thunderReady) {
            player.play(thunder, strike.volume, strike.volume, 1, 0, strike.pitch)
        }
    }

    fun close() {
        val player = pool ?: return
        pool = null
        player.setOnLoadCompleteListener(null)
        if (stream != 0) player.stop(stream)
        player.release()
    }
}
