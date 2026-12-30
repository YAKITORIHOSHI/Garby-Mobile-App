package com.thesis.garby.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.thesis.garby.R
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.realtime.TripPose
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.roundToInt

private val Floor = Color(0x1FDCEBFF)
private val Wall = Color(0x8CDCEBFF)
private val Tile = Color(0x14FFFFFF)
private val Driven = Color(0x66DCEBFF)
private val WayEdge = Color(0xFF1D4FA8)
private val Way = Color(0xFF6DA9FF)

/** GARBY reports about once a second; it glides from one report to the next. */
private const val GLIDE_MS = 1_100

/** The hallway is 41.8 m long: a floor line every 5 m shows how far GARBY has come. */
private const val TILES = 41.84f / 5f

/**
 * The hallway seen from above, like a car's navigation (owner, 2026-12-24): GARBY drives along it
 * as far as its wheels report, the blue line is the way still to go. The Base is always on the
 * left, at the upper wall; the Collection area on the right, at the lower wall.
 */
@Composable
fun HallwayMap(pose: TripPose?, toBase: Boolean?, accent: Color, driving: Boolean, modifier: Modifier = Modifier) {
    val still = LocalPerformanceProfile.current.reducedEffects
    val glide = if (still || !driving) snap<Float>() else tween(GLIDE_MS, easing = LinearEasing)
    val along = animateFloatAsState(pose?.along ?: 0f, glide, label = "along")
    val across = animateFloatAsState(pose?.across ?: 0f, glide, label = "across")
    val heading = remember { Animatable(pose?.heading ?: 0f) }
    LaunchedEffect(pose?.heading, still) {
        pose?.let { heading.animateTo(nearestTurn(heading.value, it.heading), if (still) snap() else tween(1_500)) }
    }
    // Light runs along the way ahead only while GARBY really drives.
    val flow: State<Float>? = if (driving && !still) {
        rememberInfiniteTransition(label = "way").animateFloat(
            0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "flow")
    } else null
    val garby = painterResource(R.drawable.ic_stat_garby)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.clearAndSetSemantics {
            contentDescription = when {
                pose == null -> "Hallway map. GARBY's place is not known."
                pose.along <= 0f -> "Hallway map. GARBY is at the Base end."
                pose.along >= 1f -> "Hallway map. GARBY is at the Collection area end."
                else -> "Hallway map. GARBY is ${(pose.along * 100).roundToInt()} percent of the way " +
                    "from the Base to the Collection area."
            }
        }) {
            EndLabel("Base", Icons.Rounded.Home, Arrangement.Start)
            Canvas(Modifier.fillMaxWidth().height(116.dp)) {
                val top = 8.dp.toPx()
                val bottom = size.height - top
                val middle = size.height / 2f
                val left = 26.dp.toPx()
                val right = size.width - left
                val parked = 20.dp.toPx()  // GARBY's half: parked, its back is at the wall
                val wallSide = middle - top - parked

                drawRect(Floor, Offset(0f, top), Size(size.width, bottom - top))
                for (line in 0..TILES.toInt()) {
                    val x = left + (right - left) * line / TILES
                    drawLine(Tile, Offset(x, top), Offset(x, bottom), 1.dp.toPx())
                }
                val bay = Size(44.dp.toPx(), middle - top)
                drawRoundRect(GarbyColors.Ok.copy(alpha = 0.16f), Offset(left - bay.width / 2, top), bay,
                    CornerRadius(8.dp.toPx()))
                drawRoundRect(GarbyColors.Caution.copy(alpha = 0.16f), Offset(right - bay.width / 2, middle), bay,
                    CornerRadius(8.dp.toPx()))
                drawLine(Wall, Offset(0f, top), Offset(size.width, top), 3.dp.toPx())
                drawLine(Wall, Offset(0f, bottom), Offset(size.width, bottom), 3.dp.toPx())

                val route = Path().apply {
                    moveTo(left, middle - wallSide)
                    lineTo(left, middle)
                    lineTo(right, middle)
                    lineTo(right, middle + wallSide)
                }
                fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(route, Driven, style = line(4.dp.toPx()))
                if (pose == null) return@Canvas

                val x = left + (right - left) * along.value
                val y = middle + (across.value - 0.5f) * 2f * wallSide
                if (toBase != null) {
                    val measure = PathMeasure().apply { setPath(route, false) }
                    val here = minOf(across.value, 0.5f) * 2f * wallSide + (x - left) +
                        maxOf(across.value - 0.5f, 0f) * 2f * wallSide
                    val ahead = Path()
                    measure.getSegment(if (toBase) 0f else here, if (toBase) here else measure.length, ahead)
                    drawPath(ahead, WayEdge, style = line(9.dp.toPx()))
                    drawPath(ahead, Way, style = line(6.dp.toPx()))
                    flow?.let {
                        val dash = 5.dp.toPx()
                        val gap = 13.dp.toPx()
                        val phase = (dash + gap) * it.value * if (toBase) 1f else -1f
                        drawPath(ahead, Color.White.copy(alpha = 0.85f), style = Stroke(2.5.dp.toPx(),
                            cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), phase)))
                    }
                }

                val centre = Offset(x, y)
                val radius = 14.dp.toPx()
                drawCircle(accent.copy(alpha = 0.22f), radius + 6.dp.toPx() * (0.6f + (flow?.value ?: 0.4f) * 0.6f), centre)
                rotate(heading.value, centre) {
                    drawPath(Path().apply {
                        moveTo(x + radius + 8.dp.toPx(), y)
                        lineTo(x + radius - 3.dp.toPx(), y - 8.dp.toPx())
                        lineTo(x + radius - 3.dp.toPx(), y + 8.dp.toPx())
                        close()
                    }, Color.White)
                }
                drawCircle(Color.White, radius, centre)
                drawCircle(GarbyColors.NightRaised, radius - 2.5.dp.toPx(), centre)
                val icon = 17.dp.toPx()
                translate(x - icon / 2, y - icon / 2) {
                    with(garby) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(accent)) }
                }
            }
            EndLabel("Collection area", Icons.Rounded.Delete, Arrangement.End)
        }
    }
}

@Composable
private fun EndLabel(text: String, icon: ImageVector, side: Arrangement.Horizontal) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = side, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = GarbyColors.TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = GarbyColors.TextSecondary)
    }
}

/** The same direction as [to], written so that the nose turns the short way from [from]. */
internal fun nearestTurn(from: Float, to: Float): Float = from + ((to - from) % 360f + 540f) % 360f - 180f
