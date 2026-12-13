package app.orchard.tv.ui.home

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class RimTrackTest {
    private val opening = Rect(.12f, .25f, .88f, .75f)

    @Test fun followsIrregularHighlightsAndIgnoresPaddingAndBrightFill() {
        val pixels = IntArray(36 * 24) { -1 }
        for (x in 0 until 32) for (y in 0 until 20) {
            val edge = if (x < 16) 1 else 3
            pixels[(y + 2) * 36 + x + 2] = when (y) {
                edge, 17 -> 0xffa0ecff.toInt()
                in 5..14 -> -1
                else -> 0x00ffffff
            }
        }
        val track = RimTrack(pixels, 32, 20, 2, opening, false)
        pixels.fill(0)
        assertEquals(1.5f / 20, track.y(.25f, false), .001f)
        assertEquals(3.5f / 20, track.y(.75f, false), .001f)
        assertEquals(17.5f / 20, track.y(.75f, true), .001f)
    }

    @Test fun crystalFollowsSeparateRailsEvenWithNoContrastInTheGlass() {
        val track = RimTrack(IntArray(40), 8, 5, 0, opening, true)
        for (x in listOf(0f, .5f, 1f)) {
            assertEquals(0f, track.y(x, false), 0f)
            assertEquals(1f, track.y(x, true), 0f)
        }
    }
}
