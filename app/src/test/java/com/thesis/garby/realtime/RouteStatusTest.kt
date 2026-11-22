package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Pi's location-aware route contract (owner, 2026-11-19 evening: "if garby was on the
 * disposal/collection area, the return to base was not available yet the status says that garby
 * was at collection area"). The Pi decides; the app only follows `operator.route`.
 */
class RouteStatusTest {
    private val now = 2_000_000L

    private fun operator(route: RouteStatus?, stopped: Boolean = false) = OperatorStatus(
        updatedAtMs = now, supported = true, connected = true, emergencyStopped = stopped,
        canRelease = stopped, robotState = "IDLE", developerEnabled = !stopped, route = route
    )

    private val atCollection = RouteStatus(
        place = RobotLocation.PointB, placeSource = "OUTBOUND_COMPLETE", placeAtMs = 1_000L,
        canGo = false, goBlocked = "GARBY is at the Collection area. Use Return to Base.",
        canReturn = true, canSetPlace = true
    )

    // An idle robot after an emergency stop or a power cycle: no destination flag any more.
    private val idleDevice = DeviceStatus(
        lastSeenMs = now, robotState = RobotState.Idle, isReadyToReturn = false,
        bleConnected = true, lidarHealthy = true, location = RobotLocation.PointB
    )

    @Test
    fun parsesTheMirrorObject() {
        val parsed = parseRouteStatus(mapOf(
            "place" to "POINT_B", "placeName" to "Collection area", "placeSource" to "OPERATOR",
            "placeAt" to 1234L, "canGo" to false, "goBlocked" to "  Use Return to Base.  ",
            "canReturn" to true, "returnBlocked" to "", "canSetPlace" to true, "setPlaceBlocked" to ""))
        assertEquals(RouteStatus(RobotLocation.PointB, "OPERATOR", 1234L, false, "Use Return to Base.",
            true, "", true, ""), parsed)
    }

    @Test
    fun absentIsTheOlderPiAndMalformedStaysBlocked() {
        assertNull(parseRouteStatus(null))
        val malformed = parseRouteStatus("not an object")
        assertNotNull(malformed)
        assertFalse(malformed!!.canGo)
        assertFalse(malformed.canReturn)
        assertEquals(RobotLocation.Unknown, malformed.place)
        // Booleans must be booleans, and a negative or fractional time is no time.
        val odd = parseRouteStatus(mapOf("canReturn" to "true", "placeAt" to -5, "place" to "ELSEWHERE"))!!
        assertFalse(odd.canReturn)
        assertEquals(0L, odd.placeAtMs)
        assertEquals(RobotLocation.Unknown, odd.place)
    }

    @Test
    fun returnFromAnIdleRobotAtTheCollectionArea() {
        val readiness = evaluateReturnReadiness(idleDevice, cloudConnected = true, internetAvailable = true,
            returnInFlight = false, nowMs = now, operator = operator(atCollection))
        assertTrue(readiness.canSend)
        // The same robot with an older Pi (no route object): the old destination rule refuses it.
        val older = evaluateReturnReadiness(idleDevice, cloudConnected = true, internetAvailable = true,
            returnInFlight = false, nowMs = now, operator = operator(null))
        assertFalse(older.canSend)
        assertEquals(ReturnCheck.AtDestination, older.firstUnmet)
    }

    @Test
    fun aRefusedReturnShowsThePisReason() {
        val atBase = atCollection.copy(place = RobotLocation.PointA, canReturn = false,
            returnBlocked = "GARBY is already at the Base.")
        val readiness = evaluateReturnReadiness(idleDevice, cloudConnected = true, internetAvailable = true,
            returnInFlight = false, nowMs = now, operator = operator(atBase))
        assertFalse(readiness.canSend)
        assertEquals("GARBY is already at the Base.", readiness.blockedReason)
        // A stale mirror never lets a return through.
        val stale = operator(atCollection).copy(updatedAtMs = now - OperatorLimits.STATUS_STALE_AFTER_MS - 1)
        assertFalse(evaluateReturnReadiness(idleDevice, true, true, false, now, operator = stale).canSend)
    }

    @Test
    fun goFollowsThePlaceToo() {
        assertEquals("GARBY is at the Collection area. Use Return to Base.",
            routeRequestBlockReason(operator(atCollection), loaded = true, nowMs = now, returning = false))
        val atBase = atCollection.copy(place = RobotLocation.PointA, canGo = true, canReturn = false)
        assertNull(routeRequestBlockReason(operator(atBase), loaded = true, nowMs = now, returning = false))
        assertNull(routeRequestBlockReason(operator(null), loaded = true, nowMs = now, returning = false))
        assertNotNull(routeRequestBlockReason(null, loaded = false, nowMs = now, returning = false))
    }

    @Test
    fun placeButtonsNeedOnlyThePiAndRouteTestsAReleasedStop() {
        val noLink = operator(atCollection).copy(connected = false)
        assertNull(operatorBlockReason(OperatorAction.DevPlaceBase, noLink, now, online = true, busy = false))
        val moving = atCollection.copy(canSetPlace = false, setPlaceBlocked = "GARBY is driving to the Collection area.")
        assertEquals("GARBY is driving to the Collection area.",
            operatorBlockReason(OperatorAction.DevPlaceCollection, operator(moving), now, online = true, busy = false))
        assertNull(operatorBlockReason(OperatorAction.DevRouteToBase, operator(atCollection), now, true, false))
        assertEquals("The emergency stop is on. Release it first.",
            operatorBlockReason(OperatorAction.DevRouteToCollection, operator(atCollection, stopped = true),
                now, true, false))
        assertNotNull(operatorBlockReason(OperatorAction.DevPlaceBase, operator(null), now, true, false))
    }

    @Test
    fun theNewActionsUseTheirWireNames() {
        assertEquals("DEV_PLACE_BASE", OperatorAction.DevPlaceBase.wire)
        assertEquals("DEV_PLACE_COLLECTION", OperatorAction.DevPlaceCollection.wire)
        assertEquals("DEV_ROUTE_TO_COLLECTION", OperatorAction.DevRouteToCollection.wire)
        assertEquals("DEV_ROUTE_TO_BASE", OperatorAction.DevRouteToBase.wire)
        assertTrue(OperatorAction.DevRouteToBase.isDeveloperAction)
        assertFalse(OperatorAction.DevRouteToBase.isBenchTest)
    }

    @Test
    fun everyRouteTurnIsShownAsTurning() {
        for (leg in listOf(
            "Outbound step 6 of 7: left turn · turn: only the spin circle and moving objects hold it",
            "Return step 3 of 7: left turn · centre turn, only the spin circle and moving objects hold it",
            "Outbound step 3 of 7: left turn")) {
            val state = resolveRobotActivity(
                OperatorStatus(updatedAtMs = now, supported = true, connected = true,
                    robotState = "OUTBOUND", routeLeg = leg), true, now, true, true)
            assertEquals(leg, RobotActivity.Turning, state.activity)
        }
    }
}
