package com.thesis.garby.realtime

import kotlin.math.roundToInt

enum class TripDirection(
    val wire: String,
    val state: RobotState,
    val fromBase: Boolean,
    val toBase: Boolean
) {
    Outbound("OF", RobotState.Outbound, fromBase = true, toBase = false),
    Return("RF", RobotState.Returning, fromBase = false, toBase = true),
    ReverseOutbound("OB", RobotState.Reversing, fromBase = true, toBase = true),
    ReverseReturn("RB", RobotState.Reversing, fromBase = false, toBase = false),
}

data class TripProgress(
    val direction: TripDirection,
    val step: Int,
    val operation: String,
    val current: Boolean,
    val position: Int?,
    val reportedAtMs: Long,
    /** The length of each step on the floor: leave, turn, hallway, turn, park. */
    val stepsCm: List<Int> = ROUTE_STEPS_CM
) {
    val fromBase: Float?
        get() = position?.let { if (direction.fromBase) it / 1000f else (1000 - it) / 1000f }

    private val goingBack get() = direction.state == RobotState.Reversing

    /** The way still to go, in the direction GARBY drives. */
    val leftCm: Int?
        get() = position?.let { (stepsCm.sum() * (if (goingBack) it else 1000 - it) / 1000f).roundToInt() }

    /** About how long that takes when nothing is in the way. */
    val secondsLeft: Int?
        get() = leftCm?.let { left ->
            val otherSteps = stepsCm.withIndex().filter { (index, cm) ->
                index != hallwayStep && if (goingBack) index <= step else index >= step }
            val hallway = left - otherSteps.sumOf { it.value }
            (hallway.coerceIn(0, stepsCm[hallwayStep]) / HALLWAY_CM_PER_S + otherSteps.size * OTHER_STEP_S).roundToInt()
        }

    internal val hallwayStep: Int get() = stepsCm.indexOf(stepsCm.max())
}

/** Both routes on the floor (pointsRun.ino), for robot software that does not send them. */
private val ROUTE_STEPS_CM = listOf(56, 0, 4184, 0, 82)

/** What the logged trips took: the hallway with its slower parts, and each turn, leaving or parking. */
private const val HALLWAY_CM_PER_S = 45f
private const val OTHER_STEP_S = 6

/**
 * Where GARBY is on the hallway seen from above: [along] it from the Base (0) to the Collection
 * area (1), [across] it from the Base's wall (0) to the wall of the Collection area (1), and its
 * nose in degrees clockwise from the Collection end.
 */
data class TripPose(val along: Float, val across: Float, val heading: Float) {
    companion object {
        val AtBase = TripPose(0f, 0f, 90f)
        val AtCollection = TripPose(1f, 1f, -90f)
    }
}

/**
 * GARBY leaves its wall to the middle, turns left, drives the hallway, turns left again and backs
 * into the wall there. Reverse to start drives the same way back, nose first. During a turn the
 * nose already points where the turn ends.
 */
fun tripPose(trip: TripProgress): TripPose? {
    val position = trip.position ?: return null
    val hallway = trip.hallwayStep
    val driven = position / 1000f * trip.stepsCm.sum()
    val before = trip.stepsCm.take(hallway).sum().toFloat()
    val inHallway = driven - before
    val length = trip.stepsCm[hallway].toFloat()
    val after = trip.stepsCm.drop(hallway + 1).sum().toFloat()
    val back = trip.direction.state == RobotState.Reversing
    val turning = trip.operation == "L" || trip.operation == "R"
    fun part(done: Float, of: Float) = (done / of.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val outbound = when {
        trip.step < hallway -> TripPose(0f, 0.5f * part(driven, before), if (back) -90f else if (turning) 0f else 90f)
        trip.step == hallway -> TripPose(part(inHallway, length), 0.5f, if (back) -180f else 0f)
        else -> TripPose(1f, 0.5f + 0.5f * part(inHallway - length, after), if (back && turning) -180f else -90f)
    }
    // The return route is the outbound one turned half round.
    return if (trip.direction.fromBase) outbound
        else TripPose(1f - outbound.along, 1f - outbound.across, outbound.heading - 180f)
}

/** Optional display telemetry. A leg without a valid position can still supply its phase. */
fun parseTripProgress(value: Any?): TripProgress? {
    val map = value as? Map<*, *> ?: return null
    val direction = TripDirection.entries.firstOrNull { it.wire == map["direction"] } ?: return null
    fun integer(key: String, range: IntRange): Int? {
        val number = (map[key] as? Number)?.toDouble() ?: return null
        return number.toInt().takeIf { it in range && number == it.toDouble() }
    }

    val count = integer("count", 1..255) ?: return null
    val step = integer("step", 0 until count) ?: return null
    val operation = (map["op"] as? String)?.takeIf { it.length == 1 && it[0] in "BSHLRK" }
        ?: return null
    val at = (map["reportedAt"] as? Number)?.toDouble()
    val reportedAt = at?.toLong()?.takeIf { it > 0 && at == it.toDouble() } ?: 0L
    val position = if (reportedAt > 0) {
        integer("position", if (direction.state == RobotState.Reversing) 1..999 else 0..999)
    } else {
        null
    }
    val stepsCm = (map["stepsCm"] as? List<*>)?.map { (it as? Number)?.toInt() ?: -1 }
        ?.takeIf { cm -> cm.size == count && cm.all { it in 0..100_000 } && cm.sum() > 0 }
    return TripProgress(direction, step, operation, map["current"] == true, position, reportedAt,
        stepsCm ?: ROUTE_STEPS_CM)
}
