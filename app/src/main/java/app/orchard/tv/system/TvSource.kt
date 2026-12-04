package app.orchard.tv.system

/**
 * Which source the set shows: the launcher's reading of the TV's own source switch, so Home can tell
 * a return from an input apart from a return from an app.
 *
 * VIDAA keeps the current source in `persist.sys.tvmw.source` (12 while the set shows its own
 * screens; another number while an HDMI/AV input fills the screen). The framework reports no such
 * switch to an app, and the window focus alone cannot tell it from opening an app, so it is read here.
 */
object SourceNow {

    /** `persist.sys.tvmw.source` while the set shows its own screens: Home, apps, settings. */
    const val HOME = 12

    private const val PROP = "persist.sys.tvmw.source"

    private val get: java.lang.reflect.Method? = runCatching {
        Class.forName("android.os.SystemProperties")
            .getMethod("get", String::class.java, String::class.java)
    }.getOrNull()

    /** The source on screen now, or null where it cannot be read. */
    fun current(): Int? {
        val raw = runCatching { get?.invoke(null, PROP, "") as? String }.getOrNull()
        raw?.trim()?.toIntOrNull()?.let { return it }
        // Some builds hide that class from apps: the same value through getprop.
        return runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("getprop", PROP))
            val out = p.inputStream.bufferedReader().use { it.readText() }.trim()
            p.waitFor()
            out.toIntOrNull()
        }.getOrNull()
    }
}

/**
 * A count of returns to Home from somewhere else — an input, an app, standby — bumped by the
 * activity as it comes back. The set's source property does not change on the way back (measured on
 * the owner's Hisense, 2026-12-03: it stayed at the input's number with Home on screen), but the
 * activity is always stopped while the set shows the input, and started again on the way back.
 */
object CanvasReturn {
    val epoch: Int get() = state.intValue
    private val state = androidx.compose.runtime.mutableIntStateOf(0)

    /**
     * A start where the canvas and the film may not have been composited by the set yet: the
     * wallpaper is drawn again over the buffer it has. No new buffer is asked for — a buffer
     * allocated anew is what clears an input's last frame, and allocating one at a start blacked
     * the film for a frame (the owner, 2026-12-04: "aerial flashes black once").
     */
    val repaintOnly: Int get() = redraw.intValue
    private val redraw = androidx.compose.runtime.mutableIntStateOf(0)

    fun returned() {
        state.intValue++
    }

    /** A start's repaint, without a new buffer: nothing of an input to clear (see [repaintOnly]). */
    fun repaint() {
        redraw.intValue++
    }
}

