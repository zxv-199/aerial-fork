package app.orchard.tv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.ClockDisplay
import app.orchard.tv.settings.ClockSession
import app.orchard.tv.settings.ClockTravel
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
internal fun clockInk(image: ImageBitmap?, display: ClockDisplay): Boolean {
    val start = when {
        display.centered -> .35f
        display.right -> .66f
        else -> .04f
    }
    val left = (start + display.shiftX / 960f).coerceIn(0f, .70f)
    val height = if (display.large) .28f else .075f
    val top = ((if (display.large) .15f else .025f) + display.shiftY / 540f).coerceIn(0f, 1f - height)
    return darkInkFor(image, Rect(left, top, left + .30f, top + height))
}

/** The adjustment overlay uses Home's unscaled coordinates, including the real shelf clearance. */
internal fun Modifier.desktopClock(
    display: ClockDisplay, editor: ClockSession?, margin: Dp, homeTop: Dp, shelfTop: Dp,
    panelTop: Dp, statusWidth: Dp,
) = layout { child, constraints ->
    val width = constraints.maxWidth
    val inset = margin.roundToPx()
    val large = display.large
    val stacked = app.orchard.tv.settings.SkyStyle.of(display.style) != null
    val pillStart = width - (32.dp + statusWidth + 14.dp).roundToPx()
    val end = (if (large) width - inset else pillStart).coerceAtLeast(inset + 1)
    val top = if (large) homeTop.roundToPx() else 0
    val sample = editor != null && editor.adjusting == null
    val bottom = (if (sample) minOf(panelTop, shelfTop) else shelfTop).roundToPx().coerceAtLeast(top + 1)
    val block = child.measure(Constraints(
        maxWidth = if (large) end - inset else minOf(end - inset, 470.dp.roundToPx()),
        maxHeight = if (large || stacked) bottom - top else minOf(bottom, 60.dp.roundToPx()),
    ))
    val middle = ((width - block.width) / 2).coerceIn(inset, end - block.width)
    val x = when {
        display.centered -> middle
        display.right -> end - block.width
        else -> inset
    }
    val y = if (large) top else 33.dp.roundToPx() - block.height / 2
    val left = (if (large) 32.dp else 16.dp).roundToPx()
    val maxX = (if (large) width - left else end) - block.width
    val actualX = (x + display.shiftX.dp.roundToPx()).coerceIn(left, maxX)
    val minY = when {
        !large -> 3.dp
        actualX + block.width + 22.dp.roundToPx() > pillStart -> 72.dp
        else -> 28.dp
    }.roundToPx()
    val maxY = bottom - block.height
    val actualY = (y + display.shiftY.dp.roundToPx()).coerceIn(minOf(minY, maxY), maxY)
    if (editor != null && !sample) {
        fun offsets(from: Int, to: Int, origin: Int): IntRange {
            val low = ceil((from - origin) / density).toInt()
            return low..maxOf(low, floor((to - origin) / density).toInt())
        }
        val stops = listOf(inset, middle, end - block.width).map { ((it - x) / density).roundToInt() }
        editor.travel = ClockTravel(offsets(left, maxX, x), offsets(minY, maxY, y), stops)
    }
    layout(width, bottom) { block.place(actualX, actualY) }
}.fitClock()
