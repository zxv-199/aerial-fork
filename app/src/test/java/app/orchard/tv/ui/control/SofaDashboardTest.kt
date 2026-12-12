package app.orchard.tv.ui.control

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.R
import app.orchard.tv.apps.CustomIcons
import app.orchard.tv.settings.AerialSettings
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
class SofaDashboardTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun networkBrightnessAndCleaningFitOnTheFirstPage() {
        val context = RuntimeEnvironment.getApplication()
        CustomIcons.init(context)
        AerialSettings.init(context)
        Shadows.shadowOf(context.packageManager).setSystemFeature("android.software.leanback", true)
        val host = compose.runOnUiThread {
            Robolectric.buildActivity(ComponentActivity::class.java).setup().also { controller ->
                val activity = controller.get()
                val vm = ViewModelProvider(activity)[HomeViewModel::class.java]
                activity.setContent {
                    Box(Modifier.width(290.dp)) {
                        SofaDashboard(vm, LocalDateTime.of(2026, 1, 1, 9, 0), 110, 112,
                            false, ControlCenterFocus.Default, {}, {})
                    }
                }
                controller.windowFocusChanged(true)
            }
        }
        try {
            fun text(id: Int) = compose.onNodeWithText(context.getString(id))
            for (id in listOf(R.string.cc_network, R.string.cc_brightness, R.string.cc_clean,
                R.string.cc_icon_size, R.string.cc_shelf_size, R.string.sofa_free_ram, R.string.quick_recent,
                R.string.scene_title)) {
                text(id).assertIsDisplayed()
            }
            val title = text(R.string.cc_title).getUnclippedBoundsInRoot()
            val last = text(R.string.scene_title).getUnclippedBoundsInRoot()
            assertTrue("keep the controls compact above the shelf", last.bottom - title.top < 350.dp)
        } finally {
            compose.runOnUiThread { host.close() }
        }
    }
}
