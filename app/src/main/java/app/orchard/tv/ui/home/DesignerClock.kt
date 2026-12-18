package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.PathParser
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.orchard.tv.settings.SkyMotion
import app.orchard.tv.settings.AerialSettings as Settings
import app.orchard.tv.settings.SkyStyle
import app.orchard.tv.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun seconds() = (System.currentTimeMillis() / 1000 % 60).toInt()

/** Only the active dial needs a second hand. Read ticks in draw, outside composition. */
@Composable
private fun secondHand(active: () -> Boolean): IntState {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = lifecycle.isAtLeast(Lifecycle.State.RESUMED) && active()
    val value = remember { mutableIntStateOf(seconds()) }
    LaunchedEffect(running) {
        if (running) while (true) {
            value.intValue = seconds()
            delay(1000 - System.currentTimeMillis() % 1000)
        }
    }
    return value
}

@Composable
internal fun DesignerClock(
    text: String, style: Int, base: TextStyle, modifier: Modifier, still: Boolean, active: () -> Boolean, saver: Boolean, scene: ThemeScene?,
) {
    val swiss = style == Settings.CLOCK_STYLE_SWISS
    val orbit = style == Settings.CLOCK_STYLE_ORBIT
    val compact = scene == null && !saver && base.fontSize < 32.sp
    val hand = if (!still && (swiss || orbit)) secondHand(active) else null
    val digits = text.padStart(5, '0')
    val dark = base.color.luminance() < .36f
    val flip = style == Settings.CLOCK_STYLE_SPLIT && !still
    val progress = if (flip) remember { Animatable(1f) } else null
    val previous = if (progress == null) digits else {
        var last by remember { mutableStateOf(digits) }
        LaunchedEffect(digits) {
            if (last != digits) {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(410, easing = Motion.Glide))
                last = digits
            }
        }
        last
    }
    val em = with(LocalDensity.current) { base.fontSize.toDp() }
    val round = swiss || orbit
    val height = em * when {
        round && compact -> 1.42f
        round && saver -> 1.65f
        round -> .91f
        style == Settings.CLOCK_STYLE_SPLIT -> .86f
        else -> .76f
    }
    val width = if (round) height * (if (compact) 2.8f else 1f) else em * 2.84f
    val resources = LocalContext.current.resources
    val dial = remember(digits, previous, style, dark, compact, resources) {
        if (style in Settings.CLOCK_STYLE_VEIL..Settings.clockStyles.last)
            JewelDial(resources, digits, style, dark, compact)
        else DialPainter(digits, previous, style, dark, compact)
    }
    val animated = !compact && !still && !round && !flip
    // The ink face clips 126 brush strokes to the digits. Rasterise them once on
    // the GPU per minute, not for every focus frame. Bound the layer to 2 MiB.
    val inkLayer = if (style == Settings.CLOCK_STYLE_BRUSH && !compact) Modifier.graphicsLayer {
        if (size.width * size.height <= 512 * 1024) compositingStrategy = CompositingStrategy.Offscreen
    } else Modifier
    if (animated) {
        val sky = SkyStyle.of(style)
        val phase = scene?.phase ?: skyPhase(digits, style, active, Settings.clockMotion, sky?.accentMs ?: 3600)
        val anchor = if (scene == null) Modifier else Modifier.onGloballyPositioned(scene::locateClock)
        // Keep the numbers in their own display list. Only the ornament layer
        // reads the frame clock, even at 200% desktop scale.
        Box(modifier.size(width, height).semantics { contentDescription = text }) {
            Spacer(Modifier.matchParentSize().then(inkLayer).graphicsLayer().dialLayer(dial) { dial.drawFace(it) })
            Spacer(Modifier.matchParentSize().then(anchor).graphicsLayer().dialLayer(dial) {
                if (scene == null) dial.drawAccent(it, phase.value) else scene.dial(it, dial)
            })
        }
        return
    }
    Box(modifier.size(width, height).semantics { contentDescription = text }.then(inkLayer).drawWithCache {
        val scale = minOf(size.width / dial.width, size.height / dial.height)
        onDrawBehind {
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.translate((size.width - dial.width * scale) / 2, (size.height - dial.height * scale) / 2)
            canvas.scale(scale, scale)
            dial.draw(canvas, hand?.intValue ?: 7, progress?.value ?: 1f)
            canvas.restore()
        }
    })
}

internal val SkyStyle.accentMs: Int get() = when (this) {
    SkyStyle.Butterfly -> 8600
    SkyStyle.Koi, SkyStyle.Manta, SkyStyle.Hanabi, SkyStyle.Whale, SkyStyle.Grove -> 5400
    SkyStyle.Crane, SkyStyle.Speedway, SkyStyle.Filament, SkyStyle.Transit -> 3400
    else -> 4400
}

/** A minute rollover replaces the digits but never restarts a flight mid-air.
 * A hidden screen has no frame callback. Read phase only inside the draw layer. */
@Composable
internal fun skyPhase(
    tick: Any, design: Any, active: () -> Boolean, mode: SkyMotion, duration: Int, after: Int = 0,
): State<Float> {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val ready = resumed && active()
    val repeat = mode == SkyMotion.Continuous
    val phase = remember(if (repeat) null else tick, design, mode, resumed, after) { Animatable(0f) }
    LaunchedEffect(phase, ready) {
        if (!ready) {
            if (phase.value > 0f) phase.snapTo(if (repeat) 0f else 1f)
        } else if (phase.value == 0f) {
            delay(420L + if (repeat) 0 else after)
            val cycle = tween<Float>(duration, easing = LinearEasing)
            if (repeat) phase.animateTo(1f, infiniteRepeatable(cycle))
            else phase.animateTo(1f, cycle)
        }
    }
    return phase.asState()
}

private fun Modifier.dialLayer(dial: LayeredDial, paint: (Canvas) -> Unit) = drawWithCache {
    val ratio = minOf(size.width / dial.width, size.height / dial.height)
    onDrawBehind {
        val c = drawContext.canvas.nativeCanvas
        c.save()
        c.translate((size.width - dial.width * ratio) / 2, (size.height - dial.height * ratio) / 2)
        c.scale(ratio, ratio)
        paint(c)
        c.restore()
    }
}

internal interface LayeredDial : ClockPainter {
    fun drawFace(c: Canvas)
    fun drawAccent(c: Canvas, t: Float)
    override fun draw(c: Canvas, second: Int, fraction: Float) {
        drawFace(c)
        drawAccent(c, fraction)
    }
}

internal interface ClockPainter {
    val width: Float
    val height: Float
    fun draw(c: Canvas, second: Int, fraction: Float)
}

/** Geometry, type outlines and gradients are rebuilt only on a face, time or size change. */
private class DialPainter(
    private val time: String, previous: String, private val style: Int, private val dark: Boolean, private val compact: Boolean,
) : LayeredDial {
    private val swiss = style == Settings.CLOCK_STYLE_SWISS
    private val orbit = style == Settings.CLOCK_STYLE_ORBIT
    private val split = style == Settings.CLOCK_STYLE_SPLIT
    private val brush = style == Settings.CLOCK_STYLE_BRUSH
    private val gold = style == Settings.CLOCK_STYLE_GOLD
    private val thin = style == Settings.CLOCK_STYLE_HAIRLINE
    private val glass = style == Settings.CLOCK_STYLE_LIQUID
    private val prism = style == Settings.CLOCK_STYLE_PRISM
    override val width = if (swiss || orbit) (if (compact) 280f else 100f) else 284f
    override val height = if (swiss || orbit) 100f else if (split) 86f else 76f
    private val ink = if (dark) 0xff0b1728.toInt() else 0xfffafcff.toInt()
    private val shade = if (dark) 0x80ffffff.toInt() else 0x90031022.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private fun fill(color: Int): Paint = paint.apply {
        shader = null
        style = Paint.Style.FILL
        this.color = color
    }

    private fun line(color: Int, weight: Float): Paint = fill(color).apply {
        style = Paint.Style.STROKE
        strokeWidth = weight
    }

    private fun gradient(vararg colors: Long) = LinearGradient(0f, 0f, 0f, height,
        IntArray(colors.size) { colors[it].toInt() }, null, Shader.TileMode.CLAMP)

    private val surface = when {
        swiss -> gradient(0xfffff8ec, 0xffe4d1be, 0xfff7ead9)
        split -> gradient(0xff4b4543, 0xff1d1b1a, 0xff2c2827, 0xff111011)
        gold && dark -> gradient(0xff522409, 0xffb4742e, 0xff4d1c00, 0xffa35919, 0xff3e1f0c)
        gold -> gradient(0xfff6c287, 0xfffff4ce, 0xffc28046, 0xffffe4a6, 0xffb27542, 0xffffe3b6)
        glass && dark -> gradient(0xff073754, 0xb345c9ea, 0xc900466b, 0x7a135583, 0xff063658)
        glass -> gradient(0xffefffff, 0xc571dafa, 0x521a689e, 0x73409ac2, 0xbdf1ffff, 0xff58c8ff)
        dark -> LinearGradient(12f, 0f, width, height, intArrayOf(0xff007357.toInt(), 0xff007788.toInt(),
            0xff1444bb.toInt(), 0xff7633ab.toInt(), 0xffa00a74.toInt()), null, Shader.TileMode.CLAMP)
        else -> LinearGradient(12f, 0f, width, height, intArrayOf(0xff62f5af.toInt(), 0xff61efff.toInt(),
            0xff638bff.toInt(), 0xffba85ff.toInt(), 0xffff83dc.toInt()), null, Shader.TileMode.CLAMP)
    }

    private fun face() = fill(Color.WHITE).apply { shader = surface }
    private val numbers = Typeface.create(when {
        thin -> "sans-serif-thin"
        split -> "sans-serif-black"
        gold -> "serif"
        glass || prism -> "sans-serif-rounded"
        else -> "sans-serif-medium"
    }, if (glass || prism) Typeface.BOLD else Typeface.NORMAL)

    private fun outline(value: String, left: Float, top: Float, right: Float, bottom: Float): Path {
        val path = Path()
        paint.typeface = numbers
        paint.textSize = 110f
        paint.getTextPath(value, 0, value.length, 0f, 0f, path)
        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (!bounds.isEmpty) {
            val matrix = Matrix()
            matrix.setRectToRect(bounds, RectF(left, top, right, bottom), Matrix.ScaleToFit.FILL)
            path.transform(matrix)
        }
        return path
    }

    private val numerals = when {
        swiss && !compact -> null
        (swiss || orbit) && compact -> outline(time, 111f, 26f, 278f, 74f)
        orbit -> outline(time, 16f, 39f, 84f, 61f)
        split -> null
        brush -> inkNumerals(time)
        else -> outline(time, 4f, 2.5f, 280f, 73.5f)
    }

    private val gloss = if (glass || prism) Path().apply {
        moveTo(0f, 0f)
        lineTo(width, 0f)
        lineTo(width, 17f)
        cubicTo(185f, 94f, 87f, 7f, 0f, 54f)
        close()
    } else null

    private val reflection = if (gloss != null) gradient(0x9cf6ffff, 0x15ffffff, 0x70d9faff, 0x00ffffff) else null

    override fun draw(c: Canvas, second: Int, fraction: Float) {
        when {
            swiss || orbit -> drawRound(c, second)
            split -> drawPlates(c, fraction)
            brush -> drawInk(c, requireNotNull(numerals))
            else -> drawDigits(c, requireNotNull(numerals))
        }
    }

    override fun drawFace(c: Canvas) = draw(c, 7, 1f)

    override fun drawAccent(c: Canvas, t: Float) {
        val path = numerals ?: return
        if (t <= 0f || t >= 1f) return
        val a = envelope(t)
        c.save()
        if (brush) {
            // A second impression of the vermilion seal dries to a fine edge.
            val d = 4f * (1f - t)
            c.drawRoundRect(259f - d, 45f - d, 279f + d, 70f + d, 2f, 2f,
                line(0xffee5035.toInt(), 1.4f).apply { alpha = (210f * a).toInt() })
        } else {
            c.clipPath(path)
            if (thin) {
                // The two points of the colon exchange light.
                c.clipRect(127f, 0f, 157f, height)
                c.drawPath(path, fill(if (dark) 0xff0d2554.toInt() else Color.WHITE).apply {
                    alpha = (a * 190f).toInt()
                })
                c.drawCircle(142f, 38f - 22f * cosine(t), 13f,
                    fill(if (dark) 0xff117f94.toInt() else 0xff64faff.toInt()).apply { alpha = (a * 255).toInt() })
            } else {
                val x = t * 360f - 38f
                val slope = if (glass) -27f else if (gold) 17f else 33f
                for (i in 0..5) {
                    val color = when {
                        gold -> 0xffffefaf.toInt()
                        prism && i % 2 == 0 -> 0xff91ffff.toInt()
                        prism -> 0xffffbbef.toInt()
                        else -> Color.WHITE
                    }
                    c.drawLine(x, 0f, x + slope, 76f, line(color, 34f - 6.5f * i).apply {
                        alpha = ((if (i == 5) 175f else 32f) * a).toInt()
                    })
                }
            }
        }
        c.restore()
    }

    private fun drawDigits(c: Canvas, path: Path) {
        c.save()
        c.translate(0f, 1.3f)
        c.drawPath(path, line(shade, if (thin) 1.1f else 2.5f))
        c.restore()
        if (thin) {
            c.drawPath(path, fill(ink))
            if (compact) c.drawPath(path, line(ink, 2.2f))
            c.save()
            c.clipRect(127f, 0f, 157f, height)
            c.drawPath(path, fill(if (dark) 0xff006998.toInt() else 0xff5cfaff.toInt()))
            c.restore()
            return
        }
        c.drawPath(path, face())
        if (gloss != null) {
            c.save()
            c.clipPath(path)
            c.drawPath(gloss, fill(Color.WHITE).apply { shader = reflection })
            c.drawPath(path, line(0x52ffffff, 6f))
            c.drawPath(gloss, line(0x88c0ffff.toInt(), .72f))
            c.restore()
        }
        c.drawPath(path, line(when {
            dark -> 0xbb07234a.toInt()
            gold -> 0xffffdf9e.toInt()
            else -> 0xddf4ffff.toInt()
        }, if (glass) 1.35f else .62f))
        if (glass || gold) {
            c.save()
            c.clipPath(path)
            c.drawLine(0f, 15f, width, 1f, line(0xbeffffff.toInt(), 1.4f))
            c.drawLine(0f, 73f, width, 56f, line(0x80ffffff.toInt(), 1f))
            c.restore()
        }
    }

    // Each stroke has a pressed head and tapered exit. Keep the seal clear of the last digit.
    private fun inkNumerals(value: String) = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        for (index in value.indices) {
            val digit = value[index].digitToIntOrNull() ?: continue
            val left = if (index < 2) index * 54f else (index - 3) * 54f + 136f
            addPath(InkDigits.paths[digit], left + 11f, if (index % 2 == 0) 3f else 1f)
        }
        addCircle(133f, 24f, 5.4f, Path.Direction.CW)
        addCircle(130f, 51f, 5.8f, Path.Direction.CW)
        transform(Matrix().apply { setSkew(-.23f, 0f, 0f, 38f) })
    }

    private fun drawInk(c: Canvas, path: Path) {
        c.save()
        c.translate(0f, 1f)
        c.drawPath(path, line(shade, 1f))
        c.restore()
        c.drawPath(path, fill(ink))
        c.save()
        c.clipPath(path)
        for (i in 0..125) {
            val x = (i * 53 % 261).toFloat()
            val y = 1f + i * 43 % 62
            c.drawLine(x, y, x - 4f, y + 10f, line(if (dark) 0x86fff7e3.toInt() else 0x8209171c.toInt(), .35f + (i % 4) * .15f))
        }
        c.restore()
        c.drawRoundRect(259f, 45f, 279f, 70f, 2f, 2f, fill(0xffbd3728.toInt()))
        c.drawRoundRect(261f, 47f, 277f, 68f, 1f, 1f, line(0xffffe8cf.toInt(), 1f))
        c.drawLine(269f, 48f, 269f, 67f, paint)
        for (index in 0..1) {
            val x = 264f + 10f * index
            c.drawLine(x, 51f, x, 63f, paint)
            c.drawLine(x - 2f, 56f, x + 2f, 56f, paint)
        }
    }

    private val hour = time.take(2).toIntOrNull() ?: 0
    private val minute = time.takeLast(2).toIntOrNull() ?: 0
    private val halo = if (orbit) RadialGradient(0f, 0f, 8f,
        intArrayOf(0xffffffff.toInt(), 0xb733bbff.toInt(), 0x002d73ff), null, Shader.TileMode.CLAMP) else null

    private fun drawRound(c: Canvas, second: Int) {
        c.save()
        c.translate(50f, 50f)
        c.drawCircle(0f, 1.3f, 48.5f, fill(0x52000918))
        if (swiss) {
            c.translate(-50f, -50f)
            c.drawCircle(50f, 50f, 48f, face())
            c.translate(50f, 50f)
            c.drawCircle(0f, 0f, 47.5f, line(0xdffffff1.toInt(), .7f))
        } else {
            c.drawCircle(0f, 0f, 45f, fill(0xb204102c.toInt()))
            if (compact) {
                c.drawCircle(0f, 0f, 12f, fill(0xff85dcff.toInt()))
                c.drawCircle(6f, -5f, 10f, fill(0xff0f244a.toInt()))
                c.drawCircle(16f, 13f, 2.8f, fill(Color.WHITE))
            }
            c.drawCircle(0f, 0f, 41f, line(0x482280ff, 4f))
            c.drawCircle(0f, 0f, 41f, line(0x809de3ff.toInt(), .55f))
            c.drawArc(-41f, -41f, 41f, 41f, -90f, second * 6f, false, line(0xff59b9ff.toInt(), 1.6f))
        }
        val marks = if (swiss) 0xff35261c.toInt() else 0xffceeaff.toInt()
        val step = if (compact) 5 else 1
        for (tick in 0 until 60 step step) {
            val major = tick % 5 == 0
            val edge = if (swiss) 44f else 48f
            val length = if (tick % 15 == 0) 6f else if (major) 3.3f else 1.5f
            c.drawLine(0f, -edge, 0f, length - edge, line(marks,
                if (compact) 2.5f else if (major) 1.1f else .62f))
            c.rotate(6f * step)
        }
        if (swiss) {
            hand(c, (hour % 12) * 30f + minute * .5f, 26f, 3.1f, marks)
            hand(c, minute * 6f, 39f, 1.85f, marks)
            hand(c, second * 6f, 37f, if (compact) 1.5f else .66f, 0xffdf401e.toInt())
            c.drawCircle(0f, 0f, 3f, fill(0xffae8861.toInt()))
            c.drawCircle(-.6f, -.65f, 1.7f, fill(0xfffff7dd.toInt()))
        } else {
            val angle = second * PI / 30
            c.translate(41f * sin(angle).toFloat(), -41f * cos(angle).toFloat())
            c.drawCircle(0f, 0f, 8f, fill(Color.WHITE).apply { shader = halo })
            c.drawCircle(0f, 0f, 1.95f, fill(Color.WHITE))
        }
        c.restore()
        numerals?.let { c.drawPath(it, fill(if (compact) ink else Color.WHITE)) }
    }

    private fun hand(c: Canvas, degrees: Float, length: Float, weight: Float, color: Int) {
        c.save()
        c.rotate(degrees)
        c.drawLine(0f, 0f, 0f, -length, line(color, weight))
        c.restore()
    }

    private val slots = if (split) listOf(0, 1, 3, 4).map { i ->
        val x = (if (i < 2) 5f else 150f) + (i % 3) * 65f
        fun number(value: String): Path {
            val inset = if (value[i] == '1') 15f else 10f
            return outline(value[i].toString(), x + inset, 15f, x + 63f - inset, 71f)
        }
        val digit = number(time)
        Flap(x, digit, if (time[i] != previous[i]) number(previous) else digit)
    } else emptyList()

    private class Flap(val left: Float, val digit: Path, val old: Path)

    private fun drawPlates(c: Canvas, fraction: Float) {
        c.drawRoundRect(0f, 0f, width, height, 8f, 8f, fill(0xff0b0909.toInt()))
        c.drawRoundRect(.7f, .7f, width - .7f, height - .7f, 8f, 8f, line(0xff877463.toInt(), 1.4f))
        for (slot in slots) {
            val x = slot.left
            c.drawRoundRect(x, 4f, x + 63f, 82f, 6f, 6f, face())
            val changing = slot.old !== slot.digit && fraction < 1f
            if (changing) {
                c.save()
                c.clipRect(x, 43f, x + 63f, height)
                c.drawPath(slot.old, fill(Color.WHITE))
                c.restore()
                c.save()
                c.clipRect(x, 0f, x + 63f, 43f)
                c.drawPath(slot.digit, fill(Color.WHITE))
                c.restore()
                val top = fraction < .5f
                c.save()
                c.scale(1f, kotlin.math.abs(1f - fraction * 2f), x, 43f)
                c.clipRect(x, if (top) 0f else 43f, x + 63f, if (top) 43f else height)
                c.drawRoundRect(x, 4f, x + 63f, 82f, 6f, 6f, face())
                c.drawPath(if (top) slot.old else slot.digit, fill(Color.WHITE))
                c.restore()
            } else c.drawPath(slot.digit, fill(0xfff5f1ed.toInt()))
            c.drawLine(x, 43f, x + 63f, 43f, line(0xff110f0e.toInt(), 1.5f))
            c.drawLine(x, 40f, x, 46f, line(0xffbe9f81.toInt(), 2f))
        }
        c.drawCircle(142f, 34f, 3.3f, fill(Color.WHITE))
        c.drawCircle(142f, 52f, 3.3f, paint)
    }
}

private object InkDigits {
    val paths = arrayOf(
        "M29 2 C51 -2 51 28 43 47 C35 68 9 82 3 55 C-2 34 10 5 29 2 Z " +
            "M29 11 C18 15 9 43 15 58 C21 69 38 44 39 25 C40 16 35 8 29 11 Z",
        "M9 20 Q23 9 28 2 Q33 -1 40 6 Q29 36 20 73 L18 61 L14 70 Q14 51 24 20 Q15 26 9 20 Z",
        "M0 62 C18 48 51 15 32 11 Q21 10 10 28 L5 19 C22 -10 60 0 43 29 " +
            "Q35 43 16 58 L49 50 L44 60 Q25 62 6 71 Z",
        "M5 12 Q15 1 37 2 Q55 5 45 18 L28 31 C65 32 41 83 5 67 L0 54 " +
            "C15 66 42 54 34 41 Q27 34 17 41 L11 34 L35 11 L10 20 Z",
        "M28 1 Q35 2 35 8 L10 42 L28 39 Q32 16 40 16 L43 20 L39 37 L50 35 L45 44 L37 46 " +
            "L30 73 L28 63 L24 70 L26 47 L4 53 L0 43 Z",
        "M12 6 L50 0 Q49 10 39 11 L19 14 L15 29 C52 12 61 66 13 71 Q4 71 0 58 " +
            "C35 69 45 24 12 40 L5 36 Z",
        "M42 3 C20 13 4 41 15 57 C26 75 49 27 19 39 L23 29 C55 17 55 61 26 70 " +
            "C-7 80 -6 22 35 1 Z",
        "M1 8 Q21 7 41 1 L50 9 C31 31 22 43 9 73 L6 63 Q13 41 34 13 L7 20 Z",
        "M23 1 C45 -4 59 18 35 32 C58 48 42 72 22 71 C-1 70 -9 47 12 35 Q-7 12 23 1 Z " +
            "M24 10 Q6 15 25 28 Q47 13 24 10 Z M21 40 Q0 58 22 61 Q44 58 21 40 Z",
        "M31 33 C11 50 -3 37 5 19 C15 -5 43 -5 46 11 Q53 33 10 74 L11 68 Q22 50 31 33 Z " +
            "M32 11 C22 9 9 23 14 29 Q39 21 32 11 Z",
    ).map { requireNotNull(PathParser.createPathFromPathData(it)) }
}
