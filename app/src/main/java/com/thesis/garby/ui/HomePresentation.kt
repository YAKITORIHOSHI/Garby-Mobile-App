package com.thesis.garby.ui

import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RobotActivity
import com.thesis.garby.realtime.RobotActivityState
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotPresence
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.TripDirection
import com.thesis.garby.realtime.TripProgress
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.isFreshTimestamp
import com.thesis.garby.realtime.reverseTowardBase
import com.thesis.garby.realtime.robotPresence

enum class HomeAction { Go, Return, Release, Wait, AskSupervisor }

/** The new mirror owns the place, including UNKNOWN; IDLE alone never proves an endpoint. */
fun homePlace(status: DeviceStatus?, operator: OperatorStatus?): RobotLocation {
    operator?.route?.let { return it.place }
    if (status?.robotState in listOf(RobotState.Outbound, RobotState.Returning, RobotState.Reversing)) {
        return RobotLocation.InTransit
    }
    return status?.location ?: RobotLocation.Unknown
}

fun homePlaceLabel(place: RobotLocation): String = when (place) {
    RobotLocation.PointA -> "At the Base"
    RobotLocation.PointB -> "At the Collection area"
    RobotLocation.InTransit -> "On the way"
    RobotLocation.Unknown -> "Not known"
}

fun homeAction(place: RobotLocation, emergencyStopped: Boolean): HomeAction = when {
    emergencyStopped -> HomeAction.Release
    place == RobotLocation.PointA -> HomeAction.Go
    place == RobotLocation.PointB -> HomeAction.Return
    place == RobotLocation.InTransit -> HomeAction.Wait
    else -> HomeAction.AskSupervisor
}

fun homeActivityLabel(activity: RobotActivityState, robotState: RobotState?): String = when (activity.activity) {
    RobotActivity.EmergencyStopped -> "Stopped by the emergency stop"
    RobotActivity.Blocked -> "Waiting for the way to clear"
    RobotActivity.Fault -> "Needs the supervisor"
    RobotActivity.Idle, RobotActivity.Parked -> "Waiting"
    RobotActivity.Running, RobotActivity.Turning -> when (robotState) {
        RobotState.Returning -> "Returning to Base"
        RobotState.Reversing -> "Going back to where it started"
        else -> "Driving to the Collection area"
    }
    RobotActivity.Unknown -> "Waiting for GARBY to report"
}

enum class HomeTripState { Live, Held, Parked, LastReported, Waiting }

data class HomeTrip(
    val title: String,
    val detail: String,
    val state: HomeTripState,
    val position: Float? = null,
    val trailFromBase: Boolean? = null,
    val animate: Boolean = false
)

private const val TRIP_POSITION_STALE_MS = 6_000L
private const val TRIP_FUTURE_TOLERANCE_MS = 5_000L

/** The trip display shares the robot's status and the same endpoint evidence as Home's controls. */
fun homeTrip(
    status: DeviceStatus?,
    operator: OperatorStatus?,
    activity: RobotActivityState,
    nowMs: Long,
    online: Boolean
): HomeTrip {
    val robotState = RobotState.fromWire(operator?.robotState) ?: status?.robotState
    val underway = robotState == RobotState.Outbound || robotState == RobotState.Returning ||
        robotState == RobotState.Reversing
    val controllersLive = online && operator?.let { it.connected && it.supported && it.isFresh(nowMs) } == true
    val place = homePlace(status, operator).let {
        if (it == RobotLocation.Unknown && operator?.route == null && robotState == RobotState.AtDestination)
            RobotLocation.PointB else it
    }
    val endpoint = place == RobotLocation.PointA || place == RobotLocation.PointB
    if (endpoint && !(underway && controllersLive)) {
        val atBase = place == RobotLocation.PointA
        val name = if (atBase) "Base" else "Collection area"
        val source = operator?.route?.placeSource
        val completed = when (source) {
            "OUTBOUND_COMPLETE" -> !atBase
            "RETURN_COMPLETE" -> atBase
            "REVERSE_COMPLETE", "OPERATOR" -> false
            else -> status?.lastArrival?.point == place || (!atBase && robotState == RobotState.AtDestination)
        }
        val parked = completed || source == "REVERSE_COMPLETE"
        val live = if (operator != null) controllersLive else {
            online && status?.bleConnected == true && robotPresence(status, nowMs) == RobotPresence.Live
        }
        val title = when {
            !live -> "Last reported at the $name"
            parked -> "Parked at the $name"
            else -> homePlaceLabel(place)
        }
        val detail = if (activity.activity == RobotActivity.EmergencyStopped) "Emergency stop is on." else ""
        return HomeTrip(title, detail, when {
            !live -> HomeTripState.LastReported
            parked -> HomeTripState.Parked
            else -> HomeTripState.Waiting
        }, position = if (atBase) 0f else 1f, trailFromBase = (!atBase).takeIf { completed })
    }

    val trip = operator?.trip?.takeIf { !underway || it.direction.state == robotState }
    val position = trip?.takeIf { it.reportedAtMs - nowMs <= TRIP_FUTURE_TOLERANCE_MS }?.fromBase
    val trail = trip?.direction?.fromBase?.takeIf { position != null }
    val toBase = trip?.direction?.toBase ?: when (robotState) {
        RobotState.Outbound -> false
        RobotState.Returning -> true
        RobotState.Reversing -> operator?.let { reverseTowardBase(it.routeLeg) }
        else -> null
    }
    val destination = when (toBase) {
        true -> "the Base"
        false -> "the Collection area"
        null -> null
    }
    val lastPosition = if (position != null) "Last reported position" else "Waiting for a position report"
    if (activity.activity == RobotActivity.EmergencyStopped || activity.activity == RobotActivity.Fault) {
        return HomeTrip(homeActivityLabel(activity, robotState), lastPosition, HomeTripState.Held, position, trail)
    }
    if (!underway || !controllersLive) {
        val title = if (place == RobotLocation.InTransit) "On the route" else "Location unavailable"
        return HomeTrip(title, lastPosition,
            if (position != null) HomeTripState.LastReported else HomeTripState.Waiting, position, trail)
    }

    val title = when {
        destination == null -> "Heading back to the start"
        robotState == RobotState.Reversing -> "Retracing to $destination"
        else -> "Heading to $destination"
    }
    val phase = trip?.takeIf { it.current }?.let(::tripPhase)
    val fresh = position != null && trip.current &&
        isFreshTimestamp(trip.reportedAtMs, nowMs, TRIP_POSITION_STALE_MS, TRIP_FUTURE_TOLERANCE_MS)
    if (activity.activity == RobotActivity.Blocked) {
        val detail = listOfNotNull(phase, activity.detail, lastPosition.takeUnless { fresh }).joinToString(" · ")
        return HomeTrip("Trip paused", detail, HomeTripState.Held, position, trail)
    }
    val detail = when {
        !fresh -> listOfNotNull(phase, lastPosition).joinToString(" · ")
        robotState == RobotState.Reversing -> phase.orEmpty()
        else -> listOfNotNull(phase, trip.position?.let { "About ${it / 10}% of route" }).joinToString(" · ")
    }
    return HomeTrip(title, detail,
        when {
            fresh -> HomeTripState.Live
            position != null -> HomeTripState.LastReported
            else -> HomeTripState.Waiting
        },
        position, trail, animate = fresh && activity.activity == RobotActivity.Running)
}

private fun tripPhase(trip: TripProgress): String = when (trip.operation) {
    "H" -> "In the hallway"
    "L", "R" -> "Turning"
    "K" -> if (trip.direction.state == RobotState.Reversing) "Leaving the parking spot" else "Parking"
    "B" -> "Calibrating"
    else -> when {
        trip.step != 0 -> "Driving"
        trip.direction == TripDirection.ReverseOutbound || trip.direction == TripDirection.ReverseReturn ->
            "Approaching the start"
        trip.direction == TripDirection.Outbound -> "Leaving the Base"
        else -> "Leaving the Collection area"
    }
}
