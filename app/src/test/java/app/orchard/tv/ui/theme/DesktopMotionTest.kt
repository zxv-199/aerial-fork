package app.orchard.tv.ui.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopMotionTest {
    @Test fun panelHandoffKeepsOneSetOfLabelsEvenWhenReversed() {
        for (step in -100..100) {
            val progress = step / 100f
            val control = Motion.controlAlpha(progress)
            val sheet = Motion.sheetAlpha(progress)
            assertEquals(0f, control * sheet, 0f)
            assertEquals(progress, control - sheet, 0f)
        }
        assertEquals(265, Motion.panelTiming(1f, -1f))
        assertEquals(265, Motion.panelTiming(-1f, 1f))
        assertEquals(60, Motion.panelTiming(.75f, 1f))
        assertEquals(0, Motion.panelTiming(-1f, -1f))
    }

    @Test fun anchorTracksTileAndClampsToScreen() {
        assertEquals(TransformOrigin.Center, folderPivot(null, 960f, 540f))
        assertEquals(TransformOrigin(.25f, .75f), folderPivot(Rect(210f, 390f, 270f, 420f), 960f, 540f))
        assertEquals(TransformOrigin(1f, 0f), folderPivot(Rect(950f, -60f, 1100f, 10f), 960f, 540f))
    }

    @Test fun repeatedInputKeepsSpeedOnlyTowardTheLatestDestination() {
        assertEquals(410f, directedVelocity(410f, 120f), 0f)
        assertEquals(-95f, directedVelocity(-95f, -3f), 0f)
        assertEquals(0f, directedVelocity(-95f, 3f), 0f)
        assertEquals(0f, directedVelocity(410f, 0f), 0f)
    }

    @Test fun heldScrollCatchesUpWithinBounds() {
        assertEquals(240f, scrollStiffness(100f, 100f), .01f)
        assertEquals(292f, scrollStiffness(200f, 100f), .01f)
        assertEquals(396f, scrollStiffness(10000f, 0f), .01f)
    }
}
