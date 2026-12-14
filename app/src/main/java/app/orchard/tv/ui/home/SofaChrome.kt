package app.orchard.tv.ui.home

import android.net.TrafficStats
import android.os.Build
import android.os.SystemClock
import android.text.format.Formatter
import android.view.InputDevice
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Rect
import app.orchard.tv.ui.components.backdropLight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.orchard.tv.HomeViewModel
import app.orchard.tv.R
import app.orchard.tv.settings.ClockDisplay
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.system.Memory
import app.orchard.tv.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Only the home chrome sleeps. Wallpaper playback and the user's screensaver timer continue. */
@Composable
internal fun ImmersiveTimer(vm: HomeViewModel, canHide: () -> Boolean) {
    val allowed = canHide()
    val seconds = SofaSettings.idle
    val last = if (seconds > 0 && allowed) vm.lastInputAt else 0L
    LaunchedEffect(seconds, allowed, last) {
        vm.immersive = false
        if (!allowed || seconds == 0 || last == 0L) return@LaunchedEffect
        delay((last + seconds * 1000L - SystemClock.uptimeMillis()).coerceAtLeast(0L))
        if (vm.lastInputAt == last && vm.resumed && !vm.screensaverVisible) vm.immersive = true
    }
}

/** Judge the area under this label, not the theme or the average of the entire photograph. */
@Composable
internal fun brightCorner(image: ImageBitmap?, right: Boolean, large: Boolean = false): Boolean {
    val left = if (right) .66f else .04f
    val top = if (large) .15f else .025f
    return darkInkFor(image, Rect(left, top, left + .30f, if (large) .43f else .10f))
}

@Composable
internal fun darkInkFor(image: ImageBitmap?, region: Rect, fallback: Boolean = false): Boolean =
    remember(image, region, fallback) {
        image?.asAndroidBitmap()?.backdropLight(region)?.useDarkInk ?: fallback
    }

@Composable
internal fun StatusDetails(fg: Color, display: ClockDisplay) {
    val context = LocalContext.current
    val text = Type.Callout.copy(color = fg)
    if (display.detail(display.memory)) {
        var free by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(context) {
            while (true) {
                free = withContext(Dispatchers.IO) {
                    Memory.read(context)?.let { (total, available) ->
                        if (total > 0) (100L * available / total).toInt().coerceIn(0, 100) else null
                    }
                }
                delay(10_000)
            }
        }
        free?.let { BasicText(stringResource(R.string.sofa_free, it), style = text, maxLines = 1) }
    }
    if (display.detail(display.speed)) {
        var rate by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(context) {
            fun received() = runCatching { TrafficStats.getTotalRxBytes() }.getOrDefault(-1L)
            var previous = received()
            var then = SystemClock.elapsedRealtime()
            while (previous >= 0L) {
                delay(2500)
                val current = received()
                val now = SystemClock.elapsedRealtime()
                rate = if (current >= previous && now > then)
                    Formatter.formatShortFileSize(context, (current - previous) * 1000 / (now - then)) else null
                previous = current
                then = now
            }
        }
        rate?.let { BasicText(stringResource(R.string.sofa_rate, it), style = text, maxLines = 1) }
    }
    if (display.detail(display.accessories) && Build.VERSION.SDK_INT >= 31) {
        var battery by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(Unit) {
            while (true) {
                battery = withContext(Dispatchers.IO) {
                    runCatching {
                        InputDevice.getDeviceIds().asSequence().firstNotNullOfOrNull { id ->
                            val device = InputDevice.getDevice(id) ?: return@firstNotNullOfOrNull null
                            if (device.isVirtual) return@firstNotNullOfOrNull null
                            device.batteryState.takeIf { it.isPresent && it.capacity in 0f..1f }
                                ?.let { (it.capacity * 100).roundToInt() }
                        }
                    }.getOrNull()
                }
                delay(60_000)
            }
        }
        battery?.let { BasicText(stringResource(R.string.sofa_bat_value, it), style = text, maxLines = 1) }
    }
}
