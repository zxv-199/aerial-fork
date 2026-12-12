package app.orchard.tv.settings

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FlagshipControlsTest {
    @Test fun olderHistoryIsReadAndOnlyRepeatsAreFrequent() {
        var history = LaunchHistory.read("a\nb\nc")
        assertTrue(history.frequent().isEmpty())
        history = history.record("a").record("b").record("d")
        assertEquals(listOf("b", "a"), history.frequent())
        assertEquals(listOf("d", "b", "a", "c"), history.recent())
        repeat(100) { history = history.record("app$it") }
        assertEquals(64, history.keys.size)
        assertEquals(12, history.recent().size)
        assertTrue(history.frequent().isEmpty())
    }

    @Test fun onlyPresentationFlagsTravel() {
        val app = RuntimeEnvironment.getApplication()
        val p = app.getSharedPreferences("settings", 0)
        SofaSettings.init(p)
        val rows = listOf(SofaSettings.MEMORY, SofaSettings.BRIGHTNESS, SofaSettings.SIZES)
        rows.forEach { row ->
            assertTrue(SofaSettings.shows(row))
            SofaSettings.toggleRow(row)
            SofaSettings.init(p)
            assertFalse(SofaSettings.shows(row))
        }
        p.edit().putBoolean("horizon_clock", false).putInt("saver_slide", 18).apply()
        val data = DesktopSnapshot.metadata(app)
        DesktopRestore.validate(data)
        assertFalse(data.getJSONObject("settings").getBoolean("horizon_clock"))
        assertEquals(18, data.getJSONObject("settings").getInt("saver_slide"))
        assertEquals(7, data.getJSONObject("settings").getInt("hidden_rows"))
        assertFalse(data.has("quick_history"))
        rows.forEach(SofaSettings::toggleRow)
        assertTrue(rows.all(SofaSettings::shows))
    }

    @Test fun reminderRoundsUpAndStopsAtZero() {
        assertEquals(0, BreakReminder.remaining(0, 0))
        assertEquals(1, BreakReminder.remaining(60000, 1))
        assertEquals(2, BreakReminder.remaining(60001, 0))
        assertEquals(0, BreakReminder.remaining(60001, 62000))
        assertEquals(BreakReminder.intervals.distinct().sorted(), BreakReminder.intervals)
    }
}
