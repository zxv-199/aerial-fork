package app.orchard.tv.ui.components

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Whether controls composed under this provider may take the focus. A panel kept composed but
 * out of sight (the wallpaper sheet, warmed so its first opening is not its first draw) sets it
 * false, so Home's focus search never lands on a control no one can see.
 */
val LocalControlsFocusable = androidx.compose.runtime.compositionLocalOf { true }

fun KeyEvent.isSelect(): Boolean = when (nativeKeyEvent.keyCode) {
    NativeKeyEvent.KEYCODE_DPAD_CENTER, NativeKeyEvent.KEYCODE_ENTER, NativeKeyEvent.KEYCODE_NUMPAD_ENTER,
    NativeKeyEvent.KEYCODE_BUTTON_A, NativeKeyEvent.KEYCODE_BUTTON_SELECT -> true
    else -> false
}

class PressState {
    var focused by mutableStateOf(false)
    var pressed by mutableStateOf(false)

    /** The press under way came from the remote; a finger on the control must not end it. */
    internal var byKey = false
    internal var hold: Job? = null

    internal fun release() {
        hold?.cancel()
        hold = null
        pressed = false
        byKey = false
    }
}

/**
 * Takes taps that land on an overlay's panel, so they neither fall through to Home nor reach a
 * scrim around the panel that closes it.
 */
fun Modifier.consumeTaps(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/**
 * A tap here closes the overlay. Add it only while the overlay is up: an idle pointer handler
 * still takes every touch from Home beneath it.
 */
fun Modifier.dismissOnTap(onDismiss: () -> Unit): Modifier = pointerInput(Unit) { detectTapGestures { onDismiss() } }

/**
 * A focusable control for the remote. It fires on key up, and only for a press that began on it:
 * when a long press opens a menu, the key-up that ends that press must not also choose the menu's
 * first item.
 *
 * A tap (touch screen or mouse, issue #60) does the same: it focuses the control and fires when the
 * finger lifts. Touches already go only to the control they began on, and a drag that turns into a
 * scroll cancels the tap.
 */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    focusedScale: Float = 1.06f,
    onKey: ((KeyEvent) -> Boolean)? = null,
    /**
     * A finger held on the control (touch screen): the same as a held OK on the remote, as an app's
     * tile has it (issue #60). Null where a hold means nothing.
     */
    onLongPress: (() -> Unit)? = null,
    /**
     * What a screen reader says for this control (TalkBack, issue #1476). The texts inside are read
     * anyway; give it where the control shows only a glyph, or where the texts alone say too little.
     */
    label: String? = null,
    /** Optional remote hold. Controls with their own key handling keep the touch-only callback. */
    onLongSelect: (() -> Unit)? = null,
    content: @Composable BoxScope.(PressState) -> Unit,
) {
    val state = remember { PressState() }
    val ownRequester = remember { FocusRequester() }
    val requester = focusRequester ?: ownRequester
    val click by rememberUpdatedState(onClick)
    val holdScope = if (onLongSelect != null) rememberCoroutineScope() else null
    val holdMillis = if (onLongSelect != null) LocalViewConfiguration.current.longPressTimeoutMillis else 0L
    val touchHold = onLongPress ?: onLongSelect
    fun held() {
        if (!state.byKey || onLongSelect == null) return
        state.release()
        Sounds.select()
        onLongSelect()
    }
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = when {
            reduced -> 1f
            state.pressed -> if (state.focused) focusedScale * .955f else .955f
            state.focused -> focusedScale
            else -> 1f
        },
        animationSpec = if (state.pressed) tween(100, easing = Motion.EaseOut) else spring(dampingRatio = 1f, stiffness = 520f),
        label = "pressable-scale",
    )
    Box(
        modifier
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused && !state.focused) Sounds.focusMoved()
                state.focused = it.isFocused
                if (!it.isFocused) state.release()
            }
            .pointerInput(enabled, touchHold != null) {
                if (!enabled) return@pointerInput
                val held = touchHold
                detectTapGestures(
                    onPress = {
                        state.pressed = true
                        tryAwaitRelease()
                        if (!state.byKey) state.pressed = false
                    },
                    onTap = {
                        runCatching { requester.requestFocus() }
                        Sounds.select()
                        click()
                    },
                    // A held finger asks what a held OK asks; the lift that ends it is this
                    // control's, so it cannot also choose a menu's first row (as AppTile).
                    onLongPress = if (held == null) null else {
                        { _ ->
                            state.pressed = false
                            runCatching { requester.requestFocus() }
                            Sounds.select()
                            held()
                        }
                    },
                )
            }
            .onKeyEvent { e ->
                if (onKey?.invoke(e) == true) return@onKeyEvent true
                if (!e.isSelect()) return@onKeyEvent false
                when (e.type) {
                    KeyEventType.KeyDown -> {
                        val key = e.nativeKeyEvent
                        if (key.repeatCount == 0) {
                            state.hold?.cancel()
                            state.pressed = true
                            state.byKey = true
                            state.hold = holdScope?.launch {
                                delay(holdMillis)
                                held()
                            }
                        } else if (key.isLongPress || key.eventTime - key.downTime >= holdMillis) {
                            held()
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        val key = e.nativeKeyEvent
                        if (!key.isCanceled && key.eventTime - key.downTime >= holdMillis) held()
                        val was = state.pressed && state.byKey && !key.isCanceled
                        state.release()
                        if (was) {
                            Sounds.select()
                            onClick()
                        }
                        true
                    }
                    else -> false
                }
            }
            // One node for the screen reader: the texts inside merge into it, and its click is the
            // control's own (TalkBack's double tap, or OK sent as an accessibility action).
            .semantics(mergeDescendants = true) {
                role = Role.Button
                label?.let { contentDescription = it }
                if (!enabled) disabled()
                onClick { Sounds.select(); click(); true }
                if (onLongSelect != null) onLongClick { Sounds.select(); onLongSelect(); true }
            }
            .focusable(enabled && LocalControlsFocusable.current)
            // After the focusable: the bounds a scroll container brings into view are then the
            // card's own, not the 8% larger ones of the focus animation, which made a sheet or
            // list shift a few pixels with every move of focus and settle back.
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) { content(state) }
}
