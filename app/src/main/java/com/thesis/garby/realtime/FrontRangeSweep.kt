package com.thesis.garby.realtime

import kotlin.math.abs

private val sweepSessionId = Regex("[0-9a-f]{8}")
internal const val FRONT_RANGE_SWEEP_MAX_BEARING = 64
internal const val FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS = 4_000L
private const val SWEEP_FRAME_MAX_AGE_MS = 1_250L
private const val SWEEP_CLOCK_TOLERANCE_MS = 500L
private const val SURFACE_SAMPLE_GAP_MS = 180
private const val SURFACE_RANGE_NOISE_MM = 40.0

internal fun frontRangeSurfaceIsContinuous(rightMm: Int, leftMm: Int, stepRadians: Double): Boolean {
    val maxRangeJump = maxOf(SURFACE_RANGE_NOISE_MM, minOf(rightMm, leftMm) * stepRadians)
    return rightMm > 0 && leftMm > 0 && abs(rightMm - leftMm) <= maxRangeJump
}

/** The Pi stamps both the newest bearing and the age of each retained bearing. */
internal data class FrontRangeSweepPoint(val bearingDeg: Int, val mm: Int, val ageMs: Int)

internal data class FrontRangeSweepFrame(
    val sessionId: String,
    val atMs: Long,
    val latest: FrontRangeSweepPoint,
    val points: List<FrontRangeSweepPoint>,
    val stepDeg: Int
) {
    fun isFresh(nowMs: Long): Boolean = nowMs - atMs in -SWEEP_CLOCK_TOLERANCE_MS until SWEEP_FRAME_MAX_AGE_MS

    fun pointAgeMs(point: FrontRangeSweepPoint, nowMs: Long): Long =
        (nowMs - atMs).coerceAtLeast(0L) + point.ageMs

    fun surfaceSegments(nowMs: Long): List<Pair<FrontRangeSweepPoint, FrontRangeSweepPoint>> {
        if (!isFresh(nowMs)) return emptyList()
        val stepRadians = Math.toRadians(stepDeg.toDouble())
        return points.zipWithNext().filter { (right, left) ->
            left.bearingDeg - right.bearingDeg == stepDeg &&
                pointAgeMs(right, nowMs) < FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS &&
                pointAgeMs(left, nowMs) < FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS &&
                abs(right.ageMs - left.ageMs) <= SURFACE_SAMPLE_GAP_MS &&
                frontRangeSurfaceIsContinuous(right.mm, left.mm, stepRadians)
        }
    }
}

internal fun decodeFrontRangeSweep(raw: Any?): FrontRangeSweepFrame? {
    val fields = raw as? Map<*, *> ?: return null
    if (sweepInt(fields["v"], 1..1) == null) return null
    val id = (fields["id"] as? String)?.takeIf(sweepSessionId::matches) ?: return null
    val profile = fields["profile"] as? Map<*, *>
    return profile?.let { decodeSweepReadings(it, id, stepDeg = 4) } ?: decodeSweepReadings(fields, id, stepDeg = 8)
}

private fun decodeSweepReadings(fields: Map<*, *>, id: String, stepDeg: Int): FrontRangeSweepFrame? {
    val timestamp = fields["at"] as? Number ?: return null
    val atMs = timestamp.toLong()
    if (atMs <= 0 || timestamp.toDouble() != atMs.toDouble()) return null
    val lastBin = 2 * FRONT_RANGE_SWEEP_MAX_BEARING / stepDeg
    val newestBin = sweepInt(fields["bin"], 0..lastBin) ?: return null
    val newestBearing = newestBin * stepDeg - FRONT_RANGE_SWEEP_MAX_BEARING
    val rows = fields["p"] as? List<*> ?: return null
    if (rows.size !in 1..lastBin + 1) return null
    val points = rows.map { value ->
        val row = value as? List<*> ?: return null
        if (row.size != 3) return null
        val bin = sweepInt(row[0], 0..lastBin) ?: return null
        val mm = sweepInt(row[1], -1..4000) ?: return null
        val age = sweepInt(row[2], 0..FRONT_RANGE_SWEEP_POINT_MAX_AGE_MS.toInt()) ?: return null
        FrontRangeSweepPoint(bin * stepDeg - FRONT_RANGE_SWEEP_MAX_BEARING, mm, age)
    }.sortedBy { it.bearingDeg }
    if (points.map { it.bearingDeg }.toSet().size != points.size) return null
    val latest = points.firstOrNull { it.bearingDeg == newestBearing && it.ageMs == 0 } ?: return null
    return FrontRangeSweepFrame(id, atMs, latest, points, stepDeg)
}

private fun sweepInt(value: Any?, range: IntRange): Int? {
    val number = (value as? Number)?.toDouble() ?: return null
    val integer = number.toInt()
    return integer.takeIf { it in range && number == it.toDouble() }
}

internal fun frontRangeSweepBlockReason(
    status: OperatorStatus?, nowMs: Long, online: Boolean, cloudConnected: Boolean, busy: Boolean
): String? = when {
    !online || !cloudConnected -> "Waiting for the phone’s cloud connection."
    status == null || !status.isFresh(nowMs) || !status.connected || !status.supported ->
        "Waiting for GARBY’s controllers."
    // Only while the emergency stop holds GARBY: released, it is ready to run (owner, 2026-12-03).
    status.emergencyStopped != true -> "Press the red STOP first: the sweep runs only while GARBY is stopped."
    status.ultrasonicEnabled != true -> "Turn on ToF + servo checks first."
    status.robotState != "IDLE" || status.developerPending || !status.canConfigure || busy ->
        "The sweep is available when GARBY is idle."
    else -> null
}
