package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.ui.components.baked
import app.orchard.tv.ui.components.frozen
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The tinted glass goes behind a separate app mark, never across an opaque banner. */
internal fun focusGlass(style: FocusStyle, box: Rect): Brush? {
    val colors = when (style) {
        FocusStyle.FrostBloom -> listOf(Color(0xB0205598), Color(0xAB061938), Color(0xBC124682))
        FocusStyle.Lantern -> listOf(Color(0xB59C4111), Color(0xCE762B01), Color(0xD5DE7210))
        FocusStyle.Ruby -> listOf(Color(0xAA780D27), Color(0xB0391322), Color(0x97A60C37))
        FocusStyle.Aqua -> listOf(Color(0xAA1672AC), Color(0xB0112637), Color(0x970884AC))
        FocusStyle.Onyx -> listOf(Color(0xAA69492A), Color(0xB02B2020), Color(0x9795663C))
        FocusStyle.Tide -> listOf(Color(0xAA455E77), Color(0xB01F2A39), Color(0x974D6982))
        FocusStyle.Wisteria -> listOf(Color(0xAA622B8E), Color(0xB030213F), Color(0x9769399A))
        FocusStyle.Ginkgo -> listOf(Color(0xAA804409), Color(0xB0392412), Color(0x979E550C))
        FocusStyle.Clasp -> listOf(Color(0x8849DFFF), Color(0x771987F6), Color(0x9900C9FA))
        FocusStyle.Pulse -> listOf(Color(0xAA00FFF9), Color(0x8A09B6D6), Color(0x991CEBF1))
        else -> return null
    }
    return Brush.verticalGradient(colors, box.top, box.bottom)
}

/**
 * ShelfAtlas supplies a transparent, unscaled edge with the actual crystals or scrolls.
 * Fit it once when the focus cache changes size. Animation reuses the single finished image.
 */
internal class FocusOrnament(
    resources: Resources, style: FocusStyle, icon: IconStyle, size: Size, dp: Float, unit: Float, weight: Int,
) {
    private val pad = ceil(FocusFrameOutset.value * unit).toInt()
    private val origin = Offset(-pad.toFloat(), -pad.toFloat())
    private val image = run {
        val id = style.ornament
        val source = baked(listOf("focus-source", id)) {
            BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false })
        }
        val w = size.width.roundToInt().coerceAtLeast(1)
        val h = size.height.roundToInt().coerceAtLeast(1)
        val lift = unit * 1.2f
        val halfW = w / 2f + lift
        val halfH = h / 2f + lift
        val radius = minOf(icon.cornerDp * dp + lift, halfW, halfH)
        val cut = style == FocusStyle.Onyx
        val oldRadius = style.sourceRadius
        val spread = (pad - lift) * (.5f + weight * .005f).coerceAtMost(1f)
        val points = FloatArray((COLS + 1) * (ROWS + 1) * 2)
        var index = 0
        for (row in 0..ROWS) {
            val y = source.height * (row.toFloat() / ROWS - .5f)
            val dy = 64f - abs(y)
            for (column in 0..COLS) {
                val x = source.width * (column.toFloat() / COLS - .5f)
                val dx = 92f - abs(x)
                // Shift the vertex along the corner diagonal. Straight portions stay straight,
                // even when the destination is a much wider TV banner.
                val old = inset(oldRadius, abs(dx - dy), cut)
                val u = (dx - old) * halfW / 92f
                val v = (dy - old) * halfH / 64f
                val target = if (cut) inset(halfH * .40f, abs(u - v), true)
                    else inset(radius, abs(u - v), icon == IconStyle.Obsidian)
                // Leave the transparent centre undisturbed, including on small chamfered tiles.
                val fade = ((.75f - maxOf(dx / 92f, dy / 64f)) * 3f).coerceIn(0f, 1f)
                val margin = pad - lift + target * fade
                val left = margin + fit(dx - old * fade, halfW / 92f, spread)
                val top = margin + fit(dy - old * fade, halfH / 64f, spread)
                points[index++] = if (x < 0) left else w + 2 * pad - left
                points[index++] = if (y < 0) top else h + 2 * pad - top
            }
        }
        val bitmap = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawBitmapMesh(source, COLS, ROWS, points, 0, null, 0, Paint(Paint.FILTER_BITMAP_FLAG))
        bitmap.frozen().asImageBitmap().apply { prepareToDraw() }
    }

    fun draw(scope: DrawScope, alpha: Float) = with(scope) {
        drawImage(image, topLeft = origin, alpha = alpha)
    }

    private companion object {
        const val COLS = 38
        const val ROWS = 30

        // Scale the inner surface with the icon, but keep its glow inside the allotted gap.
        fun fit(d: Float, scale: Float, spread: Float): Float {
            if (d >= 0f) return d * scale
            // Compress the weak tail more than the details immediately next to the rim.
            val t = -d / 22f
            return -spread * t * (1.32f - .32f * t)
        }

        /** Distance from a square corner to a round or chamfered corner on a 45° line. */
        fun inset(r: Float, delta: Float, bevel: Boolean): Float = when {
            delta >= r -> 0f
            bevel -> (r - delta) / 2f
            else -> r - (delta + sqrt(2f * r * r - delta * delta)) / 2f
        }
    }
}
