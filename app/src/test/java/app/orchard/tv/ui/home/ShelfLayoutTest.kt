package app.orchard.tv.ui.home

import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.PlateOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfLayoutTest {
    @Test fun firstDownScrollsToTheGridWhetherOrNotTheNextRowPeeks() {
        for (columns in 3..7) for (peek in listOf(false, true)) for (names in listOf(false, true)) {
            val grid = GridMetrics(960.dp, 540.dp, columns, names, peek, true, columns, PlateOutline.WhaleTide)
            val next = grid.slot(columns, onTop = false)
            assertEquals(0.dp, grid.scrollFor(0, 2))
            assertEquals(grid.restY.value, (next.y - grid.scrollFor(1, 2)).value, .001f)
            assertTrue(grid.scrollFor(1, 2) >= grid.collapse)
            if (peek) assertEquals(528f, grid.slot(columns, onTop = true).y.value, .001f)
        }
    }

    @Test fun scaleLimitsKeepEveryColumnAndLeaveSpaceForTheWholeRing() {
        for (screenW in listOf(920, 960, 1024)) for (columns in 3..7) for (count in listOf(1, columns)) {
            for (outline in PlateOutline.entries) {
                val grid = GridMetrics(screenW.dp, 540.dp, columns, true, true, true, count, outline)
                val plate = grid.shelfPlate
                val zoom = grid.shelfZoom(grid.shelfMax)
                assertEquals(screenW.toFloat(), (zoom.x(plate.left) + zoom.x(plate.right)).value, .001f)
                assertTrue(zoom.x(plate.left) >= 9.99.dp)
                assertTrue(grid.shelfMax in 104..150)
                assertTrue(grid.iconMax in 101..150)
                assertEquals(grid.shelfMax / 100f, zoom.scale / grid.shelfZoom(100).scale, .0001f)
                assertEquals(zoom.scale, grid.shelfZoom(150).scale, .0001f)
                for (percent in 100..grid.iconMax) {
                    val width = grid.shelfTileW
                    val gap = grid.shelfGap
                    val scale = percent / 100f
                    val focused = scale * tileFocusZoom(width, gap, scale)
                    val occupied = width * scale / 2 + (width / 2 + FocusFrameOutset) * focused
                    assertTrue(occupied <= width + gap)
                    assertTrue(focused <= tileRingScale(width, gap, grid.iconMax) + .0001f)
                }
            }
        }
    }

    @Test fun colorfulFramesFitTheFocusRingAndLabelsAtBothZoomLimits() {
        val frames = PlateOutline.entries.filter { (it.artwork?.frameAspect ?: 0f) > 0f }
        assertEquals(6, frames.size)
        for (outline in frames) for (columns in 3..7) {
            val frame = requireNotNull(outline.artwork)
            for (names in listOf(false, true)) for (peek in listOf(false, true)) {
                val grid = GridMetrics(960.dp, 540.dp, columns, names, peek, true, columns, outline)
                val plate = grid.shelfPlate
                val room = plate.bottom - plate.top - grid.clearanceV * 2
                val focus = tileRingScale(grid.shelfTileW, grid.shelfGap, grid.iconMax)
                val ring = (grid.shelfTileH + FocusFrameOutset * 2) * focus
                assertEquals((ring + if (names) 28.dp else 0.dp).value, room.value, .001f)
                // AppTile places the 24 dp label 10 dp below the focused face.
                if (names) assertTrue(room >= ring / 2 + grid.shelfTileH * focus / 2 + 34.dp)

                val gap = PlateClearance(grid.clearanceH.value, grid.clearanceV.value)
                val (side, top, bottom) = frame.frameOutsets((plate.right - plate.left).value, gap)
                for (percent in listOf(AerialSettings.SHELF_SIZE_MIN, 98, grid.shelfMax)) {
                    val zoom = grid.shelfZoom(percent)
                    assertTrue(zoom.x(plate.left - side.dp) >= 9.99.dp)
                    assertTrue(zoom.x(plate.right + side.dp) <= 950.01.dp)
                    assertTrue(zoom.y(plate.top - top.dp) >= 231.99.dp)
                    assertEquals(510f, zoom.y(plate.bottom + bottom.dp).value, .001f)
                }
            }
        }
    }
}
