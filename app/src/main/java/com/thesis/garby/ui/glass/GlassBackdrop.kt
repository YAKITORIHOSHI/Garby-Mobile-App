package com.thesis.garby.ui.glass

import android.graphics.Matrix
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onLayoutRectChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.thesis.garby.R
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.rememberResourceBitmap
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.roundToInt

enum class Backdrop(
    @param:DrawableRes internal val image: Int,
    @param:DrawableRes internal val frostedImage: Int,
    internal val dim: Float
) {
    Vivid(R.drawable.app_background, R.drawable.marble_frost_vivid, 0.10f),
    Deep(R.drawable.darker_app_background, R.drawable.marble_frost_deep, 0.16f)
}

private class GlassScene(val backdrop: Backdrop, val view: View, val texture: State<ImageBitmap?>) {
    var bounds by mutableStateOf(IntRect.Zero)
}

private val LocalGlassScene = staticCompositionLocalOf<GlassScene?> { null }

@Composable
private fun currentGlassScene(): GlassScene? = LocalGlassScene.current?.takeIf {
    // A full-screen dialog can paint its own backdrop in its own window.
    it.view === LocalView.current
}

/** Paints the marble once and shares an aligned, softly filtered copy with the glass above it. */
@Composable
internal fun GlassBackdrop(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    if (currentGlassScene()?.backdrop == backdrop) {
        Box(modifier, content = content)
        return
    }

    val profile = LocalPerformanceProfile.current
    val bitmap by rememberResourceBitmap(backdrop.image, minOf(640, profile.backdropMaxDimensionPx))
    val texture = rememberResourceBitmap(backdrop.frostedImage, 418)
    val view = LocalView.current
    val scene = remember(backdrop, view, texture) { GlassScene(backdrop, view, texture) }
    CompositionLocalProvider(LocalGlassScene provides scene) {
        Box(
            modifier
                .background(GarbyColors.Night)
                .onLayoutRectChanged(debounceMillis = 0) { scene.bounds = it.boundsInScreen }
        ) {
            bitmap?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.88f,
                    modifier = Modifier.matchParentSize()
                )
            }
            Box(Modifier.matchParentSize().backdropLighting(backdrop.dim))
            content()
        }
    }
}

/** A second, stronger magnification in the bevel bends the scene around the glass edge. */
@Composable
internal fun Modifier.refractedBackdrop(shape: Shape, tier: GlassTier): Modifier {
    val scene = LocalGlassScene.current ?: return this
    val refractBevel = tier != GlassTier.Regular || !LocalPerformanceProfile.current.reducedEffects
    var surfaceOrigin by remember { mutableStateOf<IntOffset?>(null) }
    // Screen coordinates let a confirmation dialog share the scene behind its window.
    return onLayoutRectChanged(debounceMillis = 0) { surfaceOrigin = it.positionInScreen }
        .drawWithCache {
            val texture = scene.texture.value
            val bounds = scene.bounds
            if (texture == null || bounds.width <= 0 || bounds.height <= 0) {
                onDrawBehind {}
            } else {
                val ratio = maxOf(bounds.width.toFloat() / texture.width, bounds.height.toFloat() / texture.height)
                val imageSize = IntSize((texture.width * ratio).roundToInt(), (texture.height * ratio).roundToInt())
                val imageOrigin = bounds.topLeft + IntOffset(
                    (bounds.width - imageSize.width) / 2,
                    (bounds.height - imageSize.height) / 2
                )
                val drawBevel = if (refractBevel) {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val bevel = Stroke(width = minOf(2 * tier.bevel.toPx(), size.minDimension / 2f))
                    val magnification = tier.magnification + 0.09f
                    val scaleX = magnification * imageSize.width / texture.width
                    val scaleY = magnification * imageSize.height / texture.height
                    val shader = ImageShader(texture, TileMode.Clamp, TileMode.Clamp)
                    val brush = ShaderBrush(shader)
                    val transform = Matrix()
                    val draw: DrawScope.(IntOffset) -> Unit = { offset ->
                        val origin = center + (Offset(offset.x.toFloat(), offset.y.toFloat()) - center) * magnification
                        transform.setScale(scaleX, scaleY)
                        transform.postTranslate(origin.x, origin.y)
                        shader.setLocalMatrix(transform)
                        drawOutline(outline, brush, alpha = 0.66f, style = bevel)
                    }
                    draw
                } else null
                onDrawBehind {
                    surfaceOrigin?.let { origin ->
                        val offset = imageOrigin - origin
                        scale(tier.magnification) {
                            drawImage(texture, dstOffset = offset, dstSize = imageSize, alpha = tier.transmission)
                        }
                        drawBevel?.invoke(this, offset)
                    }
                }
            }
        }
}

private fun Modifier.backdropLighting(dim: Float): Modifier = drawWithCache {
    val shade = Brush.verticalGradient(
        0f to GarbyColors.Night.copy(alpha = dim + 0.22f),
        0.48f to GarbyColors.Night.copy(alpha = dim),
        1f to GarbyColors.Night.copy(alpha = dim + 0.27f)
    )
    val cool = Brush.radialGradient(
        colors = listOf(Color(0xAD455D91), Color(0x682E3E67), Color.Transparent),
        center = Offset(size.width * 0.93f, size.height * 0.12f),
        radius = (size.maxDimension * 0.68f).coerceAtLeast(1f)
    )
    val warm = Brush.radialGradient(
        colors = listOf(Color(0x6BB63165), Color.Transparent),
        center = Offset(size.width * 0.04f, size.height * 0.78f),
        radius = (size.maxDimension * 0.42f).coerceAtLeast(1f)
    )
    onDrawBehind {
        drawRect(shade)
        drawRect(cool)
        drawRect(warm)
    }
}
