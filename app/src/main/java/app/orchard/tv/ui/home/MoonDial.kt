package app.orchard.tv.ui.home

import android.content.res.Resources
import android.graphics.*
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import app.orchard.tv.R
import app.orchard.tv.ui.components.baked
import kotlin.math.PI
import kotlin.math.sin

internal fun prism(resources: Resources, id: Int) = baked(listOf("clock-inlay", id)) {
    BitmapFactory.decodeResource(resources, id)
}

/** The four source numerals occupy interchangeable 204 x 300 cells. The six other
 * glyphs use the same cap height, terminal angles and polished prism surface. */
private fun crystalDigit(n: Int) = PathParser.createPathFromPathData(when (n) {
    1 -> "M39 49 L111 4 137 4 137 291 99 291 99 52 39 86Z"
    4 -> "M3 188 L126 4 164 4 164 187 199 187 199 220 164 220 164 291 127 291 127 220 3 220Z " +
        "M45 187 L127 187 127 61Z"
    5 -> "M41 5 H181 L175 40 H71 L59 119 C119 90 197 117 197 201 C197 310 47 337 9 244 " +
        "L41 226 C67 291 158 268 158 201 C158 145 101 119 51 159 L20 153Z"
    7 -> "M12 5 H194 L194 34 84 291 43 291 155 42 H12Z"
    8 -> "M102 3 C187 3 217 96 151 141 C239 185 202 297 102 297 " +
        "C2 297 -35 185 53 141 C-13 96 17 3 102 3Z " +
        "M102 34 C36 34 36 126 102 126 C168 126 168 34 102 34Z " +
        "M102 157 C20 157 20 265 102 265 C184 265 184 157 102 157Z"
    else -> error("Unknown crystal digit")
}).apply { fillType = Path.FillType.EVEN_ODD }

private class OrbitInk(resources: Resources, dark: Boolean) {
    private val atlas = prism(resources, R.drawable.moon_cuts)
    private val image = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cells = Array(6) { Rect(it * 204, 0, it * 204 + 204, 300) }
    private val star = PathParser.createPathFromPathData(
        "M0 -1 Q.055 -.08 1 0 Q.055 .08 0 1 Q-.055 .08 -1 0 Q-.055 -.08 0 -1Z")
    private val facet = PathParser.createPathFromPathData("M0 -1 L.26 -.25 1 0 0 0 0 1 -.26 .25 -1 0 0 0Z")
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1.55f, 0x75FCFDFF, 0x00625AF9, Shader.TileMode.CLAMP)
    }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val ice = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAB98A0F5.toInt() }
    private val under = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = if (dark) 0xB42B326C.toInt() else 0x38253771
        strokeWidth = if (dark) 4.2f else 3f
    }
    private val beam = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0xDEFFFFFF.toInt()
    }
    fun track(c: Canvas, path: Path) {
        c.drawPath(path, under)
        c.drawPath(path, beam)
    }
    fun glint(c: Canvas, x: Float, y: Float, r: Float) = c.withSave {
        translate(x, y)
        scale(r, r)
        drawCircle(0f, 0f, 1.55f, glow)
        drawPath(star, white)
        drawPath(facet, ice)
    }
    fun gem(c: Canvas, index: Int, x: Float, y: Float) = c.withSave {
        translate(x, y)
        drawBitmap(atlas, cells[index], dest, image)
    }
    private val dest = Rect(0, 0, 204, 300)
}

internal class MoonDial(resources: Resources, time: String, dark: Boolean, compact: Boolean) : LayeredDial {
    override val width = 284f
    override val height = 76f
    private val ink = OrbitInk(resources, dark)
    private val xs = floatArrayOf(201f, 408f, 832f, 1045f)
    private val digits = time.filter { it.isDigit() }.takeLast(4).padStart(4, '0').map { it.digitToInt() }
    private val orbit = PathParser.createPathFromPathData(
        "M231 416 C106 465 52 535 253 506 C547 467 958 260 1257 237 C1387 228 1390 281 1241 352 " +
        "M116 487 C62 598 702 355 1100 277 C1234 244 1373 239 1349 283")
    private val additional = digits.filter { it == 1 || it == 4 || it == 5 || it == 7 || it == 8 }
        .distinct().associateWith(::crystalDigit)
    private val crystal = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(prism(resources, R.drawable.moon_prism), Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
            .apply { setLocalMatrix(Matrix().apply { setScale(1.21f, 1.18f); postRotate(-17f) }) }
    }
    private val silver = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeWidth = if (compact) 4.6f else 2.1f
        color = Color.WHITE
    }
    private val outline = if (dark) Paint(silver).apply { color = 0xA2262A53.toInt(); strokeWidth = 8f } else null
    override fun drawFace(c: Canvas) = c.withSave {
        val ratio = this@MoonDial.width / 1252f
        scale(ratio, ratio)
        translate(-108f, -206f)
        for (i in digits.indices) withSave {
            translate(xs[i], 218f)
            val d = digits[i]
            if (d == 9) rotate(180f, 102f, 150f)
            val cell = when (d) { 2 -> 0; 0 -> 1; 3 -> 2; 6, 9 -> 3; else -> -1 }
            if (cell >= 0) ink.gem(this, cell, 0f, 0f)
            else {
                val contour = additional.getValue(d)
                outline?.let { drawPath(contour, it) }
                drawPath(contour, crystal)
                drawPath(contour, silver)
            }
        }
        ink.track(this, orbit)
        ink.gem(this, 4, 614f, 252f)
        ink.glint(this, 185f, 518f, 12f)
        ink.glint(this, 1271f, 235f, 12f)
        ink.glint(this, 783f, 310f, 27f)
        ink.glint(this, 747f, 344f, 14f)
        ink.glint(this, 865f, 344f, 10f)
    }

    private val satellites by lazy(LazyThreadSafetyMode.NONE) { LightTrack(orbit) }

    override fun drawAccent(c: Canvas, t: Float) {
        if (t <= 0f || t >= 1f) return
        c.withSave {
            val ratio = this@MoonDial.width / 1252f
            scale(ratio, ratio)
            translate(-108f, -206f)
            // One comet on each actual orbit, travelling in opposite directions.
            for (i in 0..1) for (j in 0..7) {
                val f = (t * 1.16f - i * .09f - j * .008f)
                if (f <= 0f || f >= 1f) continue
                satellites.at(i, if (i == 0) f else 1f - f)
                ink.glint(this, satellites.x, satellites.y, envelope(f) * (if (j == 0) 26f else 9f - j))
            }
        }
    }
}

/** Keep a clear night visibly different from a cloudy night, with the same orbit. */
internal class MoonWeather(resources: Resources, private val clear: Boolean) {
    private val ink = OrbitInk(resources, false)
    private val track = PathParser.createPathFromPathData(
        "M808 674 C650 784 1155 662 1042 617 Q1019 611 978 618")
    fun draw(c: Canvas, phase: Float) = c.withSave {
        val drift = sin(2 * PI * phase).toFloat()
        if (clear) {
            scale(64f / 258f, 64f / 258f)
            ink.gem(this, 4, 0f, 12f)
            ink.glint(this, 171f, 75f, 29f + drift * 4f)
            ink.glint(this, 134f, 105f, 15f - drift * 3f)
            ink.glint(this, 218f, 100f, 11f + drift * 3f)
            return@withSave
        }
        scale(64f / 176, 64f / 176)
        translate(-772f, -557f)
        ink.gem(this, 5, 804f, 560f + drift * 3f)
        ink.track(this, track)
        ink.glint(this, 804f, 717f, 14f - drift * 3f)
        ink.glint(this, 1029f, 614f, 14f + drift * 3f)
    }
}
