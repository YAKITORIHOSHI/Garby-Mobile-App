package com.thesis.garby.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thesis.garby.R
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.rememberResourceBitmap

/** The round GARBY logo inside a glass ring. The source image is off-centre, hence the bias. */
@Composable
fun LogoBadge(size: Dp, modifier: Modifier = Modifier, ring: Dp = 3.dp) {
    val profile = LocalPerformanceProfile.current
    val bitmap by rememberResourceBitmap(R.drawable.app_icon, profile.logoMaxDimensionPx)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .glassSurface(CircleShape, GlassTier.Floating)
            .padding(ring)
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "GARBY logo",
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(horizontalBias = -0.22f, verticalBias = 0f),
                modifier = Modifier
                    .size(size - ring * 2)
                    .clip(CircleShape)
            )
        }
    }
}

/** One coloured segment of a [BandBar], ending at [upper] on the bar's scale. */
data class BarBand(val upper: Float, val color: Color)

/**
 * A horizontal scale split into bands with a marker for the value. The marker is clamped to the
 * scale; the caller prints the real value.
 */
@Composable
fun BandBar(
    value: Float?,
    maxValue: Float,
    bands: List<BarBand>,
    modifier: Modifier = Modifier,
    markerColor: Color = Color.White
) {
    val fraction = value?.takeIf { it.isFinite() && maxValue > 0f }?.let { (it / maxValue).coerceIn(0f, 1f) }
    val animated = if (LocalPerformanceProfile.current.reducedEffects) rememberUpdatedState(fraction ?: 0f) else
        animateFloatAsState(fraction ?: 0f, animationSpec = tween(250), label = "bandBar")
    Canvas(
        modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val barHeight = 6.dp.toPx()
        val y = size.height / 2f
        var start = 0f
        bands.forEach { band ->
            val end = (band.upper / maxValue).coerceIn(0f, 1f) * size.width
            if (end > start) {
                drawLine(
                    color = band.color.copy(alpha = 0.55f),
                    start = Offset(start, y),
                    end = Offset(end, y),
                    strokeWidth = barHeight
                )
            }
            start = end
        }
        if (fraction != null) {
            val x = (animated.value * size.width).coerceIn(barHeight, size.width - barHeight)
            drawCircle(markerColor.copy(alpha = 0.3f), radius = size.height / 2f + 2.dp.toPx(), center = Offset(x, y))
            drawCircle(markerColor, radius = size.height / 2f - 1.dp.toPx(), center = Offset(x, y))
        }
    }
}

/**
 * A glass placeholder shaped like a metric card, shown until the first value arrives. A band of
 * light travels across it; on the conservative performance profile it stays still.
 */
@Composable
fun ShimmerPanel(label: String, modifier: Modifier = Modifier) {
    val phase = rememberSheenPhase()
    GlassPanel(modifier = modifier.semantics { contentDescription = label }) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .drawWithCache {
                    val bars = listOf(
                        Triple(0f, 40.dp.toPx(), 40.dp.toPx()),
                        Triple(54.dp.toPx(), size.width * 0.55f, 12.dp.toPx()),
                        Triple(76.dp.toPx(), size.width * 0.8f, 20.dp.toPx())
                    )
                    onDrawBehind {
                        // The phase is read here, in the draw phase: no recomposition per frame.
                        val brush = sheenBrush(size.width.coerceAtLeast(1f), phase?.value ?: 0.45f)
                        bars.forEach { (top, width, height) ->
                            drawRoundRect(
                                brush = brush,
                                topLeft = Offset(0f, top),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(height / 2f)
                            )
                        }
                    }
                }
        )
    }
}
