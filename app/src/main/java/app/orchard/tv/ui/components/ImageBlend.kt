package app.orchard.tv.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion

/** At most two decoded frames participate, even if the remote is held down. */
internal class ImageBlend<T : Any>(initial: T?) {
    var current by mutableStateOf(initial)
        private set
    var previous by mutableStateOf<T?>(null)
        private set
    private val fade = Animatable(1f)
    private var start by mutableStateOf(0f)
    val progress: Float get() = if (previous == null) 1f else start + (1f - start) * fade.value

    fun settle(next: T?) {
        previous = null
        current = next
    }

    suspend fun show(next: T?, duration: Int) {
        if (next === current && previous == null) return
        val old = current
        val t = progress
        val reverse = previous != null && next === previous
        if (next == null || old == null || duration == 0 || next === old) {
            settle(next)
            return
        }
        // A reversal reuses the exact two images. For a third choice keep the dominant one.
        fade.snapTo(0f)
        previous = if (reverse || t >= .5f) old else previous
        current = next
        start = if (reverse) 1f - t else 0f
        fade.animateTo(1f, tween((duration * (1f - start)).toInt().coerceAtLeast(1), easing = Motion.Glide))
        previous = null
    }
}

@Composable
internal fun <T : Any> rememberImageBlend(frame: T?, duration: Int = Motion.WallpaperMs): ImageBlend<T> {
    val blend = remember { ImageBlend(frame) }
    val reduced = LocalReducedMotion.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(frame)
    DisposableEffect(lifecycle, blend) {
        // A paused frame clock cannot finish the fade. Drop its outgoing full-size image now.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) blend.settle(latest)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(frame, reduced, lifecycle) {
        val visible = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        blend.show(frame, if (reduced || !visible) 0 else duration)
    }
    return blend
}

/** Source-over composition must keep total opacity fixed while the film is fading too. */
internal fun underAlpha(opacity: Float, progress: Float): Float {
    val uncovered = 1f - opacity * progress
    return if (uncovered <= 0f) 0f else (opacity * (1f - progress) / uncovered).coerceIn(0f, 1f)
}
