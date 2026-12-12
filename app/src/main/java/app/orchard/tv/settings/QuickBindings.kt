package app.orchard.tv.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class QuickAction { None, QuickPanel, ControlCenter, Scenes, Studio, Gallery }

/** The original menu behavior is retained until a gesture is explicitly assigned. */
class QuickBindings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("quick_actions", Context.MODE_PRIVATE)
    private fun read(key: String) = QuickAction.entries.firstOrNull { it.name == prefs.getString(key, null) } ?: QuickAction.None
    var longMenu by mutableStateOf(read("long_menu")); private set
    var doubleMenu by mutableStateOf(read("double_menu")); private set
    fun chooseLongMenu(value: QuickAction) { longMenu = value; prefs.edit().putString("long_menu", value.name).apply() }
    fun chooseDoubleMenu(value: QuickAction) { doubleMenu = value; prefs.edit().putString("double_menu", value.name).apply() }

    companion object {
        internal fun action(context: Context, key: String): QuickAction {
            val name = context.getSharedPreferences("quick_actions", Context.MODE_PRIVATE).getString(key, null)
            return QuickAction.entries.firstOrNull { it.name == name } ?: QuickAction.None
        }
    }
}

/** Owns MENU only when configured; the caller must cancel on focus loss or disposal. */
class QuickGestureDetector(
    context: Context,
    private val onSingle: () -> Unit,
    private val onAction: (QuickAction) -> Unit,
) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var down = false
    private var held = false
    private var pendingSingle = false
    private val single = Runnable { pendingSingle = false; onSingle() }
    private val long = Runnable {
        if (down) {
            if (pendingSingle) { handler.removeCallbacks(single); pendingSingle = false; onSingle() }
            held = true
            val action = QuickBindings.action(appContext, "long_menu")
            if (action != QuickAction.None) onAction(action)
        }
    }
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_MENU) return false
        val longAction = QuickBindings.action(appContext, "long_menu")
        val doubleAction = QuickBindings.action(appContext, "double_menu")
        if (!down && !pendingSingle && longAction == QuickAction.None && doubleAction == QuickAction.None) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!down && event.repeatCount == 0) {
                    down = true; held = false
                    if (longAction != QuickAction.None) handler.postDelayed(long, ViewConfiguration.getLongPressTimeout().toLong())
                }
            }
            KeyEvent.ACTION_UP -> {
                if (!down) return true
                down = false
                handler.removeCallbacks(long)
                if (!event.isCanceled && !held) {
                    if (pendingSingle) {
                        handler.removeCallbacks(single); pendingSingle = false
                        if (doubleAction != QuickAction.None) onAction(doubleAction) else { onSingle(); onSingle() }
                    } else if (doubleAction != QuickAction.None) {
                        pendingSingle = true
                        handler.postDelayed(single, ViewConfiguration.getDoubleTapTimeout().toLong())
                    } else onSingle()
                }
            }
        }
        return true
    }
    fun cancel() { handler.removeCallbacks(single); handler.removeCallbacks(long); down = false; held = false; pendingSingle = false }
}
