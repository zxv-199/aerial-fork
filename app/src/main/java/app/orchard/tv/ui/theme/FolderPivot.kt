package app.orchard.tv.ui.theme

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Rect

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
