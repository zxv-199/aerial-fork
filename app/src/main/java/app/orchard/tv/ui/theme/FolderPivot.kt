package app.orchard.tv.ui.theme

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin

/** The opening and closing transition share the tile's visual centre, including grid scroll. */
internal fun folderPivot(anchor: Rect?, width: Float, height: Float): TransformOrigin {
    if (anchor == null || width <= 0f || height <= 0f) return TransformOrigin.Center
    return TransformOrigin(
        (anchor.center.x / width).coerceIn(0f, 1f),
        (anchor.center.y / height).coerceIn(0f, 1f),
    )
}

internal fun scrollStiffness(distance: Float, pitch: Float): Float {
    val rows = distance / pitch.coerceAtLeast(1f)
    return 240f + (rows - 1f).coerceIn(0f, 3f) * 52f
}

/** Keep momentum during repeats, but release it immediately on a direction reversal. */
internal fun directedVelocity(velocity: Float, distance: Float): Float =
    if (velocity * distance > 0f) velocity else 0f
