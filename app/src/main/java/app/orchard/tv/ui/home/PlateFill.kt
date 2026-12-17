package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import app.orchard.tv.settings.Finish
import app.orchard.tv.settings.PlateMaterial
import app.orchard.tv.ui.components.backdropLight
import kotlin.math.roundToInt
import kotlin.math.sin

/** An existing wallpaper image positioned in the same screen space as HomeBackground. */
internal class PlateSample(
    val bitmap: Bitmap, val screen: IntSize, val shelf: Rect, val moving: Boolean = false,
) {
    val light = bitmap.backdropLight(Rect(shelf.left / screen.width, shelf.top / screen.height,
        shelf.right / screen.width, shelf.bottom / screen.height))
}

/** Composite the combined coats onto the existing swatch or custom-opacity shelf mask. */
internal fun paintPlateFill(
    canvas: Canvas,
    surface: RectF,
    body: RectF,
    material: PlateMaterial,
    sample: PlateSample?,
    finish: Finish = Finish(),
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    paint.alpha = (255 * finish.opacity + 50) / 100
    val layer = canvas.saveLayer(surface, paint)
    paintPlateSurface(canvas, surface, body, material, sample, finish)
    canvas.restoreToCount(layer)
}

/** Paint into an empty surface. Apply opacity once with the coverage mask after all coats. */
internal fun paintPlateSurface(
    canvas: Canvas, surface: RectF, body: RectF, material: PlateMaterial, sample: PlateSample?, finish: Finish,
    sampleBody: RectF = body,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val frost = (material.frost * finish.frost / 100f + (finish.frost - 100).coerceAtLeast(0) / 100f).coerceIn(0f, 1f)
    if (sample != null && !sample.moving && frost > 0f) {
        paint.shader = backdropShader(sample, sampleBody)
        paint.alpha = (255 * frost).roundToInt()
        canvas.drawRect(surface, paint)
    }

    val colors = material.colors.map { it.toArgb() }.toIntArray()
    paint.shader = if (material.horizontalGradient) {
        LinearGradient(body.left, 0f, body.right, 0f, colors, null, Shader.TileMode.CLAMP)
    } else {
        LinearGradient(0f, body.top, 0f, body.bottom, colors, null, Shader.TileMode.CLAMP)
    }
    paint.alpha = material.opacity
    canvas.drawRect(surface, paint)
    drawInclusions(canvas, surface, body, material, paint)

    if (finish.blend > 0) {
        paint.shader = finish.tintGradient(body)
        paint.alpha = 255 * finish.blend / 100
        canvas.drawRect(surface, paint)
    }
}

internal fun Finish.tintGradient(body: RectF): LinearGradient {
    fun tint(offset: Int) = Color.HSVToColor(floatArrayOf((hue + offset) % 360f, .72f, 1f))
    return LinearGradient(body.left, body.top, body.right, body.bottom,
        intArrayOf(tint(0), tint(36), tint(82)), null, Shader.TileMode.CLAMP)
}

/** Pigment and specks live in the material band, clipped by the actual inside edge of each rim. */
private fun drawInclusions(canvas: Canvas, bounds: RectF, body: RectF, material: PlateMaterial, paint: Paint) {
    val w = body.width()
    val h = body.height()
    val unit = minOf(w / 1060f, h / 140f)
    paint.alpha = 255
    fun glow(u: Float, v: Float, rx: Float, ry: Float, color: Int, slope: Float = 0f) {
        canvas.save()
        canvas.translate(body.left + u * w, body.top + v * h)
        if (slope != 0f) canvas.skew(0f, slope * h / w)
        canvas.scale(rx * w, ry * h)
        paint.shader = RadialGradient(0f, 0f, 1f, color, color and 0xffffff, Shader.TileMode.CLAMP)
        canvas.drawRect(-1f, -1f, 1f, 1f, paint)
        canvas.restore()
    }
    // Slope is measured in shelf heights per shelf width. Reflections keep their angle
    // relative to the opening, regardless of how the launcher fits the icon row.
    fun silk(color: Int, light: Int, slope: Float) {
        for (i in 0..3) {
            val u = .07f + i * .28f
            val v = if (i % 2 == 0) .17f else .88f
            glow(u, v, .19f, .21f, color, slope)
            glow(u + .035f, v + .05f, .11f, .021f, light, slope)
        }
    }
    // Static flecks are baked into the material once. Keep the centre quiet behind the logos.
    fun flecks(count: Int, rgb: Int, spread: Float) {
        val rng = kotlin.random.Random(material.id)
        paint.shader = null
        repeat(count) { i ->
            val x = bounds.left + bounds.width() * rng.nextFloat()
            val depth = rng.nextFloat()
            val v = spread * depth * depth
            val y = if (i % 5 == 0) body.top + h * v else body.bottom - h * v
            paint.color = (rng.nextInt(35, 183) shl 24) or rgb
            canvas.drawCircle(x, y, unit * (.27f + rng.nextFloat() * .83f), paint)
        }
    }
    when (material) {
        PlateMaterial.Eventide, PlateMaterial.Solstice -> {
            glow(.24f, .86f, .43f, .25f, 0x87FF921C.toInt(), -.17f)
            glow(.79f, .82f, .42f, .19f, 0x9600B3FE.toInt(), .23f)
            glow(.51f, .91f, .13f, .03f, 0xCCFFE7AC.toInt())
        }
        PlateMaterial.Abyss, PlateMaterial.Alpenglow, PlateMaterial.Fireflies -> {
            for (i in 0..8) glow(i / 8f, .73f, .041f, .37f, 0x4544FFE3, (i - 4) * 1.7f)
            glow(.41f, .94f, .58f, .031f, 0x8CCFFFFF.toInt())
            if (material == PlateMaterial.Fireflies) flecks(85, 0xE4FF79, .37f)
        }
        PlateMaterial.Cinder, PlateMaterial.Vermilion -> {
            silk(0x45FF3209, 0xA4FFAB38.toInt(), -.67f)
            flecks(114, 0xFFB363, .32f)
        }
        PlateMaterial.Wormhole, PlateMaterial.Afterglow -> {
            glow(.37f, .88f, .48f, .04f, 0xC782CFFF.toInt())
            glow(.75f, .22f, .46f, .17f, 0x72FD61EB, -.32f)
        }
        PlateMaterial.Cryolite -> {
            silk(0x5CD9F0FF, 0x99DCFFFF.toInt(), -3.8f)
            flecks(174, 0xD4F4FF, .44f)
        }
        PlateMaterial.Alloy -> {
            glow(.1f, .10f, .22f, .65f, 0x58FFF0F3)
            glow(.9f, .10f, .22f, .65f, 0x58FFF0F3)
            glow(.5f, .97f, .54f, .47f, 0x5694BEFF)
        }
        PlateMaterial.Bisque -> {
            glow(.5f, .05f, .47f, .36f, 0x70FFFFFD)
            glow(.5f, .95f, .44f, .45f, 0x8CFFF6D7.toInt())
            glow(.08f, .7f, .3f, .55f, 0x5C74FFC7)
            glow(.92f, .7f, .3f, .55f, 0x5C74FFC7)
        }
        PlateMaterial.Palladium -> {
            glow(.16f, .3f, .24f, .82f, 0x80FFEFDF.toInt(), -2.5f)
            glow(.78f, .2f, .22f, .81f, 0x80FFFFFF.toInt(), -2.5f)
        }
        PlateMaterial.Ion -> {
            glow(.44f, .9f, .4f, .6f, 0x8832FFFE.toInt())
            glow(.93f, .12f, .64f, .36f, 0x7B1680FE)
        }
        PlateMaterial.Snow -> {
            glow(.5f, 0f, .55f, .45f, 0x6855BDFF)
            glow(.5f, 1f, .58f, .52f, 0x604DA9FF)
        }
        PlateMaterial.Merlot -> {
            glow(.5f, 1.08f, .34f, .36f, 0x9DCC320A.toInt())
            glow(.5f, 0f, .56f, .38f, 0x72A0190D)
            return
        }
        PlateMaterial.Polar -> {
            glow(.22f, .92f, .36f, .55f, 0x8913E4B8.toInt())
            glow(.85f, .08f, .26f, .59f, 0x9A974BFF.toInt())
            // Tilt translucent shafts of light. A soft falloff keeps them continuous on 4K.
            repeat(26) { i ->
                val x = body.left + w * ((i % 7) * .173f + (i / 7) * .021f)
                val y = body.top + h * (.3f + .17f * sin(i * 1.8f))
                val hue = if (i % 4 == 0) 0x378666FF else 0x243CFFD6
                canvas.save()
                canvas.translate(x, y)
                canvas.skew(-.46f, 0f)
                canvas.scale(w * (.015f + .008f * (i % 3)), h * .7f)
                paint.shader = RadialGradient(0f, 0f, 1f, hue, hue and 0x00ffffff, Shader.TileMode.CLAMP)
                canvas.drawRect(-1f, -1f, 1f, 1f, paint)
                canvas.restore()
            }
        }
        PlateMaterial.Garnet -> silk(0x57EB0040, 0x99FF1743.toInt(), -2.6f)
        PlateMaterial.Bronze -> silk(0x5CDFA474, 0xBAFFC585.toInt(), -2.5f)
        PlateMaterial.Honey -> {
            silk(0x53FF9920, 0x7EFFBA37, -1.4f)
            glow(.75f, .05f, .27f, .11f, 0x62FF9E16)
            glow(.2f, .94f, .26f, .1f, 0x6EFFB029)
        }
        PlateMaterial.Lagoon -> {
            glow(.5f, .99f, .69f, .33f, 0x7900C7FF)
            for (i in 0..9) {
                val u = i / 9f
                val v = .94f - .18f * sin(3.4f + i * 1.72f)
                val slope = (if (i % 2 == 0) 1f else -1f) * (1.5f + i % 4)
                glow(u, v, .135f, .12f, 0x4C21D6FE, slope)
                glow(u, v, .132f, .019f, 0x99C6FAFF.toInt(), slope)
                glow(1f - u, 1f - v, .12f, .054f, 0x3325C5FF, -slope)
            }
        }
        PlateMaterial.Moonstone -> {
            for (i in 0..5) {
                val hue = if (i % 2 == 0) 0x7352F5FF else 0x67C477FF
                glow(i / 5f, .94f, .19f, .1f, hue, if (i % 2 == 0) 1.1f else -1.1f)
                glow(1f - i / 5f, .02f, .15f, .14f, hue)
            }
        }
        PlateMaterial.Amethyst -> {
            glow(.5f, .96f, .68f, .34f, 0x718239BC)
            for (i in 0..4) {
                val u = .2f * i
                val slope = if (i % 2 == 0) 1.3f else -1.3f
                glow(u, .87f, .24f, .064f, 0x65BA73FF, slope)
                glow(1f - u, .06f, .19f, .05f, 0x3F896CCC, -slope)
            }
        }
        PlateMaterial.Stardust -> {
            glow(.22f, .92f, .28f, .21f, 0x762887D6, -.96f)
            glow(.72f, .77f, .35f, .26f, 0x64125CB0, -.9f)
            glow(.45f, .01f, .55f, .13f, 0x7057D6FF)
            flecks(290, 0xBBE8FF, .74f)
        }
        PlateMaterial.Cosmos -> {
            glow(.82f, .01f, .45f, .34f, 0x70FF843F, -.46f)
            glow(.1f, .93f, .36f, .4f, 0x733966FF, .7f)
            for (i in 0..15) {
                val u = i / 15f
                val v = .84f + .10f * sin(1.72f * i)
                val slope = 1.55f * kotlin.math.cos(1.72f * i)
                glow(u, v, .13f, .19f, 0x55B62BB3, slope)
                glow(u, v, .09f, .042f, 0x67F75CA1, slope)
            }
            flecks(180, 0xFFD1E8, .37f)
        }
        PlateMaterial.Lacquer -> {
            glow(.57f, .12f, .55f, .48f, 0x42EC846E, -.35f)
            glow(.35f, .98f, .54f, .36f, 0x78CB1027, -.7f)
            glow(.73f, 1.04f, .31f, .29f, 0x78E23527, -.96f)
        }
        PlateMaterial.Ripple -> {
            glow(.5f, 1f, .72f, .36f, 0x8200C8B6.toInt())
            for (i in 0..10) {
                val u = i / 10f
                val slope = if (i % 2 == 0) 1.1f else -1.4f
                glow(u, .97f, .13f, .1f, 0x5500FFD2, slope)
                glow(u, .98f, .13f, .02f, 0x77AAFFF3, slope)
            }
        }
        PlateMaterial.Plankton -> {
            glow(.14f, .94f, .29f, .21f, 0x980073EC.toInt())
            glow(.69f, .95f, .24f, .14f, 0x8230B5FF.toInt())
            glow(.91f, 1f, .23f, .25f, 0x9F20EFC7.toInt())
            flecks(410, 0x62E6FF, .13f)
        }
        PlateMaterial.Beryl -> {
            glow(.17f, .14f, .33f, .28f, 0x5700C2A8, .59f)
            glow(.81f, .88f, .34f, .21f, 0x6200AD88, -.84f)
            glow(.48f, 1f, .3f, .21f, 0x60A5D654)
        }
        PlateMaterial.Champagne -> {
            silk(0x60F6A362, 0x99FFDD9B.toInt(), -1.35f)
            flecks(180, 0xFFE499, .26f)
        }
        PlateMaterial.Nacre -> {
            glow(.22f, .22f, .47f, .38f, 0x64FDEED9, 1.6f)
            glow(.75f, .78f, .4f, .47f, 0x659DE9DB, 1.65f)
            silk(0x2CE197AF, 0x53FFF4E6, 1.5f)
        }
        PlateMaterial.Ultraviolet -> {
            glow(.12f, .9f, .38f, .18f, 0xBD00F5FF.toInt(), -.18f)
            glow(.89f, .13f, .35f, .2f, 0xBDFF1282.toInt(), -.18f)
            glow(.5f, .96f, .32f, .06f, 0x9D8139FF.toInt())
        }
        PlateMaterial.Cobalt -> {
            glow(.5f, .03f, .6f, .51f, 0xA6FBFFFF.toInt())
            glow(.4f, .91f, .52f, .16f, 0x861453A8.toInt(), .21f)
            flecks(135, 0xFFFFFF, .15f)
        }
        PlateMaterial.Lotus -> {
            glow(.3f, .17f, .4f, .29f, 0x735DFAB1, -.72f)
            glow(.76f, .94f, .33f, .17f, 0x70FAAB44, .34f)
            flecks(230, 0x87FDF6, .36f)
        }
        PlateMaterial.Mahogany, PlateMaterial.Linen, PlateMaterial.Obsidian -> {
            val wood = material == PlateMaterial.Mahogany
            val linen = material == PlateMaterial.Linen
            glow(.38f, .36f, .27f, 1.2f, if (wood) 0x48FF9D50 else 0x33FFF4E2, -2f)
            paint.shader = null
            val rng = kotlin.random.Random(material.id)
            val strokes = (bounds.height() / unit.coerceAtLeast(1f)).toInt()
            val grain = android.graphics.Path()
            repeat(strokes) { i ->
                val y = bounds.height() * i / strokes
                paint.color = if (i % 2 == 0) 0x19FFF5CE else 0x260A0811
                paint.strokeWidth = unit * (.4f + rng.nextFloat() * .7f)
                paint.style = Paint.Style.STROKE
                if (wood) {
                    val knot = sin(i * .08f) * h * .12f
                    grain.rewind()
                    grain.moveTo(0f, y)
                    grain.cubicTo(.32f * w, y + knot, .61f * w, y - 2 * knot, bounds.right, y + knot)
                    canvas.drawPath(grain, paint)
                } else {
                    val x = rng.nextFloat() * w
                    canvas.drawLine(if (linen) 0f else x - .6f * w, y, if (linen) bounds.right else x + .6f * w, y, paint)
                }
            }
            if (linen) {
                paint.color = 0x30FFF1DD
                for (x in 0..bounds.width().toInt() step maxOf(2, (2.5f * unit).toInt()))
                    canvas.drawLine(x.toFloat(), 0f, x.toFloat(), bounds.bottom, paint)
            }
            paint.style = Paint.Style.FILL
        }
        PlateMaterial.Quartz -> {
            glow(.35f, .05f, .58f, .15f, 0x89F7FFFF.toInt())
            glow(.68f, .96f, .39f, .09f, 0x7AC4FCFF)
        }
        PlateMaterial.Petrol -> {
            silk(0x4DD864EC, 0x73B9FFDA, 1.67f)
            glow(.74f, .13f, .36f, .24f, 0x68FFF09D, -1.05f)
        }
        PlateMaterial.Sorbet -> {
            glow(.32f, .82f, .42f, .62f, 0x7CFA4264)
            glow(.59f, .27f, .39f, .46f, 0x74FFDE9E)
        }
        PlateMaterial.Rain -> {
            glow(.32f, .92f, .48f, .49f, 0x4B84D3FF)
            val rng = kotlin.random.Random(material.id)
            paint.shader = null
            repeat(105) {
                val x = rng.nextFloat() * bounds.width()
                val y = rng.nextFloat() * bounds.height()
                val r = unit * (.8f + 3.3f * rng.nextFloat())
                paint.color = 0x49092139
                canvas.drawCircle(x, y, r, paint)
                paint.color = 0x8DFCFFFF.toInt()
                canvas.drawCircle(x - r * .23f, y - r * .31f, r * .31f, paint)
            }
        }
        PlateMaterial.Dew -> {
            glow(.27f, .02f, .52f, .13f, 0x76FFFFFF)
            glow(.78f, .98f, .39f, .1f, 0x6969EFFF)
        }
        PlateMaterial.Porcelain -> {
            glow(.37f, .28f, .44f, .69f, 0x78FFFBEC, -.62f)
            glow(.7f, .96f, .37f, .45f, 0x44339C9E)
        }
        PlateMaterial.Sundown -> {
            glow(.49f, .87f, .42f, .38f, 0x9CFFDB84.toInt(), -.42f)
            glow(.34f, .13f, .44f, .56f, 0x708651B4)
        }
        PlateMaterial.Ink -> {
            glow(.36f, .1f, .58f, .28f, 0x4456ACBF, -.73f)
            glow(.75f, .96f, .35f, .11f, 0x5B9BADCE, -.73f)
        }
        PlateMaterial.Iris -> {
            silk(0x4844FFF9, 0x65FFEBFA, -1.28f)
            glow(.7f, .34f, .39f, .54f, 0x62FFB0E5, -1.28f)
        }
        PlateMaterial.Whisky -> {
            glow(.65f, .82f, .44f, .49f, 0x68F39630, -.55f)
            glow(.12f, .03f, .31f, .16f, 0x88FFCD72.toInt())
            flecks(270, 0xFFCF7C, .31f)
        }
        PlateMaterial.Clear, PlateMaterial.Mist, PlateMaterial.Graphite -> {
            glow(.36f, .01f, .7f, .13f, 0x42F8FDFF)
            glow(.7f, .99f, .42f, .08f, 0x29CFE8FF)
        }
        PlateMaterial.Oyster, PlateMaterial.Peach, PlateMaterial.Spectrum ->
            silk(0x44FFF6EF, 0x56FFFDFC, -1.8f)
        PlateMaterial.Glacier, PlateMaterial.Seafoam, PlateMaterial.Blush, PlateMaterial.Lavender -> {
            glow(.23f, .08f, .49f, .56f, 0x4DFFFFFF, -.62f)
            glow(.82f, .97f, .42f, .33f, 0x42EBF4FF, -1f)
        }
        PlateMaterial.Twilight -> {
            glow(.76f, .89f, .48f, .48f, 0x6BFF975D)
            glow(.21f, .04f, .39f, .58f, 0x586847FF)
        }
        PlateMaterial.Aurora -> {
            glow(.26f, .78f, .33f, .38f, 0x7959FFD6, -1.9f)
            glow(.58f, .28f, .28f, .26f, 0x7450E4FF, -1.5f)
            glow(.74f, .21f, .31f, .32f, 0x66C57CFF, -1.2f)
        }
        else -> return
    }
    if (material != PlateMaterial.Snow && material != PlateMaterial.Polar) return
    // Fixed seeds keep the grain still while a slider moves.
    paint.shader = null
    val rng = kotlin.random.Random(material.id)
    repeat(if (material == PlateMaterial.Snow) 2100 else 530) {
        val u = rng.nextFloat()
        val v = rng.nextFloat()
        paint.color = Color.argb((rng.nextInt(35, 210) * (.45f + kotlin.math.abs(v - .5f))).toInt(), 205, 239, 255)
        canvas.drawCircle(bounds.width() * u, bounds.height() * v, (.28f + rng.nextFloat() * .8f) * unit, paint)
    }
}

private fun PlateSample.wallpaperRect(body: RectF): RectF {
    val x = body.width() / shelf.width
    val y = body.height() / shelf.height
    val left = body.left - shelf.left * x
    val top = body.top - shelf.top * y
    return RectF(left, top, left + screen.width * x, top + screen.height * y)
}

private fun backdropShader(sample: PlateSample, body: RectF, bend: Float = 0f): BitmapShader {
    val image = sample.bitmap
    val wallpaper = sample.wallpaperRect(body)
    return BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply {
            setScale(wallpaper.width() / image.width, wallpaper.height() / image.height)
            postTranslate(wallpaper.left, wallpaper.top)
            // The bevel gathers a wider strip of the scene than the flat glass.
            if (bend != 0f) {
                postScale(1f - bend * .14f, 1f - bend, body.centerX(), body.centerY())
                postTranslate(-sample.light.direction * body.height() * bend * .35f, 0f)
            }
        })
    }
}

/** A single continuous reflection across the glass and its ornaments, baked off the UI thread. */
internal fun lightPlate(canvas: Canvas, body: RectF, sample: PlateSample?, strength: Int) {
    // Finish the material and the ornament in the same light. SRC_ATOP preserves every
    // transparent pixel, including the fine spray, as well as the owner's glass opacity.
    if (sample == null || strength == 0) return
    val surface = RectF(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat())
    val sun = sample.light
    val amount = strength / 100f
    val coat = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        shader = backdropShader(sample, body)
        alpha = (amount * (6f + 10f * sun.mean)).roundToInt()
    }
    canvas.drawRect(surface, coat)

    // Diffuse skylight wraps around the shoulders, with a narrower return at the lower lip.
    val height = body.height()
    val slope = minOf(body.width() * .025f, height * .21f) * (1f - sun.direction)
    val edge = LinearGradient(body.left, body.top - slope, body.left - slope * height / body.width(),
        body.bottom, intArrayOf(0x46FFFFFF, 0x30FFFFFF, 0x00FFFFFF, 0x0008182D, 0x44041329, 0x1802223A),
        floatArrayOf(0f, .12f, .38f, .65f, .92f, 1f), Shader.TileMode.CLAMP)
    coat.alpha = (strength * (.68f + .54f * sun.mean)).roundToInt()
    coat.shader = edge
    canvas.drawRect(surface, coat)

    val light = LinearGradient(0f, body.top, 0f, body.bottom,
        intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x58FFFFFF),
        floatArrayOf(0f, .21f, .82f, 1f), Shader.TileMode.CLAMP)
    coat.alpha = (strength * (.82f + .48f * sun.brightest)).roundToInt()
    coat.shader = ComposeShader(backdropShader(sample, body, bend = .38f), light, PorterDuff.Mode.DST_IN)
    canvas.drawRect(surface, coat)
}
