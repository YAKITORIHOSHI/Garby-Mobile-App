package com.thesis.garby.realtime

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
    val reportedAtMs: Long
) {
    val fromBase: Float?
        get() = position?.let { if (direction.fromBase) it / 1000f else (1000 - it) / 1000f }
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
    return TripProgress(direction, step, operation, map["current"] == true, position, reportedAt)
}
