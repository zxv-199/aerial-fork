package app.orchard.tv.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.ui.components.DiagLayers
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.theme.directedVelocity
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal val ShelfCaptionHeight = 20.dp

/** A single spring follows the latest column. A wrap or a burst never queues a trip across the row. */
@Composable
internal fun rememberShelfTravel(focus: State<Int>, columns: Int, reduced: Boolean): () -> Float {
    if (reduced) return { 0f }
    val position = remember(focus, columns) { Animatable(-1f, visibilityThreshold = .002f) }
    LaunchedEffect(position) {
        var previous = -1
        snapshotFlow { focus.value.takeIf { it in 0 until columns } ?: -1 }.collect { column ->
            val slide = column >= 0 && previous >= 0 && abs(previous - column) == 1
            previous = column
            if (slide) launch(start = CoroutineStart.UNDISPATCHED) {
                position.animateTo(column.toFloat(), spring(dampingRatio = 1f, stiffness = 1950f),
                    initialVelocity = directedVelocity(position.velocity, column - position.value))
            }
            else position.snapTo(column.toFloat())
        }
    }
    return remember(position) {
        {
            val column = focus.value
            if (position.targetValue < 0f || abs(position.targetValue - column) > 1f) 0f
            else (position.value - column).coerceIn(-1f, 1f)
        }
    }
}

/** A single moving layer under the apps lights the glass and grazes the two rails. */
@Composable
internal fun ShelfAccent(
    grid: GridMetrics, zoom: ShelfZoom, focus: State<Int>, travel: () -> Float,
    label: (Int) -> String?, accent: Int, opacity: () -> Float,
) {
    val column = focus.value
    if (column !in 0 until grid.columns) return
    val tile = grid.shelfSlot(column)
    val center = zoom.x(tile.x + grid.shelfTileW / 2)
    val pitch = grid.shelfPitch * zoom.scale
    val plate = grid.shelfPlate
    val left = zoom.x(plate.left + grid.clearanceH)
    val top = zoom.y(plate.top + grid.clearanceV)
    val width = zoom.x(plate.right - grid.clearanceH) - left
    val height = zoom.y(plate.bottom - grid.clearanceV - grid.firstGap) - top
    if (!AerialSettings.lite && DiagLayers.shows("plate")) {
        val color = FocusInk.color(accent)
        val feather = height * .16f
        val span = height + feather * 2
        Box(Modifier.offset(left - pitch * .35f, top - feather).size(width + pitch * .7f, span).clipToBounds()) {
            Spacer(
                Modifier.size(pitch * 1.55f, span)
                    .graphicsLayer {
                        // The gradients move as one, at native resolution. Keep their
                        // render target below 1 MiB, including on large UHD shelves.
                        compositingStrategy = if (size.width * size.height <= 256 * 1024)
                            CompositingStrategy.Offscreen else CompositingStrategy.Auto
                        translationX = (center - left).toPx() + pitch.toPx() * (travel() + .35f) - size.width / 2
                        alpha = opacity()
                    }
                    .drawWithCache {
                        val glow = Brush.radialGradient(
                            0f to color.copy(alpha = .2f), .68f to color.copy(alpha = .50f),
                            1f to color.copy(alpha = 0f), center = Offset(size.width / 2, size.height / 2),
                            radius = size.width / 2,
                        )
                        val bounce = Brush.radialGradient(
                            0f to Color.White.copy(.36f), .24f to color.copy(.26f), 1f to color.copy(0f),
                            center = Offset.Zero, radius = 1f,
                        )
                        val inset = feather.toPx()
                        onDrawBehind {
                            scale(1f, height.toPx() / size.width) { drawCircle(glow, radius = size.width / 2) }
                            fun glint(y: Float) = withTransform({
                                translate(size.width / 2, y)
                                scale(size.width * .41f, inset, Offset.Zero)
                            }) { drawCircle(bounce, 1f, Offset.Zero) }
                            glint(inset)
                            glint(size.height - inset)
                        }
                    },
            )
        }
    }
    val name = label(column)
    if (name != null && DiagLayers.shows("names")) {
        val screenWidth = zoom.x(plate.left) + zoom.x(plate.right)
        Box(
            Modifier.offset(y = grid.captionTop)
                .widthIn(max = 188.dp).height(ShelfCaptionHeight)
                .graphicsLayer {
                    translationX = (center.toPx() + pitch.toPx() * travel() - size.width / 2)
                        .coerceIn(10.dp.toPx(), screenWidth.toPx() - size.width - 10.dp.toPx())
                    alpha = opacity()
                }
                .background(Color(0xB8151926), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(name, style = Type.Callout.copy(color = Color.White),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
