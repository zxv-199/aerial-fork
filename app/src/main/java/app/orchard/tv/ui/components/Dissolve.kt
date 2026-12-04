package app.orchard.tv.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The new content fades in over the old, which stays whole beneath it until it is covered.
 *
 * A Crossfade fades both at once: two opaque pictures at half each cover only three quarters of
 * the screen mid-way, and the black behind them shows through as a dip. Only for content that is
 * opaque and covers the same area, or the old would vanish in one frame at the end.
 */
@Composable
fun <T> Dissolve(
    targetState: T,
    durationMs: Int,
    easing: Easing,
    modifier: Modifier = Modifier,
    label: String = "dissolve",
    fadeFromNothing: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            // Fading in from nothing is not a cross-dissolve: there is no old picture to cover
            // the frame, so the glass under it shows through for the whole fade. Where the first
            // picture is what the window already has, it goes up whole and at once instead.
            if (!fadeFromNothing && initialState == null && targetState != null) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(tween(durationMs, easing = easing)) togetherWith ExitTransition.KeepUntilTransitionsFinished)
                    .using(null)
            }
        },
        label = label,
    ) { content(it) }
}
