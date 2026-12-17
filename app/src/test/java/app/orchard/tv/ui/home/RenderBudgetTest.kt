package app.orchard.tv.ui.home

import org.junit.Assert.*
import org.junit.Test

class RenderBudgetTest {
    private val mb = 1024L * 1024L

    @Test fun pressureHasHysteresisAndIgnoresMissingReadings() {
        fun tight(free: Long, was: Boolean = false, low: Boolean = false) =
            RenderBudget.pressured(free * mb, 200 * mb, low, was)
        assertTrue(tight(290))
        assertTrue(tight(350, was = true))
        assertFalse(tight(350))
        assertFalse(tight(456, was = true))
        assertTrue(tight(1500, low = true))
        assertFalse(tight(0))
        assertTrue(tight(0, was = true))
    }
}
