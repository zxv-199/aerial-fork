package app.orchard.tv.ui.home

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import android.view.KeyEvent as NativeKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import app.orchard.tv.CcPage
import app.orchard.tv.ControlCenterFocus
import app.orchard.tv.HomeViewModel
import app.orchard.tv.Overlay
import app.orchard.tv.R
import app.orchard.tv.WallpaperFocus
import app.orchard.tv.apps.AppEntry
import app.orchard.tv.apps.SourceLooks
import app.orchard.tv.guard.KidsWatch
import app.orchard.tv.settings.AerialSettings
import app.orchard.tv.settings.ClockSession
import app.orchard.tv.settings.Edition
import app.orchard.tv.settings.Editions
import app.orchard.tv.settings.PlateOutline
import app.orchard.tv.settings.QuickAction
import app.orchard.tv.settings.QuickGestureDetector
import app.orchard.tv.settings.Restricted
import app.orchard.tv.settings.SceneProfiles
import app.orchard.tv.settings.SofaSettings
import app.orchard.tv.system.CanvasReturn
import app.orchard.tv.system.DiagLog
import app.orchard.tv.system.LaunchFallback
import app.orchard.tv.system.SourceNow
import app.orchard.tv.system.SystemProbe
import app.orchard.tv.ui.components.UhdCanvas
import app.orchard.tv.ui.components.backdropLight
import app.orchard.tv.ui.components.diagLayer
import app.orchard.tv.ui.components.rememberImageBlend
import app.orchard.tv.ui.control.ControlCenter
import app.orchard.tv.ui.control.LocalPanelFrost
import app.orchard.tv.ui.control.PanelWarm
import app.orchard.tv.ui.control.floatingSurface
import app.orchard.tv.ui.theme.LocalReducedMotion
import app.orchard.tv.ui.theme.Motion
import app.orchard.tv.ui.theme.Palette
import app.orchard.tv.ui.theme.Type
import app.orchard.tv.ui.theme.directedVelocity
import app.orchard.tv.ui.wallpaper.LocalGalleryDecoder
import app.orchard.tv.ui.wallpaper.WallpaperSheet
import app.orchard.tv.wallpaper.AerialFormats
import app.orchard.tv.wallpaper.ScreensaverMode
import app.orchard.tv.wallpaper.Wallpapers
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The plate's distance from the bottom edge with no second row peeking: as from the sides. */
private val PlateMarginBottom = 30.dp

/** Where the large clock's date sits: just under the status pill. */
private val LargeClockTop = 80.dp

/**
 * From the large clock's top to where the shelf may start: its weather line ends some 136 dp down
 * (216 dp from the top, MiTV-MFTR0, 1.65), and a gap.
 */
private val LargeClockHeight = 152.dp

/** How much taller the glass plate grows to hold the top row's names, with the second row kept clear of it. */
private val PlateNameRoom = 28.dp

private const val CC_WARM_AFTER_MS = 650L
private const val PAGE_RETAIN_MS = 6_000L

private val GridMargin = 56.dp

/** The highest the row above may sit once Home has scrolled into the grid: clear of the status pill. */
private val RowAboveTop = 72.dp

/**
 * The gap between tiles for [columns] a row (AerialSettings.homeColumns): narrower gaps as more
 * apps fit across the screen, with three and seven receiving their own balanced spacing.
 */
internal fun gridGap(columns: Int): Dp = when (columns) {
    3 -> 46.dp
    4 -> 34.dp
    6 -> 24.dp
    7 -> 20.dp
    else -> 28.dp
}

/** The unscaled width of one grid slot. */
internal fun restTileWidth(screenW: Dp, columns: Int): Dp = (screenW - GridMargin * 2 - gridGap(columns) * (columns - 1)) / columns

// Includes a gap above the shelf. This is the design canvas, not a fixed screen position.
internal val EditionPanelSpace = 410.dp

/** Grid geometry for the screen at hand. On a 1080p TV this is a 960×540 dp canvas. */
internal class GridMetrics(
    private val screenW: Dp, val screenH: Dp, val columns: Int, plateNames: Boolean, peek: Boolean,
    largeClock: Boolean, topApps: Int, outline: PlateOutline, selectedName: Boolean = false,
) {
    val margin = GridMargin
    val gap = gridGap(columns)
    val tileW = restTileWidth(screenW, columns)
    val tileH = tileW * 9f / 16f
    val pitchX = tileW + gap

    // The centred wide shelf removes one grid pitch, split between both ends.
    private val rowFull = screenW - GridMargin * 2
    private val shelfRowW = if (columns == 3) rowFull * .79f else rowFull - pitchX
    private val shelfCount = topApps.coerceIn(1, columns)
    // Compact frames have a narrow opening. Keep enough space for the largest focus
    // even with seven columns, without widening the gutters of the app grid.
    private val gutter = if (outline.artwork.compact) maxOf(.13f, 16.dp / tileW) else gap / tileW
    private val shelfFit = shelfRowW / (shelfCount + (shelfCount - 1) * gutter)
    val shelfTileW = minOf(shelfFit, tileW)
    val shelfGap = shelfTileW * gutter
    val shelfTileH = shelfTileW * 9f / 16f
    private val shelfStartX = (screenW - shelfRowW) / 2f
    private val shelfPadH = PlatePadH * (shelfTileW / tileW)
    private val shelfPadV = PlatePadV * (shelfTileW / tileW)

    // Size all rows against the tighter pitch, including the folder and grid transitions.
    val iconMax = minOf(tileIconLimit(shelfTileW, shelfGap), tileIconLimit(tileW, gap))
    private val gridOverhang = tileH * ((tileRingScale(tileW, gap, iconMax) + iconMax / 100f - 2f) / 2)
    val pitchY = tileH + maxOf(50.dp, gridOverhang + 40.dp)
    private val ringScale = tileRingScale(shelfTileW, shelfGap, iconMax)
    private val ringWidth = (shelfTileW + FocusFrameOutset * 2) * ringScale
    private val rowWidth = shelfRowW - shelfTileW + ringWidth
    private val sideSpace = rowWidth * outline.artwork.extraSide
    // Shift only the app row into the clear span. A whale and a breaking wave are not mirror images.
    val shelfOffset = rowWidth * outline.artwork.shift
    val clearanceH = shelfPadH + (shelfTileW - ringWidth) / 2 - sideSpace
    // Spread the available glass across the gaps. Keep a short row together and centre
    // it. The zoom slider still scales only the tiles and never changes their centres.
    val shelfPitch = minOf(
        (shelfTileW + shelfGap) * 1.16f,
        (rowWidth + sideSpace * 2 - ringWidth) / (shelfCount - 1).coerceAtLeast(1),
    )
    // Centre the union of the raised and resting bounds, keeping the lower label space.
    val clearanceV = shelfPadV + (shelfTileH - FocusLift) / 2 - (shelfTileH / 2 + FocusFrameOutset) * ringScale

    /**
     * Extra room under the top row while it is the one in focus, for names on a plate grown to
     * hold them. Down in the grid the plate is gone and the rows close up to even spacing.
     */
    val firstGap = if (plateNames) PlateNameRoom else 0.dp

    val clockY = LargeClockTop
    fun clockBottom(percent: Int) = shelfZoom(percent).y(shelfPlate.top - topRoom) - 18.dp

    // Only the next row's top edge is visible with the preview enabled.
    val topRowY = if (peek) screenH - pitchY - 12.dp - firstGap
        else screenH - tileH - (PlateMarginBottom + PlatePadV) - firstGap

    /**
     * Where a row rests once you go down into the grid: the row above stays in view, its top under
     * the status pill (28 dp down, 34 tall). Four a row are tall enough that 37% of the screen put
     * that row over the pill; six still rest at 37%, five some 5 dp lower.
     */
    val restY = maxOf(screenH * 0.37f, RowAboveTop + pitchY)

    /**
     * How far the grid scrolls before the shelf has given way: the clock and the plate fade over
     * it, the grid's glass comes in, the film stops past half of it. The top row's way up to
     * [restY], but never less than half a row so playback starts even for very tall tiles.
     */
    val collapse = (topRowY - restY).coerceAtLeast(pitchY / 2)

    val gridPlate = DpRect(
        margin - PlatePadH,
        topRowY - PlatePadV,
        margin + rowFull + PlatePadH,
        topRowY + tileH + PlatePadV + firstGap,
    )
    private val midY = topRowY + tileH / 2
    private val halfHeight = shelfTileH / 2 + shelfPadV
    val shelfPlate = DpRect(shelfStartX - shelfPadH, midY - halfHeight,
        shelfStartX + shelfRowW + shelfPadH, midY + halfHeight + firstGap)

    // Use the same bounds for the scale control and the actual renderer. Large ornaments
    // must fit between the clock, the edge of the panel and the next row's preview.
    private val plateWidth = shelfPlate.right - shelfPlate.left
    private val plateHeight = shelfPlate.bottom - shelfPlate.top
    private val outsets = outline.outsets(plateWidth.value, PlateClearance(clearanceH.value, clearanceV.value), plateHeight.value)
    // The next row peeks by 12 dp and its enlarged icons can extend above their slots.
    val captionTop = screenH - (if (peek) 28.dp else 8.dp) - ShelfCaptionHeight
    private val bottomLimit = if (selectedName) captionTop - 4.dp else screenH - PlateMarginBottom
    val bottomRoom = outsets.bottom.dp
    // The open styles can sit inside the shelf padding. Fit both the layout and its visible edges.
    private val sideRoom = maxOf(0.dp, outsets.side.dp)
    private val topRoom = maxOf(0.dp, outsets.top.dp)
    private val topLimit = if (largeClock) LargeClockTop + LargeClockHeight else RowAboveTop
    private val fit = minOf(
        (screenW - 20.dp) / (plateWidth + sideRoom * 2),
        (bottomLimit - topLimit) / (plateHeight + topRoom + bottomRoom),
    )
    // Keep the original reference size and four percent of headroom on height-limited frames.
    private val baseline = minOf(plateWidth / (plateWidth + sideRoom * 2), fit / 1.04f)
    val shelfMax = (fit / baseline * AerialSettings.DEFAULT_SCALE_PERCENT + .001f).toInt()
        .coerceAtMost(AerialSettings.SHELF_SIZE_MAX)

    /** Fit the panel to the unmodified shelf first. Keep TV text readable on three-column layouts. */
    fun panelScale(percent: Int): Float {
        val shelfTop = shelfZoom(percent).y(shelfPlate.top - topRoom)
        return minOf(shelfTop / EditionPanelSpace, screenW / 948.dp).coerceIn(.91f, 1.025f)
    }

    fun shelfZoom(percent: Int, previewTop: Dp = 0.dp): ShelfZoom {
        val requested = baseline * percent.coerceIn(AerialSettings.SHELF_SIZE_MIN, shelfMax) / AerialSettings.DEFAULT_SCALE_PERCENT
        // Only the live fitting room reserves space for its controls, including tall wing tips.
        val scale = if (previewTop > topLimit && previewTop < bottomLimit) {
            minOf(requested, (bottomLimit - previewTop) / (plateHeight + topRoom + bottomRoom))
        } else requested
        val bottom = bottomLimit - bottomRoom * scale
        return ShelfZoom(scale, DpOffset(screenW / 2, shelfPlate.bottom), DpOffset(0.dp, bottom - shelfPlate.bottom))
    }

    /** Dp and not a Pair: called for every tile on every frame of a scroll, and a Pair boxes three
     * objects each call, where a DpOffset is a value class and allocates nothing. */
    fun slot(index: Int, onTop: Boolean): DpOffset {
        val row = index / columns
        val y = topRowY + pitchY * row + if (row > 0 && onTop) firstGap else 0.dp
        return DpOffset(margin + pitchX * (index % columns), y)
    }

    /** The shrunk top row's slot: centred on the plate, its tiles level with the row's middle. */
    fun shelfSlot(index: Int) = DpOffset(
        (screenW - shelfTileW) / 2 + shelfOffset + shelfPitch * ((index % columns) - (shelfCount - 1) / 2f),
        topRowY + (tileH - shelfTileH + FocusLift) / 2,
    )

    /** The shelf is narrower than the grid. Match columns even while the two widths animate. */
    fun nextRowIndex(index: Int, count: Int): Int? {
        val start = (index / columns + 1) * columns
        return if (start >= count) null else minOf(index + columns, count - 1)
    }

    fun scrollFor(row: Int, rows: Int): Dp {
        if (row <= 0) return 0.dp
        val wanted = topRowY + pitchY * row - restY
        val bottom = topRowY + pitchY * rows + 36.dp - screenH
        return minOf(wanted, maxOf(bottom, topRowY + pitchY - restY))
    }

    // Keep the first grid viewport ready while the shelf expands. The first Down press
    // should not create a row of faces and text in the middle of the spring.
    private val firstViewportEnd = ceil(1f + (screenH - restY) / pitchY).toInt()

    /** The grid rows on screen and one adjacent row on either side. */
    fun nearbyRows(scroll: Dp, rows: Int): IntRange {
        val position = (scroll - topRowY) / pitchY
        val first = (floor(position).toInt() - 1).coerceAtLeast(0)
        val last = maxOf(firstViewportEnd, ceil(position + screenH / pitchY).toInt()).coerceAtMost(rows - 1)
        return first..last
    }
}

internal class ShelfZoom(val scale: Float, private val anchor: DpOffset, private val shift: DpOffset = DpOffset.Zero) {
    fun x(x: Dp) = lerp(anchor.x, x, scale) + shift.x
    fun y(y: Dp) = lerp(anchor.y, y, scale) + shift.y
}

/** Measure only the end states. Interpolate centers and the uniform 16:9 scale on the layer. */
@Composable
private fun GridTileSlot(
    metrics: GridMetrics,
    index: Int,
    gridGapOffset: () -> Int,
    gridAlpha: () -> Float,
    zoom: ShelfZoom,
    animateFit: Boolean,
    shelfFraction: () -> Float,
    saverFade: () -> Float,
    content: @Composable (Dp, Dp, Dp, Float, Modifier) -> Unit,
) {
    if (index < metrics.columns) {
        val atShelf by remember(shelfFraction) { derivedStateOf { shelfFraction() <= 0f } }
        val shelf = metrics.shelfSlot(index)
        val grid = metrics.slot(index, onTop = false)
        val width = if (atShelf) metrics.shelfTileW else metrics.tileW
        val height = if (atShelf) metrics.shelfTileH else metrics.tileH
        val gap = if (atShelf) metrics.shelfGap else metrics.gap
        val startX = zoom.x(shelf.x + metrics.shelfTileW / 2)
        val startY = zoom.y(shelf.y + metrics.shelfTileH / 2)
        val endX = grid.x + metrics.tileW / 2
        val endY = grid.y + metrics.tileH / 2
        val startScale = metrics.shelfTileW * zoom.scale / metrics.tileW
        // Wide ornaments and open rails have different usable spans. Interpolate only
        // the tile layer, keeping the texture and layout at their final resolution.
        val fit = if (animateFit && atShelf) {
            val half = width.value * zoom.scale / 2
            animateRectAsState(Rect(startX.value - half, startY.value - half,
                startX.value + half, startY.value + half), tween(Motion.PlateMs, easing = Motion.Glide),
                label = "shelf-fit")
        } else null
        content(width, height, gap, if (atShelf) zoom.scale else 1f, Modifier.graphicsLayer {
            val k = shelfFraction()
            val bounds = fit?.value
            val scale = if (!atShelf) startScale + (1f - startScale) * k
                else if (bounds != null) bounds.width / (width.value * zoom.scale) else 1f
            scaleX = scale
            scaleY = scale
            val x = bounds?.center?.x?.dp ?: lerp(startX, endX, k)
            val y = bounds?.center?.y?.dp ?: lerp(startY, endY, k)
            translationX = (x - width / 2).roundToPx().toFloat()
            translationY = (y - height / 2 + 18.dp * saverFade()).roundToPx().toFloat()
        })
    } else {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val slot = metrics.slot(index, onTop = false)
        val target = with(LocalDensity.current) { IntOffset(slot.x.roundToPx(), slot.y.roundToPx()) }
        val at = animateIntOffsetAsState(target, spring(dampingRatio = 1f, stiffness = 190f), label = "slot")
        // Keep a single render node for placement and fading. Neither the name gap nor
        // the transition into the grid needs to place the whole app catalog every frame.
        content(metrics.tileW, metrics.tileH, metrics.gap, 1f, Modifier.graphicsLayer {
            val pos = at.value
            translationX = if (rtl) -pos.x.toFloat() else pos.x.toFloat()
            alpha = gridAlpha()
            translationY = pos.y.toFloat() + if (alpha > 0f) {
                gridGapOffset() + (saverFade() * 18.dp.toPx()).roundToInt()
            } else 0
            compositingStrategy = CompositingStrategy.ModulateAlpha
        })
    }
}

/** Row changes retarget the spring without rebuilding the wallpaper, overlays or other tiles. */
@Composable
private fun GridScrollEffects(
    vm: HomeViewModel,
    apps: List<AppEntry>,
    metrics: GridMetrics,
    scroll: Animatable<Float, *>,
    focusRow: () -> Int,
    focusIndex: () -> Int,
    focusCache: TileFocusCache,
    iconPercent: Int,
    shelfScale: Float,
    dragged: Boolean,
    gridEnabled: Boolean,
) {
    val density = LocalDensity.current
    val resources = LocalContext.current.resources
    val reduced = LocalReducedMotion.current
    val columns = metrics.columns
    val rows = (apps.size + columns - 1) / columns
    val row = focusRow()
    val inGrid = row > 0
    val target = with(density) { metrics.scrollFor(row, rows).toPx() }
    val look = LocalAssignedLook.current
    val style = look.icon
    val weight = SceneProfiles.finish.weight
    val pitch = with(density) { metrics.pitchY.toPx() }
    val destination by rememberUpdatedState(target)
    LaunchedEffect(scroll, pitch, dragged, reduced) {
        if (dragged) return@LaunchedEffect
        // Start the replacement before the old animation is cancelled. Animatable inherits its
        // velocity; cancelling the whole effect on every key used to zero it between rows.
        snapshotFlow { destination }.collect { next ->
            if (reduced) scroll.snapTo(next)
            else launch(start = CoroutineStart.UNDISPATCHED) {
                val response = app.orchard.tv.ui.theme.scrollStiffness(abs(next - scroll.value), pitch)
                scroll.animateTo(next, spring(dampingRatio = 1f, stiffness = response),
                    initialVelocity = directedVelocity(scroll.velocity, next - scroll.value))
            }
        }
    }
    // One owner schedules both sizes using the actual layout and wallpaper-assigned style.
    // A new row cancels pending work even when the grid is already at its bottom limit.
    val warm = gridEnabled && !dragged && vm.resumed && !vm.screenOff && !vm.screensaverVisible
    val warmShadow = rows > 1 && !AerialSettings.lite
    val lastRow = remember(metrics) { mutableStateOf(row) }
    LaunchedEffect(warm, apps, metrics, density, look.focus, look.accent, weight, style, row,
        iconPercent, shelfScale, reduced, warmShadow, focusCache) {
        if (!warm || apps.isEmpty()) return@LaunchedEffect
        val direction = row.compareTo(lastRow.value)
        lastRow.value = row
        val column = focusIndex().coerceAtLeast(0) % columns
        val iconScale = iconPercent.toFloat() / AerialSettings.DEFAULT_SCALE_PERCENT
        // Predict the destination even when the last few rows share the same scroll limit.
        val nearby = metrics.nearbyRows(metrics.scrollFor(row, rows), rows)
        withFrameNanos { }
        val wanted = withContext(Dispatchers.Default) {
            val plan = metrics.facePlan(
                apps, nearby, row, density.density, style, iconScale, shelfScale, reduced, TileFaces.budget, column, direction,
            )
            if (direction != 0 && !reduced) {
                val lead = metrics.leadingFaces(plan, apps, row, direction, column)
                TileFaces.prepare(lead, resources)
            }
            plan
        }
        // New key presses cancel speculative work. Fill the rest only after the spring settles.
        snapshotFlow { scroll.isRunning }.first { !it }
        TileFaces.prepare(wanted, resources)
        val from = row * columns
        TileFaces.markReturnRow(wanted, (from until minOf(from + columns, apps.size)).mapTo(hashSetOf()) { apps[it].art })
        if (!inGrid && warmShadow) {
            val width = with(density) { metrics.tileW.roundToPx() }
            val height = with(density) { metrics.tileH.roundToPx() }
            if (width > 0 && height > 0) {
                withContext(Dispatchers.Default) {
                    TileShadows.get(width, height, style, density.density).image.prepareToDraw()
                }
                val size = androidx.compose.ui.geometry.Size(width.toFloat(), height.toFloat())
                focusCache.prime(look.focus, style, size, density.density, look.accent, weight)
            }
        }
        // A short reversal reuses both viewports. Long idle periods keep just the warm plan.
        delay(6_000)
        withContext(Dispatchers.Default) { TileFaces.retain(wanted) }
    }
}

/** How long the screensaver waits for the wallpaper's film to move before playing its own. */
private const val FILM_SAVER_WAIT_MS = 10_000L

/** How long the large clock's time takes back from the screensaver's corner (ShelfClock waits for it). */
internal const val CLOCK_BACK_MS = 1000

@Composable
internal fun ApplyPanelPalette(design: Edition, hour: Int) {
    val skin = if (design.custom) SofaSettings.panelSkin(hour, Editions.mode, Editions.mode == 2)
        else SofaSettings.panelSkin(hour, AerialSettings.surfaceStyle)
    val accent = if (design.custom) Editions.tint else AerialSettings.accentTheme
    LaunchedEffect(design, skin, accent) {
        Palette.applyPanelSkin(skin)
        Palette.applyAccent(accent)
    }
}

@SuppressLint("NewApi")
@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onOpen: (Intent) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstall: (String) -> Unit,
    onStartScreensaver: () -> Unit,
) {
    val apps = vm.apps
    val overlay = vm.overlay
    val moving = vm.movingKey
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val now by rememberNow()
    val design = Editions.current
    ApplyPanelPalette(design, now.hour)
    val scope = rememberCoroutineScope()

    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }
    val pillRequester = remember { FocusRequester() }
    val appContext = LocalContext.current
    val firmwareInputPanel = remember {
        SystemProbe.tclInputPanel(appContext) != null || SystemProbe.coocaaInputPanel(appContext) ||
            SystemProbe.tianciInputPanel(appContext) || SystemProbe.tclSourceManagerPanel(appContext) ||
            SystemProbe.tclQuickPanel(appContext)
    }

    var focusedKey by remember { mutableStateOf<String?>(null) }
    // Where focus goes when the overlay closes, when that is not the tile it was on. Kept apart
    // from focusedKey: a closing menu hands focus to whatever tile lies under it first.
    var focusAfterOverlay by remember { mutableStateOf<String?>(null) }
    var indexAfterOverlay by remember { mutableStateOf(0) }
    var pillFocused by remember { mutableStateOf(false) }
    var lastFocusedIndex by remember { mutableStateOf(0) }
    // A horizontal key changes two tiles and the caption, not the whole wallpaper and grid.
    val focusedIndex by remember(apps) { derivedStateOf { apps.indexOfFirst { it.key == focusedKey } } }
    val columns = AerialSettings.homeColumns
    val focusedRow by remember(apps, columns) {
        derivedStateOf { if (pillFocused || focusedIndex < 0) 0 else focusedIndex / columns }
    }
    // Kids mode's lock covers Home: nothing under it takes focus.
    val kidsLock = if (Restricted.active) Restricted.lock else null
    val gridEnabled = overlay == Overlay.None && kidsLock == null
    val normalHome = gridEnabled && !Restricted.active && moving == null && vm.resumed &&
        !vm.screenOff && !vm.screensaverVisible
    val reminder = vm.breakAt
    LaunchedEffect(reminder, normalHome, vm.immersive) {
        if (reminder > 0 && normalHome && !vm.immersive) {
            delay((reminder - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            vm.deliverReminder(reminder)
        }
    }
    val menuGesture = remember(appContext, vm) {
        QuickGestureDetector(appContext, onSingle = {
            if (vm.overlay != Overlay.None || Restricted.active || !vm.resumed) return@QuickGestureDetector
            val key = focusedKey
            if (pillFocused || key == null) vm.overlay = Overlay.ControlCenter()
            else if (!vm.noteHomeLocked()) {
                focusAfterOverlay = key
                indexAfterOverlay = vm.apps.indexOfFirst { it.key == key }.coerceAtLeast(0)
                vm.overlay = Overlay.AppMenu(key, Rect.Zero)
            }
        }, onAction = { action ->
            if (vm.overlay == Overlay.None && !Restricted.active && vm.resumed) {
                when (action) {
                    QuickAction.None -> Unit
                    QuickAction.Scenes -> vm.overlay = Overlay.ControlCenter(CcPage.Scenes)
                    QuickAction.Studio -> vm.overlay = Overlay.ControlCenter(CcPage.Looks)
                    QuickAction.Gallery -> vm.overlay = Overlay.Wallpaper(WallpaperFocus.Saver)
                    QuickAction.ControlCenter -> vm.overlay = Overlay.ControlCenter()
                    QuickAction.QuickPanel -> vm.overlay = Overlay.ControlCenter(CcPage.Quick)
                }
            }
        })
    }
    DisposableEffect(normalHome, pillFocused, menuGesture) {
        onDispose { menuGesture.cancel() }
    }

    // The aerial wallpaper's film, and how far it shows through.
    val filmCover = remember { Animatable(0f) }
    val liveFilm = remember { LiveFilm() }
    DisposableEffect(liveFilm) {
        LiveFilm.onHome = liveFilm
        onDispose { if (LiveFilm.onHome === liveFilm) LiveFilm.onHome = null }
    }
    val homeVideo = remember { HomeVideo() }
    DisposableEffect(homeVideo) {
        HomeVideo.onHome = homeVideo
        onDispose { if (HomeVideo.onHome === homeVideo) HomeVideo.onHome = null }
    }
    // A screensaver of aerials over the aerial wallpaper, or of the owner's videos over their video
    // wallpaper, carries the wallpaper's film on, one shot from Home to screensaver: the apps fade,
    // the clock moves to the corner (saverCarriesWallpaper). Whether the film is moving already or
    // still on its frame (Back on the top row), as long as Home shows it: on the top row with
    // nothing over it. A film that does not move within FILM_SAVER_WAIT_MS hands over to the
    // screensaver's own films.
    var filmFailed by remember(vm.screensaverVisible) { mutableStateOf(false) }
    val filmSaverChosen = remember(vm.screensaverVisible) {
        vm.screensaverVisible && saverCarriesWallpaper(appContext) &&
            (filmCover.value > 0.5f || focusedRow == 0 && overlay == Overlay.None && moving == null)
    }
    val filmSaver = filmSaverChosen && !filmFailed
    LaunchedEffect(filmSaverChosen) {
        if (!filmSaverChosen) return@LaunchedEffect
        val moved = withTimeoutOrNull(FILM_SAVER_WAIT_MS) { snapshotFlow { filmCover.value > 0.99f }.first { it } }
        if (moved == null) {
            DiagLog.i("wallpaper film did not move for the screensaver; its own films instead")
            filmFailed = true
        }
    }
    // The plate over a stopped film, once its glass is ready; out as the film moves again.
    val filmStopped by animateFloatAsState(
        if (liveFilm.stopped) 1f else 0f,
        tween(if (liveFilm.stopped) 250 else 900, easing = Motion.EaseOut), label = "film-stopped",
    )
    // A photo screensaver over a picture wallpaper carries the picture on the same way: its shading
    // lifts and it slowly draws in from just as Home shows it (HomeBackground), and the photos move
    // on from it.
    val stillSaver = remember(vm.screensaverVisible) {
        if (vm.screensaverVisible && focusedRow == 0 && overlay == Overlay.None && moving == null && Wallpapers.backdrop != null) {
            Wallpapers.screensaverPicture()
        } else null
    }
    val stillCarry = remember(stillSaver) { stillSaver?.let { SaverCarry.Still(it) } }
    var saverImage by remember { mutableStateOf<ImageBitmap?>(null) }
    val saverReveal = remember { Animatable(0f) }
    val saverPush = remember { Animatable(0f) }
    LaunchedEffect(stillSaver) {
        if (stillSaver != null) {
            saverPush.snapTo(0f)
            saverImage = Wallpapers.displayPicture(stillSaver, Wallpapers.screenW, Wallpapers.screenH, saver = false)
                ?: return@LaunchedEffect
            coroutineScope {
                val pushing = if (reduced) null else launch { drawIn(saverPush) }
                launch { saverReveal.animateTo(1f, tween(1800, easing = Motion.EaseInOut)) }
                // Covered by the next photo: nothing of it shows, so it stops drawing.
                snapshotFlow { stillCarry?.covered == true }.first { it }
                pushing?.cancel()
                saverReveal.snapTo(0f)
                saverPush.snapTo(0f)
                saverImage = null
            }
        } else if (saverImage != null) {
            // Back to Home: the picture settles back as the shading returns.
            coroutineScope {
                launch { saverPush.animateTo(0f, tween(380, easing = Motion.EaseOut)) }
                saverReveal.animateTo(0f, tween(380, easing = Motion.EaseOut))
            }
            saverImage = null
        }
    }
    val carrying = filmSaver || stillSaver != null
    val toSaver = remember { Animatable(0f) }
    LaunchedEffect(carrying) {
        when {
            reduced -> toSaver.snapTo(if (carrying) 1f else 0f)
            carrying -> toSaver.animateTo(1f, tween(2000, easing = Motion.EaseInOut))
            // A key woke it: Home comes back at once and settles in, the way it went. At 380 ms the
            // apps' part of it (60% of the way) was over in a blink and read as a cut (issue #357).
            else -> toSaver.animateTo(0f, tween(650, easing = Motion.EaseOut))
        }
    }
    // The large clock's time goes back the way it came, at half the pace. On Home's 650 ms ease-out
    // it was most of the way back in two or three frames (Xiaomi MiTV-MFTR0: 45-57 ms a frame as it
    // wakes) and leapt; out of the corner and back are one motion run both ways.
    val clockToSaver = remember { Animatable(0f) }
    LaunchedEffect(carrying) {
        when {
            reduced -> clockToSaver.snapTo(if (carrying) 1f else 0f)
            carrying -> clockToSaver.animateTo(1f, tween(2000, easing = Motion.EaseInOut))
            else -> clockToSaver.animateTo(0f, tween(CLOCK_BACK_MS, easing = Motion.EaseInOut))
        }
    }

    // Grid scroll offset (px). The remote sets it from the focused row; a finger drags it freely
    // (issue #60), and then it stays where the finger left it until the next key press.
    val scroll = remember { Animatable(0f) }
    var dragged by remember { mutableStateOf(false) }
    val movingNow by rememberUpdatedState(moving)

    fun focusApp(index: Int) {
        val attached = vm.apps
        val app = attached.getOrNull(index.coerceIn(0, (attached.size - 1).coerceAtLeast(0))) ?: return
        runCatching { requester(app.key).requestFocus() }
    }

    // First focus once the apps are in; afterwards, put focus back wherever it was when an overlay closes.
    LaunchedEffect(vm.loaded, overlay, vm.resumed, kidsLock == null) {
        if (!vm.loaded || !vm.resumed || !gridEnabled || moving != null || vm.homeResetPending) return@LaunchedEffect
        withFrameNanos { }
        val wanted = focusAfterOverlay
        focusAfterOverlay = null
        if (wanted != null) { focusedKey = wanted; pillFocused = false }
        val index = vm.apps.indexOfFirst { it.key == focusedKey }
        // A tile that went while the overlay was up (hidden, put in a folder, a folder ungrouped)
        // leaves focus where it was.
        if (pillFocused && focusedKey != null) runCatching { pillRequester.requestFocus() }
        else focusApp(if (index >= 0) index else if (wanted != null) indexAfterOverlay else lastFocusedIndex)
    }
    // A folder whose last app left closes.
    LaunchedEffect(overlay, vm.folderApps) {
        val open = (overlay as? Overlay.Folder)?.id ?: (overlay as? Overlay.AppMenu)?.inFolder ?: return@LaunchedEffect
        if (vm.folderApps[open].isNullOrEmpty()) vm.overlay = Overlay.None
    }
    // An app vanished from under the focus (uninstalled or hidden): take its neighbour.
    LaunchedEffect(apps) {
        if (focusedKey != null && apps.none { it.key == focusedKey } && overlay == Overlay.None) {
            withFrameNanos { }
            focusApp(lastFocusedIndex)
        }
        // While moving, focus follows the app to its new slot.
        moving?.let { withFrameNanos { }; runCatching { requester(it).requestFocus() } }
    }
    // Moving starts from the menu, which is still on screen for a frame: focus the app once it is gone.
    LaunchedEffect(moving) {
        val key = moving ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { requester(key).requestFocus() }
    }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused, vm.homeResetPending, vm.loaded) {
        if (windowFocused && vm.homeResetPending && vm.loaded) {
            withFrameNanos { }
            dragged = false
            focusApp(0)
            vm.homeResetPending = false
        }
    }

    // Off to an input and back (HDMI 4, the PC): the set can leave the input's last frame standing on
    // screen, and the wallpaper keeps the frame it was left on, so the input shows in the corner in
    // the picture's place (the owner, 2026-12-03). Nothing in the framework says "an input came and
    // went", so the set's own source property is read: away from Home and back, the wallpaper layer
    // is built again over whatever the set left, instead of standing on it.
    var sourceEpoch by remember { mutableStateOf(0) }
    // Returns from an input are counted by the activity: the set's source property does not change
    // on the way back (measured 2026-12-03 00:54), the activity is stopped while the input shows.
    val epoch = CanvasReturn.epoch + sourceEpoch
    // Where the UI's own layer is drawn from: walked up to the 4K canvas to have it drawn anew.
    val ui = LocalView.current
    LaunchedEffect(epoch) {
        if (epoch == 0) return@LaunchedEffect
        // The set can leave the input's last frame standing in the canvas — a block of it in a
        // corner, the wallpaper black (the owner, 2026-12-03). Everything is built again over it.
        DiagLog.i("home: back from away, canvas drawn anew, wallpaper rebuilt")
        Wallpapers.dropFilmFrost()
        Wallpapers.rebuildBackdrop()
        var p = ui.parent
        while (p != null && p !is UhdCanvas.Host) p = p.parent
        (p as? UhdCanvas.Host)?.repaint()
    }
    // A start where the canvas and the film may not have been composited yet: drawn again into the
    // buffer it has, nothing rebuilt, no buffer asked for anew — a new buffer blacked the film for a
    // frame at every start of a moving wallpaper (the owner, 2026-12-04: "aerial flashes black once").
    val repaintOnly = CanvasReturn.repaintOnly
    LaunchedEffect(repaintOnly) {
        if (repaintOnly == 0) return@LaunchedEffect
        DiagLog.i("home: start, canvas drawn again into its own buffer")
        var p = ui.parent
        while (p != null && p !is UhdCanvas.Host) p = p.parent
        (p as? UhdCanvas.Host)?.repaint(fresh = false)
    }
    LaunchedEffect(Unit) {
        // A start settles the set's source property — a box comes up reporting the input it last
        // showed, then Home. That is not a return from an input and must not build the wallpaper
        // and the canvas anew a second into the start (it showed as a second black, the owner's
        // recording, 2026-12-04). Only watch once Home has been up a few seconds.
        delay(3_000)
        var last = SourceNow.current()
        while (true) {
            delay(500)
            val now = SourceNow.current()
            if (now == null) continue
            if (now == last) continue
            val away = last
            last = now
            if (now == SourceNow.HOME && away != null && away != SourceNow.HOME) {
                // A moment more for the set's own switch to settle before the layer is rebuilt.
                delay(600)
                DiagLog.i("source: back on the set's own screen from $away, wallpaper rebuilt")
                Wallpapers.dropFilmFrost()
                // The whole wallpaper layer again, not just its picture: the film gets a new player
                // and a new surface, which is the only way an input's last frame is got rid of when
                // the set leaves it standing under Home (the owner, 2026-12-03: back from HDMI 4 the
                // wallpaper stayed black).
                sourceEpoch++
                Wallpapers.rebuildBackdrop()
            }
        }
    }

    BackHandler(enabled = overlay == Overlay.None && moving == null) {
        // tvOS: Back from inside the grid returns to the top row; Back on the top row starts the
        // screensaver. A grid scrolled by touch counts as being inside it.
        val scrolled = dragged && scroll.value > 1f
        dragged = false
        // Handled even when that is turned off: unhandled, Back would close Home itself.
        if (focusedRow > 0 || scrolled) focusApp(focusedIndex.coerceAtLeast(0) % columns)
        else when (AerialSettings.backChoice) {
            AerialSettings.BACK_STARTS_SCREENSAVER -> onStartScreensaver()
            // Straight back to the shelf's first app, for homes where Back is the way up.
            AerialSettings.BACK_FIRST_APP -> { pillFocused = false; focusApp(0) }
        }
    }

    WithAssignedLook(now, Restricted.active) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { e ->
                // The remote takes the grid back from the finger: scroll follows focus again.
                // Back leaves it to BackHandler, which needs to know the grid was dragged
                // (gesture navigation sends Back as a key too).
                if (e.nativeKeyEvent.keyCode != NativeKeyEvent.KEYCODE_BACK) dragged = false
                if (normalHome && menuGesture.onKeyEvent(e.nativeKeyEvent)) return@onPreviewKeyEvent true
                if (e.nativeKeyEvent.keyCode == NativeKeyEvent.KEYCODE_MENU && e.nativeKeyEvent.repeatCount > 0)
                    return@onPreviewKeyEvent true
                // Moving takes the remote here rather than on the moving tile: the tile does not
                // always get focus back when the menu closes, and focus then landed on the first
                // tile, which moved focus instead of the app (#58).
                if (moving != null) {
                    val code = e.nativeKeyEvent.keyCode
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent code != NativeKeyEvent.KEYCODE_HOME
                    when (code) {
                        NativeKeyEvent.KEYCODE_DPAD_LEFT -> vm.moveBy(-1)
                        NativeKeyEvent.KEYCODE_DPAD_RIGHT -> vm.moveBy(1)
                        NativeKeyEvent.KEYCODE_DPAD_UP -> vm.moveBy(-columns)
                        NativeKeyEvent.KEYCODE_DPAD_DOWN -> vm.moveBy(columns)
                        NativeKeyEvent.KEYCODE_BACK, NativeKeyEvent.KEYCODE_DPAD_CENTER,
                        NativeKeyEvent.KEYCODE_ENTER, NativeKeyEvent.KEYCODE_NUMPAD_ENTER -> vm.endMove()
                        else -> return@onPreviewKeyEvent false
                    }
                    return@onPreviewKeyEvent true
                }
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.nativeKeyEvent.keyCode) {
                    NativeKeyEvent.KEYCODE_MENU -> {
                        if ((overlay as? Overlay.ControlCenter)?.page == CcPage.Main && !Restricted.active) {
                            if (e.nativeKeyEvent.repeatCount == 0) app.orchard.tv.ui.control.switchEdition(design.next())
                            return@onPreviewKeyEvent true
                        }
                        if (kidsLock != null) return@onPreviewKeyEvent true
                        // On an app tile, Menu opens that app's menu (AppTile): remotes whose held
                        // OK never reads as held had no other way to it (issue #28). Control
                        // Center stays one press up, on the status pill, where Menu still opens it.
                        if (overlay == Overlay.None && !pillFocused && focusedIndex >= 0) return@onPreviewKeyEvent false
                        // Inside a folder, Menu is the focused app's, as on Home.
                        if (overlay is Overlay.Folder) return@onPreviewKeyEvent false
                        vm.overlay = if (overlay is Overlay.ControlCenter) Overlay.None else Overlay.ControlCenter()
                        true
                    }
                    NativeKeyEvent.KEYCODE_SETTINGS -> {
                        // The remote's gear key reaches Home where no firmware answers it: a stock
                        // Android TV launcher opens the settings on it, and with Aerial as Home it did
                        // nothing (Riviera RLED-GLT32TPQ10, MediaTek, Android 14, issue #1190).
                        // Kids and Elders mode keeps the settings shut, as Control Center does.
                        if (kidsLock != null || Restricted.active) return@onPreviewKeyEvent true
                        vm.whenUnlocked {
                            LaunchFallback.arm(SystemProbe.settingsFallbacks(appContext))
                            onOpen(SystemProbe.settingsIntent(appContext))
                        }
                        true
                    }
                    NativeKeyEvent.KEYCODE_TV_INPUT -> {
                        // Kids and Elders mode switches only to the inputs it shows, as tiles.
                        if (Restricted.active && !firmwareInputPanel) return@onPreviewKeyEvent true
                        // TCL's firmware opens its own input panel on this key; answering it here
                        // as well drew both panels at once (TCL MT5879, PR #334).
                        if (firmwareInputPanel) return@onPreviewKeyEvent false
                        // With no inputs listed to Android, the key opens the TV's own input panel,
                        // as Control Center's Inputs button does: the key reached Aerial and only
                        // showed an empty Inputs page (Philips 75PUF6393/T3, TV838, MStar, Android
                        // 6, issue #1580, the reporter's log on 1.99).
                        vm.overlay = if (vm.sources.isEmpty() && SystemProbe.openInputPicker(appContext)) Overlay.None
                        else Overlay.ControlCenter(CcPage.Inputs)
                        true
                    }
                    else -> false
                }
            },
    ) {
        val rows = (apps.size + columns - 1) / columns
        val inGrid by remember(apps, columns) { derivedStateOf { focusedRow > 0 } }
        // With every name shown, the top row's go on its glass plate, which grows to hold them.
        val nameMode = AerialSettings.appNameMode
        val plateNames = nameMode == AerialSettings.APP_NAMES_ALL
        val peek = AerialSettings.peekNextRow
        val wallpaperOpen = overlay is Overlay.Wallpaper
        // The prewarmed sheet keeps focus callbacks across openings. Keep their state holder stable.
        val galleryOpen = remember { mutableStateOf(false) }
        val galleryDecoder = remember { mutableStateOf(false) }
        val externalFilm = (galleryDecoder.value && wallpaperOpen) || VideoSaverFrames.active
        val clockEditor = remember { mutableStateOf<ClockSession?>(null) }
        LaunchedEffect(wallpaperOpen, design) { if (!wallpaperOpen) clockEditor.value = null }
        val ccPage = (overlay as? Overlay.ControlCenter)?.page
        val clockMove = remember(ccPage, design) { mutableStateOf<ClockSession?>(null) }
        val editor = if (wallpaperOpen) clockEditor.value else clockMove.value
        val editingClock = editor != null || ccPage == CcPage.ClockSize
        val look = LocalAssignedLook.current
        val display = (editor?.preview ?: look.display).let {
            if (!it.on && ccPage == CcPage.ClockSize) it.copy(side = AerialSettings.CLOCK_LEFT) else it
        }
        var pillWidth by remember { mutableStateOf(96.dp) }
        val largeClock = display.large
        val outline = look.outline
        val selectedName = nameMode == AerialSettings.APP_NAMES_FOCUSED
        val metrics = remember(maxWidth, maxHeight, columns, plateNames, peek, largeClock, apps.size, outline, selectedName) {
            GridMetrics(maxWidth, maxHeight, columns, plateNames, peek, largeClock, apps.size, outline, selectedName)
        }
        val iconSize = AerialSettings.iconSizePercent.coerceAtMost(metrics.iconMax)
        val shelfSize = AerialSettings.shelfSizePercent.coerceAtMost(metrics.shelfMax)
        var previewTop by remember(ccPage) { mutableStateOf(0.dp) }
        val themed = design.custom && !Restricted.active
        // During an audition the outline changes on every key. Keep the controls still and
        // fit only the preview to the measured space below them.
        val fitting = ccPage == CcPage.Looks
        val panelScale = remember(themed, design, maxWidth, maxHeight, columns, plateNames, peek,
            selectedName, largeClock, AerialSettings.shelfSizePercent, if (fitting) null else outline) {
            if (themed) metrics.panelScale(shelfSize) else 1f
        }
        val panelDensity = remember(density, panelScale) {
            if (panelScale == 1f) density else Density(density.density * panelScale, density.fontScale)
        }
        val reserve = if (themed && !editingClock && (ccPage == CcPage.Main || overlay is Overlay.Wallpaper)) {
            EditionPanelSpace * panelScale
        } else previewTop
        val shelfZoom = remember(metrics, shelfSize, reserve) { metrics.shelfZoom(shelfSize, reserve) }
        val placement = Modifier.diagLayer("clock").desktopClock(
            display, editor, metrics.margin, metrics.clockY, metrics.clockBottom(shelfSize),
            maxHeight - 322.dp * panelScale - 22.dp, pillWidth,
        )
        val collapsePx = with(density) { metrics.collapse.toPx() }
        // The shelf gives way as the picture travels, not when a threshold is crossed: the top row
        // shrinks onto the plate by as much as the scroll has moved. A boolean at 55% flipped a
        // second set of springs under a row that was still moving, and every crossing of it started
        // them again: the shake the owner saw shrinking in. Zero to one here is a reading of the
        // scroll, so the shrink has nothing of its own to settle after the gesture stops.
        // Spread the shelf's resize over almost the whole journey. Smootherstep has zero speed and
        // zero acceleration at both ends, so the first and last pixels of a grow/shrink do not form
        // a visible corner. It still reads the same scroll value: no delayed second animation.
        val shelfK by remember(collapsePx) {
            derivedStateOf(structuralEqualityPolicy()) {
                val from = collapsePx * 0.03f
                val to = collapsePx * 0.97f
                val raw = ((scroll.value - from) / (to - from)).coerceIn(0f, 1f)
                raw * raw * raw * (raw * (raw * 6f - 15f) + 10f)
            }
        }

        // Share the row boundaries so a pixel of scroll does not update a visibility observer
        // for every tile. One extra row absorbs the shelf's shift and the tile effects.
        val nearbyRows = remember(metrics, density, rows) {
            derivedStateOf(structuralEqualityPolicy()) { metrics.nearbyRows(with(density) { scroll.value.toDp() }, rows) }
        }
        val maxScroll = with(density) { metrics.scrollFor(rows - 1, rows).toPx() }.coerceAtLeast(0f)
        LaunchedEffect(maxScroll) { scroll.updateBounds(0f, maxScroll) }
        val gridOpacity by remember(collapsePx) {
            derivedStateOf(structuralEqualityPolicy()) { (scroll.value / collapsePx * 2.5f).coerceIn(0f, 1f) }
        }
        val pastShelf by remember(collapsePx) { derivedStateOf { scroll.value > collapsePx / 2 } }
        val decay = rememberSplineBasedDecay<Float>()
        val focusCache = remember(appContext) { TileFocusCache(appContext.resources) }
        GridScrollEffects(vm, apps, metrics, scroll, { if (editingClock) 0 else focusedRow }, { focusedIndex }, focusCache,
            iconSize, shelfZoom.scale, dragged, gridEnabled)

        // A finger that left the picture somewhere else: once it stops, focus goes to the row it
        // left in view. Dragged back up to the top, Home is the shelf again — plate centred, top row
        // shrunk onto it — instead of a grid row still holding the focus with nothing on screen to
        // show for it, which took a Back press to undo.
        LaunchedEffect(dragged, rows) {
            if (!dragged) return@LaunchedEffect
            snapshotFlow { scroll.value }.collectLatest { v ->
                // Short: the hand is off, and the shelf should start coming back to the top while
                // the picture is still settling, not a beat after it has stopped dead.
                delay(180)
                if (moving != null) return@collectLatest
                var row = 0
                var near = Float.MAX_VALUE
                for (r in 0 until rows.coerceAtLeast(1)) {
                    val at = with(density) { metrics.scrollFor(r, rows).toPx() }
                    val d = abs(at - v)
                    if (d < near) {
                        near = d
                        row = r
                    }
                }
                if (row != focusedRow || focusedIndex < 0) {
                    // Follow focus again from here, so the row it lands on is scrolled to its rest.
                    dragged = false
                    focusApp(row * columns + (focusedIndex.coerceAtLeast(0) % columns))
                }
            }
        }

        // The folder open, or under its app's menu.
        var folderAnchor by remember { mutableStateOf<Rect?>(null) }
        val folderOrigin = app.orchard.tv.ui.theme.folderPivot(
            folderAnchor, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(),
        )
        val openFolder = (overlay as? Overlay.Folder)?.id ?: (overlay as? Overlay.AppMenu)?.inFolder
        val folderOpen = overlay is Overlay.HiddenApps || openFolder != null
        val ccOpen = overlay is Overlay.ControlCenter
        val livePreview = ccPage?.livePreview == true
        val showcase = design.custom && !Restricted.active &&
            (ccPage == CcPage.Main || ccPage == CcPage.Looks || overlay is Overlay.Wallpaper)
        val panelTarget = when {
            ccOpen -> 1f
            wallpaperOpen -> -1f
            else -> 0f
        }
        val panel = remember { Animatable(panelTarget) }
        LaunchedEffect(panelTarget, reduced) {
            val from = panel.value
            if (reduced) panel.snapTo(panelTarget)
            else if (from != panelTarget) panel.animateTo(panelTarget, Motion.handoff(from, panelTarget))
        }
        val controlIn = remember { derivedStateOf { Motion.controlAlpha(panel.value) } }
        val sheetIn = remember { derivedStateOf { Motion.sheetAlpha(panel.value) } }
        // Travel only when crossing the desktop boundary. Text stays still between panels.
        val panelLift = animateFloatAsState(if (ccOpen || wallpaperOpen) 0f else 1f,
            Motion.panel(ccOpen || wallpaperOpen, reduced), label = "panel-lift")
        val backdropMotion = Motion.panel(ccOpen || wallpaperOpen || folderOpen, reduced)
        val clockHidden = !editingClock && ((showcase && !fitting) || ccPage == CcPage.Scenes || previewTop > 0.dp)
        val clockFade by animateFloatAsState(if (clockHidden) 1f else 0f, backdropMotion, label = "panel-clock")
        val showEditionClock = !editingClock && showcase && (ccPage != CcPage.Looks || previewTop > 0.dp)
        val editionClock by animateFloatAsState(if (showEditionClock) 1f else 0f, backdropMotion, label = "edition-clock")
        val clockVisible by remember { derivedStateOf { editionClock > 0f } }
        val statusHidden = !editingClock && overlay != Overlay.None && (ccPage != CcPage.Looks || previewTop > 0.dp)
        val statusFade by animateFloatAsState(if (statusHidden) 0f else 1f, backdropMotion, label = "panel-status")
        // The studio hides the desktop readout. Keep the live dial during the fade
        // and restore it in the same composition that opens the full-screen preview.
        val shelfClockCovered by remember { derivedStateOf { clockFade >= 1f } }
        val cornerClockCovered by remember { derivedStateOf { statusFade <= 0f } }
        ImmersiveTimer(vm) { normalHome && !inGrid && !pastShelf && !pillFocused && !dragged }
        // The timer resets when the saver takes over. Keep an already hidden dock
        // hidden for the entire hand-off, even if the film falls back to photos.
        val saverAfterIdle = remember(vm.screensaverVisible) { vm.screensaverVisible && vm.immersive }
        val hideHome = vm.immersive || (saverAfterIdle && !carrying)
        val foreground by animateFloatAsState(
            if (hideHome) 0f else 1f,
            tween(if (reduced) 0 else if (hideHome) 900 else 180, easing = Motion.EaseOut),
            label = "dock-visibility",
        )
        var ccWarm by remember { mutableStateOf(PanelWarm.None) }
        var sheetWarm by remember { mutableStateOf(false) }
        // Frost the wallpaper behind the dock for the four editions. Auditioning a look
        // needs the unmodified scene. Moving films keep playing beneath a lighter blend.
        val homeFrost by animateFloatAsState(
            targetValue = when {
                !showcase || editingClock || livePreview || AerialSettings.lite -> 0f
                Wallpapers.moves() -> .22f
                wallpaperOpen -> .62f
                else -> .46f
            },
            animationSpec = backdropMotion, label = "panel-wallpaper",
        )
        // Use the existing wallpaper frost. The fitting room must keep the real background visible.
        val backdropFrost by animateFloatAsState(
            when {
                folderOpen -> 1f
                showcase || editingClock -> 0f
                ccOpen && !livePreview || wallpaperOpen -> .72f
                else -> 0f
            },
            backdropMotion, label = "backdrop-frost",
        )
        val backdropVeil by animateFloatAsState(
            // One continuous veil for Control Center and Personalize. Keeping the target unchanged
            // during their hand-off avoids the old veil-out / new veil-in flash.
            when { livePreview || showcase || editingClock -> 0f; wallpaperOpen -> 1f; ccOpen -> .52f; else -> 0f },
            backdropMotion, label = "backdrop-veil",
        )

        val dragState = rememberDraggableState { delta ->
            dragged = true
            scope.launch(start = CoroutineStart.UNDISPATCHED) { scroll.snapTo(scroll.value - delta) }
        }
        // Moving wallpaper plays on the shelf. Personal videos wait for stillness unless set to keep moving.
        // Keep the SurfaceView outside the cached or hidden Home layer. It must
        // continue to punch through the window for video behind translucent panels.
        // "Background: clear" (AerialSettings.sharpBackdrop) keeps the film running in the grid as
        // well: nothing frosts it there, so the wallpaper goes on moving behind the apps. The
        // scroll's own past-the-shelf point does not stop it either then: it is crossed on the way
        // down, halfway to the grid.
        // A menu that leaves Home sharp (Control Center, Personalize, an app's menu on Home) stands
        // over a film that goes on moving: the wallpaper froze the moment one opened, which read as
        // broken (owner, 2026-12-02). A frosted panel, a folder, an app or a screensaver still stop it.
        val sharpPanel = overlay == Overlay.None || overlay is Overlay.ControlCenter ||
            overlay is Overlay.Wallpaper || (overlay is Overlay.AppMenu && overlay.inFolder == null)
        val filmMoves = {
            vm.filmFront && !vm.screenOff && sharpPanel && !vm.screensaverVisible && moving == null &&
                (AerialSettings.sharpBackdrop || (!inGrid && !pastShelf))
        }
        val weatherActive = {
            (gridEnabled || editingClock) && vm.resumed && !vm.screenOff && !vm.immersive && !vm.screensaverVisible &&
                !dragged && moving == null && !inGrid && !scroll.isRunning
        }
        val sourceInput = Wallpapers.sourceInput
        // Nothing over Home blurs it: a paused film stays (why: at LiveWallpaper below).
        val filmStandsIn = overlay == Overlay.None || overlay is Overlay.ControlCenter || overlay is Overlay.Wallpaper ||
            (overlay is Overlay.AppMenu && overlay.inFolder == null)
        when {
            externalFilm -> Unit
            Wallpapers.selectedId == Wallpapers.LIVE -> key("live", epoch) { LiveWallpaper(
                shouldMove = filmMoves,
                keep = vm.filmFront && (!vm.screensaverVisible || filmSaver),
                cover = filmCover,
                hold = filmSaver && vm.filmFront,
                // Control Center, Personalize and an app's menu on Home leave Home sharp (dimmed,
                // above the sheet, beside the menu): the paused film stays. Swapped for its picture
                // there, the background jumped (another plane and processing; a key frame a second
                // off where the exact frame did not decode, Xiaomi MiTV-MFTR0 and TCL MT5879); the
                // menu flashed so as it opened (the owner, MFTR0). In a folder Home is frosted.
                standIn = filmStandsIn,
                panel = overlay != Overlay.None,
                otherFormatSaver = vm.screensaverVisible && !filmSaver && Wallpapers.screensaver == ScreensaverMode.Aerial &&
                    !AerialFormats.screensaverCarriesWallpaper(appContext),
                lastInputAt = { vm.lastInputAt },
                live = liveFilm,
            ) }
            // Anew for each choice, so another of the owner's videos does not keep the last one's player.
            Wallpapers.isVideo() -> key(Wallpapers.selectedId, epoch, AerialSettings.filmFrame) {
                VideoWallpaper(
                    shouldMove = filmMoves,
                    keep = vm.filmFront && (!vm.screensaverVisible || filmSaver),
                    hold = filmSaver && vm.filmFront,
                    home = homeVideo,
                    standIn = filmStandsIn,
                    // A menu over Home keeps the film moving: keys in the menu are not "left Home".
                    panel = overlay != Overlay.None,
                    lastInputAt = { vm.lastInputAt },
                    cover = filmCover,
                    behindApp = !vm.filmFront,
                )
            }
            sourceInput != null -> SourceWallpaper(sourceInput, show = vm.resumed && !vm.screensaverVisible, cover = filmCover)
        }
        // The aerial film's own glass for the grid: the one playing or stopped, else the one
        // the picture was taken from.
        val pictureClip = remember(Wallpapers.backdrop) { Wallpapers.livePictureSpot()?.first }
        val clip = if (Wallpapers.selectedId == Wallpapers.LIVE) liveFilm.film?.id ?: pictureClip else null
        LaunchedEffect(clip) { Wallpapers.showClipGlass(clip) }
        val clipGlass = Wallpapers.clipGlass?.takeIf { it.first == clip }?.second
        val trial = rememberStudioWallpaper()
        val panelFrost = trial?.frost ?: clipGlass ?: (if (Wallpapers.moves()) Wallpapers.filmFrost else null)
            ?: Wallpapers.frosted.takeIf { Wallpapers.backdrop != null }
        val frostBlend = rememberImageBlend(panelFrost)
        // Read the existing, downsampled wallpaper once per slot. Moving the selection
        // never reads back a frame from the TV or allocates a texture.
        val lightSource = if (AerialSettings.lite || SceneProfiles.finish.reflection == 0) null
            else panelFrost ?: trial?.home ?: Wallpapers.backdrop
        val reflections = remember(lightSource, metrics, shelfZoom) {
            val bitmap = lightSource?.asAndroidBitmap() ?: return@remember emptyList<Color>()
            List(columns) { slot ->
                val tile = metrics.shelfSlot(slot)
                bitmap.backdropLight(Rect(
                    shelfZoom.x(tile.x) / maxWidth, shelfZoom.y(tile.y) / maxHeight,
                    shelfZoom.x(tile.x + metrics.shelfTileW) / maxWidth,
                    shelfZoom.y(tile.y + metrics.shelfTileH) / maxHeight,
                )).reflection
            }
        }
        // Android expands the app from its true launch bounds. Only the tapped tile
        // compresses and settles back, without waiting before startActivity().
        val launching = vm.launchingTile
        val departure = remember(launching) { Animatable(0f) }
        LaunchedEffect(launching, vm.resumed, reduced, vm.screenOff) {
            if (launching == null) return@LaunchedEffect
            if (!reduced && !vm.screenOff) {
                if (!vm.resumed) {
                    departure.snapTo(1f)
                    return@LaunchedEffect
                }
                if (departure.value == 0f) {
                    departure.animateTo(1f, tween(110, easing = Motion.EaseOut))
                    delay(240) // Also handle targets that never pause the launcher.
                }
                departure.animateTo(0f, spring(dampingRatio = .84f, stiffness = 365f))
            }
            if (vm.launchingTile == launching) vm.launchingTile = null
        }
        val allowWeather = normalHome && windowFocused && !reduced && !editingClock &&
            launching == null && !carrying
        val onShelf = allowWeather && !inGrid && !pastShelf
        val sceneReady = onShelf && !dragged && !scroll.isRunning
        val scene = rememberThemeScene(
            display, outline, now.minute, sceneReady && !hideHome && apps.isNotEmpty(),
            metrics, minOf(columns, apps.size),
        )
        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    dragState,
                    Orientation.Vertical,
                    enabled = gridEnabled && rows > 1,
                    onDragStopped = { velocity ->
                        if (!reduced) scroll.animateDecay(-velocity, decay)
                    },
                )
                // While moving an app, a tap on empty space ends the move, as OK does.
                .pointerInput(Unit) { detectTapGestures { if (movingNow != null) vm.endMove() } }
                .graphicsLayer {
                    alpha = if (backdropFrost > 0.999f) 0f else 1f
                },
        ) {
            // Keep the plate at full width for a short row (#284). Only the group of tiles
            // is centred within the opening, so the glass still lines up with the grid.
            val (plate, referencePlate, expandedPlate) = remember(metrics, shelfZoom, density, apps.isEmpty()) {
                if (apps.isEmpty()) return@remember Triple(null, null, null)
                with(density) {
                    val grid = metrics.gridPlate
                    val shelf = metrics.shelfPlate
                    Triple(
                        Rect(shelfZoom.x(shelf.left).toPx(), shelfZoom.y(shelf.top).toPx(),
                            shelfZoom.x(shelf.right).toPx(), shelfZoom.y(shelf.bottom).toPx()),
                        Rect(shelf.left.toPx(), shelf.top.toPx(), shelf.right.toPx(), shelf.bottom.toPx()),
                        Rect(grid.left.toPx(), grid.top.toPx(), grid.right.toPx(), grid.bottom.toPx()),
                    )
                }
            }
            // Another wallpaper chosen: nothing shows through until the new one has a frame.
            LaunchedEffect(Wallpapers.selectedId, externalFilm) { filmCover.snapTo(0f) }
            // Before Android 7 there is no picture of Home under Control Center (issue #466), so the
            // GPU draws every tile again under the panel each frame. Lite there once let the clock and
            // tiles fade out under the veil; Home looked gone behind the panel (issue #823), so they stay.
            val previewing = ccPage == CcPage.Looks || ccPage == CcPage.Scenes
            val activeIndex = remember(apps, previewing, gridEnabled) {
                derivedStateOf {
                    when {
                        previewing -> focusedIndex.coerceAtLeast(0)
                        gridEnabled && !pillFocused -> focusedIndex
                        else -> -1
                    }
                }
            }
            val travel = rememberShelfTravel(activeIndex, columns, reduced || moving != null)
            val animateFocus = vm.resumed && !vm.immersive && !vm.screenOff && !vm.screensaverVisible
            val hasTile by remember(activeIndex) { derivedStateOf { activeIndex.value >= 0 } }
            val phase = rememberFocusPhase(
                animateFocus && hasTile && !reduced && SceneProfiles.finish.glow > 0, look.focus.periodMs,
            )
            val rimTarget = remember(activeIndex, metrics, animateFocus, reduced, moving != null) {
                derivedStateOf {
                    val i = activeIndex.value
                    if (!animateFocus || reduced || moving != null || i !in 0 until columns || scroll.value > 1f) -1f
                    else (metrics.shelfSlot(i).x + metrics.shelfTileW / 2 - metrics.shelfPlate.left) /
                        (metrics.shelfPlate.right - metrics.shelfPlate.left)
                }
            }
            val rail = outline.artwork.rail
            val open = rail != null || outline.artwork.scene
            val row = remember(open, metrics, iconSize, apps) {
                if (!open) null else RailRow.forShelf(metrics, iconSize, apps.take(columns).map { it.art.tint })
            }
            val rimFocus = remember(rimTarget, travel, metrics, row, activeIndex, scene) {
                val pitch = metrics.shelfPitch / (metrics.shelfPlate.right - metrics.shelfPlate.left)
                RimFocus(rimTarget, row, activeIndex, scene) { travel() * pitch }
            }
            HomeBackground(
                // The chosen wallpaper; in "Follow App" mode, light from the focused app.
                backdrop = trial?.home ?: Wallpapers.backdrop ?: (apps.getOrNull(focusedIndex) ?: apps.firstOrNull())?.art?.backdrop,
                frosted = trial?.frost ?: Wallpapers.frosted.takeIf { Wallpapers.backdrop != null },
                panelFrost = frostBlend,
                panelDepth = { homeFrost },
                plate = plate,
                rimFocus = rimFocus,
                animateWallpaper = sceneReady,
                ambientWallpaper = onShelf,
                retainWallpaper = allowWeather,
                minute = now.minute,
                referencePlate = referencePlate,
                expandedPlate = expandedPlate,
                plateProgress = { shelfK },
                scroll = { scroll.value },
                collapse = collapsePx,
                cover = { if (trial == null && !externalFilm) filmCover.value else 0f },
                // An input's picture gets the shade a picture has; in the grid it gives way to the
                // glass, as any wallpaper does (it cannot be blurred). Not a film, moving or not
                // (the owner, 2026-10-29): since the aerial wallpaper keeps moving under keys
                // (Wallpapers.keepsMoving) it was still shaded here, a full-screen draw each frame
                // (Xiaomi MiTV-MFTR0: GPU 9.8 -> 6.9 ms a frame moving focus over the film).
                shadeMoving = trial == null && sourceInput != null,
                foreground = { if (saverAfterIdle) 0f else foreground },
                filmStopped = { filmStopped },
                toSaver = { toSaver.value },
                filmGlass = (Wallpapers.filmFrost ?: Wallpapers.frosted).takeIf { Wallpapers.moves() && Wallpapers.backdrop != null },
                saverImage = saverImage,
                saverReveal = { saverReveal.value },
                saverPush = { saverPush.value },
                wallpaper = trial?.id ?: Wallpapers.selectedId,
                glassAwaitsStop = Wallpapers.selectedId == Wallpapers.LIVE && clipGlass == null,
                gridGlass = clipGlass.takeIf { trial == null },
                plateClearance = with(density) {
                    PlateClearance(metrics.clearanceH.toPx(), metrics.clearanceV.toPx())
                },
            )

            Box(
                Modifier
                    .fillMaxSize()
                    // Scroll the recorded grid as a unit. The coordinate transform still
                    // follows the tiles for focus search, touch, and launch bounds.
                    .graphicsLayer {
                        translationY = -scroll.value.roundToInt().toFloat()
                        alpha = foreground
                    },
            ) {
                ShelfAccent(
                    metrics, shelfZoom, activeIndex, travel,
                    label = { column -> apps.getOrNull(column)?.label?.takeIf { selectedName } },
                    accent = look.accent,
                    openRail = open,
                    reflections = reflections,
                    opacity = { if (saverAfterIdle) 0f else (1f - gridOpacity) * (1f - toSaver.value) },
                )
                if ((display.on || display.showWeather) && display.large && !(fitting && clockHidden && shelfClockCovered)) {
                    ShelfClock(
                        scene = scene,
                        display = display,
                        now = now,
                        weatherActive = weatherActive,
                        alignEnd = display.right,
                        darkInk = clockInk(panelFrost, display),
                        showTime = display.on,
                        modifier = placement
                            // No offscreen buffer while it fades: it would be the clock's capBox, and the
                            // Chinese, the icon and the shadows above and below it were cut off (#727).
                            .graphicsLayer {
                                alpha = if (editingClock) 1f else (1f - clockFade) *
                                    (1f - (scroll.value / collapsePx * 1.6f).coerceIn(0f, 1f))
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            },
                        toSaver = { clockToSaver.value },
                        saving = vm.screensaverVisible,
                        away = carrying,
                    )
                }

                // Only rearranged apps need separate springs. All other rows share the name gap.
                val gridGap = animateFloatAsState(
                    if (metrics.firstGap == 0.dp || inGrid) 0f else with(density) { metrics.firstGap.toPx() },
                    spring(dampingRatio = 1f, stiffness = 190f), label = "grid-name-gap",
                )
                apps.forEachIndexed { index, app ->
                    key(app.key) {
                        val saverFade = { ((toSaver.value - 0.05f * (index % columns)) / 0.6f).coerceIn(0f, 1f) }
                        val row = index / columns
                        val nearby = remember(nearbyRows, row) { derivedStateOf { row in nearbyRows.value } }
                        GridTileSlot(metrics, index, { gridGap.value.roundToInt() }, {
                            when {
                                !nearby.value && moving == null -> 0f
                                peek -> 1f
                                else -> gridOpacity
                            }
                        }, shelfZoom, previewing && !reduced, { shelfK }, saverFade) { tileW, tileH, tileGap, tileScale, placement ->
                            val activeTile by remember(index, activeIndex) {
                                derivedStateOf { activeIndex.value == index }
                            }
                            AppTile(
                                app = app,
                                width = tileW,
                                height = tileH,
                                gap = tileGap,
                                shelfScale = tileScale,
                                iconPercent = iconSize,
                                shelfTravel = if (activeTile) travel else null,
                                sharedPhase = if (activeTile) phase else null,
                                reflection = reflections.getOrNull(index % columns) ?: Color.Unspecified,
                                launchProgress = if (app.key == launching) departure.asState() else null,
                                previewFocus = previewing && activeTile,
                                animateFocus = animateFocus && activeTile,
                                focusCache = focusCache,
                                focusRequester = requester(app.key),
                                enabled = gridEnabled,
                                moving = moving == app.key,
                                drawTile = moving != null || (nearby.value &&
                                    (!fitting || row == 0 || peek || gridOpacity > 0f)),
                                opacity = { if (saverAfterIdle) 0f else 1f - saverFade() },
                                onFocused = {
                                    if (focusedKey != app.key) menuGesture.cancel()
                                    focusedKey = app.key
                                    lastFocusedIndex = index
                                    pillFocused = false
                                },
                                onClick = { bounds ->
                                    val mover = moving
                                    if (mover == null) {
                                        val folder = app.folder
                                        if (folder == null) onLaunch(app, bounds)
                                        else {
                                            // Closing the folder comes back to its tile.
                                            focusAfterOverlay = app.key
                                            indexAfterOverlay = index
                                            folderAnchor = bounds
                                            vm.overlay = Overlay.Folder(folder.id)
                                        }
                                    }
                                    // While moving, tapping a tile puts the app there; tapping the app
                                    // itself is done.
                                    else if (mover == app.key) vm.endMove()
                                    else {
                                        vm.moveBy(index - apps.indexOfFirst { it.key == mover })
                                        runCatching { requester(mover).requestFocus() }
                                    }
                                },
                                onLongPress = { bounds ->
                                    // Nothing to rearrange in Kids and Elders mode (#1013), nor on a locked Home.
                                    if (moving == null && !Restricted.active && !vm.noteHomeLocked()) {
                                        focusAfterOverlay = app.key
                                        indexAfterOverlay = index
                                        vm.overlay = Overlay.AppMenu(app.key, bounds ?: Rect.Zero)
                                    }
                                },
                                modifier = Modifier
                                    .diagLayer("tiles")
                                    .zIndex(if (activeTile) 1f else 0f)
                                    .focusProperties {
                                        // Fixed neighbours avoid a spatial search through every moving tile.
                                        if (index % columns != 0) left = requester(apps[index - 1].key)
                                        if (index % columns != columns - 1 && index < apps.lastIndex) {
                                            right = requester(apps[index + 1].key)
                                        }
                                        if (index >= columns) up = requester(apps[index - columns].key)
                                        down = metrics.nextRowIndex(index, apps.size)
                                            ?.let { requester(apps[it].key) } ?: FocusRequester.Cancel
                                    }
                                    .then(placement),
                                rowEnd = index % columns == columns - 1 || index == apps.lastIndex,
                                rightWrap = requester(apps[(index / columns) * columns].key),
                                leftWrap = if (index % columns == 0) {
                                    val end = minOf((index / columns + 1) * columns, apps.size) - 1
                                    if (end > index) requester(apps[end].key) else null
                                } else null,
                                // The selected-only shelf caption sits below the outer ornament.
                                showName = nameMode != AerialSettings.APP_NAMES_NONE &&
                                    (plate == null || index >= columns || plateNames || nameMode == AerialSettings.APP_NAMES_GRID),
                                gridNameReveal = if (index < columns && nameMode == AerialSettings.APP_NAMES_GRID) {
                                    { shelfK }
                                } else null,
                                nameOnPlate = plateNames && plate != null && index < columns,
                            )
                        }
                    }
                }
            }
        }

        val idleMode = SofaSettings.idleDisplay
        val readout = remember(display, idleMode, SofaSettings.idle) {
            if (SofaSettings.idle > 0) idleMode.readout(display) else null
        }
        if (readout != null && !editingClock) {
            // Change layouts only after the regular clock has receded. Never leave an
            // invisible second weather observer or a running dial behind Home.
            val reveal = animateFloatAsState(
                targetValue = if (vm.immersive && !vm.screensaverVisible) 1f else 0f,
                animationSpec = when {
                    reduced -> tween(0)
                    vm.screensaverVisible -> tween(180, easing = Motion.EaseOut)
                    vm.immersive -> tween(560, delayMillis = 340, easing = Motion.EaseOut)
                    else -> tween(110, easing = Motion.EaseOut)
                },
                label = "immersive-clock",
            )
            val visible by remember(reveal) { derivedStateOf { reveal.value > 0f } }
            if (visible) ShelfClock(
                display = readout,
                now = now,
                weatherActive = { vm.immersive && vm.resumed && !vm.screenOff && !vm.screensaverVisible },
                alignEnd = readout.right,
                darkInk = clockInk(panelFrost, readout),
                modifier = Modifier.diagLayer("clock").desktopClock(
                    readout, null, metrics.margin, metrics.clockY, metrics.clockBottom(shelfSize), 0.dp, pillWidth,
                ).graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * 6.dp.toPx()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
            )
        }

        // Over a moving film, the veil alone: a picture of the film under it froze the wallpaper
        // for the whole opening beat, which read as the wallpaper stopping (owner, 2026-12-07).
        PanelBackdrop(
            rememberImageBlend(Wallpapers.frosted.takeIf { Wallpapers.backdrop != null && (!Wallpapers.moves() || folderOpen) }),
            { backdropFrost },
            { backdropVeil },
            warm = ccWarm == PanelWarm.Fade && !design.custom && overlay == Overlay.None,
        )

        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = if (editingClock) 1f else statusFade * foreground * (1f - (toSaver.value * 2f).coerceIn(0f, 1f))
        }) {
            if (display.on && !display.large && !(fitting && statusHidden && cornerClockCovered)) {
                CornerClock(
                    scene = scene,
                    display = display, now = now, darkInk = clockInk(panelFrost, display),
                    weatherActive = weatherActive, modifier = placement, toSaver = { toSaver.value },
                    saving = vm.screensaverVisible,
                )
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 32.dp).height(30.dp)) {
                StatusPill(
                    display = display, editing = editingClock,
                    now = now,
                    frost = panelFrost,
                    weatherActive = weatherActive,
                    active = (gridEnabled || editingClock || ccOpen) && vm.resumed &&
                        !vm.screenOff && !vm.screensaverVisible && !vm.immersive,
                    previewing = ccPage == CcPage.Looks || ccPage == CcPage.Scenes,
                    network = vm.network,
                    showTime = { !display.on || (!editingClock && (if (dragged) pastShelf else inGrid)) },
                    enabled = gridEnabled && moving == null,
                    focusRequester = pillRequester,
                    modifier = Modifier
                        .diagLayer("pill")
                        .onSizeChanged { pillWidth = with(density) { it.width.toDp().coerceAtLeast(96.dp) } }
                        .focusProperties {
                            val key = focusedKey
                            val rowEnd = minOf(apps.size, columns) - 1
                            if (key != null && apps.indexOfFirst { it.key == key } in 0..rowEnd) {
                                down = requester(key); left = requester(key); right = requester(key)
                            } else if (rowEnd >= 0) {
                                left = requester(apps[rowEnd].key); right = requester(apps[0].key)
                            }
                        },
                    onFocused = { gained ->
                        pillFocused = gained
                        if (gained && focusedKey == null && apps.isNotEmpty()) focusApp(0)
                    },
                    onClick = {
                        pillFocused = true
                        vm.overlay = Overlay.ControlCenter()
                    },
                )
            }
        }

        // Prime this composition and edition, not a process-wide flag that survives an
        // Activity recreation. Moving up to the control pill is also an intent to open.
        var ccReady by remember(design) { mutableStateOf(false) }
        var sheetReady by remember(design) { mutableStateOf(false) }
        val mayWarm = vm.loaded && normalHome && !dragged
        LaunchedEffect(design, mayWarm, ccOpen, wallpaperOpen, pillFocused) {
            if (ccOpen) ccReady = true
            if (wallpaperOpen) sheetReady = true
            if (!mayWarm || (ccReady && sheetReady)) return@LaunchedEffect
            try {
                if (!ccReady) {
                    if (!pillFocused) {
                        delay(CC_WARM_AFTER_MS)
                        while (SystemClock.uptimeMillis() - vm.lastInputAt < CC_WARM_AFTER_MS) delay(200)
                    }
                    ccWarm = PanelWarm.Fade
                    repeat(3) { withFrameNanos { } }
                    if (!reduced) {
                        ccWarm = PanelWarm.Scale
                        repeat(3) { withFrameNanos { } }
                    }
                    ccReady = true
                    ccWarm = PanelWarm.None
                }
                if (!sheetReady && !pillFocused) {
                    delay(1_200)
                    while (SystemClock.uptimeMillis() - vm.lastInputAt < CC_WARM_AFTER_MS) delay(200)
                    sheetWarm = true
                    repeat(3) { withFrameNanos { } }
                    sheetReady = true
                }
            } finally {
                ccWarm = PanelWarm.None
                sheetWarm = false
            }
        }
        // Preserve scroll state on a quick return. Once the user stays on Home, release
        // secondary subcompositions and cold picker images, keeping the first page ready.
        var visitedPages by remember { mutableStateOf(false) }
        DisposableEffect(wallpaperOpen) {
            onDispose { if (wallpaperOpen) app.orchard.tv.wallpaper.DisplayPictures.clear() }
        }
        LaunchedEffect(wallpaperOpen, overlay == Overlay.None) {
            if (wallpaperOpen) visitedPages = true
            if (overlay == Overlay.None && visitedPages) {
                delay(PAGE_RETAIN_MS)
                app.orchard.tv.ui.wallpaper.PersonalizationCache.clear()
                Wallpapers.coolThumbnails()
                visitedPages = false
            }
        }
        CompositionLocalProvider(LocalPanelFrost provides frostBlend) {
            CompositionLocalProvider(LocalDensity provides panelDensity) {
                if (!editingClock && (showEditionClock || clockVisible)) {
                    Box(Modifier.graphicsLayer { alpha = editionClock }) {
                        EditionClock(design, now, weatherActive)
                    }
                }
                ControlCenter(
                    clockMove = clockMove,
                    visible = overlay is Overlay.ControlCenter,
                    requestedPage = ccPage ?: CcPage.Main,
                    progress = controlIn,
                    lift = panelLift,
                    vm = vm,
                    now = now,
                    onOpen = { vm.overlay = Overlay.None; onOpen(it) },
                    onLaunch = { vm.overlay = Overlay.None; onLaunch(it, null) },
                    onClose = { vm.overlay = Overlay.None },
                    warm = ccWarm,
                    onPreviewTop = { previewTop = it * panelScale },
                    iconMax = metrics.iconMax,
                    shelfMax = metrics.shelfMax,
                    focusInputSettings = (overlay as? Overlay.ControlCenter)?.focusInputSettings == true,
                    focus = (overlay as? Overlay.ControlCenter)?.focus ?: ControlCenterFocus.Default,
                )
            }

            FolderView(
                origin = folderOrigin,
                name = openFolder?.let { id -> apps.firstOrNull { it.folder?.id == id }?.label },
                apps = openFolder?.let { vm.folderApps[it] }.orEmpty(),
                visible = openFolder != null,
                enabled = overlay is Overlay.Folder,
                movingKey = moving?.takeIf { vm.movingInFolder != null },
                iconPercent = iconSize,
                tileW = metrics.tileW,
                tileH = metrics.tileH,
                gap = metrics.gap,
                columns = columns,
                onLaunch = onLaunch,
                onLongPress = { app, bounds ->
                    if (!vm.noteHomeLocked()) vm.overlay = Overlay.AppMenu(app.key, bounds ?: Rect.Zero, inFolder = openFolder)
                },
                onDismiss = { vm.overlay = Overlay.None },
            )

            val menu = overlay as? Overlay.AppMenu
            // A menu opened in a folder closes back to the folder.
            fun closeMenu() { vm.overlay = menu?.inFolder?.let { Overlay.Folder(it) } ?: Overlay.None }
            AppMenu(
                app = menu?.let { vm.entry(it.key) },
                anchor = menu?.anchor,
                inFolder = menu?.inFolder != null,
                folders = vm.folders(),
                onMove = { vm.startMove(it, menu?.inFolder) },
                onHide = { key ->
                    closeMenu()
                    vm.hide(key)
                },
                onInfo = { closeMenu(); onAppInfo(it) },
                onUninstall = { closeMenu(); onUninstall(it) },
                onUnpin = { key ->
                    closeMenu()
                    vm.entry(key)?.source?.let { vm.setSourcePinned(it, false) }
                },
                onResetIcon = { key ->
                    closeMenu()
                    vm.resetIcon(key)
                },
                onBootTarget = { key ->
                    closeMenu()
                    val entry = vm.entry(key)
                    val source = entry?.source
                    when {
                        source != null -> vm.chooseBootTarget(sourceId = source.id.takeIf { it != AerialSettings.bootSource })
                        entry != null -> vm.chooseBootTarget(pkg = key.takeIf { it != AerialSettings.bootApp })
                    }
                },
                onSourceDevice = { id, device ->
                    closeMenu()
                    SourceLooks.chooseDevice(id, device)
                },
                onToFolder = { key, id ->
                    val folderKey = vm.putInFolder(key, id)
                    // From Home, focus goes to the folder the app went into.
                    if (menu?.inFolder == null) focusAfterOverlay = folderKey
                    closeMenu()
                },
                onOutOfFolder = { key ->
                    vm.takeOutOfFolder(key)
                    closeMenu()
                },
                onRenameFolder = { id, name ->
                    vm.renameFolder(id, name)
                    closeMenu()
                },
                onUngroup = { id ->
                    vm.ungroup(id)
                    closeMenu()
                },
                onDismiss = { closeMenu() },
            )

            // Over an open folder too, where an app can move as well (issue #1344).
            AnimatedVisibility(
                visible = moving != null,
                enter = fadeIn(tween(200, easing = Motion.EaseOut)) + slideInVertically(tween(260, easing = Motion.EaseOut)) { it / 2 },
                exit = fadeOut(tween(150, easing = Motion.EaseOut)) + slideOutVertically(tween(150, easing = Motion.EaseOut)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
            ) {
                // Screens that can be touched also say how to move with a finger.
                val touch = LocalConfiguration.current.touchscreen != Configuration.TOUCHSCREEN_NOTOUCH
                BasicText(
                    stringResource(if (touch) R.string.move_hint_touch else R.string.move_hint),
                    style = Type.Body,
                    modifier = Modifier
                        .floatingSurface()
                        .height(40.dp)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }

            KidsSetupSheet(
                visible = overlay is Overlay.Kids,
                candidates = vm.kidsCandidates,
                onStart = {
                    if (!Restricted.enabled) Restricted.chooseEnabled(true)
                    Restricted.start()
                    vm.overlay = Overlay.None
                    vm.homeResetPending = true
                    KidsWatch.poke()
                },
                onDismiss = { vm.overlay = Overlay.Wallpaper() },
            )

            // Locked mid-panel (the day's time ran out with Control Center open): the lock is all there is.
            LaunchedEffect(kidsLock != null) {
                if (kidsLock != null && vm.overlay !is Overlay.Pin) vm.overlay = Overlay.None
            }
            KidsLockScreen(
                lock = kidsLock,
                pinOpen = overlay is Overlay.Pin,
                onParent = { right -> vm.overlay = Overlay.Pin(PinMode.Verify) { vm.overlay = Overlay.None; right() } },
                onLeave = { Restricted.suspend(); KidsWatch.poke() },
            )

            HiddenAppsSheet(
                visible = overlay is Overlay.HiddenApps,
                apps = vm.hiddenApps,
                onUnhide = { key ->
                    vm.unhide(key)
                    if (vm.hiddenApps.isEmpty()) vm.overlay = Overlay.Wallpaper(WallpaperFocus.HiddenApps)
                },
                // Hidden apps are reached from Personalization, and Back returns there.
                onDismiss = { vm.overlay = Overlay.Wallpaper(WallpaperFocus.HiddenApps) },
            )

            CompositionLocalProvider(LocalDensity provides panelDensity, LocalGalleryDecoder provides galleryDecoder) {
                WallpaperSheet(
                    clockEditor = clockEditor,
                    clockLook = look,
                    iconMax = metrics.iconMax,
                    shelfMax = metrics.shelfMax,
                    onSize = { vm.overlay = Overlay.ControlCenter(it, focus = ControlCenterFocus.Personalize) },
                    onStudio = { vm.overlay = Overlay.ControlCenter(CcPage.Looks, focus = ControlCenterFocus.Personalize) },
                    visible = overlay is Overlay.Wallpaper,
                    progress = sheetIn,
                    focusTarget = (overlay as? Overlay.Wallpaper)?.focus ?: WallpaperFocus.Default,
                    warm = sheetWarm,
                    onDismiss = {
                        vm.overlay = Overlay.ControlCenter(focus = ControlCenterFocus.Personalize)
                    },
                    hiddenCount = vm.hiddenApps.size,
                    onHiddenApps = { vm.whenUnlocked { vm.overlay = Overlay.HiddenApps } },
                    // Locking needs nothing; unlocking, the PIN where one is set.
                    onHomeLock = { on ->
                        if (on == AerialSettings.homeLocked) Unit
                        else if (on) AerialSettings.chooseHomeLocked(true)
                        else vm.whenUnlocked { AerialSettings.chooseHomeLocked(false); vm.overlay = Overlay.Wallpaper() }
                    },
                    onKids = vm::setUpKidsMode,
                    homeStatus = vm.homeStatus,
                    onUpdate = { vm.overlay = Overlay.ControlCenter(CcPage.Update) },
                    galleryOpen = galleryOpen,
                    onPin = { on ->
                        if (on) vm.overlay = Overlay.Pin(PinMode.Create) { vm.overlay = Overlay.Wallpaper() }
                        // Kids mode cannot be left without a PIN: it goes with it.
                        else vm.whenUnlocked { AerialSettings.choosePin(null); Restricted.chooseEnabled(false); vm.overlay = Overlay.Wallpaper() }
                    },
                )
            }

            val pin = overlay as? Overlay.Pin
            PinPad(
                visible = pin != null,
                mode = pin?.mode,
                onDone = { pin?.onDone?.invoke() },
                onCancel = { vm.overlay = Overlay.None },
            )

            NoticeBanner(vm.notice, Modifier.align(Alignment.TopCenter).padding(top = 24.dp), vm.noticeGlyph)
        }

        Screensaver(visible = vm.screensaverVisible, now = now, skips = vm.screensaverSkips, carry = when {
                filmSaver -> if (Wallpapers.isVideo()) SaverCarry.Video(homeVideo) else SaverCarry.Film(liveFilm)
                stillCarry != null -> stillCarry
                else -> null
            },
        )
    }
    }
}
