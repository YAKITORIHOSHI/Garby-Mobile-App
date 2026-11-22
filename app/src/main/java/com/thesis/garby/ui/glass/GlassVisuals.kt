package com.thesis.garby.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.thesis.garby.R
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.rememberResourceBitmap
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.roundToInt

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

/** Where the robot is along its route, as far as its state says. */
enum class RoutePosition { AtBase, ToDestination, AtDestination, ToBase, Stopped, Unknown }

/** The indoor route stays in the same orientation for outbound, return and reverse trips. */
@Composable
fun RouteTrack(
    position: Float?,
    trailFromBase: Boolean?,
    accent: Color,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val reducedEffects = LocalPerformanceProfile.current.reducedEffects
    val visualPosition = if (reducedEffects || !animate) {
        rememberUpdatedState(position ?: 0f)
    } else {
        animateFloatAsState(position ?: 0f, tween(280), label = "routeMarker")
    }
    val markerFill = remember(accent) {
        Brush.verticalGradient(listOf(
            lerp(GarbyColors.NightRaised, accent, 0.25f).copy(alpha = 0.72f),
            GarbyColors.NightRaised.copy(alpha = 0.83f)
        ))
    }

    Column(modifier) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(48.dp).clearAndSetSemantics {
                contentDescription = if (position == null) "Route position unavailable" else
                    "Route between the Base and the Collection area"
                if (position != null) stateDescription = "${(position * 1000).roundToInt() / 10}% from the Base"
            }
        ) {
            val edge = minOf(22.dp, maxWidth / 2)
            val width = maxWidth - edge * 2
            val markerSize = 34.dp
            Canvas(Modifier.matchParentSize()) {
                val railInset = edge.toPx()
                val atStart = if (layoutDirection == LayoutDirection.Ltr) railInset else size.width - railInset
                val atEnd = size.width - atStart
                val center = size.height * 0.5f
                val start = Offset(atStart, center)
                val end = Offset(atEnd, center)
                val stroke = 4.dp.toPx()
                drawLine(Color(0x19E8E2F6), start, end, strokeWidth = 16.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color(0x40DCEBFF), start, end, stroke, StrokeCap.Round)
                if (position != null && trailFromBase != null) {
                    val x = atStart + (atEnd - atStart) * visualPosition.value
                    drawLine(accent, if (trailFromBase) start else end, Offset(x, center),
                        strokeWidth = stroke, cap = StrokeCap.Round)
                }
                drawCircle(GarbyColors.NightRaised, radius = 6.dp.toPx(), center = start)
                drawCircle(GarbyColors.NightRaised, radius = 6.dp.toPx(), center = end)
                drawCircle(GarbyColors.TextMuted, radius = 3.dp.toPx(), center = start)
                drawCircle(GarbyColors.TextMuted, radius = 3.dp.toPx(), center = end)
            }
            if (position != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (edge + width * visualPosition.value - markerSize / 2).roundToPx(),
                                y = ((48.dp - markerSize) / 2).roundToPx()
                            )
                        }
                        .size(markerSize)
                        .glassSurface(CircleShape, GlassTier.Clear, fill = markerFill,
                            rim = SolidColor(accent))
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_stat_garby),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RouteEndLabel("Base", Icons.Rounded.Home, end = false, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            RouteEndLabel("Collection area", Icons.Rounded.Flag, end = true, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RouteEndLabel(label: String, icon: ImageVector, end: Boolean, modifier: Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = if (end) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!end) {
            Icon(icon, contentDescription = null, tint = GarbyColors.TextMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = GarbyColors.TextMuted,
            textAlign = if (end) TextAlign.End else TextAlign.Start, modifier = Modifier.weight(1f, fill = false))
        if (end) {
            Spacer(Modifier.width(4.dp))
            Icon(icon, contentDescription = null, tint = GarbyColors.TextMuted, modifier = Modifier.size(14.dp))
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
