package app.orchard.tv.system

import android.content.Context
import kotlin.math.roundToInt

/** VIDAA VX5Q's Screen brightness control. Leave its picture preset and ambient sensor alone. */
internal object HisenseLcdPanel {
    const val MAX = 30

    fun notch(level: Float) = (level * MAX).roundToInt().coerceIn(0, MAX)

    fun step(level: Float, direction: Int) = (notch(level) + direction.coerceIn(-1, 1)).coerceIn(0, MAX)

    private class Controls(val manager: Any) {
        val read = manager.javaClass.getMethod("getCustomBacklight")
        val write = manager.javaClass.getMethod("setCustomBacklight", Int::class.javaPrimitiveType)
        val mode = manager.javaClass.getMethod("getBacklightMode")
        val picture = manager.javaClass.getMethod("getPictureMode")
    }

    @Volatile private var cached: Controls? = null
    @Volatile private var rejected = false

    private fun controls(context: Context): Controls? {
        if (!DeviceProfile.hisenseLcd || rejected) return null
        cached?.let { return it }
        val manager = HisenseLaserPanel.pictureManager(context) ?: return null
        return runCatching { Controls(manager) }.getOrNull()?.also { cached = it }
    }

    fun level(context: Context): Float? {
        val controls = controls(context) ?: return null
        return runCatching {
            val raw = controls.read.invoke(controls.manager) as Int
            if (raw !in 0..MAX || controls.mode.invoke(controls.manager) != 0 ||
                (controls.picture.invoke(controls.manager) as Int) < 0) null
            else raw / MAX.toFloat()
        }.getOrNull()
    }

    fun write(context: Context, target: Int) {
        val controls = controls(context) ?: return
        if (target !in 0..MAX || level(context) == null) return
        // A refused write must return to the firmware panel, not a slider with a fictitious value.
        rejected = runCatching { controls.write.invoke(controls.manager, target) == false }.getOrDefault(true)
    }
}
