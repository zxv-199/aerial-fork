package app.orchard.tv.wallpaper

import android.view.KeyEvent
import app.orchard.tv.MainActivity
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.LookSet
import app.orchard.tv.settings.LookSelection
import app.orchard.tv.settings.LookStudioState
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.SceneProfiles
import java.lang.ref.WeakReference

/** A foreground launcher bridge. Never send global keys or retain a paused activity. */
internal object PhoneDesktop {
    private var foreground = WeakReference<MainActivity>(null)

    private var pendingReload = false

    fun attach(activity: MainActivity) {
        foreground = WeakReference(activity)
        if (pendingReload) reload()
    }
    fun detach(activity: MainActivity) {
        if (foreground.get() === activity) foreground.clear()
    }

    fun permitted() = !Restricted.active && !AerialSettings.locked && !AerialSettings.homeLocked

    fun ready(): Boolean = permitted() && foreground.get()?.hasWindowFocus() == true

    fun command(key: String): Boolean {
        if (!ready()) return false
        val activity = foreground.get() ?: return false
        val code = when (key) {
            "up" -> KeyEvent.KEYCODE_DPAD_UP
            "down" -> KeyEvent.KEYCODE_DPAD_DOWN
            "left" -> KeyEvent.KEYCODE_DPAD_LEFT
            "right" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "ok" -> KeyEvent.KEYCODE_DPAD_CENTER
            "back" -> KeyEvent.KEYCODE_BACK
            else -> return false
        }
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }

    fun wear(name: String): Boolean {
        if (!ready() || LookStudioState.preview != null) return false
        val set = LookSet.entries.firstOrNull { it.name == name } ?: return false
        val activity = foreground.get() ?: return false
        val library = app.orchard.tv.settings.LookLibrary(activity)
        library.apply(set.wearing(LookSelection.capture()))
        SceneProfiles.setManual(Wallpapers.selectedId)
        return true
    }

    fun reload() {
        // The owner may have left Home while a large backup was being committed.
        val activity = foreground.get()
        pendingReload = activity == null
        activity?.reloadDesktop()
    }
}
