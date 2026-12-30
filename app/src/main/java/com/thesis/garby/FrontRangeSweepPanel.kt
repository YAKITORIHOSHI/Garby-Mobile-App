package com.thesis.garby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thesis.garby.realtime.FRONT_RANGE_SWEEP_MAX_BEARING
import com.thesis.garby.realtime.FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS
import com.thesis.garby.realtime.FrontRangeSweepFrame
import com.thesis.garby.realtime.FrontRangeSweepPoint
import com.thesis.garby.ui.glass.GlassButton
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.cos
import kotlin.math.sin

private val SweepCyan = Color(0xFF5DE5FF)
private val SweepGrid = SweepCyan.copy(alpha = 0.26f)
private val SweepRangesMm = listOf(500, 1000, 2000, 4000)

private fun sweepRangeLabel(mm: Int): String = if (mm < 1000) "${mm / 10} cm" else "${mm / 1000} m"

private fun sweepFade(ageMs: Long): Float = 1f - 0.8f * ageMs / FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS

@Composable
internal fun FrontRangeSweepPanel(
    state: FrontRangeSweepUiState, nowMs: Long, blocked: String?, onStart: () -> Unit, onStop: () -> Unit
) {
    var rangeMm by rememberSaveable { mutableIntStateOf(1000) }
    val frame = state.frame?.takeIf { state.active && it.isFresh(nowMs) }
    val returns = frame?.points?.mapNotNull { point ->
        val age = frame.pointAgeMs(point, nowMs)
        if (point.mm > 0 && age < FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS) point to age else null
    }.orEmpty()
    val latest = frame?.latest
    val locale = LocalConfiguration.current.locales[0]
    val reading = when {
        !state.active -> blocked ?: state.message ?: "Start a stationary VL53L1X sweep."
        latest == null -> "Waiting for sweep readings…"
        else -> {
            val bearing = when {
                latest.bearingDeg < 0 -> "${-latest.bearingDeg}° right"
                latest.bearingDeg > 0 -> "${latest.bearingDeg}° left"
                else -> "0° forward"
            }
            val distance = when (latest.mm) {
                -1 -> "No usable reading"
                0 -> "No return"
                else -> "${"%.1f".format(locale, latest.mm / 10f)} cm"
            }
            "$bearing · $distance"
        }
    }
    val nearest = returns.minOfOrNull { (point, _) -> point.mm }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Forward", style = MaterialTheme.typography.labelMedium, color = GarbyColors.TextSecondary)
        FrontRangeSweepRadar(rangeMm, frame, nowMs, returns)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SweepRangesMm.forEach { mm ->
                FilterChip(selected = rangeMm == mm, onClick = { rangeMm = mm }, label = { Text(sweepRangeLabel(mm)) })
            }
        }
    }
    Text(reading, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextPrimary,
        minLines = 2)
    Text(nearest?.let { "Nearest recent return · ${"%.1f".format(locale, it / 10f)} cm" } ?: "Nearest recent return · —",
        style = MaterialTheme.typography.labelMedium, color = GarbyColors.TextSecondary)
    GlassButton(
        text = if (state.active) "Stop sweep" else "Start sweep",
        onClick = if (state.active) onStop else onStart,
        modifier = Modifier.fillMaxWidth(), enabled = state.active || blocked == null
    )
}

@Composable
private fun FrontRangeSweepRadar(
    maximumMm: Int,
    frame: FrontRangeSweepFrame?,
    nowMs: Long,
    returns: List<Pair<FrontRangeSweepPoint, Long>>
) {
    val beamHalfWidthDeg = if (frame?.stepDeg == 4) 7.5f else 10f
    val surface = frame?.surfaceSegments(nowMs).orEmpty()
    Canvas(Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1.75f).semantics {
        contentDescription = "Front surface profile, ${sweepRangeLabel(maximumMm)} range"
    }) {
        val origin = Offset(size.width / 2f, size.height - 9.dp.toPx())
        val radius = minOf(size.width / 2f - 9.dp.toPx(), size.height - 18.dp.toPx())
        val pxPerMm = radius / maximumMm
        val fanHalfAngle = FRONT_RANGE_SWEEP_MAX_BEARING + beamHalfWidthDeg
        fun corner(reach: Float) = Offset(origin.x - reach, origin.y - reach)
        fun bounds(reach: Float) = Size(2 * reach, 2 * reach)
        fun endpoint(bearing: Int, reach: Float): Offset {
            val angle = Math.toRadians(bearing.toDouble())
            return Offset(origin.x - (sin(angle) * reach).toFloat(), origin.y - (cos(angle) * reach).toFloat())
        }

        drawArc(SweepGrid.copy(alpha = 0.10f), -90f - fanHalfAngle, 2 * fanHalfAngle, true,
            topLeft = corner(radius), size = bounds(radius))
        for (ring in 1..4) {
            val reach = radius * ring / 4f
            drawArc(SweepGrid, -90f - fanHalfAngle, 2 * fanHalfAngle, false,
                topLeft = corner(reach), size = bounds(reach), style = Stroke(1.dp.toPx()))
        }
        for (bearing in listOf(-64, -32, 0, 32, 64)) {
            drawLine(SweepGrid, origin, endpoint(bearing, radius))
        }
        if (frame != null) {
            val bearing = frame.latest.bearingDeg
            drawArc(SweepCyan.copy(alpha = 0.13f), -90f - bearing - beamHalfWidthDeg, 2 * beamHalfWidthDeg,
                true, topLeft = corner(radius), size = bounds(radius))
            drawLine(SweepCyan.copy(alpha = 0.64f), origin, endpoint(bearing, radius), strokeWidth = 1.dp.toPx())
            for ((right, left) in surface) {
                if (right.mm > maximumMm || left.mm > maximumMm) continue
                val age = maxOf(frame.pointAgeMs(right, nowMs), frame.pointAgeMs(left, nowMs))
                drawLine(SweepCyan.copy(alpha = sweepFade(age)),
                    endpoint(right.bearingDeg, right.mm * pxPerMm), endpoint(left.bearingDeg, left.mm * pxPerMm),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        for ((point, age) in returns) {
            if (point.mm > maximumMm) continue
            drawCircle(SweepCyan.copy(alpha = sweepFade(age)), 2.dp.toPx(), endpoint(point.bearingDeg, point.mm * pxPerMm))
        }
        drawCircle(GarbyColors.TextPrimary, 3.dp.toPx(), origin)
    }
}
