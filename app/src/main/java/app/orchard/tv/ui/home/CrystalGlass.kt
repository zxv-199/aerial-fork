package app.orchard.tv.ui.home

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max

/** The last Home render, before the glass view is composited over it. */
@Stable
class CrystalSceneState {
    var frame by mutableStateOf<ImageBitmap?>(null)
}

val LocalCrystalSceneState = compositionLocalOf<CrystalSceneState?> { null }

private data class GlassModel(
    val bitmap: Bitmap,
    val sourceLeft: Float,
    val sourceTop: Float,
    val sourceWidth: Float,
    val sourceHeight: Float,
    val shapeWidth: Float,
    val shapeHeight: Float,
    val radius: Float,
    val band: Float,
)

/**
 * A transformable OpenGL ES 2 surface. TextureView, unlike SurfaceView, follows the tile's focus
 * scale and rotation. The scene is sampled on the GL thread; no Android 12 RenderEffect is used.
 */
class CrystalGlassTextureView(context: android.content.Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private var worker: GlassWorker? = null
    @Volatile private var latest: GlassModel? = null

    init {
        surfaceTextureListener = this
        isOpaque = false
    }

    fun setGlass(
        frame: ImageBitmap,
        sourceLeft: Float,
        sourceTop: Float,
        sourceWidth: Float,
        sourceHeight: Float,
        shapeWidth: Float,
        shapeHeight: Float,
        radius: Float,
        band: Float,
    ) {
        latest = GlassModel(
            frame.asAndroidBitmap(), sourceLeft, sourceTop, sourceWidth, sourceHeight,
            shapeWidth, shapeHeight, radius, band,
        )
        worker?.render(latest!!)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        val thread = HandlerThread("fastTv-crystal").apply { start() }
        worker = GlassWorker(thread, surface, width, height).also { created -> latest?.let(created::render) }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        worker?.resize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        worker?.close()
        worker = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private class GlassWorker(
        thread: HandlerThread,
        texture: SurfaceTexture,
        width: Int,
        height: Int,
    ) {
        private val handler = Handler(thread.looper)
        private val surface = Surface(texture)
        @Volatile private var model: GlassModel? = null
        @Volatile private var viewWidth = width
        @Volatile private var viewHeight = height
        @Volatile private var closed = false
        private val draw = Runnable { drawFrame() }

        private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var context: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var program = 0
        private var sceneTexture = 0
        private var uploaded: Bitmap? = null

        private val quad: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
                position(0)
            }

        init {
            handler.post {
                runCatching { initGl() }.onFailure {
                    Log.w("CrystalGlass", "OpenGL initialization failed", it)
                    closed = true
                }
            }
        }

        fun render(value: GlassModel?) {
            if (value == null || closed) return
            model = value
            handler.removeCallbacks(draw)
            handler.post(draw)
        }

        fun resize(width: Int, height: Int) {
            viewWidth = width
            viewHeight = height
            handler.removeCallbacks(draw)
            handler.post(draw)
        }

        fun close() {
            closed = true
            handler.removeCallbacks(draw)
            handler.post {
                releaseGl()
                surface.release()
                handler.looper.quitSafely()
            }
        }

        private fun initGl() {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val versions = IntArray(2)
            check(EGL14.eglInitialize(display, versions, 0, versions, 1)) { "eglInitialize" }
            val attributes = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0, EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0) { "eglChooseConfig" }
            context = EGL14.eglCreateContext(
                display, configs[0], EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
            )
            eglSurface = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
            check(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context)) { "eglMakeCurrent" }
            program = link(VERTEX, FRAGMENT)
            sceneTexture = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTexture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        }

        private fun drawFrame() {
            val value = model ?: return
            if (closed || display === EGL14.EGL_NO_DISPLAY || context === EGL14.EGL_NO_CONTEXT) return
            runCatching {
                if (uploaded !== value.bitmap) {
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTexture)
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, value.bitmap, 0)
                    uploaded = value.bitmap
                }
                val w = max(1, viewWidth)
                val h = max(1, viewHeight)
                GLES20.glViewport(0, 0, w, h)
                GLES20.glClearColor(0f, 0f, 0f, 0f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                GLES20.glUseProgram(program)
                val position = GLES20.glGetAttribLocation(program, "aPosition")
                GLES20.glEnableVertexAttribArray(position)
                GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, quad)
                uniform2("uViewSize", w.toFloat(), h.toFloat())
                uniform2("uShapeSize", value.shapeWidth, value.shapeHeight)
                uniform2("uSceneSize", value.bitmap.width.toFloat(), value.bitmap.height.toFloat())
                uniform2("uSourceOffset", value.sourceLeft, value.sourceTop)
                uniform2("uSourceScale", value.sourceWidth, value.sourceHeight)
                uniform1("uRadius", value.radius)
                uniform1("uBand", value.band)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTexture)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uScene"), 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GLES20.glDisableVertexAttribArray(position)
                EGL14.eglSwapBuffers(display, eglSurface)
            }.onFailure { Log.w("CrystalGlass", "OpenGL frame failed", it) }
        }

        private fun uniform1(name: String, value: Float) {
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, name), value)
        }

        private fun uniform2(name: String, x: Float, y: Float) {
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, name), x, y)
        }

        private fun releaseGl() {
            if (display === EGL14.EGL_NO_DISPLAY) return
            if (sceneTexture != 0) GLES20.glDeleteTextures(1, intArrayOf(sceneTexture), 0)
            if (program != 0) GLES20.glDeleteProgram(program)
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface !== EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
            if (context !== EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
            display = EGL14.EGL_NO_DISPLAY
            context = EGL14.EGL_NO_CONTEXT
            eglSurface = EGL14.EGL_NO_SURFACE
        }

        private fun link(vertex: String, fragment: String): Int {
            fun compile(type: Int, source: String): Int {
                val shader = GLES20.glCreateShader(type)
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
                val ok = IntArray(1)
                GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
                check(ok[0] != 0) { GLES20.glGetShaderInfoLog(shader) }
                return shader
            }
            val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
            val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
            return GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, vs)
                GLES20.glAttachShader(it, fs)
                GLES20.glLinkProgram(it)
                val ok = IntArray(1)
                GLES20.glGetProgramiv(it, GLES20.GL_LINK_STATUS, ok, 0)
                check(ok[0] != 0) { GLES20.glGetProgramInfoLog(it) }
                GLES20.glDeleteShader(vs)
                GLES20.glDeleteShader(fs)
            }
        }
    }
}

private const val VERTEX = """
attribute vec2 aPosition;
varying vec2 vUv;
void main() {
    vUv = aPosition * 0.5 + 0.5;
    gl_Position = vec4(aPosition, 0.0, 1.0);
}
"""

private const val FRAGMENT = """
precision highp float;
varying vec2 vUv;
uniform sampler2D uScene;
uniform vec2 uViewSize;
uniform vec2 uShapeSize;
uniform vec2 uSceneSize;
uniform vec2 uSourceOffset;
uniform vec2 uSourceScale;
uniform float uRadius;
uniform float uBand;

float roundedDistance(vec2 p) {
    vec2 q = abs(p) - (uShapeSize * 0.5 - vec2(uRadius));
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uRadius;
}

void main() {
    vec2 screenUv = vec2(vUv.x, 1.0 - vUv.y);
    vec2 p = (screenUv - 0.5) * uViewSize;
    float d = roundedDistance(p);
    float ring = (1.0 - smoothstep(0.0, 0.9, d)) * smoothstep(-uBand - 0.9, -uBand, d);
    float shadow = (1.0 - smoothstep(0.0, uBand * 1.7, d)) * smoothstep(-0.5, 1.0, d) * 0.12;

    vec2 gradient = vec2(
        roundedDistance(p + vec2(1.0, 0.0)) - roundedDistance(p - vec2(1.0, 0.0)),
        roundedDistance(p + vec2(0.0, 1.0)) - roundedDistance(p - vec2(0.0, 1.0))
    );
    vec2 normal = normalize(gradient + vec2(0.0001));
    float depth = clamp((d + uBand) / uBand, 0.0, 1.0);
    float lens = sin(depth * 3.14159265);
    // A strong lens, but no blur filter: the sampled artwork keeps its original detail.
    vec2 bend = normal * lens * uBand * 0.44 / uSceneSize;
    vec2 baseUv = uSourceOffset + screenUv * uSourceScale;
    vec2 uv = vec2(baseUv.x, 1.0 - baseUv.y);
    vec2 dispersion = bend * 0.055;
    vec3 refracted = vec3(
        texture2D(uScene, uv + bend + dispersion).r,
        texture2D(uScene, uv + bend).g,
        texture2D(uScene, uv + bend - dispersion).b
    );

    float light = max(dot(normal, normalize(vec2(-0.58, -0.82))), 0.0);
    float shade = max(dot(normal, normalize(vec2(0.55, 0.84))), 0.0);
    float fresnel = pow(abs(depth - 0.5) * 2.0, 1.55);
    float outerLine = 1.0 - smoothstep(0.18, 0.85, abs(d + 0.45));
    float innerLine = 1.0 - smoothstep(0.15, 0.95, abs(d + uBand - 0.6));
    float topGlint = pow(light, 5.0) * (0.12 + 0.88 * fresnel);
    float lowerRight = pow(shade, 3.0) * fresnel;
    vec3 glass = refracted * (1.025 + 0.035 * light - 0.025 * shade);
    // Clear crystal: white light belongs to narrow bevels, not a milky layer over the icon.
    glass = mix(glass, vec3(1.0), 0.055 * fresnel);
    glass += vec3(1.0) * (0.82 * topGlint + outerLine * (0.20 + 0.60 * light) + innerLine * (0.12 + 0.36 * light));
    glass += vec3(0.12, 0.20, 0.25) * lowerRight * 0.30;
    glass = clamp(glass, 0.0, 1.0);

    float alpha = ring * 0.98;
    float outAlpha = alpha + shadow * (1.0 - alpha);
    vec3 premultiplied = glass * alpha;
    gl_FragColor = vec4(premultiplied, outAlpha);
}
"""
