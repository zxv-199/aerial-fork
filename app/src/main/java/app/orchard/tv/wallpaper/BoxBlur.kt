package app.orchard.tv.wallpaper

/** Separable ARGB box blur, with edge replication and integer rounding after each pass. */
internal fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int) {
    val line = IntArray(maxOf(width, height))
    repeat(passes) {
        for (y in 0 until height) {
            blurLine(pixels, line, y * width, 1, width, radius)
        }
        for (x in 0 until width) {
            blurLine(pixels, line, x, width, height, radius)
        }
    }
}

private fun blurLine(pixels: IntArray, line: IntArray, start: Int, stride: Int, length: Int, radius: Int) {
    for (i in 0 until length) line[i] = pixels[start + i * stride]

    val count = radius * 2 + 1
    var alpha = 0
    var red = 0
    var green = 0
    var blue = 0
    for (k in -radius..radius) {
        val color = line[k.coerceIn(0, length - 1)]
        alpha += color ushr 24
        red += (color ushr 16) and 255
        green += (color ushr 8) and 255
        blue += color and 255
    }

    for (i in 0 until length) {
        pixels[start + i * stride] = ((alpha / count) shl 24) or ((red / count) shl 16) or
            ((green / count) shl 8) or (blue / count)
        val leaving = line[(i - radius).coerceAtLeast(0)]
        val entering = line[(i + radius + 1).coerceAtMost(length - 1)]
        alpha += (entering ushr 24) - (leaving ushr 24)
        red += ((entering ushr 16) and 255) - ((leaving ushr 16) and 255)
        green += ((entering ushr 8) and 255) - ((leaving ushr 8) and 255)
        blue += (entering and 255) - (leaving and 255)
    }
}
