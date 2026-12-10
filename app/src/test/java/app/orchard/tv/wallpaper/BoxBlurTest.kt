package app.orchard.tv.wallpaper

import java.util.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class BoxBlurTest {
    @Test
    fun matchesClampedKernelIncludingAlphaAndRepeatedRounding() {
        val random = Random(37)
        for ((width, height) in listOf(1 to 1, 1 to 11, 13 to 1, 3 to 5, 64 to 36, 180 to 320, 320 to 180)) {
            val input = IntArray(width * height) { random.nextInt() }
            for ((radius, passes) in listOf(0 to 1, 4 to 3, 7 to 3, 12 to 4)) {
                var expected = input.copyOf()
                repeat(passes) {
                    expected = referencePass(expected, width, height, radius, horizontal = true)
                    expected = referencePass(expected, width, height, radius, horizontal = false)
                }
                val actual = input.copyOf()
                boxBlur(actual, width, height, radius, passes)
                assertArrayEquals("width=$width height=$height radius=$radius passes=$passes", expected, actual)
            }
        }
    }

    private fun referencePass(src: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean): IntArray {
        val count = 2 * radius + 1
        return IntArray(src.size) { index ->
            val x = index % width
            val y = index / width
            var alpha = 0
            var red = 0
            var green = 0
            var blue = 0
            for (k in -radius..radius) {
                val sx = if (horizontal) (x + k).coerceIn(0, width - 1) else x
                val sy = if (horizontal) y else (y + k).coerceIn(0, height - 1)
                val color = src[sy * width + sx]
                alpha += color ushr 24
                red += (color ushr 16) and 255
                green += (color ushr 8) and 255
                blue += color and 255
            }
            ((alpha / count) shl 24) or ((red / count) shl 16) or
                ((green / count) shl 8) or (blue / count)
        }
    }
}
