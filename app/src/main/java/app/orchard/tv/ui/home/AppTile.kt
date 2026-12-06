package app.orchard.tv.ui.home

import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.apps.TileArt
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.FocusStyle
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.LocalGlassBackdrop
import app.orchard.tv.ui.components.liquidGlassRing
import com.kyant.backdrop.isRenderEffectSupported
import app.orchard.tv.ui.components.baked
import app.orchard.tv.ui.components.frozen
import app.orchard.tv.ui.components.smoothMask
import app.orchard.tv.ui.components.smoothRectPath
import app.orchard.tv.system.DiagLog
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.components.DiagLayers
import app.orchard.tv.wallpaper.Wallpapers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.roundToInt

// D-pad remotes give no tilt to follow, so the lift itself has to read from across the room.
private const val FOCUSED_SCALE = 1.15f
private const val PRESSED_SCALE = 1.05f

/**
 * A tile's rest bounds grown about their middle to its size when focused: where the launch
 * animation starts, since the focused tile is what the viewer sees.
 */
fun Rect.asFocusedTile(): Rect {
    val dx = width * (FOCUSED_SCALE - 1f) / 2f
    val dy = height * (FOCUSED_SCALE - 1f) / 2f
    return Rect(left - dx, top - dy, right + dx, bottom + dy)
}

/** Half a sine wave, so a back-and-forth eases through each turn. */
private val SineEasing = Easing { t -> (1f - cos(PI * t).toFloat()) / 2f }
private val Corner = 12.dp
private const val RIM_AT_REST = 0.07f

// High-contrast focus frame: a white ring this far outside the tile, as tvOS draws it.
// v12-1: pulled in 5dp → 3dp. v13-1: 3dp → 1dp — the ring now hugs the card's own edge.
private val RingGap = 1.dp
private val ShadowBlur = 14.dp
private val ShadowDrop = 12.dp
private val RingWidth = 3.dp

private fun tileCorner(style: Int): Dp = when (style) {
    AerialSettings.ICON_ROUNDED -> 25.dp
    AerialSettings.ICON_GLASS -> 18.dp
    AerialSettings.ICON_NEON -> 16.dp
    AerialSettings.ICON_PORCELAIN -> 20.dp
    AerialSettings.ICON_CARBON -> 14.dp
    AerialSettings.ICON_CRYSTAL -> 25.dp
    AerialSettings.ICON_FLOAT -> 22.dp
    else -> Corner
}

/** A restrained six-colour family: apricot, mist blue, mint, lavender, champagne and sage. */
private fun crystalPalette(tint: Color, key: String): Triple<Color, Color, Color> {
    val hues = floatArrayOf(28f, 205f, 154f, 266f, 40f, 126f)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(tint.toArgb(), hsv)
    val hue = if (hsv[1] < 0.12f) hues[(key.hashCode() and Int.MAX_VALUE) % hues.size]
    else hues.minByOrNull { candidate ->
        val distance = kotlin.math.abs(candidate - hsv[0])
        minOf(distance, 360f - distance)
    } ?: hues[0]
    fun tone(saturation: Float, value: Float) = Color(
        android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)),
    )
    return Triple(tone(0.46f, 0.90f), tone(0.50f, 0.80f), tone(0.54f, 0.70f))
}

private class TileBounds {
    var value: Rect? = null
}

private val ScanFocusStyles = setOf(
    FocusStyle.Sweep, FocusStyle.Particles, FocusStyle.Aurora, FocusStyle.Pulse, FocusStyle.Corners,
    FocusStyle.Comet, FocusStyle.Ripple, FocusStyle.Prism, FocusStyle.Wave,
    FocusStyle.Nebula, FocusStyle.Halo, FocusStyle.Sparkle, FocusStyle.Voltage,
    FocusStyle.Bloom, FocusStyle.Spectrum, FocusStyle.Holo, FocusStyle.Radar,
    FocusStyle.Hex, FocusStyle.Orbit, FocusStyle.Glitch, FocusStyle.Singularity,
    FocusStyle.Circuit,
)

/** The styles whose one motion reads better turning over at each end than restarting. */
private val SineFocusStyles = setOf(
    FocusStyle.Pulse, FocusStyle.Corners, FocusStyle.Halo, FocusStyle.Sparkle,
)

/**
 * One app on the home screen, drawn the tvOS way: it lifts toward you when focused, a soft light
 * lies across its top edge, its name appears beneath it, and it leans and springs back when you
 * push against the edge of the grid. Adaptive icons keep their two layers, so the logo shifts
 * against its background when the tile leans.
 */
@Composable
fun AppTile(
    app: AppEntry,
    width: Dp,
    height: Dp,
    focusRequester: FocusRequester,
    enabled: Boolean,
    moving: Boolean,
    /** Extra opacity applied inside each drawing layer, without a layer around the whole tile. */
    opacity: () -> Float = { 1f },
    onFocused: () -> Unit,
    onClick: (Rect?) -> Unit,
    onLongPress: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
    /** Last tile of its row: Right stops here instead of finding the status pill above (#211). */
    rowEnd: Boolean = false,
    /** Where Right goes on that last tile: the row's first, so the row cycles instead of stopping. */
    rightWrap: FocusRequester? = null,
    /** Where Left goes on a row's first tile: its last one. Null on every other tile. */
    leftWrap: FocusRequester? = null,
    /** False on the glass plate: the top row shows no names there, as on tvOS 26. */
    showName: Boolean = true,
    /** The name sits on the glass plate, which ends just under it: it does not step down past the focus frame. */
    nameOnPlate: Boolean = false,
) {
    val reduced = LocalReducedMotion.current
    val focusStyle = AerialSettings.focusStyle
    val composeDensity = LocalDensity.current
    val crystalScene = LocalCrystalSceneState.current
    val visualWidth = width
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var focused by remember { mutableStateOf(false) }
    // Once per tile: a focused one drawn from its artwork before its face was made (issue #654).
    val rawLogged = remember { booleanArrayOf(false) }
    var pressed by remember { mutableStateOf(false) }
    // Click and long-press callbacks need the latest bounds, but they do not need Compose state.
    // Only the OpenGL crystal material subscribes to bounds changes during scrolling.
    val bounds = remember { TileBounds() }
    var crystalBounds by remember { mutableStateOf<Rect?>(null) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var longFired by remember { mutableStateOf(false) }
    var menuPressed by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val longPress by rememberUpdatedState(onLongPress)

    // Lean (degrees) and push (px) used by the edge nudge.
    val leanY = remember { Animatable(0f) }
    val leanX = remember { Animatable(0f) }
    val push = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    val scale by animateFloatAsState(
        targetValue = when {
            reduced -> 1f
            pressed -> PRESSED_SCALE
            focused || moving -> FOCUSED_SCALE
            else -> 1f
        },
        // Press answers immediately. Focus keeps the full 15% lift, but travels through it more
        // slowly: both arrival and departure use the same gentle curve, including Up/Down reversals.
        // The value is consumed by the drawing layers below, not used to rebuild ordinary tiles.
        animationSpec = if (pressed) tween(110, easing = Motion.EaseOut) else tween(520, easing = Motion.Glide),
        label = "tile-scale",
    )
    val liftState = animateFloatAsState(
        targetValue = if (focused || moving) 1f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 180f),
        label = "tile-lift",
    )
    val lift by liftState
    val ringState = animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(200, easing = Motion.EaseOut),
        label = "tile-ring",
    )
    val ring by ringState
    // The frame comes on quickly with the zoom and goes off faster still, so moving along a row
    // never shows two frames at once. It grows out from the tile's edge to its place.
    val ringInState = animateFloatAsState(
        targetValue = if (focused || moving) 1f else 0f,
        animationSpec = if (focused || moving) spring(dampingRatio = 1f, stiffness = 360f) else spring(dampingRatio = 1f, stiffness = 1800f),
        label = "tile-ring-in",
    )
    val ringIn by ringInState
    // Whether the shadow and the frame are there at all changes once per focus move; the values
    // themselves are read only in the layers and draws below. Read in composition, every frame of
    // the springs recomposed the whole tile and threw away its drawing cache.
    val showShadow by remember { derivedStateOf { liftState.value > 0.01f } }
    // Each style is a small light mark on this tile, not a frame shared by the row.
    val showFrame by remember {
        derivedStateOf { ringState.value > 0.01f && ringInState.value > 0.01f }
    }

    // tvOS "jiggle" while the app is being moved.
    val wobble = if (moving && !reduced) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            initialValue = -1.3f, targetValue = 1.3f,
            // A sine, not a triangle: linear turned back hard at each end and read as a buzz.
            animationSpec = infiniteRepeatable(tween(130, easing = SineEasing), RepeatMode.Reverse),
            label = "jiggle-angle",
        )
    } else null
    val scan = if (focused && focusStyle in ScanFocusStyles && !reduced) {
        rememberInfiniteTransition(label = "focus-scan").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(
                    when (focusStyle) {
                        FocusStyle.Sweep -> 1350
                        FocusStyle.Aurora -> 4200
                        FocusStyle.Pulse -> 1800
                        FocusStyle.Corners -> 1400
                        FocusStyle.Comet -> 2600
                        FocusStyle.Ripple -> 3000
                        FocusStyle.Prism -> 3600
                        FocusStyle.Wave -> 2400
                        FocusStyle.Nebula -> 6200
                        FocusStyle.Halo -> 2200
                        FocusStyle.Sparkle -> 1500
                        FocusStyle.Voltage -> 900
                        FocusStyle.Bloom -> 3200
                        FocusStyle.Spectrum -> 5400
                        FocusStyle.Holo -> 2600
                        FocusStyle.Radar -> 2800
                        FocusStyle.Hex -> 2400
                        FocusStyle.Orbit -> 5200
                        FocusStyle.Glitch -> 2200
                        FocusStyle.Singularity -> 4600
                        FocusStyle.Circuit -> 3000
                        else -> 5200
                    },
                    easing = if (focusStyle in SineFocusStyles) SineEasing else LinearEasing,
                ),
                if (focusStyle in SineFocusStyles) RepeatMode.Reverse else RepeatMode.Restart,
            ),
            label = "focus-scan-position",
        )
    } else null

    // One small bump back, as tvOS does: at 0.45 damping it swung past rest and rocked once more.
    fun nudge(dx: Float, dy: Float) {
        if (reduced) return
        scope.launch {
            push.animateTo(Offset(dx * 14f, dy * 14f), tween(90, easing = Motion.EaseOut))
            push.animateTo(Offset.Zero, spring(dampingRatio = 0.65f, stiffness = 520f))
        }
        scope.launch {
            leanY.animateTo(dx * 5f, tween(90, easing = Motion.EaseOut))
            leanY.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
        }
        scope.launch {
            leanX.animateTo(-dy * 5f, tween(90, easing = Motion.EaseOut))
            leanX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
        }
    }

    Box(modifier.size(width, height), contentAlignment = Alignment.Center) {
        if (showShadow && !AerialSettings.lite && DiagLayers.shows("shadow")) {
            // A lifted tile casts a soft shadow below it, as cards do on tvOS. The system's
            // elevation shadow is too faint to read on a TV; this one is baked, so it costs one
            // image draw while a tile is lifted.
            Canvas(
                Modifier
                    .size(visualWidth, height)
                    .graphicsLayer {
                        zoom(scale)
                        rotationY = leanY.value
                        rotationX = leanX.value
                        rotationZ = wobble?.value ?: 0f
                        translationX = push.value.x
                        translationY = push.value.y + ShadowDrop.toPx() * lift
                        cameraDistance = 14f * density
                        alpha = (if (AerialSettings.iconStyle == AerialSettings.ICON_CRYSTAL) 0.32f else 1f) * lift * opacity()
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            ) {
                val shadow = tileShadow(size.width.roundToInt(), size.height.roundToInt(), tileCorner(AerialSettings.iconStyle).toPx(), ShadowBlur.toPx())
                translate(-shadow.ext, -shadow.ext) { drawImage(shadow.image) }
            }
        }
        Box(
            Modifier
                .size(visualWidth, height)
                .onGloballyPositioned {
                    val at = it.boundsInWindow()
                    bounds.value = at
                    if (focusStyle == FocusStyle.Crystal) crystalBounds = at
                }
                .graphicsLayer {
                    alpha = opacity()
                    // Fading into the screensaver, without an offscreen buffer per tile: every tile
                    // of both rows fades at once (Xiaomi MiTV-MFTR0 over the aerial film, four
                    // screensaver entries: 49 janky frames with the buffers, 27 without). The logo
                    // over the plate lets a little of it through meanwhile, unseen in a fade that short.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    zoom(scale)
                    rotationY = leanY.value
                    rotationX = leanX.value
                    rotationZ = wobble?.value ?: 0f
                    translationX = push.value.x
                    translationY = push.value.y
                    cameraDistance = 14f * density
                    // The plain rounded rect holds the continuous outline the tile draws itself,
                    // and the hardware clips to it for free.
                    shape = RoundedCornerShape(tileCorner(AerialSettings.iconStyle))
                    clip = true
                }
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (it.isFocused && !focused) Sounds.focusMoved()
                    focused = it.isFocused
                    if (it.isFocused) onFocused() else {
                        pressed = false
                        longPressJob?.cancel()
                    }
                }
                .onKeyEvent { e ->
                    val code = e.nativeKeyEvent.keyCode
                    val down = e.type == KeyEventType.KeyDown
                    val dir = when (code) {
                        NativeKeyEvent.KEYCODE_DPAD_LEFT -> FocusDirection.Left
                        NativeKeyEvent.KEYCODE_DPAD_RIGHT -> FocusDirection.Right
                        NativeKeyEvent.KEYCODE_DPAD_UP -> FocusDirection.Up
                        NativeKeyEvent.KEYCODE_DPAD_DOWN -> FocusDirection.Down
                        else -> null
                    }
                    if (dir != null) {
                        // A held key repeats: the wall is told once, on the first press, or the tile
                        // stayed pushed and leaning and the limit sound ran on while the key was held.
                        if (down && !focusManager.moveFocus(dir) && e.nativeKeyEvent.repeatCount == 0) {
                            Sounds.limit()
                            when (dir) {
                                FocusDirection.Left -> nudge(-1f, 0f)
                                FocusDirection.Right -> nudge(1f, 0f)
                                FocusDirection.Up -> nudge(0f, -1f)
                                else -> nudge(0f, 1f)
                            }
                        }
                        return@onKeyEvent true
                    }
                    // The Menu key opens the same menu: old remotes (Phicomm boxes) rarely report a
                    // held OK as held (issue #28). On key-up, and only for a press that began on
                    // this tile, so no release is left over to choose the menu's first row.
                    if (e.nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_MENU) {
                        if (down && e.nativeKeyEvent.repeatCount == 0) menuPressed = true
                        else if (e.type == KeyEventType.KeyUp && menuPressed) {
                            menuPressed = false
                            Sounds.select()
                            onLongPress(bounds.value)
                        }
                        return@onKeyEvent true
                    }
                    if (!e.isSelect()) return@onKeyEvent false
                    if (down) {
                        if (e.nativeKeyEvent.repeatCount > 0 && pressed && !longFired) {
                            // Remotes that auto-repeat a held key report the long press themselves.
                            longPressJob?.cancel()
                            longFired = true
                            pressed = false
                            Sounds.select()
                            onLongPress(bounds.value)
                        } else if (e.nativeKeyEvent.repeatCount == 0) {
                            pressed = true
                            longFired = false
                            longPressJob?.cancel()
                            longPressJob = scope.launch {
                                delay(550)
                                if (pressed) {
                                    longFired = true
                                    pressed = false
                                    Sounds.select()
                                    onLongPress(bounds.value)
                                }
                            }
                        }
                    } else if (e.type == KeyEventType.KeyUp) {
                        longPressJob?.cancel()
                        if (pressed && !longFired) {
                            Sounds.select()
                            onClick(bounds.value)
                        }
                        pressed = false
                    }
                    true
                }
                // Touch (issue #60): a tap opens the app and a long press opens its menu, both
                // focusing the tile first. The lift that ends a long press belongs to this tile's
                // gesture, so it cannot choose the menu's first row. A drag that scrolls the grid
                // cancels both.
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                        onTap = {
                            runCatching { focusRequester.requestFocus() }
                            Sounds.select()
                            click(bounds.value)
                        },
                        onLongPress = {
                            pressed = false
                            runCatching { focusRequester.requestFocus() }
                            Sounds.select()
                            longPress(bounds.value)
                        },
                    )
                }
                .focusProperties {
                    // A row cycles: Right on its last tile comes round to its first, Left on its
                    // first to its last. Without a wrap it still stops there (#211).
                    if (rowEnd) right = rightWrap ?: FocusRequester.Cancel
                    if (leftWrap != null) left = leftWrap
                }
                // The tile's name for a screen reader (TalkBack, issue #1476), whether or not it is
                // drawn under the tile; double tap opens the app, a long one opens its menu.
                .semantics {
                    contentDescription = app.label
                    role = Role.Button
                    onClick { Sounds.select(); click(bounds.value); true }
                    onLongClick { Sounds.select(); longPress(bounds.value); true }
                }
                .focusable(enabled),
        ) {
            Spacer(Modifier.fillMaxSize().drawWithCache {
                val art = app.art
                val iconStyle = AerialSettings.iconStyle
                val pastel = if (iconStyle == AerialSettings.ICON_CRYSTAL) crystalPalette(art.tint, app.key) else null
                val iconCorner = tileCorner(iconStyle)
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val full = IntSize(w, h)
                // The plate is a picture made once: the artwork cut to the continuous outline with
                // its rim, so a tile is one image draw, as before. Cut on the GPU (a path, or masks
                // sampled with the artwork) it took the Xiaomi MFTR0 from 11ms to 15-72ms a frame.
                // There are two, each shown pixel for pixel: one at rest size, and one at the focused
                // size, made the first time the tile is focused. With only the rest one, the focus
                // zoom stretched it and banners read soft (issue #307); with only the focused one,
                // tiles at rest were shrunk and lost a little.
                val fw = focusedPx(size.width)
                val fh = focusedPx(size.height)
                // Made in the background (TileFaces.prepare). Until it is there the artwork is drawn
                // as it is, inside the layer's rounded clip: nearly the same picture, and the tiles
                // show at once instead of waiting for the faces.
                fun face(fw: Int, fh: Int): ImageBitmap? = TileFaces.ready(art.back, fw, fh)
                    ?: if (TileFaces.background) null
                    else TileFaces.face(art.back, fw, fh, Corner.toPx() * fw / w, 0.5.dp.toPx() * fw / w)
                val shape = BitmapShader(smoothMask(w, h, iconCorner.toPx()), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    .apply { setLocalMatrix(Matrix().apply { setScale(size.width / w, size.height / h) }) }
                val rim = tileRim(w, h, iconCorner.toPx(), 0.5.dp.toPx())
                onDrawBehind {
                    // Plate and logo are placed in the face's pixels; at focus the zoom undoes the scale.
                    val lifted = scale > (1f + FOCUSED_SCALE) / 2f
                    val pw = if (lifted) fw else w
                    val ph = if (lifted) fh else h
                    // Read here so the tile draws again when the faces it waits for are made.
                    TileFaces.version
                    // Lite: no sheen (a shader per frame) and no parallax on the focused tile.
                    val lite = AerialSettings.lite
                    if (iconStyle == AerialSettings.ICON_FLOAT) {
                        // The slab hangs above the plate: a soft shadow well under it, then the dark
                        // wall of its underside, which its own bright lip sits on top of.
                        val liftGap = 5.dp.toPx()
                        drawOval(
                            Brush.radialGradient(
                                listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent),
                                center = Offset(size.width / 2f, size.height + liftGap * 0.4f),
                                radius = size.width * 0.54f,
                            ),
                            topLeft = Offset(size.width * 0.05f, size.height - liftGap * 1.1f),
                            size = Size(size.width * 0.90f, liftGap * 3.4f),
                        )
                        drawRoundRect(
                            Color(0xFF05070A).copy(alpha = 0.52f),
                            topLeft = Offset(size.width * 0.035f, size.height - liftGap),
                            size = Size(size.width * 0.93f, liftGap * 2.2f),
                            cornerRadius = CornerRadius(iconCorner.toPx(), iconCorner.toPx()),
                        )
                    }
                    scale(size.width / pw, size.height / ph, pivot = Offset.Zero) {
                        // Crystal 3D is a finish over the original artwork, never a replacement for it.
                        // Keeping the app's own colours and logo is what makes it recognizable.
                        val made = if (iconStyle == AerialSettings.ICON_CRYSTAL) null else face(pw, ph)
                        if (made != null) drawImage(made)
                        else {
                            if (!rawLogged[0] && iconStyle != AerialSettings.ICON_CRYSTAL && (focused || lift > 0.01f)) { rawLogged[0] = true; DiagLog.i("tile ${app.label} drawn before its face, ${pw}x$ph") }
                            clipPath(smoothRectPath(Rect(0f, 0f, pw.toFloat(), ph.toFloat()), (if (iconStyle == AerialSettings.ICON_CRYSTAL) iconCorner else Corner).toPx() * pw / size.width)) {
                                drawImage(art.back, dstSize = IntSize(pw, ph), filterQuality = if (iconStyle == AerialSettings.ICON_CRYSTAL) FilterQuality.High else FilterQuality.Medium)
                            }
                        }
                        if (pastel != null) {
                            drawRoundRect(
                                Brush.verticalGradient(
                                    0f to pastel.first,
                                    0.52f to pastel.second,
                                    1f to pastel.third,
                                ),
                                size = Size(pw.toFloat(), ph.toFloat()),
                                cornerRadius = CornerRadius(iconCorner.toPx() * pw / w),
                                // Separate logos stay fully original; banner-only art keeps more of its image.
                                alpha = if (art.fore == null) 0.30f else 0.94f,
                            )
                        }
                        if (iconStyle == AerialSettings.ICON_CRYSTAL) {
                            // No-light material: depth comes from occlusion below the logo, never a white veil.
                            val layerSize = Size(pw.toFloat(), ph.toFloat())
                            val layerCorner = CornerRadius(iconCorner.toPx() * pw / w)
                            drawRoundRect(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    0.84f to Color.Black.copy(alpha = 0.04f),
                                    1f to Color.Black.copy(alpha = 0.18f),
                                ),
                                size = layerSize, cornerRadius = layerCorner,
                            )
                        }
                        art.fore?.let { fore ->
                            val at = art.foreAt
                            val px = if (lite) 0f else leanY.value / 7f * pw * 0.035f
                            val py = if (lite) 0f else -leanX.value / 7f * ph * 0.035f
                            drawImage(
                                fore,
                                dstOffset = IntOffset((at.left * pw + px).roundToInt(), (at.top * ph + py).roundToInt()),
                                dstSize = IntSize((at.width * pw).roundToInt(), (at.height * ph).roundToInt()),
                                filterQuality = if (iconStyle == AerialSettings.ICON_CRYSTAL) FilterQuality.High else FilterQuality.Medium,
                            )
                        }
                    }
                    if (iconStyle == AerialSettings.ICON_FLOAT) {
                        // Bevels of a thick slab: lit on the top lip, in shade along the bottom,
                        // with one hair of bounced light under it. Static: no shader per frame.
                        val gap = 0.6.dp.toPx()
                        val top = Offset(gap, gap)
                        val area = Size(size.width - gap * 2f, size.height - gap * 2f)
                        val radius = CornerRadius((tileCorner(iconStyle).toPx() - gap).coerceAtLeast(1f))
                        drawRoundRect(
                            Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.50f),
                                0.06f to Color.White.copy(alpha = 0.05f),
                                0.88f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.26f),
                            ),
                            topLeft = top, size = area, cornerRadius = radius,
                            style = Stroke(1.3.dp.toPx()),
                        )
                        drawRoundRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.86f to Color.Transparent,
                                1f to Color.White.copy(alpha = 0.34f),
                            ),
                            topLeft = top, size = area, cornerRadius = radius,
                            style = Stroke(0.9.dp.toPx()),
                        )
                    }
                    if (lift > 0.01f && !lite && iconStyle != AerialSettings.ICON_CRYSTAL && iconStyle != AerialSettings.ICON_FLOAT) {
                        // Light from above: a soft sheen across the top, brighter where the tile leans toward it.
                        val glintX = size.width * (0.3f + leanY.value / 7f * 0.25f)
                        val glint = RadialGradient(
                            glintX, -size.height * 0.25f, size.width * 0.75f,
                            Color.White.copy(alpha = 0.28f * lift).toArgb(), Color.Transparent.toArgb(), Shader.TileMode.CLAMP,
                        )
                        drawRect(ShaderBrush(ComposeShader(glint, shape, PorterDuff.Mode.DST_IN)), blendMode = BlendMode.Screen)
                    }
                    // A focused tile's rim catches a little more light.
                    if (lift > 0.01f && iconStyle != AerialSettings.ICON_CRYSTAL && iconStyle != AerialSettings.ICON_FLOAT) drawImage(rim, dstSize = full, alpha = 0.08f * lift)

                    // App icon finishes: the artwork is untouched, only its silhouette and surface.
                    if (iconStyle != AerialSettings.ICON_NATIVE) {
                        val inset = 0.8.dp.toPx()
                        val at = Offset(inset, inset)
                        val area = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val radius = CornerRadius((iconCorner.toPx() - inset).coerceAtLeast(1f))
                        fun border(brush: Brush, width: Float, alpha: Float) = drawRoundRect(
                            brush = brush, topLeft = at, size = area, cornerRadius = radius,
                            alpha = alpha, style = Stroke(width),
                        )
                        when (iconStyle) {
                            AerialSettings.ICON_ROUNDED -> border(
                                Brush.verticalGradient(listOf(Color.White, Color(0x66FFFFFF))), 0.8.dp.toPx(), 0.28f,
                            )
                            AerialSettings.ICON_GLASS -> {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = 0.20f),
                                        0.42f to Color.White.copy(alpha = 0.025f),
                                        1f to Color(0xFF8CCFE8).copy(alpha = 0.08f),
                                    ),
                                    size = size, cornerRadius = CornerRadius(iconCorner.toPx()),
                                )
                                border(Brush.verticalGradient(listOf(Color.White, Color(0xFF9EDCF4))), 1.1.dp.toPx(), 0.66f)
                            }
                            AerialSettings.ICON_NEON -> {
                                val neon = Brush.horizontalGradient(listOf(Color(0xFF66F6E4), Color(0xFF70AFFF), Color(0xFFD69BFF)))
                                border(neon, 5.dp.toPx(), 0.10f)
                                border(neon, 1.4.dp.toPx(), 0.86f)
                            }
                            AerialSettings.ICON_PORCELAIN -> {
                                drawRoundRect(Color.White.copy(alpha = 0.22f), size = size, cornerRadius = CornerRadius(iconCorner.toPx()))
                                border(Brush.verticalGradient(listOf(Color.White, Color(0xFFD8D5CC))), 1.4.dp.toPx(), 0.88f)
                            }
                            AerialSettings.ICON_CARBON -> {
                                drawRoundRect(Color(0xFF071018).copy(alpha = 0.34f), size = size, cornerRadius = CornerRadius(iconCorner.toPx()))
                                border(Brush.verticalGradient(listOf(Color(0xFF91A0AE), Color(0xFF36434E))), 1.1.dp.toPx(), 0.72f)
                            }
                            AerialSettings.ICON_CRYSTAL -> {
                                // A quiet colored edge defines the silhouette without white glare.
                                val edge = Brush.verticalGradient(
                                    0f to (pastel?.second ?: Color(0xFF5C6B78)).copy(alpha = 0.38f),
                                    0.55f to Color.Black.copy(alpha = 0.08f),
                                    1f to Color.Black.copy(alpha = 0.22f),
                                )
                                border(edge, 1.4.dp.toPx(), 0.88f)
                            }
                            AerialSettings.ICON_FLOAT -> Unit
                        }
                    }
                }
            })
        }

        val glScene = crystalScene?.frame
        val openGlCrystal = showFrame && focusStyle == FocusStyle.Crystal && glScene != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !AerialSettings.lite
        // Ordinary focus marks never consume window bounds. Do not subscribe them to this state:
        // every scrolling tile would otherwise recompose whenever its bounds changed. The OpenGL
        // crystal material still reads the live bounds below and updates exactly as before.
        val glassBounds = if (openGlCrystal) crystalBounds else null
        if (openGlCrystal && glassBounds != null && glScene != null) {
            val outerPad = 26.dp
            val gap = 2.5.dp
            val sourcePad = with(composeDensity) { outerPad.toPx() } * scale
            AndroidView(
                factory = { CrystalGlassTextureView(it) },
                update = { view ->
                    with(composeDensity) {
                        view.setGlass(
                            frame = glScene,
                            sourceLeft = (glassBounds.left - sourcePad) / glScene.width,
                            sourceTop = (glassBounds.top - sourcePad) / glScene.height,
                            sourceWidth = (glassBounds.width + sourcePad * 2f) / glScene.width,
                            sourceHeight = (glassBounds.height + sourcePad * 2f) / glScene.height,
                            shapeWidth = (visualWidth.toPx() + gap.toPx() * 2f) * FOCUSED_SCALE,
                            shapeHeight = (height.toPx() + gap.toPx() * 2f) * FOCUSED_SCALE,
                            radius = (tileCorner(AerialSettings.iconStyle) + gap).toPx() * FOCUSED_SCALE,
                            band = 16.dp.toPx() * FOCUSED_SCALE,
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .requiredSize((visualWidth + outerPad * 2f) * FOCUSED_SCALE, (height + outerPad * 2f) * FOCUSED_SCALE)
                    .graphicsLayer {
                        zoom(scale / FOCUSED_SCALE)
                        rotationY = leanY.value
                        rotationX = leanX.value
                        rotationZ = wobble?.value ?: 0f
                        translationX = push.value.x
                        translationY = push.value.y
                        cameraDistance = 14f * density
                        alpha = ring * ringIn * opacity()
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            )
        }

        if (showFrame) {
            // The frame sits outside the tile, so it is drawn on its own unclipped layer that moves
            // exactly as the tile does: same lift, lean, push and jiggle.
            // White glass, picked between the two looks (2026-12-02): one ring on every wallpaper —
            // bright rim, shadow under it — rather than a copy of the picture behind it, which came
            // out coloured on a bright photo and plain on a dark one.
            Canvas(
                Modifier
                    .size(visualWidth, height)
                    .graphicsLayer {
                        zoom(scale)
                        rotationY = leanY.value
                        rotationX = leanX.value
                        rotationZ = wobble?.value ?: 0f
                        translationX = push.value.x
                        translationY = push.value.y
                        cameraDistance = 14f * density
                        alpha = ring * ringIn * opacity()
                        // No offscreen buffer while fading: it would be only tile-sized and clip the
                        // frame down to the four corner arcs that reach inside the tile's bounds.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            ) {
                val ink = FocusInk.color()
                val stops = FocusInk.stops()
                val spectrum = FocusInk.palette()

                fun lightBar(x: Float, y: Float, w: Float, h: Float, strength: Float = 1f) {
                    val bloom = (if (FocusInk.glowing) 11.dp else 8.dp).toPx()
                    drawRoundRect(
                        ink.copy(alpha = 0.09f * strength), Offset(x - bloom, y - bloom / 2f),
                        Size(w + bloom * 2f, h + bloom), CornerRadius((h + bloom) / 2f),
                    )
                    drawRoundRect(
                        ink.copy(alpha = 0.22f * strength), Offset(x - 3.dp.toPx(), y - 2.dp.toPx()),
                        Size(w + 6.dp.toPx(), h + 4.dp.toPx()), CornerRadius((h + 4.dp.toPx()) / 2f),
                    )
                    drawRoundRect(
                        Brush.horizontalGradient(stops, startX = x, endX = x + w),
                        Offset(x, y), Size(w, h), CornerRadius(h / 2f), alpha = strength,
                    )
                }

                when (focusStyle) {
                    FocusStyle.Underline -> {
                        val w = size.width * 0.62f
                        lightBar((size.width - w) / 2f, size.height + 6.dp.toPx(), w, 4.dp.toPx())
                    }
                    FocusStyle.Sweep -> {
                        val w = size.width * 0.74f
                        val x = (size.width - w) / 2f
                        lightBar(x, size.height + 7.dp.toPx(), w, 2.dp.toPx(), 0.28f)
                        val segment = w * 0.22f
                        val at = x + (w - segment) * (scan?.value ?: 0.5f)
                        lightBar(at, size.height + 5.dp.toPx(), segment, 4.dp.toPx())
                    }
                    FocusStyle.Crystal -> if (!openGlCrystal) crystalFocus(ink, tileCorner(AerialSettings.iconStyle).toPx())
                    FocusStyle.Particles -> particleFocus(spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Neon -> neonFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx())
                    FocusStyle.Aurora -> auroraFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Pulse -> pulseFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0.5f)
                    FocusStyle.Corners -> cornersFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0.5f)
                    FocusStyle.Comet -> cometFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Ripple -> rippleFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Prism -> prismFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Wave -> waveFocus(ink, spectrum, scan?.value ?: 0f)
                    FocusStyle.Nebula -> nebulaFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Halo -> haloFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0.5f)
                    FocusStyle.Sparkle -> sparkleFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0.5f)
                    FocusStyle.Voltage -> voltageFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Bloom -> bloomFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Spectrum -> spectrumFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Holo -> holoFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Radar -> radarFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Hex -> hexFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Orbit -> orbitFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Glitch -> glitchFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Singularity -> singularityFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                    FocusStyle.Circuit -> circuitFocus(ink, spectrum, tileCorner(AerialSettings.iconStyle).toPx(), scan?.value ?: 0f)
                }
            }
        }

        if (showName && DiagLayers.shows("names")) BasicText(
            text = app.label,
            style = Type.Headline.copy(
                color = Color.White,
                textAlign = TextAlign.Center,
                // Names sit on the wallpaper; a soft shadow keeps them readable over bright photos.
                shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 8f),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = height + 10.dp)
                .requiredSize(width + 36.dp, 24.dp)
                .graphicsLayer {
                    // Only the focused app shows its name. With every name shown, the others stay a
                    // little dimmer than the focused one.
                    alpha = (if (AerialSettings.showAllNames) 0.7f + 0.3f * lift else lift) * opacity()
                    // Keep the shadow outside the text bounds when the name is dimmed or fading.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    // Sits just under the lifted tile, and rises into place as it appears.
                    translationY = height.toPx() * (scale - 1f) / 2f - (1f - lift) * 6.dp.toPx() +
                        if (nameOnPlate) 0f else ring * ringIn * 4.dp.toPx() * scale
                },
        )
    }
}


/**
 * The tile at rest: [back] cut to the continuous outline, with a hairline rim as on tvOS icons so
 * dark artwork still reads against black.
 */
/**
 * A side of the focused tile in pixels: about [FOCUSED_SCALE] times [px], grown by the same whole
 * number of pixels at both ends, so a face of this size lands exactly on the screen's pixels. At
 * 294 px × 1.15 = 338.1 the face drifted across pixel boundaries and was resampled on the screen,
 * which cost about as much sharpness as the stretch it replaced (Xiaomi MiTV-MFTR0, issue #307).
 */
private fun focusedPx(px: Float): Int {
    val r = px.roundToInt()
    return r + 2 * (r * (FOCUSED_SCALE - 1f) / 2f).roundToInt()
}

/** The tile's zoom for [scale], per axis, so that at [FOCUSED_SCALE] each side is exactly [focusedPx]. */
/** A short section of a closed focus rim, used for real specular edges rather than a flat outline. */
private fun rimSection(rim: Path, from: Float, to: Float): Path {
    val measure = android.graphics.PathMeasure(rim.asAndroidPath(), false)
    val section = Path()
    measure.getSegment(measure.length * from, measure.length * to, section.asAndroidPath(), true)
    return section
}

private fun rimPoint(measure: android.graphics.PathMeasure, fraction: Float): Offset {
    val at = ((fraction % 1f) + 1f) % 1f
    val point = FloatArray(2)
    measure.getPosTan(measure.length * at, point, null)
    return Offset(point[0], point[1])
}

/**
 * A clear, solid crystal rim rather than a coloured neon outline. The broad pale wall gives the
 * glass thickness; two independent contours and local bevels provide the transparent-plastic /
 * polished-crystal look of the selected reference. It is static: no travelling coloured glint.
 */
private fun DrawScope.crystalFocus(ink: Color, corner: Float) {
    val gap = 4.5.dp.toPx()
    val outer = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val innerGap = 0.2.dp.toPx()
    val inner = smoothRectPath(
        Rect(-innerGap, -innerGap, size.width + innerGap, size.height + innerGap),
        corner + innerGap,
    )
    // A dim cool edge under the clear wall separates it from both pale and dark wallpaper.
    drawPath(outer, Color(0xFF536876).copy(alpha = 0.09f), style = Stroke(9.dp.toPx()))
    drawPath(outer, Color.White.copy(alpha = 0.13f), style = Stroke(8.dp.toPx()))
    // Broad, mostly white crystal wall. Colour appears only as restrained refracted light.
    drawPath(
        outer,
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.90f),
                Color(0xFFF5FDFF).copy(alpha = 0.48f),
                Color(0xFFD8F3FA).copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.76f),
                ink.copy(alpha = 0.24f),
            ),
            start = Offset(-gap, -gap), end = Offset(size.width + gap, size.height + gap),
        ),
        style = Stroke(6.4.dp.toPx()),
    )
    // The polished outside contour stays crisp, never a wide luminous halo.
    drawPath(
        outer,
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.42f), Color(0xFFC9F2FF).copy(alpha = 0.66f), Color.White.copy(alpha = 0.88f)),
            start = Offset.Zero, end = Offset(size.width, size.height),
        ),
        style = Stroke(1.15.dp.toPx()),
    )
    // The inside contour is the far wall of the glass and is what makes it read as a thick lens.
    drawPath(
        inner,
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.26f), Color(0xFFE7F7FF).copy(alpha = 0.84f)),
            startY = 0f, endY = size.height,
        ),
        style = Stroke(1.45.dp.toPx()),
    )
    drawPath(rimSection(outer, 0.015f, 0.40f), Color.White.copy(alpha = 0.96f), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
    drawPath(rimSection(inner, 0.03f, 0.34f), Color.White, style = Stroke(0.85.dp.toPx(), cap = StrokeCap.Round))
    // Small lower-right cyan/violet bevels reproduce refraction without tinting the whole frame.
    drawPath(
        rimSection(outer, 0.47f, 0.72f),
        Brush.linearGradient(
            listOf(Color(0xFFBEEFFF).copy(alpha = 0.30f), Color(0xFF9FE4F5).copy(alpha = 0.64f), ink.copy(alpha = 0.36f)),
            start = Offset(size.width, 0f), end = Offset(size.width * 0.45f, size.height),
        ),
        style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(rimSection(outer, 0.72f, 0.94f), Color(0xFFD6C7F2).copy(alpha = 0.50f), style = Stroke(1.55.dp.toPx(), cap = StrokeCap.Round))
    drawPath(rimSection(inner, 0.49f, 0.91f), Color(0xFF416273).copy(alpha = 0.12f), style = Stroke(0.65.dp.toPx(), cap = StrokeCap.Round))
    drawPath(rimSection(inner, 0.73f, 0.94f), Color.White.copy(alpha = 0.72f), style = Stroke(0.85.dp.toPx(), cap = StrokeCap.Round))
}

/** Individual particles and their short tails travel on the tile's actual continuous rounded path. */
private fun DrawScope.particleFocus(stops: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val measure = android.graphics.PathMeasure(rim.asAndroidPath(), false)
    val count = 44
    for (i in 0 until count) {
        val progress = i.toFloat() / count + phase
        val point = rimPoint(measure, progress)
        val pulse = (0.5f + 0.5f * sin((i * 0.71f - phase * 2f) * PI).toFloat())
        val bright = 0.30f + 0.70f * pulse
        val colour = stops[i % stops.size]
        if (i % 2 == 0) {
            val tail = rimPoint(measure, progress - 0.008f - 0.004f * pulse)
            drawLine(
                colour.copy(alpha = 0.20f * bright), tail, point,
                strokeWidth = (0.8f + pulse) * 1.dp.toPx(), cap = StrokeCap.Round,
            )
        }
        val radius = (0.75f + 1.25f * pulse) * 1.dp.toPx()
        drawCircle(colour.copy(alpha = 0.10f * bright), radius * 4.2f, point)
        drawCircle(colour.copy(alpha = 0.50f + 0.45f * pulse), radius, point)
        if (i % 7 == 0 || pulse > 0.94f) {
            drawCircle(Color.White.copy(alpha = 0.90f), radius * 0.43f, point)
            if (i % 7 == 0) {
                drawLine(Color.White.copy(alpha = 0.38f), point - Offset(radius * 1.8f, 0f), point + Offset(radius * 1.8f, 0f), 0.55.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White.copy(alpha = 0.38f), point - Offset(0f, radius * 1.8f), point + Offset(0f, radius * 1.8f), 0.55.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** A crisp white-hot core inside several translucent neon walls; no blur or offscreen buffer. */
private fun DrawScope.neonFocus(ink: Color, spectrum: List<Color>, corner: Float) {
    val gap = 6.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.055f), style = Stroke(20.dp.toPx()))
    drawPath(rim, ink.copy(alpha = 0.11f), style = Stroke(12.dp.toPx()))
    drawPath(rim, ink.copy(alpha = 0.20f), style = Stroke(7.dp.toPx()))
    drawPath(rim, brush, style = Stroke(4.2.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.82f), style = Stroke(1.05.dp.toPx()))
    drawPath(rimSection(rim, 0.02f, 0.24f), Color.White.copy(alpha = 0.95f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    drawPath(rimSection(rim, 0.54f, 0.72f), ink.copy(alpha = 0.95f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
}

/** A seamless aurora glint: the segment and its head wrap across the closed path's start/end. */
private fun DrawScope.auroraFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.08f), style = Stroke(16.dp.toPx()))
    drawPath(rim, brush, alpha = 0.28f, style = Stroke(8.dp.toPx()))
    drawPath(rim, brush, alpha = 0.92f, style = Stroke(3.2.dp.toPx()))
    // Travel the whole rim, not 0…78% followed by a jump. rimLoopSection joins the last part of
    // the path to the first while crossing the seam, so the glint never vanishes or restarts early.
    val start = ((phase % 1f) + 1f) % 1f
    val glint = rimLoopSection(rim, start, 0.22f)
    drawPath(glint, ink.copy(alpha = 0.16f), style = Stroke(15.dp.toPx(), cap = StrokeCap.Round))
    drawPath(glint, brush, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
    drawPath(glint, Color.White.copy(alpha = 0.94f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    val point = rimPoint(android.graphics.PathMeasure(rim.asAndroidPath(), false), start + 0.11f)
    drawCircle(Color.White.copy(alpha = 0.12f), 7.dp.toPx(), point)
    drawCircle(Color.White.copy(alpha = 0.92f), 1.5.dp.toPx(), point)
}

/** Two coordinated rings breathe in place; reduced motion leaves a bright, stationary middle state. */
private fun DrawScope.pulseFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val pulse = phase.coerceIn(0f, 1f)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    val gap = (5f + 2.5f * pulse).dp.toPx()
    val outer = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val innerGap = 1.dp.toPx()
    val inner = smoothRectPath(Rect(-innerGap, -innerGap, size.width + innerGap, size.height + innerGap), corner + innerGap)
    drawPath(outer, ink.copy(alpha = 0.04f + 0.07f * pulse), style = Stroke((13f + 7f * pulse).dp.toPx()))
    drawPath(outer, brush, alpha = 0.55f + 0.40f * pulse, style = Stroke((2.8f + 1.2f * pulse).dp.toPx()))
    drawPath(outer, Color.White.copy(alpha = 0.45f + 0.42f * pulse), style = Stroke(0.9.dp.toPx()))
    drawPath(inner, ink.copy(alpha = 0.12f + 0.16f * pulse), style = Stroke(4.dp.toPx()))
    drawPath(inner, Color.White.copy(alpha = 0.35f + 0.48f * pulse), style = Stroke(1.1.dp.toPx()))
}

/** Four rounded energy brackets with luminous end points, following the tile's corner geometry. */
private fun DrawScope.cornersFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val pulse = phase.coerceIn(0f, 1f)
    val gap = 7.dp.toPx()
    val left = -gap
    val top = -gap
    val right = size.width + gap
    val bottom = size.height + gap
    val radius = corner + gap
    val arm = (minOf(size.width, size.height) * 0.24f).coerceIn(18.dp.toPx(), 34.dp.toPx())
    val paths = listOf(
        Path().apply {
            moveTo(left + arm, top); lineTo(left + radius, top)
            arcTo(Rect(left, top, left + radius * 2, top + radius * 2), 270f, -90f, false)
            lineTo(left, top + arm)
        },
        Path().apply {
            moveTo(right - arm, top); lineTo(right - radius, top)
            arcTo(Rect(right - radius * 2, top, right, top + radius * 2), 270f, 90f, false)
            lineTo(right, top + arm)
        },
        Path().apply {
            moveTo(right, bottom - arm); lineTo(right, bottom - radius)
            arcTo(Rect(right - radius * 2, bottom - radius * 2, right, bottom), 0f, 90f, false)
            lineTo(right - arm, bottom)
        },
        Path().apply {
            moveTo(left + arm, bottom); lineTo(left + radius, bottom)
            arcTo(Rect(left, bottom - radius * 2, left + radius * 2, bottom), 90f, 90f, false)
            lineTo(left, bottom - arm)
        },
    )
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    for (path in paths) {
        drawPath(path, ink.copy(alpha = 0.07f + 0.06f * pulse), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, ink.copy(alpha = 0.20f + 0.15f * pulse), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, brush, style = Stroke(2.7.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = 0.72f), style = Stroke(0.8.dp.toPx(), cap = StrokeCap.Round))
    }
    val tips = listOf(
        Offset(left + arm, top), Offset(left, top + arm), Offset(right - arm, top), Offset(right, top + arm),
        Offset(right, bottom - arm), Offset(right - arm, bottom), Offset(left + arm, bottom), Offset(left, bottom - arm),
    )
    for ((index, point) in tips.withIndex()) {
        val colour = spectrum[index % spectrum.size]
        drawCircle(colour.copy(alpha = 0.10f + 0.12f * pulse), (4.5f + 2f * pulse).dp.toPx(), point)
        drawCircle(Color.White.copy(alpha = 0.70f + 0.28f * pulse), 1.35.dp.toPx(), point)
    }
}

/** A path section that crosses the rim's start/end instead of disappearing at the wrap point. */
private fun rimLoopSection(rim: Path, start: Float, length: Float): Path {
    val first = ((start % 1f) + 1f) % 1f
    val end = first + length
    if (end <= 1f) return rimSection(rim, first, end)
    return Path().apply {
        addPath(rimSection(rim, first, 1f))
        addPath(rimSection(rim, 0f, end - 1f))
    }
}

/** Two opposite-moving comets, each with a tapered-looking layered tail and a white-hot head. */
private fun DrawScope.cometFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.06f), style = Stroke(13.dp.toPx()))
    drawPath(rim, brush, alpha = 0.24f, style = Stroke(2.4.dp.toPx()))
    val at = phase.coerceIn(0f, 1f)
    val heads = listOf(at, (1f - at) % 1f)
    val tails = listOf(
        rimLoopSection(rim, at - 0.19f, 0.19f),
        rimLoopSection(rim, heads[1], 0.19f),
    )
    val measure = android.graphics.PathMeasure(rim.asAndroidPath(), false)
    for (index in tails.indices) {
        val tail = tails[index]
        val head = rimPoint(measure, heads[index])
        val colour = spectrum[index % spectrum.size]
        drawPath(tail, colour.copy(alpha = 0.10f), style = Stroke(13.dp.toPx(), cap = StrokeCap.Round))
        drawPath(tail, brush, alpha = 0.72f, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        drawPath(tail, Color.White.copy(alpha = 0.36f), style = Stroke(1.1.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(colour.copy(alpha = 0.12f), 10.dp.toPx(), head)
        drawCircle(colour.copy(alpha = 0.34f), 5.dp.toPx(), head)
        drawCircle(Color.White.copy(alpha = 0.96f), 1.8.dp.toPx(), head)
    }
}

/** Three successive expanding rings, anchored by a crisp inner rim so focus never becomes vague. */
private fun DrawScope.rippleFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset.Zero, end = Offset(size.width, size.height))
    for (index in 0 until 3) {
        val wave = (phase + index / 3f) % 1f
        val gap = (3f + wave * 13f).dp.toPx()
        val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
        val fade = 1f - wave
        drawPath(rim, ink.copy(alpha = 0.07f * fade), style = Stroke((9f - wave * 4f).dp.toPx()))
        drawPath(rim, brush, alpha = 0.58f * fade, style = Stroke((2.2f - wave).dp.toPx()))
    }
    val gap = 1.5.dp.toPx()
    val core = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    drawPath(core, brush, alpha = 0.88f, style = Stroke(2.3.dp.toPx()))
    drawPath(core, Color.White.copy(alpha = 0.72f), style = Stroke(0.75.dp.toPx()))
}

/** A double spectral lens with three travelling refraction highlights, distinct from the removed crystal. */
private fun DrawScope.prismFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val brush = Brush.linearGradient(colours, start = Offset(size.width, 0f), end = Offset(0f, size.height))
    val outerGap = 7.dp.toPx()
    val outer = smoothRectPath(Rect(-outerGap, -outerGap, size.width + outerGap, size.height + outerGap), corner + outerGap)
    val innerGap = 1.5.dp.toPx()
    val inner = smoothRectPath(Rect(-innerGap, -innerGap, size.width + innerGap, size.height + innerGap), corner + innerGap)
    drawPath(outer, ink.copy(alpha = 0.09f), style = Stroke(17.dp.toPx()))
    drawPath(outer, brush, alpha = 0.24f, style = Stroke(8.dp.toPx()))
    drawPath(outer, brush, alpha = 0.94f, style = Stroke(3.4.dp.toPx()))
    drawPath(outer, Color.White.copy(alpha = 0.66f), style = Stroke(0.75.dp.toPx()))
    drawPath(inner, brush, alpha = 0.58f, style = Stroke(1.6.dp.toPx()))
    drawPath(inner, Color.White.copy(alpha = 0.52f), style = Stroke(0.6.dp.toPx()))
    for (index in 0 until 3) {
        val start = phase + index / 3f
        val glint = rimLoopSection(outer, start, 0.105f)
        val colour = spectrum[index % spectrum.size]
        drawPath(glint, colour.copy(alpha = 0.22f), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
        drawPath(glint, Color.White.copy(alpha = 0.92f), style = Stroke(1.65.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Two continuous sine-wave light ribbons and a pearl that fades at the ends of each journey. */
private fun DrawScope.waveFocus(ink: Color, spectrum: List<Color>, phase: Float) {
    val colours = if (spectrum.size == 1) listOf(spectrum[0], spectrum[0]) else spectrum
    val left = size.width * 0.06f
    val span = size.width * 0.88f
    val base = size.height + 8.dp.toPx()
    fun wave(baseY: Float, amplitude: Float, offset: Float): Path {
        val path = Path()
        for (step in 0..64) {
            val t = step / 64f
            val x = left + span * t
            val y = baseY + sin((t * 2.2f - phase * 2f + offset) * PI).toFloat() * amplitude
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        return path
    }
    val first = wave(base, 2.6.dp.toPx(), 0f)
    val second = wave(base + 4.5.dp.toPx(), 1.8.dp.toPx(), 0.65f)
    val brush = Brush.horizontalGradient(colours, startX = left, endX = left + span)
    for (path in listOf(first, second)) {
        drawPath(path, ink.copy(alpha = 0.07f), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, ink.copy(alpha = 0.16f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, brush, alpha = 0.90f, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = 0.48f), style = Stroke(0.65.dp.toPx(), cap = StrokeCap.Round))
    }
    val pearlAlpha = sin(phase * PI).toFloat().coerceIn(0f, 1f)
    val pearl = Offset(left + span * phase, base + sin((phase * 2.2f - phase * 2f) * PI).toFloat() * 2.6.dp.toPx())
    drawCircle(ink.copy(alpha = 0.15f * pearlAlpha), 8.dp.toPx(), pearl)
    drawCircle(Color.White.copy(alpha = 0.92f * pearlAlpha), 1.6.dp.toPx(), pearl)
}

/**
 * [palette] turned by [phase] of a full revolution, interpolated so a wash slides through its
 * colours instead of stepping from one to the next.
 */
private fun flowWash(palette: List<Color>, phase: Float): List<Color> {
    if (palette.size < 2) return palette
    val n = palette.size
    val at = (((phase % 1f) + 1f) % 1f) * n
    return List(n) { index ->
        val f = (index + at) % n
        val i = f.toInt() % n
        lerp(palette[i], palette[(i + 1) % n], f - f.toInt())
    }
}

/** A cracked bolt between two points: a straight line pushed off its middle by a fresh seed. */
private fun lightning(from: Offset, to: Offset, amplitude: Float, seed: Float, steps: Int = 7): Path {
    val path = Path()
    val span = to - from
    val length = span.getDistance()
    if (length < 1f) return path
    val normal = Offset(-span.y / length, span.x / length)
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val jitter = if (i == 0 || i == steps) 0f
        else sin((i * 12.9898f + seed * 78.233f) * PI).toFloat() * amplitude
        val point = from + span * t + normal * jitter
        if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    return path
}

/** A drifting nebula: a wide colour wash whose hues travel, with slow stars riding the rim. */
private fun DrawScope.nebulaFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val wash = flowWash(if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum, phase)
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.05f), style = Stroke(22.dp.toPx()))
    drawPath(rim, brush, alpha = 0.16f, style = Stroke(13.dp.toPx()))
    drawPath(rim, brush, alpha = 0.58f, style = Stroke(6.4.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.55f), style = Stroke(1.1.dp.toPx()))
    val measure = android.graphics.PathMeasure(rim.asAndroidPath(), false)
    val stars = 18
    for (i in 0 until stars) {
        val point = rimPoint(measure, i.toFloat() / stars + phase * 0.35f)
        val twinkle = 0.5f + 0.5f * sin((i * 0.9f - phase * 2f) * PI).toFloat()
        val colour = wash[i % wash.size]
        drawCircle(colour.copy(alpha = 0.10f * twinkle), 5.5.dp.toPx(), point)
        drawCircle(colour.copy(alpha = 0.72f * twinkle), 1.5.dp.toPx(), point)
        if (i % 3 == 0) drawCircle(Color.White.copy(alpha = 0.85f * twinkle), 0.7.dp.toPx(), point)
    }
}

/** One wide halo breathing in and out around a crisp rim; the quiet showiest of the set. */
private fun DrawScope.haloFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val pulse = phase.coerceIn(0f, 1f)
    val wash = flowWash(if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum, phase * 0.5f)
    val gap = (4f + 3f * pulse).dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val innerGap = 1.dp.toPx()
    val inner = smoothRectPath(
        Rect(-innerGap, -innerGap, size.width + innerGap, size.height + innerGap),
        corner + innerGap,
    )
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.04f + 0.05f * pulse), style = Stroke((26f + 8f * pulse).dp.toPx()))
    drawPath(rim, brush, alpha = 0.14f + 0.10f * pulse, style = Stroke((14f + 4f * pulse).dp.toPx()))
    drawPath(rim, brush, alpha = 0.60f + 0.30f * pulse, style = Stroke((5.5f + 1.5f * pulse).dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.62f + 0.30f * pulse), style = Stroke(1.dp.toPx()))
    drawPath(inner, ink.copy(alpha = 0.10f + 0.10f * pulse), style = Stroke(3.2.dp.toPx()))
    drawPath(inner, Color.White.copy(alpha = 0.30f + 0.30f * pulse), style = Stroke(0.9.dp.toPx()))
}

/** Four corner flares that swell together, each a cross of two tapering rays over the rim. */
private fun DrawScope.sparkleFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 6.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val wash = flowWash(if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum, phase)
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.06f), style = Stroke(12.dp.toPx()))
    drawPath(rim, brush, alpha = 0.85f, style = Stroke(2.4.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.55f), style = Stroke(0.7.dp.toPx()))
    val glow = phase.coerceIn(0f, 1f)
    val ray = (16f + 9f * glow).dp.toPx()
    val corners = listOf(
        Offset(-gap, -gap), Offset(size.width + gap, -gap),
        Offset(size.width + gap, size.height + gap), Offset(-gap, size.height + gap),
    )
    val outX = listOf(-1f, 1f, 1f, -1f)
    val outY = listOf(-1f, -1f, 1f, 1f)
    for (index in corners.indices) {
        val at = corners[index]
        val colour = wash[index % wash.size]
        drawCircle(colour.copy(alpha = 0.14f + 0.20f * glow), (7f + 3f * glow).dp.toPx(), at)
        val horizontal = at + Offset(outX[index] * ray, 0f)
        val vertical = at + Offset(0f, outY[index] * ray)
        val inwardH = at - Offset(outX[index] * ray * 0.55f, 0f)
        val inwardV = at - Offset(0f, outY[index] * ray * 0.55f)
        drawLine(colour.copy(alpha = 0.22f + 0.28f * glow), inwardH, horizontal, (3.2f + 1.2f * glow).dp.toPx(), StrokeCap.Round)
        drawLine(colour.copy(alpha = 0.22f + 0.28f * glow), inwardV, vertical, (3.2f + 1.2f * glow).dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.70f + 0.28f * glow), inwardH, horizontal, 1.1.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.70f + 0.28f * glow), inwardV, vertical, 1.1.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.94f), 1.9.dp.toPx(), at)
    }
}

/** Crackling bolts running each side of the rim; they re-crack rather than travel. */
private fun DrawScope.voltageFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val wash = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.05f), style = Stroke(15.dp.toPx()))
    drawPath(rim, brush, alpha = 0.16f, style = Stroke(3.dp.toPx()))
    val left = -gap
    val top = -gap
    val right = size.width + gap
    val bottom = size.height + gap
    val sides = listOf(
        Offset(left + corner, top) to Offset(right - corner, top),
        Offset(right, top + corner) to Offset(right, bottom - corner),
        Offset(right - corner, bottom) to Offset(left + corner, bottom),
        Offset(left, bottom - corner) to Offset(left, top + corner),
    )
    for ((index, side) in sides.withIndex()) {
        val colour = wash[index % wash.size]
        val bolt = lightning(side.first, side.second, 2.6.dp.toPx(), phase * 41f + index * 13f)
        drawPath(bolt, colour.copy(alpha = 0.28f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        drawPath(bolt, brush, alpha = 0.88f, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(bolt, Color.White.copy(alpha = 0.86f), style = Stroke(0.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Embers flying off the rim and fading, over a bright hairline; the fireworks of the set. */
private fun DrawScope.bloomFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 6.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val wash = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(size.width, size.height))
    drawPath(rim, ink.copy(alpha = 0.07f), style = Stroke(14.dp.toPx()))
    drawPath(rim, brush, alpha = 0.58f, style = Stroke(2.2.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.45f), style = Stroke(0.7.dp.toPx()))
    val measure = android.graphics.PathMeasure(rim.asAndroidPath(), false)
    val centre = Offset(size.width / 2f, size.height / 2f)
    val sparks = 26
    for (i in 0 until sparks) {
        val life = ((phase + i.toFloat() / sparks) % 1f + 1f) % 1f
        val point = rimPoint(measure, i.toFloat() / sparks)
        val away = point - centre
        val length = away.getDistance()
        if (length < 1f) continue
        val at = point + away / length * (life * 9.dp.toPx())
        val fade = 1f - life
        val colour = wash[i % wash.size]
        drawCircle(colour.copy(alpha = 0.55f * fade), (2.2f - 1.2f * life).dp.toPx(), at)
        if (i % 2 == 0) drawCircle(Color.White.copy(alpha = 0.70f * fade), (0.9f - 0.5f * life).dp.toPx(), at)
    }
}

/** A whole rim revolving through the palette, with one white glint riding the colours. */
private fun DrawScope.spectrumFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val gap = 7.dp.toPx()
    val rim = smoothRectPath(Rect(-gap, -gap, size.width + gap, size.height + gap), corner + gap)
    val wash = flowWash(if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum, phase)
    val closed = wash + wash.first()
    val brush = Brush.sweepGradient(closed, center = Offset(size.width / 2f, size.height / 2f))
    drawPath(rim, ink.copy(alpha = 0.08f), style = Stroke(18.dp.toPx()))
    drawPath(rim, brush, alpha = 0.22f, style = Stroke(9.dp.toPx()))
    drawPath(rim, brush, alpha = 0.96f, style = Stroke(3.4.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.50f), style = Stroke(0.8.dp.toPx()))
    val glint = rimLoopSection(rim, phase, 0.18f)
    drawPath(glint, Color.White.copy(alpha = 0.20f), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(glint, Color.White.copy(alpha = 0.90f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
}

/**
 * A projection field over the whole card: a hairline grid, bands drifting down it and one bright
 * scan line, and the clamps of a projector standing at the four corners outside the tile, so the
 * app reads as an object held inside the field rather than a picture with marks printed on it.
 */
private fun DrawScope.holoFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase)
    val brush = Brush.linearGradient(wash, start = Offset.Zero, end = Offset(w, h))
    val tint = wash[((phase * wash.size).toInt() % wash.size + wash.size) % wash.size]
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    val gap = 3.dp.toPx()
    val field = smoothRectPath(Rect(-gap, -gap, w + gap, h + gap), corner + gap)
    drawPath(field, brush, alpha = 0.52f, style = Stroke(1.7.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.14f), style = Stroke(0.8.dp.toPx()))
    clipPath(rim) {
        val column = w / 7f
        for (i in 1..6) {
            drawLine(Color.White.copy(alpha = 0.11f), Offset(column * i, 0f), Offset(column * i, h), 0.9.dp.toPx())
        }
        val row = h / 5f
        for (i in 1..4) {
            drawLine(Color.White.copy(alpha = 0.085f), Offset(0f, row * i), Offset(w, row * i), 0.85.dp.toPx())
        }
        // Whole revolutions only, so the sweep leaves the bottom edge as the next one enters the
        // top: the line loops instead of snapping halfway down.
        for (i in 0 until 7) {
            val y = (((i / 7f) + phase) % 1f) * h
            drawLine(brush, Offset(0f, y), Offset(w, y), 1.8.dp.toPx(), alpha = 0.22f)
        }
        val head = (phase % 1f) * (h + 36.dp.toPx()) - 18.dp.toPx()
        val tail = 32.dp.toPx()
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, tint.copy(alpha = 0.40f)), startY = head - tail, endY = head),
            topLeft = Offset(0f, head - tail), size = Size(w, tail),
        )
        drawLine(tint.copy(alpha = 0.32f), Offset(0f, head), Offset(w, head), 4.6.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.92f), Offset(0f, head), Offset(w, head), 1.9.dp.toPx())
    }
    // Corner clamps: the arms stand clear of the tile and close around it, so the icon sits inside
    // the field instead of under four marks drawn on top of it.
    val out = 7.dp.toPx()
    val arm = 18.dp.toPx()
    val spots = listOf(
        Triple(Offset(-out, -out), 1f, 1f),
        Triple(Offset(w + out, -out), -1f, 1f),
        Triple(Offset(w + out, h + out), -1f, -1f),
        Triple(Offset(-out, h + out), 1f, -1f),
    )
    for ((index, spot) in spots.withIndex()) {
        val (at, dx, dy) = spot
        val along = at + Offset(arm * dx, 0f)
        val down = at + Offset(0f, arm * dy)
        // One colour per clamp, taken round the wash, so the four corners read as four lamps.
        val colour = wash[(index * wash.size / 4) % wash.size]
        drawLine(colour.copy(alpha = 0.30f), at, along, 7.dp.toPx(), StrokeCap.Round)
        drawLine(colour.copy(alpha = 0.30f), at, down, 7.dp.toPx(), StrokeCap.Round)
        drawLine(colour, at, along, 3.2.dp.toPx(), StrokeCap.Round)
        drawLine(colour, at, down, 3.2.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.90f), at, at + Offset(arm * 0.72f * dx, 0f), 1.7.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.90f), at, at + Offset(0f, arm * 0.72f * dy), 1.7.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.92f), 2.dp.toPx(), at)
    }
}

/** A radar sweep turning out of the card's centre, its trailing wedge lighting range rings and blips. */
private fun DrawScope.radarFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val centre = Offset(w / 2f, h / 2f)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase * 0.25f)
    val tint = wash.first()
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    drawPath(rim, tint.copy(alpha = 0.30f), style = Stroke(1.2.dp.toPx()))
    drawPath(rim, Color.White.copy(alpha = 0.16f), style = Stroke(0.6.dp.toPx()))
    for (i in 1..3) {
        val rx = w / 2f * i / 3f
        val ry = h / 2f * i / 3f
        drawOval(
            tint.copy(alpha = 0.10f),
            topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
            style = Stroke(0.8.dp.toPx()),
        )
    }
    val radius = hypot(w.toDouble(), h.toDouble()).toFloat() / 2f
    val angle = phase * 360f - 90f
    val rad = angle * PI.toFloat() / 180f
    val dir = Offset(cos(rad), sin(rad))
    val wedge = Path().apply {
        moveTo(centre.x, centre.y)
        arcTo(Rect(centre - Offset(radius, radius), centre + Offset(radius, radius)), angle - 58f, 58f, false)
        close()
    }
    clipPath(rim) {
        drawPath(
            wedge,
            Brush.linearGradient(
                listOf(wash[wash.size / 2].copy(alpha = 0.30f), Color.Transparent),
                start = centre, end = centre + dir * radius,
            ),
        )
        drawLine(Color.White.copy(alpha = 0.55f), centre, centre + dir * radius, 1.3.dp.toPx())
        drawCircle(Color.White.copy(alpha = 0.85f), 1.6.dp.toPx(), centre)
        val blips = listOf(
            Triple(0.66f, 0.30f, 0.9f), Triple(0.30f, 0.64f, 0.7f),
            Triple(0.76f, 0.72f, 1f), Triple(0.22f, 0.26f, 0.6f),
        )
        for ((fx, fy, strength) in blips) {
            val at = Offset(w * fx, h * fy)
            val delta = (((kotlin.math.atan2(at.y - centre.y, at.x - centre.x) * 180f / PI.toFloat() - angle) % 360f) + 360f) % 360f
            val lit = if (delta > 180f) 0f else (1f - delta / 46f).coerceIn(0f, 1f) * strength
            if (lit > 0.01f) {
                drawCircle(wash.last().copy(alpha = 0.30f * lit), (6f * lit).dp.toPx(), at)
                drawCircle(Color.White.copy(alpha = 0.90f * lit), 1.5.dp.toPx(), at)
            }
        }
    }
}

/** A honeycomb shield: hex cells lighting up only near the edge, four emitters breathing at the corners. */
private fun DrawScope.hexFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase * 0.4f)
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    drawPath(rim, wash.first().copy(alpha = 0.24f), style = Stroke(1.dp.toPx()))
    val r = 15.dp.toPx()
    val hexW = 1.7320508f * r
    val rowH = 1.5f * r
    val band = minOf(w, h) * 0.20f
    val points = Array(6) { i ->
        val a = (-90f + i * 60f) * PI.toFloat() / 180f
        Offset(cos(a) * r, sin(a) * r)
    }
    clipPath(rim) {
        var row = 0
        var y = 0f
        while (y <= h + r) {
            val offsetX = if (row % 2 == 0) 0f else hexW / 2f
            var x = offsetX - hexW
            while (x <= w + hexW) {
                val edge = minOf(x, w - x, y, h - y)
                if (edge >= 0f && edge < band) {
                    val near = 1f - edge / band
                    val ripple = 0.5f + 0.5f * sin((near * 3.2f - phase * 2f) * PI).toFloat()
                    val cell = Path()
                    for (i in 0 until 6) {
                        val p = Offset(x + points[i].x, y + points[i].y)
                        if (i == 0) cell.moveTo(p.x, p.y) else cell.lineTo(p.x, p.y)
                    }
                    cell.close()
                    val tint = wash[((row + (x / hexW).toInt()) % wash.size + wash.size) % wash.size]
                    drawPath(cell, tint.copy(alpha = 0.10f + 0.30f * near * ripple), style = Stroke(0.9.dp.toPx()))
                    if (ripple > 0.86f) drawCircle(Color.White.copy(alpha = 0.32f * near), 1.dp.toPx(), Offset(x, y))
                }
                x += hexW
            }
            y += rowH
            row++
        }
    }
    val at = 9.dp.toPx()
    val spots = listOf(Offset(at, at), Offset(w - at, at), Offset(w - at, h - at), Offset(at, h - at))
    for ((i, spot) in spots.withIndex()) {
        val bloom = 0.5f + 0.5f * sin((phase * 2f + i * 0.25f) * PI).toFloat()
        drawCircle(wash[i % wash.size].copy(alpha = 0.22f + 0.20f * bloom), (7f + 2f * bloom).dp.toPx(), spot)
        drawCircle(Color.White.copy(alpha = 0.80f), 1.5.dp.toPx(), spot)
    }
}

/** Tilted orbits sailing around the card, each star trailing light: the one style with depth outside it. */
private fun DrawScope.orbitFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val centre = Offset(w / 2f, h / 2f)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase * 0.3f)
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    drawPath(rim, Color.White.copy(alpha = 0.10f), style = Stroke(0.8.dp.toPx()))
    val rings = listOf(
        Triple(-18f, 0.62f, 0.42f),
        Triple(14f, 0.56f, 0.32f),
        Triple(-4f, 0.48f, 0.52f),
    )
    for ((index, ring) in rings.withIndex()) {
        val (tilt, fx, fy) = ring
        val rx = w * fx
        val ry = h * fy
        val colour = wash[index % wash.size]
        rotate(tilt, centre) {
            drawOval(
                colour.copy(alpha = 0.16f),
                topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
                style = Stroke(1.1.dp.toPx()),
            )
            drawOval(
                Color.White.copy(alpha = 0.10f),
                topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
                style = Stroke(0.5.dp.toPx()),
            )
        }
        val angle = phase * 360f + index * 120f
        fun point(atAngle: Float): Offset {
            val a = atAngle * PI.toFloat() / 180f
            val x = cos(a) * rx
            val y = sin(a) * ry
            val t = tilt * PI.toFloat() / 180f
            return centre + Offset(x * cos(t) - y * sin(t), x * sin(t) + y * cos(t))
        }
        val head = point(angle)
        val tail = point(angle - 26f)
        drawLine(colour.copy(alpha = 0.40f), tail, head, 2.4.dp.toPx(), StrokeCap.Round)
        drawCircle(colour.copy(alpha = 0.22f), 7.dp.toPx(), head)
        drawCircle(colour.copy(alpha = 0.70f), 2.6.dp.toPx(), head)
        drawCircle(Color.White.copy(alpha = 0.95f), 1.2.dp.toPx(), head)
    }
}

/** A signal that keeps slipping: split red and cyan edges, and short bursts of torn slices. */
private fun DrawScope.glitchFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase)
    val cycle = (phase * 3f) % 1f
    val burst = if (cycle < 0.22f) 1f - cycle / 0.22f else 0f
    val seed = floor(phase * 3f) * 7.13f
    val split = (1.1f + 2.6f * burst).dp.toPx()
    translate(-split, 0f) {
        drawPath(rim, Color(0xFFFF2E63).copy(alpha = 0.26f + 0.40f * burst), style = Stroke(1.6.dp.toPx()))
    }
    translate(split, 0f) {
        drawPath(rim, Color(0xFF29E7FF).copy(alpha = 0.26f + 0.40f * burst), style = Stroke(1.6.dp.toPx()))
    }
    drawPath(rim, Color.White.copy(alpha = 0.34f), style = Stroke(0.8.dp.toPx()))
    if (burst > 0.02f) {
        clipPath(rim) {
            for (i in 0 until 5) {
                val noise = sin(seed + i * 78.233f) * 43758.5453f
                val f = noise - floor(noise)
                val y = f * h
                val band = (2f + 4f * (1f - burst)).dp.toPx()
                val shift = (f - 0.5f) * 20.dp.toPx() * burst
                val tint = wash[(i + (phase * 6f).toInt()) % wash.size]
                drawRect(tint.copy(alpha = 0.20f * burst), topLeft = Offset(shift, y), size = Size(w, band))
                drawRect(Color.White.copy(alpha = 0.18f * burst), topLeft = Offset(shift, y), size = Size(w, 0.8.dp.toPx()))
            }
        }
    }
}

/** A horizon ring inside the card with three accretion arcs turning at different speeds behind it. */
private fun DrawScope.singularityFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val centre = Offset(w / 2f, h / 2f)
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase)
    for (i in 1..2) {
        val gap = (2f + i * 3f).dp.toPx()
        val halo = smoothRectPath(Rect(-gap, -gap, w + gap, h + gap), corner + gap)
        drawPath(halo, wash[i % wash.size].copy(alpha = 0.06f / i), style = Stroke(4.dp.toPx() / i))
    }
    val gap = 1.2.dp.toPx()
    val horizon = smoothRectPath(Rect(gap, gap, w - gap, h - gap), (corner - gap).coerceAtLeast(1f))
    drawPath(horizon, wash.first().copy(alpha = 0.30f), style = Stroke(5.dp.toPx()))
    drawPath(horizon, Color.White.copy(alpha = 0.78f), style = Stroke(1.1.dp.toPx()))
    val arcs = listOf(
        Triple(0.46f, 0.34f, -12f),
        Triple(0.40f, 0.27f, 9f),
        Triple(0.33f, 0.21f, -3f),
    )
    for ((index, arc) in arcs.withIndex()) {
        val (fx, fy, tilt) = arc
        val rx = w * fx
        val ry = h * fy
        val colour = wash[(index + 1) % wash.size]
        rotate(tilt, centre) {
            val start = phase * 360f * (if (index % 2 == 0) 1f else -1f) + index * 120f
            drawArc(
                colour.copy(alpha = 0.20f), start, 76f, false,
                topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
                style = Stroke((7f - index).dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                colour.copy(alpha = 0.85f), start, 76f, false,
                topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
                style = Stroke((2.6f - index * 0.4f).dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                Color.White.copy(alpha = 0.55f), start + 58f, 18f, false,
                topLeft = centre - Offset(rx, ry), size = Size(rx * 2f, ry * 2f),
                style = Stroke(0.9.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

/** Circuit traces in from all four edges, pads at every bend, and pulses running the copper. */
private fun DrawScope.circuitFocus(ink: Color, spectrum: List<Color>, corner: Float, phase: Float) {
    val w = size.width
    val h = size.height
    val colours = if (spectrum.size == 1) listOf(spectrum[0], ink) else spectrum
    val wash = flowWash(colours, phase * 0.2f)
    val rim = smoothRectPath(Rect(0f, 0f, w, h), corner)
    drawPath(rim, Color.White.copy(alpha = 0.10f), style = Stroke(0.8.dp.toPx()))
    val inset = 8.dp.toPx()
    val jog = 4.dp.toPx()
    val margin = 20.dp.toPx()
    val traces = listOf(
        listOf(
            Offset(corner + margin, inset), Offset(w * 0.30f, inset), Offset(w * 0.30f, inset + jog),
            Offset(w * 0.62f, inset + jog), Offset(w * 0.62f, inset), Offset(w - corner - margin, inset),
        ),
        listOf(
            Offset(w - corner - margin, h - inset), Offset(w * 0.66f, h - inset), Offset(w * 0.66f, h - inset - jog),
            Offset(w * 0.36f, h - inset - jog), Offset(w * 0.36f, h - inset), Offset(corner + margin, h - inset),
        ),
        listOf(
            Offset(inset, corner + margin), Offset(inset, h * 0.34f), Offset(inset + jog, h * 0.34f),
            Offset(inset + jog, h * 0.70f), Offset(inset, h * 0.70f), Offset(inset, h - corner - margin),
        ),
        listOf(
            Offset(w - inset, h - corner - margin), Offset(w - inset, h * 0.64f), Offset(w - inset - jog, h * 0.64f),
            Offset(w - inset - jog, h * 0.30f), Offset(w - inset, h * 0.30f), Offset(w - inset, corner + margin),
        ),
    )
    for ((index, points) in traces.withIndex()) {
        val path = Path()
        for ((i, p) in points.withIndex()) if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        val colour = wash[index % wash.size]
        drawPath(path, colour.copy(alpha = 0.10f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, colour.copy(alpha = 0.55f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = 0.35f), style = Stroke(0.6.dp.toPx(), cap = StrokeCap.Round))
        for (p in points) {
            drawCircle(colour.copy(alpha = 0.30f), 3.4.dp.toPx(), p)
            drawCircle(Color.White.copy(alpha = 0.55f), 1.1.dp.toPx(), p)
        }
        val measure = android.graphics.PathMeasure(path.asAndroidPath(), false)
        val t = ((phase + index * 0.27f) % 1f + 1f) % 1f
        val point = FloatArray(2)
        measure.getPosTan(measure.length * t, point, null)
        val at = Offset(point[0], point[1])
        drawCircle(colour.copy(alpha = 0.35f), 6.dp.toPx(), at)
        drawCircle(colour.copy(alpha = 0.85f), 2.4.dp.toPx(), at)
        drawCircle(Color.White.copy(alpha = 0.95f), 1.dp.toPx(), at)
    }
}

private fun GraphicsLayerScope.zoom(scale: Float) {
    val t = (scale - 1f) / (FOCUSED_SCALE - 1f)
    scaleX = 1f + t * (focusedPx(size.width) / size.width - 1f)
    scaleY = 1f + t * (focusedPx(size.height) / size.height - 1f)
}

/**
 * Tile faces by artwork and pixel size. A face is a path drawn with anti-aliasing on the CPU: made
 * on a tile's first draw, the whole grid's took the main thread about 120 ms in the frame the tiles
 * first appear on a cold start (Xiaomi MiTV-MFTR0, release build; more on slower TVs). Home makes
 * them on background threads before it shows the tiles ([prepare]); a tile only draws them.
 * Kept while the artwork is: AppCatalog keeps that as long as the app is installed and unchanged.
 */
object TileFaces {
    private val made = java.util.WeakHashMap<ImageBitmap, HashMap<Long, ImageBitmap>>()

    /** Bumped when [prepare] has made a batch; tiles read it while drawing. */
    var version by mutableIntStateOf(0); private set

    /** Set while [prepare] is making faces: a tile then draws its artwork until its face is made. */
    @Volatile var background = false; private set

    /** The size [prepare] last made the faces at rest, packed as in [made]'s keys. */
    @Volatile private var restKey = 0L

    /**
     * Drops the faces at any other size than at rest (the focused ones, about 250 KB each): a tile
     * makes its own again when it is next focused. For the system's low-memory signals.
     */
    fun trimMemory() = synchronized(made) {
        val keep = restKey
        for (sizes in made.values) sizes.keys.retainAll { it == keep }
    }

    fun ready(back: ImageBitmap, w: Int, h: Int): ImageBitmap? =
        synchronized(made) { made[back]?.get((w.toLong() shl 32) or h.toLong()) }

    fun face(back: ImageBitmap, w: Int, h: Int, radius: Float, rimWidth: Float): ImageBitmap {
        val key = (w.toLong() shl 32) or h.toLong()
        synchronized(made) { made[back]?.get(key) }?.let { return it }
        val face = tileFace(back, w, h, radius, rimWidth)
        synchronized(made) { made.getOrPut(back) { HashMap(2) }[key] = face }
        return face
    }

    /**
     * Makes the faces of [arts] at rest on a screen [screenW] px wide at [density], as AppTile will
     * draw them, several at a time; with [focused], the focused faces instead. Off the main thread.
     * Sizes worked out exactly as AppTile's: a face of another size is simply made there.
     */
    suspend fun prepare(arts: List<TileArt>, screenW: Int, density: Float, focused: Boolean = false) = coroutineScope {
        val tileW = restTileWidth((screenW / density).dp, AerialSettings.homeColumns).value * density
        val tileH = tileW * 9f / 16f
        val w = tileW.roundToInt()
        val h = tileH.roundToInt()
        val fw = if (focused) focusedPx(tileW) else w
        val fh = if (focused) focusedPx(tileH) else h
        val radius = Corner.value * density * fw / w
        val rim = 0.5f * density * fw / w
        if (!focused) {
            val key = (w.toLong() shl 32) or h.toLong()
            // Another number of apps a row: the faces at the old size go, focused ones too.
            val resized = restKey != 0L && restKey != key
            restKey = key
            if (resized) trimMemory()
        }
        val todo = arts.distinctBy { System.identityHashCode(it.back) }.filter { ready(it.back, fw, fh) == null }
        if (todo.isEmpty()) return@coroutineScope
        // Only for the faces at rest: the focused ones are made ahead of need, and a tile focused
        // before its turn still makes its own.
        if (!focused) background = true
        try {
            // A few at a time, so the tiles appear in order (and Home's first frames keep a core).
            for (batch in todo.chunked(BATCH)) {
                batch.map { art -> async { runCatching { face(art.back, fw, fh, radius, rim) } } }.awaitAll()
                // Rest faces replace raw artwork already on screen, so those tiles must redraw.
                // Focused faces are simply ready for a future draw; bumping the global version for
                // every prewarm batch needlessly redraws the whole grid while the user is moving.
                if (!focused) withContext(Dispatchers.Main) { version++ }
            }
        } finally {
            if (!focused) background = false
        }
    }

    private const val BATCH = 5
}

private fun tileFace(back: ImageBitmap, w: Int, h: Int, radius: Float, rimWidth: Float): ImageBitmap {
    val src = back.asAndroidBitmap()
    val bitmap = createBitmap(w, h)
    android.graphics.Canvas(bitmap).apply {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                .apply { setLocalMatrix(Matrix().apply { setScale(w.toFloat() / src.width, h.toFloat() / src.height) }) }
        }
        drawPath(smoothRectPath(Rect(0f, 0f, w.toFloat(), h.toFloat()), radius).asAndroidPath(), fill)
        drawBitmap(tileRim(w, h, radius, rimWidth, RIM_AT_REST).asAndroidBitmap(), 0f, 0f, null)
    }
    return bitmap.frozen().asImageBitmap()
}

/** The tile's rim: a hairline just inside its continuous outline, white at [alpha] on clear. */
private fun tileRim(w: Int, h: Int, radius: Float, width: Float, alpha: Float = 1f): ImageBitmap = baked(listOf("tile-rim", w, h, radius, width, alpha)) {
    val bitmap = createBitmap(w, h)
    android.graphics.Canvas(bitmap).apply {
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.White.copy(alpha = alpha).toArgb() }
        drawPath(smoothRectPath(Rect(0f, 0f, w.toFloat(), h.toFloat()), radius).asAndroidPath(), white)
        val inner = smoothRectPath(Rect(width, width, w - width, h - width), radius - width).asAndroidPath()
        drawPath(inner, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
    }
    bitmap.frozen().asImageBitmap()
}

/** A tile's shadow, soft black under its continuous outline; [ext] px of it lie outside the tile on each side. */
private class TileShadow(val image: ImageBitmap, val ext: Float)

private fun tileShadow(w: Int, h: Int, corner: Float, blur: Float): TileShadow = baked(listOf("shadow", w, h, corner, blur)) {
    val ext = ceil(blur * 1.5f)
    val bitmap = createBitmap(w + 2 * ext.toInt(), h + 2 * ext.toInt())
    android.graphics.Canvas(bitmap).apply {
        translate(ext, ext)
        drawPath(
            smoothRectPath(Rect(0f, 0f, w.toFloat(), h.toFloat()), corner).asAndroidPath(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.Black.copy(alpha = 0.7f).toArgb()
                maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            },
        )
    }
    TileShadow(bitmap.frozen().asImageBitmap(), ext)
}

/** The high-contrast frame at its full gap; [ext] px of the picture lie outside the tile on each side. */
private class RingFrame(val image: ImageBitmap, val ext: Float)

private fun ringFrame(w: Int, h: Int, corner: Float, gap: Float, width: Float, dp: Float, pane: Int): RingFrame =
    baked(listOf("ring", w, h, corner, gap, width, dp, pane)) {
        val out = gap + width / 2
        val halo = gap + width + dp
        val ext = ceil(halo + dp + 1f)
        val bitmap = createBitmap(w + 2 * ext.toInt(), h + 2 * ext.toInt())
        val canvas = android.graphics.Canvas(bitmap).apply { translate(ext, ext) }
        // Each line follows the tile's continuous corner, centred [d] outside its edge.
        fun around(d: Float) = smoothRectPath(Rect(-d, -d, w + d, h + d), corner + d).asAndroidPath()
        fun line(lineWidth: Float, color: Color) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = lineWidth
            this.color = color.toArgb()
        }
        // A faint dark edge outside the white one keeps the frame visible over bright sky or snow.
        canvas.drawPath(around(halo), line(2 * dp, Color.Black.copy(alpha = 0.3f)))
        // The frame's pane: cool white unless the owner picked a smoke, graphite or another
        // (AerialSettings.ringStyle) — the same nine the plate under the row offers.
        val rim = ringColor(pane)
        // The glass edge glows rather than being drawn: a soft white band under the lit line, so the
        // frame reads as the rim of a lens and not as a painted outline.
        canvas.drawPath(around(out), line(9 * dp, rim.copy(alpha = 0.10f)).apply {
            maskFilter = BlurMaskFilter(5 * dp, BlurMaskFilter.Blur.NORMAL)
        })
        // Lit like the glass it sits on: brightest where light falls from the top left and at the
        // far corner, still near white everywhere so it reads from across the room.
        canvas.drawPath(around(out), line(width, rim).apply {
            shader = LinearGradient(
                -out, -out, -out, h + out,
                intArrayOf(rim.toArgb(), rim.copy(alpha = 0.45f).toArgb(), rim.copy(alpha = 0.86f).toArgb()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        })
        // A thin inner line of light: the far wall of the glass, seen through its thickness.
        canvas.drawPath(around(out - width / 2 - 0.75f * dp), line(dp, rim.copy(alpha = 0.55f)))
        // And a hairline of shadow just inside that, so the rim has a near and a far wall.
        canvas.drawPath(around(out - width / 2 - 1.75f * dp), line(0.75f * dp, Color.Black.copy(alpha = 0.18f)))
        RingFrame(bitmap.frozen().asImageBitmap(), ext)
    }

