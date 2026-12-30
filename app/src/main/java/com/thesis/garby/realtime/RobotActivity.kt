package com.thesis.garby.realtime

/** Reported execution activity, distinct from the route's last confirmed endpoint. */
enum class RobotActivity(val label: String) {
    Running("Running"), Blocked("Blocked"), Turning("Turning"), Idle("Idle"),
    Parked("Parked"), EmergencyStopped("Emergency stopped"), Fault("Route fault"),
    Unknown("Activity unavailable")
}

data class RobotActivityState(
    val activity: RobotActivity = RobotActivity.Unknown,
    val detail: String = "Waiting for GARBY's activity report.",
    val routeLeg: String = ""
)

// station_mode.RouteLeg.describe() supplies this field; missing/expired legs are empty. Since
// 2026-11-19 the turn at the hallway centre adds " · centre turn, ..." after the step, and since
// that evening every route turn adds " · turn: only the spin circle and moving objects hold it".
private val turnLeg = Regex("^(?:Outbound|Return) step [1-9][0-9]* of [1-9][0-9]*: (left|right) turn(?: \\(way back\\))?(?: · station step, station walls ignored)?(?: · centre turn, only the spin circle and moving objects hold it| · turn: only the spin circle and moving objects hold it)?$")

/** Display only. Unknown/stale telemetry cannot become a live running or idle indication. */
fun resolveRobotActivity(
    status: OperatorStatus?,
    statusLoaded: Boolean,
    nowMs: Long,
    online: Boolean,
    cloudConnected: Boolean
): RobotActivityState {
    fun unavailable(detail: String) = RobotActivityState(detail = detail)
    if (!online) return unavailable("This phone is offline.")
    if (!cloudConnected) return unavailable("The cloud link is unavailable.")
    if (!statusLoaded) return unavailable("Waiting for GARBY's activity report.")
    if (status == null) return unavailable("GARBY has not published an activity report.")
    if (!status.isFresh(nowMs)) return unavailable("GARBY's activity report is stale.")
    if (!status.connected || !status.supported) return unavailable("Waiting for the MCU to report online.")
    if (status.emergencyStopped == true) {
        return RobotActivityState(RobotActivity.EmergencyStopped, "The controllers confirmed the emergency stop.")
    }
    val robotState = RobotState.fromWire(status.robotState)
    return when (robotState) {
        RobotState.Idle -> RobotActivityState(RobotActivity.Idle, "GARBY reports idle; its location is shown separately.")
        RobotState.AtDestination -> RobotActivityState(RobotActivity.Parked, "GARBY has arrived at the Collection area.")
        RobotState.Fault -> RobotActivityState(RobotActivity.Fault, "GARBY reports a route fault. Check the robot.")
        RobotState.Outbound, RobotState.Returning, RobotState.Reversing -> {
            val leg = status.routeLeg.trim()
            val hold = status.motionHold.trim()
            when {
                // This particular Pi message reports a parking correction, not a hold.
                hold == "Parking: aligning square to the rear wall" ->
                    RobotActivityState(RobotActivity.Turning, hold, leg)
                // Pi PARKCLOSE-20261119: the measured creep to the parking wall, moving.
                hold == "Parking: closing in on the wall" ->
                    RobotActivityState(RobotActivity.Running, hold, leg)
                hold.isNotEmpty() -> RobotActivityState(RobotActivity.Blocked, plainHold(hold), leg)
                turnLeg.matches(leg) ->
                    RobotActivityState(RobotActivity.Turning, "Executing the reported turn step.", leg)
                else -> RobotActivityState(RobotActivity.Running, when (robotState) {
                    RobotState.Returning -> "Executing the return route."
                    RobotState.Reversing -> "Executing reverse to start."
                    else -> "Executing the outbound route."
                }, leg)
            }
        }
        RobotState.Unknown, null -> unavailable("The controllers have not confirmed the current activity.")
    }
}

/**
 * Why GARBY waits, for the people who use it (owner, 2026-12-24: janitors are not used to
 * technical words). The Developer tab shows the robot's own words.
 */
fun plainHold(hold: String): String {
    fun has(vararg words: String) = words.any { hold.contains(it, ignoreCase = true) }
    return when {
        hold.startsWith("Confirming") -> "The way looks clear. Checking once more"
        has("low is moving") -> "Something low is moving in front of GARBY"
        has("Looking closely") -> "Taking a closer look at something low in front"
        has("Chair leg", "Front distance", "sonar obstacle") -> "Something low is in front, like a foot or a chair leg"
        has("low front clearance") -> "Checking the floor in front"
        has("Turn sweep unknown", "Rear clearance unknown", "Stale LiDAR", "Waiting for LiDAR") ->
            "GARBY cannot see clearly yet"
        has("Turn sweep") -> "Something is too close for GARBY to turn"
        has("Rear", "behind") && !has("rear-wall", "rear wall", "rear alignment") -> "Something is behind GARBY"
        has("Side clearance") -> "Something is too close beside GARBY"
        has("LiDAR obstacle") -> "Something is too close to GARBY"
        has("Front clearance") -> "Something is in front of GARBY"
        has("Parking") -> "Lining up to park"
        has("MPU") -> "Waiting for the direction sensor"
        has("VL53L1X") -> "The floor sensor in front is not working"
        has("BLE link", "UART", "path data", "Path sequence") -> "GARBY's parts are connecting again"
        has("Motor outputs") -> "The motors are not ready"
        else -> hold
    }
}
