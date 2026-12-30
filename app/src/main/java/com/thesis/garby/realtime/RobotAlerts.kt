package com.thesis.garby.realtime

/**
 * Phone notifications decided from what GARBY's Pi publishes (owner, 2026-11-19: "Add
 * notification for Blocked, Reached Points, and Other important matters that may need for the
 * user attention"). Display only, like the mirror itself: nothing here grants or holds motion.
 * Each kind has one notification slot; later news replaces it and a cleared condition removes it.
 */
enum class AlertKind {
    /** A route held for [RobotAlertTracker.BLOCKED_AFTER_MS] or longer; cleared when it moves on. */
    Blocked,

    /** A route started: outbound, the return, or reverse to start. */
    Departed,

    /** Arrived: at the collection point, back at base, or back at a reversed route's start. */
    Arrived,

    /** The operator emergency stop latched; cleared on release. */
    EmergencyStop,

    /** The executor reported a route fault; cleared when it leaves the fault. */
    RouteFault,

    /** The Pi lost its link to the controllers during a route; cleared when it is back. */
    ControllersLost,

    /** The Pi stopped publishing while GARBY was on a route; cleared when it reports again. */
    PiSilent,
}

data class RobotAlert(val kind: AlertKind, val title: String, val text: String)

sealed interface AlertEvent {
    data class Show(val alert: RobotAlert) : AlertEvent
    data class Clear(val kind: AlertKind) : AlertEvent
}

/**
 * Where reverse to start is driving, from the Pi's route step ("Outbound step 3 of 7: left turn
 * (way back)"): true back to base (an outbound route was interrupted), false back to the
 * collection point (the return was), null when the step does not say.
 */
fun reverseTowardBase(routeLeg: String): Boolean? {
    val leg = routeLeg.trim()
    if (!leg.contains("(way back)")) return null
    return when {
        leg.startsWith("Outbound step ") -> true
        leg.startsWith("Return step ") -> false
        else -> null
    }
}

private val ROUTE_STATES = setOf(RobotState.Outbound, RobotState.Returning, RobotState.Reversing)

/** The Pi's words for parking moves in progress, not holds (RobotActivity): a correction turn
 * and the measured creep to the wall (Pi PARKCLOSE-20261119). */
private val PARKING_PROGRESS = setOf("Parking: aligning square to the rear wall",
    "Parking: closing in on the wall")

/**
 * Turns successive reports into [AlertEvent]s. Feed it every report and a clock tick (the Blocked
 * and link timers need time to pass). Transitions are announced only between two reports that both
 * came straight from the controllers: the first report, and the first after the Pi or its link was
 * silent, only set what is true now. A report the phone cannot judge (offline) changes nothing.
 */
class RobotAlertTracker(
    private val blockedAfterMs: Long = BLOCKED_AFTER_MS,
    private val linkLostAfterMs: Long = LINK_LOST_AFTER_MS,
) {
    private var baseline = false
    private var state: RobotState? = null
    private var towardBase: Boolean? = null
    private var emergencyStopped = false
    private var heldSinceMs = 0L
    private var blockedText = ""
    private var faultShown = false
    private var routeAtLinkLoss = false
    private var linkDownSinceMs = 0L
    private var linkLostShown = false
    private var routeWhenLastHeard = false
    private var silentShown = false
    private var arrivalSeen = false
    private var arrivalAtMs = 0L

    fun update(
        status: OperatorStatus?,
        arrival: RouteArrival?,
        nowMs: Long,
        phoneOnline: Boolean,
        cloudConnected: Boolean,
    ): List<AlertEvent> {
        val events = mutableListOf<AlertEvent>()
        if (!phoneOnline || !cloudConnected) return events
        arrivalEvent(arrival)?.let(events::add)

        if (status == null || !status.isFresh(nowMs)) {
            if (baseline && routeWhenLastHeard && !silentShown) {
                silentShown = true
                events += AlertEvent.Show(RobotAlert(AlertKind.PiSilent, "GARBY stopped reporting",
                    "Nothing heard from GARBY for over ${OperatorLimits.STATUS_STALE_AFTER_MS / 1000} s " +
                        "during its trip. It may have lost its power or its internet. Please check where it is."))
            }
            baseline = false
            return events
        }
        if (silentShown) {
            silentShown = false
            events += AlertEvent.Clear(AlertKind.PiSilent)
        }

        if (!status.connected || !status.supported) {
            if (linkDownSinceMs == 0L) {
                linkDownSinceMs = nowMs
                routeAtLinkLoss = baseline && state in ROUTE_STATES
            }
            if (routeAtLinkLoss && !linkLostShown && nowMs - linkDownSinceMs >= linkLostAfterMs) {
                linkLostShown = true
                events += AlertEvent.Show(RobotAlert(AlertKind.ControllersLost,
                    "GARBY is waiting for its motors",
                    "GARBY's parts lost each other during its trip. It stands still until they are connected again."))
            }
            baseline = false
            return events
        }
        linkDownSinceMs = 0L
        routeAtLinkLoss = false
        if (linkLostShown) {
            linkLostShown = false
            events += AlertEvent.Clear(AlertKind.ControllersLost)
        }

        val now = RobotState.fromWire(status.robotState)
        val stopped = status.emergencyStopped == true
        if (now in ROUTE_STATES) reverseTowardBase(status.routeLeg)?.let { towardBase = it }
        if (baseline) {
            if (now != state && now in ROUTE_STATES) events += AlertEvent.Show(departed(now))
            if (state == RobotState.Reversing && now == RobotState.Idle && !stopped) {
                events += AlertEvent.Show(RobotAlert(AlertKind.Arrived, "GARBY is back at the start",
                    when (towardBase) {
                        true -> "It drove back to the Base."
                        false -> "It drove back to the Collection area."
                        null -> "It drove back to where the trip began."
                    } + " Choose its next trip in the app."))
            }
            if (stopped && !emergencyStopped) {
                events += AlertEvent.Show(RobotAlert(AlertKind.EmergencyStop, "GARBY's red STOP is on",
                    "GARBY stands still. Open Home to choose what it does next."))
            }
        }
        if (!stopped && emergencyStopped) events += AlertEvent.Clear(AlertKind.EmergencyStop)
        if (now == RobotState.Fault && !faultShown && baseline) {
            faultShown = true
            events += AlertEvent.Show(RobotAlert(AlertKind.RouteFault, "GARBY needs help",
                "It could not finish its trip and stopped where it is. Ask the supervisor to check GARBY."))
        }
        if (now != RobotState.Fault && faultShown) {
            faultShown = false
            events += AlertEvent.Clear(AlertKind.RouteFault)
        }
        events += blockedEvents(now, status, nowMs)

        if (now !in ROUTE_STATES) towardBase = null
        state = now
        emergencyStopped = stopped
        routeWhenLastHeard = now in ROUTE_STATES
        baseline = true
        return events
    }

    private fun blockedEvents(now: RobotState?, status: OperatorStatus, nowMs: Long): List<AlertEvent> {
        val hold = status.motionHold.trim()
        val held = now in ROUTE_STATES && status.emergencyStopped != true &&
            hold.isNotEmpty() && hold !in PARKING_PROGRESS
        if (!held) {
            heldSinceMs = 0L
            if (blockedText.isEmpty()) return emptyList()
            blockedText = ""
            return listOf(AlertEvent.Clear(AlertKind.Blocked))
        }
        if (heldSinceMs == 0L) heldSinceMs = nowMs
        if (nowMs - heldSinceMs < blockedAfterMs) return emptyList()
        // "Confirming clearance" is a release in progress: keep the reason already shown.
        val reason = if (hold.startsWith("Confirming") && blockedText.isNotEmpty()) blockedText else plainHold(hold)
        if (reason == blockedText) return emptyList()
        blockedText = reason
        return listOf(AlertEvent.Show(RobotAlert(AlertKind.Blocked, "GARBY is waiting",
            "$reason. GARBY goes on by itself when the way is clear.")))
    }

    private fun departed(now: RobotState?): RobotAlert = when (now) {
        RobotState.Returning -> RobotAlert(AlertKind.Departed, "GARBY is going back to the Base",
            "Keep its way clear.")
        RobotState.Reversing -> RobotAlert(AlertKind.Departed, "GARBY is driving back to the start",
            when (towardBase) {
                true -> "It goes back to the Base."
                false -> "It goes back to the Collection area."
                null -> "It goes back to where the trip began."
            })
        else -> RobotAlert(AlertKind.Departed, "GARBY is on its way",
            "It drives to the Collection area. Keep its way clear.")
    }

    /** A new completed-route endpoint since the first one this tracker saw. */
    private fun arrivalEvent(arrival: RouteArrival?): AlertEvent? {
        if (arrival == null || arrival.confirmedAtMs <= 0L) return null
        if (!arrivalSeen) {
            arrivalSeen = true
            arrivalAtMs = arrival.confirmedAtMs
            return null
        }
        if (arrival.confirmedAtMs <= arrivalAtMs) return null
        arrivalAtMs = arrival.confirmedAtMs
        return when (arrival.point) {
            RobotLocation.PointB -> AlertEvent.Show(RobotAlert(AlertKind.Arrived,
                "GARBY is at the Collection area",
                "Change the bag, then send GARBY back to the Base from the app."))
            RobotLocation.PointA -> AlertEvent.Show(RobotAlert(AlertKind.Arrived, "GARBY is back at the Base", "It is parked and ready for its next trip."))
            else -> null
        }
    }

    companion object {
        /** A hold this long is news: ordinary clearance confirmations take a second or two. */
        const val BLOCKED_AFTER_MS = 10_000L

        /** The S3 reconnects within a few seconds after an ordinary drop. */
        const val LINK_LOST_AFTER_MS = 10_000L
    }
}
