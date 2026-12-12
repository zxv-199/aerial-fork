package app.orchard.tv.ui.control

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.orchard.tv.R
import app.orchard.tv.system.CleanupState
import app.orchard.tv.system.Memory
import app.orchard.tv.system.MemoryReading
import app.orchard.tv.ui.theme.LocalReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
class MemoryCardTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val mb = 1L shl 20
    private val before = MemoryReading(4096 * mb, 2048 * mb)
    private val after = MemoryReading(4096 * mb, 2304 * mb)

    @Test fun neverCountsCacheOrMissingSamplesAsFreedRam() {
        assertEquals(256 * mb, CleanupState.Done(before, after, 300 * mb).gainedBytes)
        assertEquals(0L, CleanupState.Done(after, before, 300 * mb).gainedBytes)
        assertNull(CleanupState.Done(null, after, 300 * mb).gainedBytes)
        assertNull(CleanupState.Done(before, null, 0).gainedBytes)
        assertNull(CleanupState.Done(before, after.copy(total = before.total * 2), 0).gainedBytes)
    }

    @Test fun showsAvailablePercentAndMeasuredOutcomeWithoutStartingRealCleanup() {
        var phase by mutableStateOf<CleanupState>(CleanupState.Idle)
        var requests = 0
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                controller.get().setContent {
                    CompositionLocalProvider(LocalReducedMotion provides true) {
                        Box(Modifier.width(290.dp)) {
                            MemoryCardContent((phase as? CleanupState.Done)?.after ?: before, phase, true) {
                                requests++
                                phase = CleanupState.Running
                            }
                        }
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            val context = host.get()
            val action = context.getString(R.string.cc_clean)
            compose.onNodeWithText(context.getString(R.string.cc_scale_value, 50)).assertExists()
            compose.onNodeWithText(action).performClick()
            compose.onNodeWithText(context.getString(R.string.cc_mem_clearing)).assertExists()
            compose.onNodeWithText(action).performClick()
            compose.runOnIdle {
                assertEquals(1, requests)
                phase = CleanupState.Done(before, after, 80 * mb)
            }
            compose.onNodeWithText(context.getString(R.string.sofa_ram_delta, Memory.text(256 * mb))).assertExists()
            compose.onNodeWithText(context.getString(R.string.cc_scale_value, 56)).assertExists()
            compose.runOnIdle { phase = CleanupState.Done(after, before, 80 * mb) }
            compose.onNodeWithText(context.getString(R.string.sofa_cache_delta, Memory.text(80 * mb))).assertExists()
            compose.runOnIdle { phase = CleanupState.Done(before, before, 0) }
            compose.onNodeWithText(context.getString(R.string.sofa_clean_done)).assertExists()
            compose.runOnIdle { phase = CleanupState.Failed }
            compose.onNodeWithText(context.getString(R.string.sofa_clean_failed)).assertExists()
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }
}
