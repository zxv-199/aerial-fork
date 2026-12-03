package app.orchard.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/**
 * The wallpaper under Home, recorded once by [rememberLayerBackdrop] and sampled by every sheet of
 * glass drawn over it: this is the material of Kyant0/AndroidLiquidGlass, the Compose port of the
 * iOS 26 glass. Null while no layer is recording (a screen shown without Home behind it), where
 * glass falls back to the baked pictures.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Records everything drawn inside it as the source every glass above samples. */
@Composable
fun rememberGlassSource(): LayerBackdrop = rememberLayerBackdrop()

/**
 * A sheet of liquid glass: the backdrop behind it, blurred, pushed through a rounded-rect lens that
 * bends it at the rim and splits its colour there, with the light on the top edge and a soft shadow
 * under it. [surface] tints the glass itself, drawn over the refraction.
 */
fun Modifier.liquidGlassSurface(
    backdrop: Backdrop,
    shape: Shape,
    refractionHeight: Dp = 16.dp,
    refractionAmount: Dp = 16.dp,
    dispersion: Boolean = true,
    blurRadius: Dp = 0.dp,
    saturation: Float = 1.4f,
    brightness: Float = 0.02f,
    surface: Color = Color.White.copy(alpha = 0.08f),
    highlightWidth: Dp = 1.dp,
    highlightAlpha: Float = 0.7f,
    shadowRadius: Dp = 16.dp,
    shadowAlpha: Float = 0.16f,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        if (blurRadius > 0.dp) blur(blurRadius.toPx())
        lens(
            refractionHeight = refractionHeight.toPx(),
            refractionAmount = refractionAmount.toPx(),
            depthEffect = true,
            chromaticAberration = dispersion,
        )
        colorControls(brightness = brightness, saturation = saturation)
    },
    highlight = {
        Highlight(
            width = highlightWidth,
            blurRadius = highlightWidth / 2f,
            alpha = highlightAlpha,
        )
    },
    shadow = {
        Shadow(
            radius = shadowRadius,
            color = Color.Black.copy(alpha = shadowAlpha),
        )
    },
    onDrawSurface = {
        if (surface.alpha > 0f) {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, surface)
        }
    },
)

/**
 * The focus frame as a ring of glass: the lens only inside a band along the tile's rim, so the
 * artwork in the middle is left as it is and only its edge is bent, split into colour and lit.
 */
fun Modifier.liquidGlassRing(
    backdrop: Backdrop,
    corner: Dp,
    band: Dp,
    dispersion: Boolean = true,
    refractionAmount: Dp = 14.dp,
    highlightAlpha: Float = 0.9f,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { androidx.compose.foundation.shape.RoundedCornerShape(corner) },
    effects = {
        lens(
            refractionHeight = (band + 8.dp).toPx(),
            refractionAmount = refractionAmount.toPx(),
            depthEffect = true,
            chromaticAberration = dispersion,
        )
        colorControls(brightness = 0.04f, saturation = 1.3f)
    },
    highlight = {
        Highlight(width = 1.2.dp, blurRadius = 0.6.dp, alpha = highlightAlpha)
    },
    shadow = null,
    onDrawBackdrop = { draw ->
        val outer = corner.toPx()
        val inner = (corner - band * 0.35f).toPx().coerceAtLeast(1f)
        val ring = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(outer, outer),
                )
            )
            val inset = band.toPx()
            addRoundRect(
                RoundRect(
                    left = inset,
                    top = inset,
                    right = size.width - inset,
                    bottom = size.height - inset,
                    cornerRadius = CornerRadius(inner, inner),
                )
            )
        }
        clipPath(ring) { draw() }
    },
)
