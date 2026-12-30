package com.thesis.garby.ui

import com.thesis.garby.ReturnNotice
import com.thesis.garby.ReturnSummary
import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.OperatorCommand
import com.thesis.garby.realtime.OperatorCommandStatus
import com.thesis.garby.realtime.OperatorLimits
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.ReturnStage
import com.thesis.garby.realtime.RobotActivity
import com.thesis.garby.realtime.RobotActivityState
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotPresence
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.TripPose
import com.thesis.garby.realtime.TripProgress
import com.thesis.garby.realtime.describeReturnFailure
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.isFreshTimestamp
import com.thesis.garby.realtime.reverseTowardBase
import com.thesis.garby.realtime.robotPresence
import com.thesis.garby.realtime.tripPose

enum class HomeAction { Go, Return, AfterStop, Wait, AskSupervisor }

/** The new mirror owns the place, including UNKNOWN; IDLE alone never proves an endpoint. */
fun homePlace(status: DeviceStatus?, operator: OperatorStatus?): RobotLocation {
    operator?.route?.let { return it.place }
    if (status?.robotState in listOf(RobotState.Outbound, RobotState.Returning, RobotState.Reversing)) {
        return RobotLocation.InTransit
    }
    return status?.location ?: RobotLocation.Unknown
}

/** [underway]: a trip is running. Ended half way, GARBY arrives nowhere by itself. */
fun homeAction(place: RobotLocation, emergencyStopped: Boolean, underway: Boolean): HomeAction = when {
    emergencyStopped -> HomeAction.AfterStop
    underway -> HomeAction.Wait
    place == RobotLocation.PointA -> HomeAction.Go
    place == RobotLocation.PointB -> HomeAction.Return
    else -> HomeAction.AskSupervisor
}

/** Home's "What to do next". Nothing else can be done while the phone or GARBY is cut off. */
fun nextStepText(action: HomeAction, operator: OperatorStatus?, phoneOnline: Boolean, garbyReports: Boolean): String = when {
    !phoneOnline -> "This phone needs the internet first. What you see here is the last it knew."
    !garbyReports -> "GARBY is not reporting. Switch it on and wait about a minute."
    action == HomeAction.Go -> when {
        operator?.alarm.isNullOrEmpty() -> "When the bin is full, GARBY leaves by itself. You can also send it now."
        operator.alarmWaits.isEmpty() -> "Time to empty the bin. GARBY leaves by itself in a moment, or send it now."
        else -> "Time to empty the bin. GARBY waits: ${operator.alarmWaits}."
    }
    action == HomeAction.Return -> "Change the bag and close the bin. Then send GARBY back."
    action == HomeAction.AfterStop -> when {
        stopChoices(operator).size > 1 -> "GARBY stands still. What should it do now?"
        // The robot's own rule (owner, 2026-12-03): at the Base an alarm releases a STOP that was on before it.
        operator?.route?.place == RobotLocation.PointA -> "GARBY stands still, but a full bin or a gas alarm still starts " +
            "a trip. Turn GARBY off before you work on it. When everything is clear, release the STOP."
        else -> "GARBY stands still. When everything is clear, release the STOP."
    }
    action == HomeAction.Wait -> "GARBY is on its way. It waits by itself when something is in front of it. " +
        "Press the red STOP if it must stop."
    // GARBY stands somewhere else than at an end.
    RobotState.fromWire(operator?.robotState) == RobotState.Fault ->
        "The trip was interrupted. Press the red STOP, then choose here what GARBY does next."
    else -> "Ask the supervisor to check where GARBY is, before it can take a trip."
}

val RobotState?.isTrip: Boolean
    get() = this == RobotState.Outbound || this == RobotState.Returning || this == RobotState.Reversing

/** After the red STOP: a stopped trip can go on or go back. Without one, only the STOP is left. */
fun stopChoices(operator: OperatorStatus?): List<OperatorAction> {
    val trip = operator != null && (operator.canContinue || operator.canReverse ||
        operator.pending && operator.route?.place == RobotLocation.InTransit)
    return if (trip) listOf(OperatorAction.Continue, OperatorAction.Reverse, OperatorAction.Release)
        else listOf(OperatorAction.Release)
}

/** A request in plain words: its button, and the question before it is sent. */
data class HomeRequest(val button: String, val title: String, val body: String)

/** [endsTrip]: a stopped trip is still there, which releasing the STOP gives up. */
fun homeRequest(action: OperatorAction, endsTrip: Boolean = false): HomeRequest = when (action) {
    OperatorAction.Continue -> HomeRequest("Continue the trip", "Continue the trip?",
        "GARBY drives on from here. Check that its way is clear and that nobody moved it by hand.")
    OperatorAction.Reverse -> HomeRequest("Go back to the start", "Go back to the start?",
        "GARBY turns around and drives back to where this trip began. Check that its way is clear " +
            "and that nobody moved it by hand.")
    OperatorAction.PiShutdown -> HomeRequest("Turn GARBY off", "Turn GARBY off?",
        "Always do this before you switch off its power. Then wait 20 seconds and use the switch on GARBY.")
    OperatorAction.PiReboot -> HomeRequest("Restart GARBY", "Restart GARBY?",
        "GARBY's computer starts again. This takes about a minute. It remembers where it is.")
    else -> if (endsTrip) HomeRequest("End the trip here", "End the trip here?",
        "GARBY stays where it is and cannot continue this trip afterwards. The supervisor may have to " +
            "bring it back.")
    else HomeRequest("Release the STOP", "Release the STOP?",
        "GARBY stays where it is and can take its next trip. At the Base with a full bin it may leave by itself.")
}

enum class HomeTripState { Live, Held, Stopped, Parked, LastReported, Waiting }

/** The sign beside the title, as in a car's navigation. */
enum class TripMove { Straight, Turn, Park, Base, Collection, Held, Stopped, Help, Unknown }

data class HomeTrip(
    val title: String,
    val detail: String,
    val state: HomeTripState,
    /** Where GARBY is drawn on the hallway; null while it is not known. */
    val pose: TripPose? = null,
    /** The end GARBY drives to; null while it is not on a trip. */
    val toBase: Boolean? = null,
    val animate: Boolean = false,
    val move: TripMove = TripMove.Unknown,
    /** The part of the trip GARBY is in, 0 (leave) to 4 (park); null while it is not known. */
    val step: Int? = null,
    /** Like a car's navigation: "12 m to go" and "about 40 s". */
    val distance: String = "",
    val time: String = ""
)

private const val TRIP_POSITION_STALE_MS = 6_000L
private const val TRIP_FUTURE_TOLERANCE_MS = 5_000L

private fun endName(base: Boolean) = if (base) "Base" else "Collection area"

/** The hallway map shares the robot's status and the same evidence of the place as Home's buttons. */
fun homeTrip(
    status: DeviceStatus?,
    operator: OperatorStatus?,
    activity: RobotActivityState,
    nowMs: Long,
    online: Boolean
): HomeTrip {
    val robotState = RobotState.fromWire(operator?.robotState) ?: status?.robotState
    val controllersLive = online && operator?.let { it.connected && it.supported && it.isFresh(nowMs) } == true
    val place = homePlace(status, operator).let {
        if (it == RobotLocation.Unknown && operator?.route == null && robotState == RobotState.AtDestination)
            RobotLocation.PointB else it
    }
    // The Pi reports although the controllers do not: only the motor computer is silent.
    val silent = if (online && robotPresence(status, nowMs) == RobotPresence.Live)
        "Its motor computer is off or not connected." else "GARBY is not reporting now."
    val endpoint = place == RobotLocation.PointA || place == RobotLocation.PointB
    if (endpoint && !(robotState.isTrip && controllersLive)) {
        val atBase = place == RobotLocation.PointA
        val live = if (operator != null) controllersLive else {
            online && status?.bleConnected == true && robotPresence(status, nowMs) == RobotPresence.Live
        }
        return HomeTrip(
            title = (if (live) "At the " else "Last seen at the ") + endName(atBase),
            detail = when {
                activity.activity == RobotActivity.EmergencyStopped -> "The red STOP is on."
                !live -> silent
                atBase -> "Ready for its next trip."
                else -> "Change the bag, then send GARBY back."
            },
            state = if (live) HomeTripState.Parked else HomeTripState.LastReported,
            pose = if (atBase) TripPose.AtBase else TripPose.AtCollection,
            move = if (atBase) TripMove.Base else TripMove.Collection
        )
    }

    val trip = operator?.trip?.takeIf { !robotState.isTrip || it.direction.state == robotState }
        ?.takeIf { it.reportedAtMs - nowMs <= TRIP_FUTURE_TOLERANCE_MS }
    val pose = trip?.let(::tripPose)
    val toBase = trip?.direction?.toBase ?: when (robotState) {
        RobotState.Outbound -> false
        RobotState.Returning -> true
        RobotState.Reversing -> operator?.let { reverseTowardBase(it.routeLeg) }
        else -> null
    }
    val distance = trip?.leftCm?.let { "${(it + 99) / 100} m to go" }.orEmpty()
    // On the way back the parts are driven in the other order.
    val step = trip?.takeIf { it.stepsCm.size == 5 && it.step in 0..4 }
        ?.let { if (it.direction.state == RobotState.Reversing) 4 - it.step else it.step }
    fun standing(state: HomeTripState, title: String, detail: String, word: String, move: TripMove) =
        HomeTrip(title, detail, state, pose, toBase, move = move, step = step, distance = distance,
            time = word.takeIf { pose != null }.orEmpty())
    if (activity.activity == RobotActivity.EmergencyStopped) {
        return standing(HomeTripState.Stopped, "Stopped by the red STOP", "Choose below what GARBY does next.", "stopped", TripMove.Stopped)
    }
    if (activity.activity == RobotActivity.Fault) {
        return standing(HomeTripState.Stopped, "GARBY needs help", "Ask the supervisor to look at GARBY.", "stopped", TripMove.Help)
    }
    if (!robotState.isTrip || !controllersLive) {
        val title = if (place == RobotLocation.InTransit) "On the way" else "GARBY's place is not known"
        val detail = if (controllersLive) "The trip was ended here." else silent
        return HomeTrip(title, detail, if (pose != null) HomeTripState.LastReported else HomeTripState.Waiting, pose, step = step)
    }

    val title = when {
        toBase == null -> "Going back to the start"
        toBase || robotState == RobotState.Reversing -> "Going back to the ${endName(toBase)}"
        else -> "Going to the ${endName(false)}"
    }
    if (activity.activity == RobotActivity.Blocked) return standing(HomeTripState.Held, title, activity.detail + ".", "waiting", TripMove.Held)
    val fresh = pose != null && trip.current &&
        isFreshTimestamp(trip.reportedAtMs, nowMs, TRIP_POSITION_STALE_MS, TRIP_FUTURE_TOLERANCE_MS)
    return HomeTrip(
        title = title,
        detail = trip?.takeIf { it.current }?.let(::tripPhase) ?: "Waiting for GARBY to say where it is.",
        state = if (fresh) HomeTripState.Live else if (pose != null) HomeTripState.LastReported else HomeTripState.Waiting,
        pose = pose,
        toBase = toBase,
        animate = fresh && activity.activity == RobotActivity.Running,
        move = trip?.takeIf { it.current }?.let(::tripMove) ?: TripMove.Unknown,
        step = step,
        distance = distance,
        time = trip?.secondsLeft?.takeIf { fresh }?.let(::aboutTime).orEmpty()
    )
}

internal fun aboutTime(seconds: Int): String =
    if (seconds < 55) "about ${(seconds + 9) / 10 * 10} s" else "about ${(seconds + 30) / 60} min"

private fun tripMove(trip: TripProgress): TripMove = when {
    trip.operation == "L" || trip.operation == "R" -> TripMove.Turn
    trip.step == trip.hallwayStep || (trip.step < trip.hallwayStep) != (trip.direction.state == RobotState.Reversing) -> TripMove.Straight
    else -> TripMove.Park
}

private fun tripPhase(trip: TripProgress): String {
    val back = trip.direction.state == RobotState.Reversing
    val before = trip.step < trip.hallwayStep
    // Metres to the end of the hallway: what is left without the steps after it.
    val straight = trip.leftCm?.let { left ->
        left - (if (back) trip.stepsCm.take(trip.hallwayStep) else trip.stepsCm.drop(trip.hallwayStep + 1)).sum()
    }?.takeIf { it > 0 }?.let { " for ${(it + 99) / 100} m" }.orEmpty()
    return when {
        trip.operation == "L" || trip.operation == "R" ->
            if (before == back) "Turning toward its place." else "Turning into the hallway."
        trip.step == trip.hallwayStep ->
            if (back) "Driving back along the hallway$straight." else "Straight ahead$straight. Then it turns left and parks."
        before != back -> "Driving out to the middle of the hallway."
        back -> "Driving back into its place."
        else -> "Backing into its place."
    }
}

/**
 * What became of a request sent from Home, in plain words. The Developer tab shows the robot's
 * own words (operatorOutcomeText).
 */
fun homeOutcomeText(command: OperatorCommand?, nowMs: Long): String? {
    val action = OperatorAction.fromWire(command?.action) ?: return null
    return when (command!!.status) {
        OperatorCommandStatus.Pending ->
            if (nowMs - command.requestedAtMs > OperatorLimits.COMMAND_LOST_AFTER_MS)
                "GARBY did not get it. Check that GARBY is on, then try again." else "Sending to GARBY…"
        OperatorCommandStatus.Claimed -> "GARBY got it. One moment…"
        OperatorCommandStatus.Accepted -> when (action) {
            OperatorAction.PiShutdown -> "GARBY is turning off. Wait 20 seconds, then switch its power off."
            OperatorAction.Reboot, OperatorAction.PiReboot -> "GARBY is restarting. It is back in about a minute."
            else -> "Done."
        }
        OperatorCommandStatus.Failed -> "GARBY did not do it. Try again, or ask the supervisor."
        OperatorCommandStatus.Unconfirmed -> "GARBY did not answer. Look at GARBY before you try again."
        OperatorCommandStatus.Unknown -> null
    }
}

/** What stands in the way of the return, or what became of the last one. */
fun returnNews(summary: ReturnSummary, nowMs: Long): String? {
    val last = summary.progress?.takeIf { nowMs - it.command.requestedAtMs < 600_000L }
    return when {
        last?.stage == ReturnStage.WaitingForAcceptance -> "Sent. Waiting for GARBY to start."
        summary.blockedReason != null -> summary.blockedReason
        summary.notice != null -> when (val notice = summary.notice) {
            is ReturnNotice.NotSent -> notice.message
            is ReturnNotice.Unconfirmed -> notice.message
        }
        last?.stage == ReturnStage.NotAccepted -> "GARBY did not get it. Check that GARBY is on, then try again."
        last?.stage == ReturnStage.Failed -> describeReturnFailure(last.command.reason)
        else -> null
    }
}
