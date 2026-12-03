/*
 * Aerial — the focused tile seen through a sheet of glass.
 *
 * The look follows the liquid glass of iOS 26 and its open Android port
 * (Kyant0/AndroidLiquidGlass, Apache 2.0): the artwork bends at a bevel like a lens, the bevel
 * catches light on whichever side faces the light, and the colour channels slide a hair apart, so
 * the edge shows a trace of dispersion instead of a painted line. Done by an AGSL shader on the
 * GPU; before Android 13 the painted frame is used as it was.
 */
package app.orchard.tv.ui.home

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap

internal object GlassRefract {

    /** AGSL arrived with Android 13; before it, and if a driver refuses the shader, null is returned. */
    val available: Boolean get() = Build.VERSION.SDK_INT >= 33

    private class Entry(val face: ImageBitmap, val w: Int, val h: Int, val radius: Int, val shader: Shader)

    private val entries = ArrayList<Entry>()

    /**
     * The shader that draws [face] (already cut to its outline, [w] by [h]) as glass. Cached per
     * face: a tile is focused many times and the shader is constant for it.
     */
    fun shader(face: ImageBitmap, w: Int, h: Int, radius: Float): Shader? {
        if (!available || w <= 0 || h <= 0) return null
        val r = radius.toInt()
        synchronized(entries) {
            entries.firstOrNull { it.face === face && it.w == w && it.h == h && it.radius == r }
                ?.let { return it.shader }
        }
        val made = runCatching { build(face, w, h, radius) }.getOrNull() ?: return null
        synchronized(entries) {
            if (entries.size > 12) entries.removeAt(0)
            entries.add(Entry(face, w, h, r, made))
        }
        return made
    }

    private fun build(face: ImageBitmap, w: Int, h: Int, radius: Float): Shader? {
        // Also checked here, not only in shader(): lint needs the guard around the API-33 call.
        if (Build.VERSION.SDK_INT < 33) return null
        val source = BitmapShader(face.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val shader = RuntimeShader(AGSL)
        val half = minOf(w, h) / 2f
        // The bevel is the band that bends: an eighth of the short side reads as a thick glass
        // edge without eating into the logo.
        val bevel = (half * 0.30f).coerceAtLeast(6f)
        shader.setInputShader("content", source)
        shader.setFloatUniform("halfSize", w / 2f, h / 2f)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("bevel", bevel)
        shader.setFloatUniform("refract", bevel * 0.62f)
        // Half a pixel of separation: visible as a whisper of colour, not as fringing.
        shader.setFloatUniform("dispersion", 0.9f)
        shader.setFloatUniform("shine", 0.42f)
        // Light falls from the top left, as the plate's own highlights do.
        shader.setFloatUniform("light", -0.45f, -1f)
        return shader
    }

    private const val AGSL = """
        uniform shader content;
        uniform float2 halfSize;
        uniform float radius;
        uniform float bevel;
        uniform float refract;
        uniform float dispersion;
        uniform float shine;
        uniform float2 light;

        float sdBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 p = fragCoord - halfSize;
            float2 b = halfSize - float2(1.0);
            float d = sdBox(p, b, radius);
            // 0 in the middle, 1 on the edge: the bevel only lives in the last band.
            float t = clamp(-d / bevel, 0.0, 1.0);
            float band = t * t;
            float2 g = float2(
                sdBox(p + float2(1.0, 0.0), b, radius) - sdBox(p - float2(1.0, 0.0), b, radius),
                sdBox(p + float2(0.0, 1.0), b, radius) - sdBox(p - float2(0.0, 1.0), b, radius));
            float2 n = g / (length(g) + 0.0001);
            // The lens: samples are pulled inward toward the middle of the tile, strongest at the
            // edge, so the artwork swells under the rounded bevel the way it does under glass.
            float2 uv = fragCoord - n * (band * refract);
            half4 cc = content.eval(uv);
            half4 cr = content.eval(uv + n * dispersion);
            half4 cb = content.eval(uv - n * dispersion);
            float3 rgb = float3(cr.r, cc.g, cb.b);
            // The sheet itself: a cool haze, thicker against the edge.
            rgb += float3(0.028, 0.033, 0.041) * band;
            // Light caught by the bevel on the side that faces the light source.
            float spec = pow(clamp(dot(n, normalize(light)), 0.0, 1.0), 1.6);
            float rim = smoothstep(0.40, 0.94, t) * (1.0 - smoothstep(0.94, 1.0, t));
            rgb += spec * rim * shine;
            // A soft reflection across the top of the sheet.
            float top = clamp(1.0 - fragCoord.y / (halfSize.y * 2.0), 0.0, 1.0);
            rgb += top * top * 0.06;
            return half4(half(rgb.r), half(rgb.g), half(rgb.b), cc.a);
        }
    """
}
