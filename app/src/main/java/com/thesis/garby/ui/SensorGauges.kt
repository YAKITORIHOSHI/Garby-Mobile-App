package com.thesis.garby.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.realtime.ExecutorThresholds
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.cos
import kotlin.math.sin

/*
 * Each sensor drawn as what it measures (owner, 2026-12-31: bars were "too plain"): the trash in
 * the bin, the scale under it, the gas around it. The limits are the robot's own, to scale. The
 * card beside a drawing says the same in words, so the drawings are silent for TalkBack.
 */

private val GAUGE_HEIGHT = 150.dp
private const val DIAL_START = 150f
private const val DIAL_SWEEP = 240f

/** A value glides to the next one, except on the slower phones. */
@Composable
private fun gliding(value: Float): State<Float> =
    if (LocalPerformanceProfile.current.reducedEffects) rememberUpdatedState(value)
    else animateFloatAsState(value, tween(400), label = "gauge")

/** Sized in dp: a larger font size must not push it out of the drawing. */
internal fun DrawScope.label(
    measurer: TextMeasurer, text: String, size: Dp, color: Color, at: Offset,
    weight: FontWeight = FontWeight.Medium, alignX: Float = 0.5f, alignY: Float = 0.5f
) {
    val layout = measurer.measure(text, TextStyle(color = color, fontSize = size.toSp(), fontWeight = weight), maxLines = 1)
    drawText(layout, topLeft = Offset(at.x - layout.size.width * alignX, at.y - layout.size.height * alignY))
}

/**
 * GARBY cut open: the sensor in the lid, the room it measures down to the trash, and the line up to
 * which the trash may come before the robot counts the bin as full. One dp is one centimetre.
 * [bands]: where each colour of the scale ends, from the sensor down; the first is the full zone.
 */
@Composable
fun BinGauge(level: Float?, noEcho: Boolean, color: Color, bands: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val room by gliding((level ?: ExecutorThresholds.BIN_DEPTH_CM).coerceAtMost(ExecutorThresholds.BIN_DEPTH_CM))
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().height(GAUGE_HEIGHT)) {
        val cm = 1.dp.toPx()
        val x = size.width / 2f - 14.dp.toPx()  // the full line's name stands to the right
        val top = 17.dp.toPx()
        val floor = top + ExecutorThresholds.BIN_DEPTH_CM * cm
        fun half(y: Float) = (35f - 7f * (y - top) / (floor - top)).dp.toPx()
        val round = 7.dp.toPx()
        val bin = Path().apply {
            moveTo(x - half(top), top)
            lineTo(x - half(floor), floor - round)
            quadraticTo(x - half(floor), floor, x - half(floor) + round, floor)
            lineTo(x + half(floor) - round, floor)
            quadraticTo(x + half(floor), floor, x + half(floor), floor - round)
            lineTo(x + half(top), top)
            close()
        }
        cart(x, floor)
        drawPath(bin, GarbyColors.Night.copy(alpha = 0.55f))
        val surface = top + room * cm
        clipPath(bin) {
            if (level != null && room < ExecutorThresholds.BIN_DEPTH_CM) trash(x - half(top), x + half(top), surface, floor, color)
            if (level != null || noEcho) sonar(Offset(x, top), if (noEcho) floor else surface, dashed = noEcho)
            drawRect(Color.White.copy(alpha = 0.07f), Offset(x - half(top) + 5.dp.toPx(), top), Size(9.dp.toPx(), floor - top))
        }
        val wall = Color.White.copy(alpha = if (level == null && !noEcho) 0.35f else 0.75f)
        drawPath(bin, wall, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        drawRoundRect(wall, Offset(x - 40.dp.toPx(), 5.dp.toPx()), Size(80.dp.toPx(), 7.dp.toPx()), CornerRadius(3.5.dp.toPx()))
        drawCircle(GarbyColors.Info, 3.5.dp.toPx(), Offset(x, top - 1.dp.toPx()))

        fun beside(y: Float, gap: Int) = Offset(x + half(y) + gap.dp.toPx(), y)
        var above = top
        for ((end, zone) in bands) {
            val below = top + end * cm
            drawLine(zone.copy(alpha = if (level == null) 0.35f else 0.95f), beside(above, 6), beside(below, 6), 4.dp.toPx())
            above = below
        }
        val limit = bands.first().first
        val full = top + limit * cm
        drawLine(Color.White, Offset(x - half(full) - 4.dp.toPx(), full), beside(full, 12),
            2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx())))
        label(measurer, "Full", 12.dp, Color.White, beside(full, 15), FontWeight.SemiBold, alignX = 0f)
        label(measurer, "${limit.toInt()} cm", 10.dp, GarbyColors.TextSecondary, beside(full, 15) + Offset(0f, 13.dp.toPx()), alignX = 0f)
        if (noEcho) label(measurer, "?", 30.dp, Color.White, Offset(x, (full + floor) / 2f), FontWeight.Bold)
    }
}

/** The base GARBY drives on, as in its symbol. */
private fun DrawScope.cart(x: Float, floor: Float) {
    val half = 38.dp.toPx()
    val top = floor + 4.dp.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(GarbyColors.Ember, GarbyColors.Crimson), top, top + 13.dp.toPx()),
        Offset(x - half, top), Size(half * 2f, 13.dp.toPx()), CornerRadius(5.dp.toPx()))
    for (side in listOf(-1f, 1f)) {
        val wheel = Offset(x + side * 21.dp.toPx(), floor + 20.dp.toPx())
        drawCircle(GarbyColors.Night, 9.dp.toPx(), wheel)
        drawCircle(Color.White.copy(alpha = 0.75f), 8.dp.toPx(), wheel, style = Stroke(2.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.75f), 2.dp.toPx(), wheel)
    }
}

/** Pieces of trash: across the bin, height above its floor in centimetres, and size. */
private val PIECES = listOf(
    Triple(0.24f, 9f, 7f), Triple(0.55f, 7f, 5f), Triple(0.77f, 13f, 8f), Triple(0.40f, 22f, 9f), Triple(0.66f, 30f, 6f),
    Triple(0.26f, 38f, 8f), Triple(0.52f, 46f, 7f), Triple(0.76f, 52f, 9f), Triple(0.36f, 61f, 6f), Triple(0.60f, 69f, 8f),
    Triple(0.30f, 79f, 7f), Triple(0.72f, 82f, 6f)
)

private fun DrawScope.trash(left: Float, right: Float, surface: Float, floor: Float, color: Color) {
    val lump = 4.dp.toPx()
    val step = (right - left) / 5f
    val heap = Path().apply {
        moveTo(left, surface + lump / 2f)
        for (i in 0 until 5) quadraticTo(left + step * (i + 0.5f), surface + if (i % 2 == 0) -lump else lump,
            left + step * (i + 1), surface + lump / 2f)
        lineTo(right, floor)
        lineTo(left, floor)
        close()
    }
    drawPath(heap, Brush.verticalGradient(listOf(color, color.copy(alpha = 0.45f)), surface, maxOf(floor, surface + 1f)))
    clipPath(heap) {
        PIECES.forEachIndexed { i, (across, above, radius) ->
            val tint = if (i % 2 == 0) GarbyColors.Night.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.22f)
            val at = Offset(left + (right - left) * across, floor - above.dp.toPx())
            if (i % 3 == 0) drawRoundRect(tint, at, Size(radius.dp.toPx() * 1.7f, radius.dp.toPx()), CornerRadius(2.dp.toPx()))
            else drawCircle(tint, radius.dp.toPx() * 0.7f, at)
        }
    }
}

/** The sensor's sound on its way down to the trash. */
private fun DrawScope.sonar(eye: Offset, reach: Float, dashed: Boolean) {
    val far = reach - eye.y
    val spread = far * 0.28f
    drawPath(Path().apply {
        moveTo(eye.x, eye.y)
        lineTo(eye.x + spread, reach)
        lineTo(eye.x - spread, reach)
        close()
    }, Brush.verticalGradient(listOf(GarbyColors.Info.copy(alpha = 0.50f), GarbyColors.Info.copy(alpha = 0.06f)), eye.y, reach + 1f))
    val gap = 13.dp.toPx()
    var radius = gap
    while (radius < far) {
        drawArc(GarbyColors.Info.copy(alpha = 0.75f - 0.5f * radius / far), 75f, 30f, false,
            Offset(eye.x - radius, eye.y - radius), Size(radius * 2f, radius * 2f),
            style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx())) else null))
        radius += gap
    }
}

private fun direction(degrees: Float): Offset {
    val angle = Math.toRadians(degrees.toDouble())
    return Offset(cos(angle).toFloat(), sin(angle).toFloat())
}

/** A weighing scale with a needle. [bands]: where each colour ends; the last one ends the scale. */
@Composable
fun ScaleDial(kilograms: Float?, limit: Float, bands: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val end = bands.last().first
    val needle by gliding((kilograms ?: 0f).coerceIn(0f, end))
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().height(GAUGE_HEIGHT)) {
        val known = kilograms != null
        val metal = Color.White.copy(alpha = if (known) 0.75f else 0.35f)
        val centre = Offset(size.width / 2f, 76.dp.toPx())
        val radius = 51.dp.toPx()
        fun degrees(value: Float) = DIAL_START + DIAL_SWEEP * value / end
        // The plate the bin stands on, its post and the stand.
        drawRoundRect(metal, Offset(centre.x - 40.dp.toPx(), 5.dp.toPx()), Size(80.dp.toPx(), 7.dp.toPx()), CornerRadius(3.5.dp.toPx()))
        drawRect(metal.copy(alpha = metal.alpha * 0.6f), Offset(centre.x - 7.dp.toPx(), 12.dp.toPx()), Size(14.dp.toPx(), 14.dp.toPx()))
        val stand = Path().apply {
            moveTo(centre.x - 28.dp.toPx(), centre.y + 34.dp.toPx())
            lineTo(centre.x + 28.dp.toPx(), centre.y + 34.dp.toPx())
            lineTo(centre.x + 42.dp.toPx(), 146.dp.toPx())
            lineTo(centre.x - 42.dp.toPx(), 146.dp.toPx())
            close()
        }
        drawPath(stand, Brush.verticalGradient(listOf(GarbyColors.Ember, GarbyColors.Crimson), centre.y + 40.dp.toPx(), 146.dp.toPx()))
        drawCircle(GarbyColors.NightRaised, radius, centre)
        drawCircle(metal, radius, centre, style = Stroke(2.dp.toPx()))

        val band = radius - 7.dp.toPx()
        var from = 0f
        for ((to, color) in bands) {
            drawArc(color.copy(alpha = if (known) 0.95f else 0.35f), degrees(from) + 1.5f, degrees(to) - degrees(from) - 3f, false,
                Offset(centre.x - band, centre.y - band), Size(band * 2f, band * 2f), style = Stroke(6.dp.toPx()))
            from = to
        }
        for (half in 0..(end * 2).toInt()) {
            val way = direction(degrees(half / 2f))
            val whole = half % 2 == 0
            drawLine(metal, centre + way * (radius - 11.dp.toPx()), centre + way * (radius - (if (whole) 17 else 14).dp.toPx()), 1.5.dp.toPx())
            if (whole) label(measurer, "${half / 2}", 11.dp, if (half / 2f == limit) Color.White else GarbyColors.TextMuted,
                centre + way * (radius - 24.dp.toPx()), if (half / 2f == limit) FontWeight.Bold else FontWeight.Medium)
        }
        // The limit, as a notch that points into the colours.
        val mark = direction(degrees(limit))
        val side = Offset(-mark.y, mark.x) * 5.dp.toPx()
        drawPath(Path().apply {
            val tip = centre + mark * (radius - 9.dp.toPx())
            val base = centre + mark * (radius + 3.dp.toPx())
            moveTo(tip.x, tip.y)
            lineTo(base.x + side.x, base.y + side.y)
            lineTo(base.x - side.x, base.y - side.y)
            close()
        }, Color.White)
        if (known) {
            val way = direction(degrees(needle))
            drawLine(Color.White, centre - way * 9.dp.toPx(), centre + way * (radius - 15.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        } else {
            label(measurer, "?", 26.dp, GarbyColors.TextMuted, centre, FontWeight.Bold)
        }
        if (known) drawCircle(GarbyColors.Ember, 5.5.dp.toPx(), centre)
        label(measurer, "kg", 12.dp, GarbyColors.TextSecondary, centre + Offset(0f, 31.dp.toPx()))
    }
}

/** A gas meter: one light after the other up to the reading, in the colour of the zone it is in. */
@Composable
fun GasDial(value: Float?, bands: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val end = bands.last().first
    val reading by gliding(value ?: 0f)
    Canvas(modifier) {
        val radius = minOf(size.width / 2f, size.height * 0.62f) - 2.dp.toPx()
        val centre = Offset(size.width / 2f, radius + 2.dp.toPx())
        for (i in 0 until LIGHTS) {
            val at = (i + 0.5f) / LIGHTS * end
            val color = bands.first { at <= it.first }.second
            val way = direction(DIAL_START + DIAL_SWEEP * at / end)
            val on = value != null && at <= reading
            drawLine(color.copy(alpha = if (on) 1f else if (value == null) 0.16f else 0.28f),
                centre + way * (radius - (if (on) 10 else 8).dp.toPx()), centre + way * radius, 3.5.dp.toPx(), StrokeCap.Round)
        }
        // A white tooth at each limit.
        for ((limit, _) in bands.dropLast(1)) {
            val way = direction(DIAL_START + DIAL_SWEEP * limit / end)
            drawLine(Color.White, centre + way * (radius - 13.dp.toPx()), centre + way * (radius + 1.dp.toPx()), 2.dp.toPx())
        }
    }
}

private const val LIGHTS = 25
