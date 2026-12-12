package app.orchard.tv.settings

import android.os.Looper
import android.view.KeyEvent
import android.view.ViewConfiguration
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@LooperMode(LooperMode.Mode.PAUSED)
class QuickGestureTest {
    private val context get() = RuntimeEnvironment.getApplication()
    @Before fun reset() { context.getSharedPreferences("quick_actions", 0).edit().clear().commit() }
    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun event(action: Int) = KeyEvent(action, KeyEvent.KEYCODE_MENU)

    @Test fun defaultsLeaveMenuUntouched() {
        val detector = QuickGestureDetector(context, { fail("single") }, { fail("action") })
        assertFalse(detector.onKeyEvent(event(KeyEvent.ACTION_DOWN)))
        assertFalse(detector.onKeyEvent(event(KeyEvent.ACTION_UP)))
    }

    @Test fun doubleAndLongDoNotAlsoInvokeSingle() {
        val bindings = QuickBindings(context)
        bindings.chooseDoubleMenu(QuickAction.QuickPanel)
        bindings.chooseLongMenu(QuickAction.ControlCenter)
        var singles = 0
        val actions = mutableListOf<QuickAction>()
        val detector = QuickGestureDetector(context, { singles++ }, { actions.add(it) })
        fun tap() { assertTrue(detector.onKeyEvent(event(KeyEvent.ACTION_DOWN))); detector.onKeyEvent(event(KeyEvent.ACTION_UP)) }
        tap(); advance(30); tap(); advance(ViewConfiguration.getDoubleTapTimeout().toLong() + 1)
        assertEquals(listOf(QuickAction.QuickPanel), actions)
        assertEquals(0, singles)
        detector.onKeyEvent(event(KeyEvent.ACTION_DOWN))
        advance(ViewConfiguration.getLongPressTimeout().toLong() + 1)
        detector.onKeyEvent(event(KeyEvent.ACTION_UP))
        assertEquals(listOf(QuickAction.QuickPanel, QuickAction.ControlCenter), actions)
        assertEquals(0, singles)
        tap(); advance(ViewConfiguration.getDoubleTapTimeout().toLong() + 1)
        assertEquals(1, singles)
    }
}
