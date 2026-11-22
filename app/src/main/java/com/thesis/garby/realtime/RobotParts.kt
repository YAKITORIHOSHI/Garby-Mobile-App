package com.thesis.garby.realtime

/**
 * The Activity tab's general status (owner, 2026-11-19): RasPi (LiDAR, level and gas sensor)
 * and MCU (SIM module, MPU, motor drivers, load cell), from the `parts` map of the Pi's operator
 * mirror (robot repository: `RasPi/part_status.py`). The Pi decides each state and its words;
 * the app only shows them. Display only: nothing here is permission to move.
 */
data class PartStatus(val level: HealthLevel, val detail: String)

data class RobotParts(
    val lidar: PartStatus,
    val sensors: PartStatus,
    /** How the four MCU parts are known: the robot's Bluetooth link. */
    val mcuLink: PartStatus,
    val sim: PartStatus,
    val mpu: PartStatus,
    val motors: PartStatus,
    val loadCell: PartStatus
) {
    /** A stale mirror describes the past: every part keeps its words but reads as unknown. */
    fun asOf(fresh: Boolean): RobotParts = if (fresh) this else RobotParts(
        lidar.lastKnown(), sensors.lastKnown(), mcuLink.lastKnown(), sim.lastKnown(),
        mpu.lastKnown(), motors.lastKnown(), loadCell.lastKnown()
    )
}

private val NOT_REPORTED = PartStatus(HealthLevel.Unknown, "Not reported")

private fun PartStatus.lastKnown(): PartStatus =
    if (level == HealthLevel.Unknown) this else PartStatus(HealthLevel.Unknown, "Last known: $detail")

fun partLevel(wire: Any?): HealthLevel = when (wire) {
    "ok" -> HealthLevel.Ok
    "caution" -> HealthLevel.Caution
    "fault" -> HealthLevel.Fault
    else -> HealthLevel.Unknown
}

/** One `{state, detail}` map; anything malformed reads as not reported. */
fun parsePart(value: Any?): PartStatus {
    val map = value as? Map<*, *> ?: return NOT_REPORTED
    val detail = (map["detail"] as? String)?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
        ?: return NOT_REPORTED
    return PartStatus(partLevel(map["state"]), detail)
}

/** The mirror's `parts`; null from Pi software older than `STATUS-20261119`. */
fun parseParts(value: Any?): RobotParts? {
    val map = value as? Map<*, *> ?: return null
    val pi = map["pi"] as? Map<*, *>
    val mcu = map["mcu"] as? Map<*, *>
    return RobotParts(
        lidar = parsePart(pi?.get("lidar")),
        sensors = parsePart(pi?.get("sensors")),
        mcuLink = parsePart(mcu?.get("link")),
        sim = parsePart(mcu?.get("sim")),
        mpu = parsePart(mcu?.get("mpu")),
        motors = parsePart(mcu?.get("motors")),
        loadCell = parsePart(mcu?.get("loadCell"))
    )
}

/** The worst level in a group, for its header: a fault beats a caution beats unknown. */
fun worstLevel(levels: List<HealthLevel>): HealthLevel = when {
    HealthLevel.Fault in levels -> HealthLevel.Fault
    HealthLevel.Caution in levels -> HealthLevel.Caution
    HealthLevel.Unknown in levels -> HealthLevel.Unknown
    else -> HealthLevel.Ok
}

/** What the Activity tab's general status shows, recomputed only when it changes. */
data class GeneralStatus(
    val loaded: Boolean = false,
    /** Whether the Pi has ever written its mirror. */
    val reported: Boolean = false,
    val piFresh: Boolean = false,
    /** Null from Pi software that does not report parts. */
    val parts: RobotParts? = null
)

fun resolveGeneralStatus(status: OperatorStatus?, loaded: Boolean, nowMs: Long): GeneralStatus {
    val fresh = status.isFresh(nowMs)
    return GeneralStatus(loaded = loaded, reported = status != null, piFresh = fresh,
        parts = status?.parts?.asOf(fresh))
}
