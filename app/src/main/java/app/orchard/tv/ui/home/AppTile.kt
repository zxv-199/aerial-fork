package app.orchard.tv.ui.home

import app.orchard.tv.settings.SceneProfiles
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.util.LruCache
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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.isSpecified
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.IconStyle
import app.orchard.tv.system.Sounds
import app.orchard.tv.ui.components.isSelect
import app.orchard.tv.ui.components.frozen
import app.orchard.tv.ui.components.baked
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.components.DiagLayers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.roundToInt

// D-pad remotes give no tilt to follow, so the lift itself has to read from across the room.
internal const val FOCUSED_SCALE = 1.15f
private const val PRESSED_SCALE = .965f
internal val FocusFrameOutset = 7.dp
internal val FocusLift = 1.8.dp
// Keep the standard lift through the original scale range. Above it only the extra
// magnification yields to the available pitch, so a complete ring always fits.
private const val ReferenceIconScale = 1.08f
private const val MinFocusZoom = 1.025f

internal fun tileIconLimit(width: Dp, gap: Dp): Int {
    val pair = width + (width + FocusFrameOutset * 2) * MinFocusZoom
    return ((width + gap - .5.dp) * 2 / pair * AerialSettings.DEFAULT_SCALE_PERCENT).toInt()
        .coerceIn(AerialSettings.DEFAULT_SCALE_PERCENT, AerialSettings.APP_ICON_SIZE_MAX)
}

internal fun tileFocusZoom(width: Dp, gap: Dp, scale: Float): Float {
    val focusRoom = (width + gap - .5.dp) * (2f / maxOf(ReferenceIconScale, scale)) - width
    return (focusRoom / (width + FocusFrameOutset * 2)).coerceIn(1f, FOCUSED_SCALE)
}

// A focused tile reaches its widest point where the lift starts giving way to the pitch.
internal fun tileRingScale(width: Dp, gap: Dp, limit: Int): Float {
    val peak = minOf(ReferenceIconScale, limit.toFloat() / AerialSettings.DEFAULT_SCALE_PERCENT)
    return peak * tileFocusZoom(width, gap, peak)
}

private fun Rect.scaledAboutCenter(scale: Float): Rect {
    val dx = width * (scale - 1f) / 2f
    val dy = height * (scale - 1f) / 2f
    return Rect(left - dx, top - dy, right + dx, bottom + dy)
}

/** Use spare space in a centred, isolated logo. Keep banners and offset artwork intact. */
internal fun Rect.fitTileLogo(): Rect {
    if (isEmpty || center.x !in 0.46f..0.54f || center.y !in 0.46f..0.54f) return this
    val factor = minOf(1.10f, .64f / width, .72f / height)
    return if (factor > 1f) scaledAboutCenter(factor) else this
}

/** Half a sine wave, so a back-and-forth eases through each turn. */
private val SineEasing = Easing { t -> (1f - cos(PI * t).toFloat()) / 2f }
private class TileBounds {
    var coordinates: LayoutCoordinates? = null
    fun scaled(scale: Float): Rect? =
        coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.scaledAboutCenter(scale)
}

private val ShadowBlur = 14.dp
private val ShadowDrop = 12.dp

/** Home shares one phase across tiles, so a moving sparkle never restarts at the seam. */
@Composable
internal fun rememberFocusPhase(active: Boolean, periodMs: Int): State<Float>? {
    if (!active || periodMs <= 0 || !LocalWindowInfo.current.isWindowFocused) return null
    return rememberInfiniteTransition(label = "focus loop").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(periodMs * 100 / SceneProfiles.finish.speed, easing = LinearEasing),
        ),
        label = "perimeter position",
    )
}

/**
 * One app on the home screen, drawn the tvOS way: it lifts toward you when focused, a soft light
 * lies across its top edge, its name appears beneath it, and it leans and springs back when you
 * push against the edge of the grid. Adaptive icons keep their two layers, so the logo shifts
 * against its background when the tile leans.
 */
@Composable
internal fun AppTile(
    app: AppEntry,
    width: Dp,
    height: Dp,
    gap: Dp,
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
    /** Home draws its selected-only shelf caption outside the ornamental frame. */
    showName: Boolean = true,
    /** The shelf's first row becomes part of the grid as the plate fades away. */
    gridNameReveal: (() -> Float)? = null,
    /** The name sits on the glass plate, which ends just under it: it does not step down past the focus frame. */
    nameOnPlate: Boolean = false,
    /** Keep the focus target attached even when a distant tile has no display list. */
    drawTile: Boolean = true,
    /** The shelf scales the art, state effects and name together. */
    shelfScale: Float = 1f,
    iconPercent: Int,
    shelfTravel: (() -> Float)? = null,
    sharedPhase: State<Float>? = null,
    reflection: Color = Color.Unspecified,
    launchProgress: State<Float>? = null,
    previewFocus: Boolean = false,
    animateFocus: Boolean = enabled,
    focusCache: TileFocusCache? = null,
) {
    val reduced = LocalReducedMotion.current
    val look = LocalAssignedLook.current
    val focusStyle = look.focus
    val iconStyle = look.icon
    val accent = look.accent
    val requestedScale = iconPercent.toFloat() / AerialSettings.DEFAULT_SCALE_PERCENT
    val iconScale = shelfScale * requestedScale
    val pitch = width + gap
    val focusZoom = tileFocusZoom(width, gap, requestedScale)
    val frameMargin = ((pitch / requestedScale - width / 2) / focusZoom - width / 2).coerceAtLeast(0.dp)
    val faceClip = remember(iconStyle) {
        RoundedCornerShape(if (iconStyle == IconStyle.Obsidian) 0.dp else iconStyle.cornerDp.dp)
    }
    val visualWidth = width
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var focused by remember { mutableStateOf(false) }
    val highlighted = previewFocus || focused || moving
    var pressed by remember { mutableStateOf(false) }
    // Click and long-press callbacks need the latest bounds, but they do not need Compose state.
    val bounds = remember { TileBounds() }
    val currentIconScale by rememberUpdatedState(iconScale)
    val currentLaunchScale by rememberUpdatedState(iconScale * if (reduced) 1f else focusZoom)
    fun tileBounds() = bounds.scaled(currentIconScale)
    fun launchBounds() = bounds.scaled(currentLaunchScale)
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
            pressed -> focusZoom * PRESSED_SCALE
            highlighted -> focusZoom
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = if (pressed) 2800f else 950f),
        label = "tile-scale",
    )
    // Let the render node animate the scale. Re-record the face only at the point where its
    // source resolution changes, rather than at every intermediate zoom value.
    val enlarged by remember(iconScale) { derivedStateOf { needsLargeFace(scale * iconScale) } }
    val liftState = animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 740f),
        label = "tile-lift",
    )
    val lift by liftState
    val floating = !reduced && !moving && !AerialSettings.lite
    val rise = if (floating) FocusLift * shelfScale else 0.dp
    // The frame comes on quickly with the zoom and goes off faster still, so moving along a row
    // never shows two frames at once. It grows out from the tile's edge to its place.
    val ringInState = animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = if (highlighted) 950f else 1800f),
        label = "tile-ring-in",
    )
    val ringIn by ringInState
    // Whether the shadow and the frame are there at all changes once per focus move; the values
    // themselves are read only in the layers and draws below. Read in composition, every frame of
    // the springs recomposed the whole tile and threw away its drawing cache.
    val showShadow by remember { derivedStateOf { liftState.value > 0.01f } }
    val finish = SceneProfiles.finish
    val showFrame = highlighted && finish.glow > 0

    // tvOS "jiggle" while the app is being moved.
    val wobble = if (moving && animateFocus && !reduced) {
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            initialValue = -1.3f, targetValue = 1.3f,
            // A sine, not a triangle: linear turned back hard at each end and read as a buzz.
            animationSpec = infiniteRepeatable(tween(130, easing = SineEasing), RepeatMode.Reverse),
            label = "jiggle-angle",
        )
    } else null
    val focusPhase = sharedPhase ?: rememberFocusPhase(
        drawTile && animateFocus && showFrame && !reduced, focusStyle.periodMs,
    )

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

    val launchLayer = if (launchProgress == null) Modifier else Modifier.graphicsLayer {
        val amount = launchProgress.value
        scaleX = 1f - .055f * amount
        scaleY = scaleX
        translationY = 2.dp.toPx() * amount
    }
    Box(modifier.size(width, height).then(launchLayer), contentAlignment = Alignment.Center) {
        if (drawTile && showShadow && !AerialSettings.lite && DiagLayers.shows("shadow")) {
            // A lifted tile casts a soft shadow below it, as cards do on tvOS. The system's
            // elevation shadow is too faint to read on a TV; this one is baked, so it costs one
            // image draw while a tile is lifted.
            Spacer(
                Modifier
                    .size(visualWidth, height)
                    .graphicsLayer {
                        zoom(scale, iconScale)
                        rotationY = leanY.value
                        rotationX = leanX.value
                        rotationZ = wobble?.value ?: 0f
                        translationX = push.value.x
                        translationY = push.value.y + (ShadowDrop.toPx() + rise.toPx() * .7f) * lift
                        cameraDistance = 14f * density
                        alpha = lift * opacity()
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .drawWithCache {
                        val shadow = TileShadows.get(size.width.roundToInt(), size.height.roundToInt(), iconStyle, density)
                        onDrawBehind { translate(-shadow.ext, -shadow.ext) { drawImage(shadow.image) } }
                    },
            )
        }
        Box(
            Modifier
                .size(visualWidth, height)
                .onPlaced { bounds.coordinates = it }
                .graphicsLayer {
                    alpha = opacity()
                    // Fading into the screensaver, without an offscreen buffer per tile: every tile
                    // of both rows fades at once (Xiaomi MiTV-MFTR0 over the aerial film, four
                    // screensaver entries: 49 janky frames with the buffers, 27 without). The logo
                    // over the plate lets a little of it through meanwhile, unseen in a fade that short.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    zoom(scale, iconScale)
                    rotationY = leanY.value
                    rotationX = leanX.value
                    rotationZ = wobble?.value ?: 0f
                    translationX = push.value.x
                    translationY = push.value.y - rise.toPx() * lift
                    cameraDistance = 14f * density
                    // The plain rounded rect holds the continuous outline the tile draws itself,
                    // and the hardware clips to it for free.
                    shape = faceClip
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
                            onLongPress(tileBounds())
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
                            onLongPress(tileBounds())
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
                                    onLongPress(tileBounds())
                                }
                            }
                        }
                    } else if (e.type == KeyEventType.KeyUp) {
                        longPressJob?.cancel()
                        if (pressed && !longFired) {
                            Sounds.select()
                            onClick(launchBounds())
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
                            click(launchBounds())
                        },
                        onLongPress = {
                            pressed = false
                            runCatching { focusRequester.requestFocus() }
                            Sounds.select()
                            longPress(tileBounds())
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
                    onClick { Sounds.select(); click(launchBounds()); true }
                    onLongClick { Sounds.select(); longPress(tileBounds()); true }
                }
                .focusable(enabled),
        ) {
            val art = app.art
            val resources = LocalContext.current.resources
            val banner = if (drawTile && iconStyle.pairedOutline != null && art.fore == null && !art.placeholder)
                BannerMarks.rememberMark(art.back) else null
            if (drawTile) Spacer(Modifier.fillMaxSize().drawWithCache {
                val w = size.width.roundToInt().coerceAtLeast(1)
                val h = size.height.roundToInt().coerceAtLeast(1)
                val rest = TileFace(art, w, h, iconStyle, density)
                val large = rest.enlarged()
                fun light(face: TileFace): (DrawScope.() -> Unit)? {
                    if (!showFrame || (art.fore == null && banner == null)) return null
                    val box = Rect(0f, 0f, face.w.toFloat(), face.h.toFloat())
                    val brush = focusGlass(focusStyle, box) ?: return null
                    val outline = tileContour(box, iconStyle, face.unit)
                    return { drawPath(outline, brush) }
                }
                val edge = if (reflection.isSpecified) tileReflection(w, h, iconStyle, density) else null
                val tint = if (edge != null) ColorFilter.tint(reflection) else null
                val at = when {
                    banner == null -> art.foreAt.fitTileLogo()
                    banner === art.back -> Rect(.105f, .105f, .895f, .895f)
                    else -> Rect(.054f, .054f, .946f, .946f)
                }
                val photo = if (banner === art.back) tileContour(
                    Rect(at.left*w, at.top*h, at.right*w, at.bottom*h), IconStyle.Titanium, density
                ) else null
                val restLight = light(rest)
                val largeLight = light(large)
                val restPainter by lazy(LazyThreadSafetyMode.NONE) { TileFaces.direct(rest, resources) }
                val focusPainter by lazy(LazyThreadSafetyMode.NONE) { TileFaces.direct(large, resources) }
                onDrawBehind {
                    val face = if (enlarged) large else rest
                    val pw = face.w
                    val ph = face.h
                    val prepared = TileFaces.ready(face)
                    if (prepared == null) {
                        // Observe a miss for this app or its shared shell. Cold sizes use the same
                        // artwork and shaders directly without making bitmaps on the UI thread.
                        TileFaces.revisionOf(face)
                    }
                    scale(size.width / pw, size.height / ph, pivot = Offset.Zero) {
                        if (prepared != null) drawImage(prepared) else {
                            (if (enlarged) focusPainter else restPainter).draw(drawContext.canvas.nativeCanvas)
                        }
                        (banner ?: art.fore)?.let { fore ->
                            (if (face === large) largeLight else restLight)?.invoke(this)
                            if (photo != null) return@let
                            val px = if (AerialSettings.lite) 0f else leanY.value / 7f * pw * .035f
                            val py = if (AerialSettings.lite) 0f else -leanX.value / 7f * ph * .035f
                            drawImage(fore,
                                dstOffset = IntOffset((at.left * pw + px).roundToInt(), (at.top * ph + py).roundToInt()),
                                dstSize = IntSize((at.width * pw).roundToInt().coerceAtLeast(1), (at.height * ph).roundToInt().coerceAtLeast(1)),
                                filterQuality = FilterQuality.Medium)
                        }
                    }
                    if (photo != null) clipPath(photo) {
                        drawImage(art.back, dstOffset = IntOffset((at.left*w).roundToInt(), (at.top*h).roundToInt()),
                            dstSize = IntSize((at.width*w).roundToInt(), (at.height*h).roundToInt()),
                            filterQuality = FilterQuality.Medium)
                    }
                    if (edge != null) drawImage(edge, colorFilter = tint, alpha = finish.reflection / 150f)
                }
            })
        }

        if (drawTile && showFrame) {
            val resources = LocalContext.current.resources
            Spacer(
                Modifier
                    .size(visualWidth, height)
                    .graphicsLayer {
                        val travel = if (reduced) 0f else shelfTravel?.invoke() ?: 0f
                        val distance = abs(travel).coerceAtMost(1f)
                        zoom(maxOf(scale, 1f + (focusZoom - 1f) * distance), iconScale)
                        rotationY = leanY.value
                        rotationX = leanX.value
                        rotationZ = wobble?.value ?: 0f
                        translationX = push.value.x + pitch.toPx() * shelfScale * travel
                        translationY = push.value.y - rise.toPx() * maxOf(lift, distance)
                        cameraDistance = 14f * density
                        alpha = (.86f + .14f * ringIn) * opacity() * finish.glow / 100f
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    // The face reflection settles after the lift. Keep it out of the
                    // continuously changing perimeter display list. No offscreen texture.
                    .then(if (!floating) Modifier else Modifier.drawWithCache {
                        val lens = tileContour(Rect(Offset.Zero, size), iconStyle, density)
                        val glint = Brush.linearGradient(
                            0f to Color.White.copy(.48f), .16f to Color.White.copy(.12f),
                            .42f to Color.Transparent, .85f to Color.Transparent, 1f to Color.White.copy(.09f),
                            start = Offset(size.width * .35f, 0f), end = Offset(size.width * .50f, size.height),
                        )
                        onDrawWithContent {
                            val settled = 1f - abs(shelfTravel?.invoke() ?: 0f).coerceAtMost(1f)
                            drawPath(lens, glint, alpha = lift * settled * .65f)
                            drawContent()
                        }
                    }.graphicsLayer())
                    .drawWithCache {
                        val drawing = focusCache?.get(focusStyle, iconStyle, size, density, accent, finish.weight)
                            ?: TileFocus(resources, focusStyle, iconStyle, Rect(Offset.Zero, size), density, accent, finish.weight)
                        val extra = frameMargin.toPx()
                        val limitFrame = frameMargin < FocusFrameOutset
                        onDrawBehind {
                            val phase = focusPhase?.value ?: .4f
                            val entrance = if (reduced || focusStyle.periodMs == 0) 1f
                                else maxOf(ringIn, abs(shelfTravel?.invoke() ?: 0f).coerceAtMost(1f))
                            if (limitFrame) {
                                clipRect(-extra, -size.height, size.width + extra, size.height * 2f) {
                                    drawing.draw(this, phase, entrance)
                                }
                            } else drawing.draw(this, phase, entrance)
                        }
                    },
            )
        }

        if (drawTile && showName && DiagLayers.shows("names")) BasicText(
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
                .requiredSize(width + minOf(gap - 4.dp, 36.dp), 24.dp)
                .graphicsLayer {
                    // Only the focused app shows its name. With every name shown, the others stay a
                    // little dimmer than the focused one.
                    alpha = (if (AerialSettings.showAllNames) 0.7f + 0.3f * lift else lift) *
                        opacity() * (gridNameReveal?.invoke() ?: 1f)
                    // Keep the shadow outside the text bounds when the name is dimmed or fading.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    scaleX = shelfScale
                    scaleY = shelfScale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    // Sits just under the lifted tile, and rises into place as it appears.
                    translationY = height.toPx() * (scale * iconScale - 1f) / 2f +
                        (shelfScale - 1f) * 10.dp.toPx() - (1f - lift) * 6.dp.toPx() * shelfScale +
                        if (nameOnPlate) 0f else ringIn * 4.dp.toPx() * scale * shelfScale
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
internal fun focusedPx(px: Float): Int {
    val r = px.roundToInt()
    return r + 2 * (r * (FOCUSED_SCALE - 1f) / 2f).roundToInt()
}

/** Apply the user's size over the pixel-aligned focus zoom. This layer leaves the slot fixed. */
private fun GraphicsLayerScope.zoom(scale: Float, iconScale: Float) {
    val t = (scale - 1f) / (FOCUSED_SCALE - 1f)
    scaleX = iconScale * (1f + t * (focusedPx(size.width) / size.width - 1f))
    scaleY = iconScale * (1f + t * (focusedPx(size.height) / size.height - 1f))
}

/** A tile's shadow, soft black under its continuous outline; [ext] px of it lie outside the tile on each side. */
internal class TileShadow(val image: ImageBitmap, val ext: Float)

/** One native-resolution alpha mask per shape, shared by all apps and wallpaper colours. */
internal fun tileReflection(w: Int, h: Int, style: IconStyle, unit: Float): ImageBitmap =
    baked(listOf("tile-reflection", w, h, style, unit)) {
        val box = Rect(0f, 0f, w.toFloat(), h.toFloat())
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = .95f * unit
            shader = android.graphics.LinearGradient(
                0f, 0f, w * .48f, h.toFloat(),
                intArrayOf(0xf5ffffff.toInt(), 0x6bffffff, 0x00ffffff, 0x99ffffff.toInt()),
                floatArrayOf(0f, .31f, .56f, 1f), android.graphics.Shader.TileMode.CLAMP,
            )
        }
        Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).also {
            android.graphics.Canvas(it).drawPath(tileContour(box, style, unit, -.55f * unit).asAndroidPath(), ink)
        }.frozen().asImageBitmap()
    }

internal object TileShadows {
    private data class Key(val width: Int, val height: Int, val style: IconStyle, val density: Float)

    // One for the shelf, one for the expanded grid. LruCache.create runs outside the
    // lock, so precomputing a blur cannot block unrelated masks or the existing shadow.
    private val cache = object : LruCache<Key, TileShadow>(2) {
        override fun create(key: Key) = render(key)
    }

    fun get(w: Int, h: Int, style: IconStyle, density: Float): TileShadow =
        checkNotNull(cache.get(Key(w, h, style, density)))

    fun clear() = cache.evictAll()

    private fun render(key: Key): TileShadow {
        val (w, h, style, unit) = key
        val blur = ShadowBlur.value * unit
        val ext = ceil(blur * 1.5f)
        val bitmap = Bitmap.createBitmap(w + 2 * ext.toInt(), h + 2 * ext.toInt(), Bitmap.Config.ALPHA_8)
        android.graphics.Canvas(bitmap).apply {
            translate(ext, ext)
            drawPath(
                tileContour(Rect(0f, 0f, w.toFloat(), h.toFloat()), style, unit).asAndroidPath(),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.Black.copy(alpha = 0.7f).toArgb()
                    maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                },
            )
        }
        return TileShadow(bitmap.frozen().asImageBitmap(), ext)
    }
}
