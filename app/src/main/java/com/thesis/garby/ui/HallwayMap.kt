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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.TurnLeft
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.thesis.garby.R
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.atan2
import kotlin.math.roundToInt

private val Floor = Color(0xFF241A24)
private val FloorTile = Color(0xFF2E222D)
private val Wall = Color(0xFF75677A)
private val WallEdge = Color(0xFFD9CEDD)
private val Driven = Color(0xFF7C6F80)
private val WayEdge = Color(0xFF1D4FA8)
private val Way = Color(0xFF6DA9FF)

/** GARBY reports about once a second; it glides from one report to the next. */
private const val GLIDE_MS = 1_100

/** The hallway between the two turns (pointsRun.ino, on the floor). */
private const val HALLWAY_M = 41.84f

/**
 * The hallway seen from above, like a car's navigation (owner, 2026-12-24; "too plain", 2026-12-31):
 * walls with the two places in them, metres from the Base, the way still to go in blue with its
 * direction, and GARBY with its nose, its light while it drives, and a sign when it waits, has
 * stopped, or cannot say where it is. The Base is always on the left, at the upper wall.
 */
@Composable
fun HallwayMap(trip: HomeTrip, accent: Color, modifier: Modifier = Modifier) {
    val pose = trip.pose
    val toBase = trip.toBase
    val still = LocalPerformanceProfile.current.reducedEffects
    val glide = if (still || !trip.animate) snap<Float>() else tween(GLIDE_MS, easing = LinearEasing)
    val along = animateFloatAsState(pose?.along ?: 0.5f, glide, label = "along")
    val across = animateFloatAsState(pose?.across ?: 0.5f, glide, label = "across")
    val heading = remember { Animatable(pose?.heading ?: 0f) }
    LaunchedEffect(pose?.heading, still) {
        pose?.let { heading.animateTo(nearestTurn(heading.value, it.heading), if (still) snap() else tween(1_500)) }
    }
    // The arrows run along the way ahead only while GARBY really drives.
    val flow: State<Float>? = if (trip.animate && !still) {
        rememberInfiniteTransition(label = "way").animateFloat(
            0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "flow")
    } else null
    val garby = painterResource(R.drawable.ic_stat_garby)
    val home = rememberVectorPainter(Icons.Rounded.Home)
    val bag = rememberVectorPainter(Icons.Rounded.Delete)
    val measurer = rememberTextMeasurer()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(modifier.fillMaxWidth().height(178.dp).clearAndSetSemantics {
            contentDescription = when {
                pose == null -> "Hallway map. GARBY's place is not known."
                pose.along <= 0f -> "Hallway map. GARBY is at the Base end."
                pose.along >= 1f -> "Hallway map. GARBY is at the Collection area end."
                else -> "Hallway map. GARBY is ${(pose.along * 100).roundToInt()} percent of the way " +
                    "from the Base to the Collection area."
            }
        }) {
            val wall = 13.dp.toPx()
            val top = wall
            val bottom = size.height - wall - 21.dp.toPx()  // metres under the lower wall
            val middle = (top + bottom) / 2f
            val left = 38.dp.toPx()
            val right = size.width - left
            val wallSide = middle - top - 30.dp.toPx()  // parked, GARBY's back is at its place in the wall

            // The floor, one tile every 5 metres.
            drawRect(Floor, Offset(0f, top), Size(size.width, bottom - top))
            val tile = (right - left) * 5f / HALLWAY_M
            var x = left - tile
            var dark = true
            while (x < size.width) {
                if (dark) drawRect(FloorTile, Offset(x, top), Size(tile, bottom - top))
                dark = !dark
                x += tile
            }
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), top, top + 16.dp.toPx()),
                Offset(0f, top), Size(size.width, 16.dp.toPx()))
            for (y in listOf(0f, bottom)) {
                drawRect(Brush.verticalGradient(listOf(Wall, Wall.copy(alpha = 0.6f)), y, y + wall), Offset(0f, y), Size(size.width, wall))
            }
            drawLine(WallEdge, Offset(0f, top), Offset(size.width, top), 2.dp.toPx())
            drawLine(WallEdge, Offset(0f, bottom), Offset(size.width, bottom), 2.dp.toPx())

            // Both places; the one GARBY drives to is blue, as the way there.
            place(Offset(left, top), 1f, toBase == true)
            place(Offset(right, bottom), -1f, toBase == false)

            // Metres from the Base.
            for (metre in 0..40 step 5) {
                val at = left + (right - left) * metre / HALLWAY_M
                val long = metre % 10 == 0
                drawLine(GarbyColors.TextMuted, Offset(at, bottom + wall + 1.dp.toPx()),
                    Offset(at, bottom + wall + (if (long) 6 else 4).dp.toPx()), 1.dp.toPx())
                if (long) label(measurer, if (metre == 40) "40 m" else "$metre", 11.dp, GarbyColors.TextMuted,
                    Offset(at, bottom + wall + 13.dp.toPx()))
            }

            val bend = 11.dp.toPx()
            val route = Path().apply {
                moveTo(left, middle - wallSide)
                lineTo(left, middle - bend)
                quadraticTo(left, middle, left + bend, middle)
                lineTo(right - bend, middle)
                quadraticTo(right, middle, right, middle + bend)
                lineTo(right, middle + wallSide)
            }
            fun line(width: Float) = Stroke(width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(route, Color.Black.copy(alpha = 0.35f), style = line(9f))
            drawPath(route, Driven, style = line(5f))

            val here = Offset(left + (right - left) * along.value, middle + (across.value - 0.5f) * 2f * wallSide)
            if (pose != null && toBase != null) {
                val measure = PathMeasure().apply { setPath(route, false) }
                val driven = minOf(across.value, 0.5f) * 2f * wallSide + (here.x - left) +
                    maxOf(across.value - 0.5f, 0f) * 2f * wallSide
                val ahead = Path()
                measure.getSegment(if (toBase) 0f else driven, if (toBase) driven else measure.length, ahead)
                drawPath(ahead, WayEdge, style = line(11f))
                drawPath(ahead, Way, style = line(7f))
                arrows(measure, driven, if (toBase) -1f else 1f, flow?.value ?: 0.5f)
            } else if (pose == null) {
                // Somewhere between the two ends: arrows both ways from the question mark.
                val measure = PathMeasure().apply { setPath(route, false) }
                arrows(measure, measure.length / 2f, -1f, 0.5f, 3)
                arrows(measure, measure.length / 2f, 1f, 0.5f, 3)
            }

            badge(home, Offset(left, top), toBase == true)
            badge(bag, Offset(right, bottom), toBase == false)
            label(measurer, "Base", 14.dp, Color.White, Offset(left + 31.dp.toPx(), top + 6.dp.toPx()), FontWeight.SemiBold, 0f, 0f)
            label(measurer, "Collection area", 14.dp, Color.White, Offset(right - 31.dp.toPx(), bottom - 6.dp.toPx()),
                FontWeight.SemiBold, 1f, 1f)

            garby(garby, here, heading.value, accent, known = pose != null,
                light = trip.state == HomeTripState.Live, glow = flow?.value ?: 0.5f)
            val sign = when {
                pose == null -> "?"
                trip.state == HomeTripState.Held || trip.state == HomeTripState.Stopped -> "!"
                else -> null
            }
            if (sign != null) {
                val at = here + Offset(15.dp.toPx(), -17.dp.toPx())
                drawCircle(Floor, 11.dp.toPx(), at)
                drawCircle(accent, 9.5.dp.toPx(), at)
                label(measurer, sign, 14.dp, GarbyColors.Night, at, FontWeight.Black)
            }
        }
    }
}

/** Where GARBY parks, in front of its wall. [side]: 1 below an upper wall, -1 above a lower one. */
private fun DrawScope.place(wall: Offset, side: Float, target: Boolean) {
    val size = Size(48.dp.toPx(), 52.dp.toPx())
    val at = Offset(wall.x - size.width / 2f, if (side > 0) wall.y else wall.y - size.height)
    val color = if (target) Way else GarbyColors.TextMuted
    drawRoundRect(color.copy(alpha = if (target) 0.30f else 0.10f), at, size, CornerRadius(9.dp.toPx()))
    drawRoundRect(color.copy(alpha = if (target) 1f else 0.55f), at, size, CornerRadius(9.dp.toPx()),
        style = Stroke(1.5.dp.toPx(), pathEffect = if (target) null
            else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
}

private fun DrawScope.badge(icon: Painter, at: Offset, target: Boolean) {
    drawCircle(Floor, 14.dp.toPx(), at)
    drawCircle(if (target) Way else WallEdge, 12.5.dp.toPx(), at)
    val size = 17.dp.toPx()
    translate(at.x - size / 2f, at.y - size / 2f) {
        with(icon) { draw(Size(size, size), colorFilter = ColorFilter.tint(GarbyColors.Night)) }
    }
}

/** Arrow heads along the route from [start], one way or the other. */
private fun DrawScope.arrows(route: PathMeasure, start: Float, way: Float, phase: Float, count: Int = Int.MAX_VALUE) {
    val gap = 17.dp.toPx()
    val size = 3.5.dp.toPx()
    var at = start + way * (26.dp.toPx() + gap * phase)
    var drawn = 0
    while (at in 6.dp.toPx()..route.length - 6.dp.toPx() && drawn < count) {
        val tangent = route.getTangent(at)
        val centre = route.getPosition(at)
        rotate(Math.toDegrees(atan2(tangent.y * way, tangent.x * way).toDouble()).toFloat(), centre) {
            drawPath(Path().apply {
                moveTo(centre.x - size * 0.6f, centre.y - size)
                lineTo(centre.x + size * 0.7f, centre.y)
                lineTo(centre.x - size * 0.6f, centre.y + size)
            }, Color.White, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        at += way * gap
        drawn++
    }
}

/** GARBY from above: its wheels, its body with the nose, and the bin's lid on top. */
private fun DrawScope.garby(symbol: Painter, at: Offset, heading: Float, accent: Color, known: Boolean, light: Boolean, glow: Float) {
    val long = 17.dp.toPx()
    val wide = 13.dp.toPx()
    drawCircle(accent.copy(alpha = 0.20f), 25.dp.toPx() + 3.dp.toPx() * glow, at)
    rotate(heading, at) {
        if (light) {
            drawPath(Path().apply {
                moveTo(at.x + long, at.y - 6.dp.toPx())
                lineTo(at.x + long + 34.dp.toPx(), at.y - 21.dp.toPx())
                lineTo(at.x + long + 34.dp.toPx(), at.y + 21.dp.toPx())
                lineTo(at.x + long, at.y + 6.dp.toPx())
                close()
            }, Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), at.x + long, at.x + long + 34.dp.toPx()))
        }
        for (side in listOf(-1f, 1f)) {
            drawRoundRect(GarbyColors.Night, Offset(at.x - 6.dp.toPx(), at.y + side * (wide + 1.dp.toPx()) - 3.5.dp.toPx()),
                Size(12.dp.toPx(), 7.dp.toPx()), CornerRadius(2.5.dp.toPx()))
        }
        val body = Offset(at.x - long, at.y - wide)
        val round = CornerRadius(7.dp.toPx())
        drawRoundRect(if (known) GarbyColors.CrimsonDeep else GarbyColors.NightRaised, body, Size(long * 2f, wide * 2f), round)
        drawRoundRect(accent, body, Size(long * 2f, wide * 2f), round, style = Stroke(2.5.dp.toPx(),
            pathEffect = if (known) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
        if (known) drawPath(Path().apply {
            moveTo(at.x + long + 7.dp.toPx(), at.y)
            lineTo(at.x + long, at.y - 6.dp.toPx())
            lineTo(at.x + long, at.y + 6.dp.toPx())
            close()
        }, Color.White)
    }
    val icon = 18.dp.toPx()
    translate(at.x - icon / 2f, at.y - icon / 2f) {
        with(symbol) { draw(Size(icon, icon), alpha = if (known) 1f else 0.6f, colorFilter = ColorFilter.tint(Color.White)) }
    }
}

private val STEPS = listOf(
    "Leave" to Icons.Rounded.NorthEast, "Turn" to Icons.Rounded.TurnLeft, "Hallway" to Icons.Rounded.Straight,
    "Turn" to Icons.Rounded.TurnLeft, "Park" to Icons.Rounded.LocalParking
)

internal fun tripSign(move: TripMove): ImageVector = when (move) {
    TripMove.Straight -> Icons.Rounded.Straight
    TripMove.Turn -> Icons.Rounded.TurnLeft
    TripMove.Park -> Icons.Rounded.LocalParking
    TripMove.Base -> Icons.Rounded.Home
    TripMove.Collection -> Icons.Rounded.Delete
    TripMove.Held -> Icons.Rounded.PanTool
    TripMove.Stopped -> Icons.Rounded.Report
    TripMove.Help -> Icons.Rounded.SupportAgent
    TripMove.Unknown -> Icons.Rounded.QuestionMark
}

/** The five parts of every trip, in the order GARBY drives them, and the one it is in. */
@Composable
fun TripSteps(step: Int, accent: Color, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = "Part ${step + 1} of ${STEPS.size} of the trip: ${STEPS[step].first}"
    }) {
        STEPS.forEachIndexed { index, (name, icon) ->
            val now = index == step
            val done = index < step
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val open = GarbyColors.TextMuted.copy(alpha = 0.35f)
                        if (index > 0) drawLine(if (done || now) Way else open, Offset(0f, center.y), center, 3.dp.toPx())
                        if (index < STEPS.lastIndex) drawLine(if (done) Way else open, center, Offset(size.width, center.y), 3.dp.toPx())
                        drawCircle(if (now) accent else if (done) Way else GarbyColors.NightRaised, 14.dp.toPx())
                        if (!now && !done) drawCircle(GarbyColors.TextMuted, 14.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                    }
                    Icon(if (done) Icons.Rounded.Check else icon, contentDescription = null, modifier = Modifier.size(18.dp),
                        tint = if (now || done) GarbyColors.Night else GarbyColors.TextSecondary)
                }
                Text(name, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    fontWeight = if (now) FontWeight.Bold else null,
                    color = if (now) GarbyColors.TextPrimary else GarbyColors.TextMuted)
            }
        }
    }
}

/** The same direction as [to], written so that the nose turns the short way from [from]. */
internal fun nearestTurn(from: Float, to: Float): Float = from + ((to - from) % 360f + 540f) % 360f - 180f
