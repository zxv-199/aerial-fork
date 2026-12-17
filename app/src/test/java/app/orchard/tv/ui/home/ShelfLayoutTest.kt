package app.orchard.tv.ui.home

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.PlateOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfLayoutTest {
    @Test fun sixTileFrameHeightsStayInTheirDesignBandsAt112Percent() {
        val slim = setOf(
            PlateOutline.Frost, PlateOutline.Aurora, PlateOutline.Chain, PlateOutline.Moon,
            PlateOutline.Sapphire, PlateOutline.Rose, PlateOutline.Onyx,
            PlateOutline.Orbit, PlateOutline.Nebula, PlateOutline.Manta, PlateOutline.Peacock,
            PlateOutline.Fan, PlateOutline.Magnolia, PlateOutline.Speedway, PlateOutline.Delft, PlateOutline.Koi, PlateOutline.Vinyl,
        )
        for (outline in PlateOutline.entries) {
            val grid = GridMetrics(960.dp, 540.dp, 6, false, false, false, 6, outline, selectedName = true)
            val plate = grid.shelfPlate
            val gap = PlateClearance(grid.clearanceH.value, grid.clearanceV.value)
            val edges = outline.outsets((plate.right - plate.left).value, gap, (plate.bottom - plate.top).value)
            val zoom = grid.shelfZoom(112)
            val height = zoom.y(plate.bottom + edges.bottom.dp) - zoom.y(plate.top - edges.top.dp)
            val pixels = height.value * 2f // 1080p reference display
            val target = when {
                outline.artwork.scene -> 265f..512f
                outline.artwork.rail != null -> 196f..216f
                outline == PlateOutline.Celadon -> 196f..216f
                outline == PlateOutline.Crane -> 220f..241f
                outline in slim -> 230f..250f
                else -> 250f..275f
            }
            assertTrue("$outline: $pixels px", pixels in target)
        }
    }

    @Test fun desktopSizeAndOutlineDetermineUsablePanelSpace() {
        for ((w, h) in listOf(960 to 540, 1024 to 576, 1120 to 540)) {
            for (outline in PlateOutline.entries) for (columns in 3..7) {
                val grid = GridMetrics(w.dp, h.dp, columns, false, true, true, columns, outline, true)
                val small = grid.panelScale(AerialSettings.SHELF_SIZE_MIN)
                val large = grid.panelScale(grid.shelfMax)
                assertTrue(large in .91f..small && small <= 1.025f)
                val limit = EditionPanelSpace * large
                val zoom = grid.shelfZoom(grid.shelfMax, limit)
                assertTrue(zoom.scale > 0 && zoom.y(grid.shelfPlate.top) >= limit - .01.dp)
                assertTrue(large * 916 <= w - 24)
            }
        }
    }

    @Test fun liveStudioKeepsTheEntireFrameBelowThePanelAtMaximumSize() {
        val limit = 336.dp
        for (outline in PlateOutline.entries) for (columns in 3..7) for (names in listOf(false, true)) {
            val grid = GridMetrics(960.dp, 540.dp, columns, names, true, true, columns, outline, !names)
            val edge = outline.outsets(grid.shelfPlate.right.value - grid.shelfPlate.left.value,
                PlateClearance(grid.clearanceH.value, grid.clearanceV.value), (grid.shelfPlate.bottom - grid.shelfPlate.top).value)
            val top = edge.top.dp
            val preview = grid.shelfZoom(grid.shelfMax, limit)
            assertTrue("$outline / $columns", preview.y(grid.shelfPlate.top - top) >= limit - .01.dp)
            assertTrue(preview.scale > 0f && preview.scale <= grid.shelfZoom(grid.shelfMax).scale)
            assertEquals(grid.shelfZoom(100).scale, grid.shelfZoom(100, 0.dp).scale, .001f)
        }
    }

    @Test fun openingTheGridDoesNotCreateANewRowMidFlight() {
        for (columns in 3..7) for (peek in listOf(false, true)) for (names in listOf(false, true)) {
            val grid = GridMetrics(960.dp, 540.dp, columns, names, peek, true, 120, PlateOutline.Frost)
            for (rows in listOf(0, 1, 2, 4, 20)) {
                val start = grid.nearbyRows(0.dp, rows)
                val first = grid.scrollFor(1, rows)
                assertTrue(start.count() <= 6)
                for (step in 0..20) {
                    val visible = grid.nearbyRows(first * (step / 20f), rows)
                    assertTrue(visible.all { it in start && it in 0 until rows })
                }
            }
            val end = grid.nearbyRows(grid.scrollFor(19, 20), 20)
            assertTrue(19 in end && 0 !in end && end.count() <= 8)
        }
    }

    @Test fun movingDownKeepsTheColumnUnlessTheLastRowEndsEarly() {
        for (columns in 3..7) {
            val grid = GridMetrics(960.dp, 540.dp, columns, false, false, false, columns, PlateOutline.Chain)
            for (count in 1..columns * 4) for (index in 0 until count) {
                val below = grid.nextRowIndex(index, count)
                when {
                    index + columns < count -> assertEquals(index + columns, below)
                    index / columns == (count - 1) / columns -> assertEquals(null, below)
                    else -> assertEquals(count - 1, below)
                }
            }
        }
    }

    @Test fun selectedCaptionClearsTheOuterFrameAndTheNextRow() {
        for (outline in PlateOutline.entries) for (columns in 3..7) for (peek in listOf(false, true)) {
            val grid = GridMetrics(960.dp, 540.dp, columns, plateNames = false, peek = peek,
                largeClock = true, topApps = columns, outline = outline, selectedName = true)
            assertEquals(0.dp, grid.firstGap)
            val plate = grid.shelfPlate
            for (percent in listOf(AerialSettings.SHELF_SIZE_MIN, 100, grid.shelfMax)) {
                val zoom = grid.shelfZoom(percent)
                val edge = zoom.y(plate.bottom + grid.bottomRoom)
                assertTrue("$outline at $percent", edge <= grid.captionTop - 3.99.dp)
            }
            val captionBottom = grid.captionTop + ShelfCaptionHeight
            val next = grid.slot(columns, onTop = true).y - grid.tileH * ((grid.iconMax / 100f - 1f) / 2)
            assertTrue(captionBottom <= 532.dp)
            if (peek) assertTrue(captionBottom < next)
        }
    }

    @Test fun largeGridIconsLeaveRoomForTheFocusedName() {
        for (columns in 3..7) {
            val grid = GridMetrics(960.dp, 540.dp, columns, false, true, true, columns, PlateOutline.Chain)
            for (percent in AerialSettings.APP_ICON_SIZE_MIN..grid.iconMax) {
                val scale = percent / 100f
                val zoom = tileFocusZoom(grid.tileW, grid.gap, scale)
                val occupied = grid.tileH * scale * (1f + zoom) / 2 + 34.dp + 4.dp * zoom
                assertTrue("$columns columns at $percent", occupied <= grid.pitchY)
            }
        }
    }

    @Test fun firstDownScrollsToTheGridWhetherOrNotTheNextRowPeeks() {
        for (columns in 3..7) for (peek in listOf(false, true)) for (names in listOf(false, true)) {
            val grid = GridMetrics(960.dp, 540.dp, columns, names, peek, true, columns, PlateOutline.Frost)
            val next = grid.slot(columns, onTop = false)
            assertEquals(0.dp, grid.scrollFor(0, 2))
            assertEquals(grid.restY.value, (next.y - grid.scrollFor(1, 2)).value, .001f)
            assertTrue(grid.scrollFor(1, 2) >= grid.collapse)
            if (peek) assertEquals(528f, grid.slot(columns, onTop = true).y.value, .001f)
        }
    }

    @Test fun smallCentredMarksGrowWithoutCroppingBannersOrMovingTheLogo() {
        val logo = Rect(.32f, .25f, .68f, .75f)
        val larger = logo.fitTileLogo()
        assertEquals(logo.center.x, larger.center.x, .0001f)
        assertEquals(logo.center.y, larger.center.y, .0001f)
        assertEquals(1.10f, larger.height / logo.height, .001f)
        assertEquals(larger.width / logo.width, larger.height / logo.height, .001f)
        for (fixed in listOf(Rect.Zero, Rect(0f, 0f, 1f, 1f), Rect(.1f, .2f, .4f, .8f))) {
            assertEquals(fixed, fixed.fitTileLogo())
        }
    }

    @Test fun evenSpacingCentresShortRowsAndKeepsTheLargestRingInsideTheOpening() {
        for (outline in PlateOutline.entries) for (columns in 3..7) for (count in 1..columns) {
            for (w in listOf(920, 960, 1024)) for (names in listOf(false, true)) {
                val grid = GridMetrics(w.dp, 540.dp, columns, names, true, true, count, outline)
                val plate = grid.shelfPlate
                val start = grid.shelfSlot(0).x + grid.shelfTileW / 2
                val end = grid.shelfSlot(count - 1).x + grid.shelfTileW / 2
                assertEquals(w + 2 * grid.shelfOffset.value, (start + end).value, .001f)
                val ring = tileRingScale(grid.shelfTileW, grid.shelfGap, grid.iconMax)
                val radius = (grid.shelfTileW / 2 + FocusFrameOutset) * ring
                assertTrue(start - radius >= plate.left + grid.clearanceH + grid.shelfOffset - .001.dp)
                assertTrue(end + radius <= plate.right - grid.clearanceH + grid.shelfOffset + .001.dp)
                if (count > 1) {
                    val pitch = grid.shelfSlot(1).x - grid.shelfSlot(0).x
                    assertTrue(pitch >= grid.shelfTileW + grid.shelfGap - .001.dp)
                    assertEquals((pitch * (count - 1)).value, (end - start).value, .001f)
                }
            }
        }
    }

    @Test fun rubyUsesSideRoomWithoutEnlargingTheTiles() {
        fun metrics(outline: PlateOutline) = GridMetrics(960.dp, 540.dp, 6, false, false, true, 6, outline)
        val ruby = metrics(PlateOutline.Ruby)
        assertEquals(metrics(PlateOutline.Frost).shelfTileW, ruby.shelfTileW)
        assertTrue(ruby.shelfPitch > (ruby.shelfTileW + ruby.shelfGap) * 1.05f)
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
        val frames = PlateOutline.entries
        assertEquals(44, frames.size)
        for (outline in frames) for (columns in 3..7) {
            for (names in listOf(false, true)) for (peek in listOf(false, true)) {
                val grid = GridMetrics(960.dp, 540.dp, columns, names, peek, true, columns, outline)
                val plate = grid.shelfPlate
                val room = plate.bottom - plate.top - grid.clearanceV * 2
                val focus = tileRingScale(grid.shelfTileW, grid.shelfGap, grid.iconMax)
                val ring = (grid.shelfTileH + FocusFrameOutset * 2) * focus
                assertEquals((ring + FocusLift + if (names) 28.dp else 0.dp).value, room.value, .001f)
                val center = grid.shelfSlot(0).y + grid.shelfTileH / 2
                assertEquals((plate.top + grid.clearanceV).value, (center - FocusLift - ring / 2).value, .001f)
                assertTrue(center + ring / 2 <= plate.bottom - grid.clearanceV + .001.dp)
                // AppTile places the 24 dp label 10 dp below the focused face.
                if (names) assertTrue(room >= ring / 2 + grid.shelfTileH * focus / 2 + 34.dp)

                val gap = PlateClearance(grid.clearanceH.value, grid.clearanceV.value)
                val (side, top, bottom) = requireNotNull(outline.outsets((plate.right - plate.left).value, gap, (plate.bottom - plate.top).value))
                assertTrue(side + gap.horizontal > 0f)
                assertTrue(top + gap.vertical > 0f && bottom + gap.vertical > 0f)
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
