package app.orchard.tv.ui.home

import android.graphics.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import app.orchard.tv.settings.*
import app.orchard.tv.settings.SkyStyle.*

/** One playhead for both surfaces. The menu, saver and unrelated clock/plate
 * combinations keep the regular, local clock painter. */
internal val SkyStyle.sceneMs get() = when (this) {
    Butterfly -> 16800
    Ruby -> 5400
    Moon -> 4800
    Whale -> 6700
    Grove -> 18400
    Transit -> 6200
    Hanabi -> 8100
    Dragons -> 5600
    Koi -> 11300
    Vinyl -> 8000
    else -> 0
}

@Composable
internal fun rememberThemeScene(
    display: ClockDisplay, outline: PlateOutline, minute: Int, enabled: Boolean, metrics: GridMetrics, count: Int,
): ThemeScene? {
    if (!enabled || !display.on || !AerialSettings.themeLink || AerialSettings.clockMotion == SkyMotion.Off) return null
    val sky = SkyStyle.of(display.style)?.takeIf { it.outline == outline && it.sceneMs > 0 } ?: return null
    val resources = LocalContext.current.resources
    val mode = AerialSettings.clockMotion
    // A continuous butterfly makes two short circuits of the dial between visits.
    val laps = if (mode == SkyMotion.Continuous && sky == Butterfly) 2 else 1
    val phase = skyPhase(minute, sky, { true }, mode, sky.sceneMs * laps)
    return remember(sky, phase, resources, count, metrics, laps) {
        val span = metrics.shelfPlate.right - metrics.shelfPlate.left
        val positions = FloatArray(count) {
            (metrics.shelfSlot(it).x + metrics.shelfTileW / 2 - metrics.shelfPlate.left) / span
        }
        ThemeScene(SkyCraft(resources, sky), phase, laps, positions)
    }
}

internal class ThemeScene(
    val art: SkyCraft, val phase: State<Float>, val laps: Int, val slots: FloatArray,
) : DialLight(art.sky) {
    private var clock: LayoutCoordinates? = null
    private var shelf: LayoutCoordinates? = null
    var face by mutableStateOf(Rect.Zero)
        private set

    fun locateClock(coordinates: LayoutCoordinates) { clock = coordinates; measure() }
    fun locateShelf(coordinates: LayoutCoordinates) { shelf = coordinates; measure() }
    fun detach() {
        shelf = null
        face = Rect.Zero
    }

    internal fun place(bounds: Rect) { face = bounds }

    private fun measure() {
        val from = clock?.takeIf { it.isAttached } ?: return
        val to = shelf?.takeIf { it.isAttached } ?: return
        place(to.localBoundingBoxOf(from, clipBounds = false))
    }

    fun dial(c: Canvas, painter: LayeredDial) {
        val t = phase.value
        when {
            t <= 0f || t >= 1f -> painter.drawAccent(c, 0f)
            sky == Butterfly && t * laps < 1f && !face.isEmpty -> with(c) {
                // Leave the colon legible while the two actual wings are over the wallpaper.
                for (i in 0..1) {
                    val y = 27f + i * 22f
                    drawCircle(142f, y, 3.1f, ink(sky.edge, .95f))
                    spark(142f, y, 4.6f)
                }
            }
            sky == Butterfly && laps == 2 && t > .5f -> painter.drawAccent(c, (t * 4f) % 1f)
            sky == Transit -> painter.drawAccent(c, ((t - .48f) / .52f).coerceIn(0f, 1f))
            sky == Grove -> painter.drawAccent(c, t * 3 % 1f)
            sky == Hanabi -> painter.drawAccent(c, t * 2 % 1f)
            else -> painter.drawAccent(c, t * laps % 1f)
        }
    }
}

@Composable
internal fun SceneLayer(actor: SceneActor, opacity: () -> Float) {
    val scene = actor.scene
    DisposableEffect(scene) { onDispose { scene.detach() } }
    Spacer(
        Modifier.fillMaxSize().onGloballyPositioned(scene::locateShelf)
            .graphicsLayer { alpha = opacity() }
            .drawBehind { actor.paint(drawContext.canvas.nativeCanvas) },
    )
}
