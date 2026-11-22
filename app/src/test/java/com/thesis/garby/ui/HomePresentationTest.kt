package com.thesis.garby.ui

import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RobotActivity
import com.thesis.garby.realtime.RobotActivityState
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.RouteStatus
import com.thesis.garby.realtime.parseTripProgress
import com.thesis.garby.realtime.resolveRobotActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The janitor's Home (owner, 2026-11-19 evening): one place, one action, plain words. */
class HomePresentationTest {
    private val now = 1_763_000_000_000L

    @Test
    fun thePisRouteObjectOwnsThePlace() {
        val operator = OperatorStatus(route = RouteStatus(place = RobotLocation.PointB))
        val status = DeviceStatus(lastSeenMs = 1L, location = RobotLocation.PointA)
        assertEquals(RobotLocation.PointB, homePlace(status, operator))
        // Older Pi: the status record's place, and any moving state is on the way.
        assertEquals(RobotLocation.PointA, homePlace(status, OperatorStatus()))
        assertEquals(RobotLocation.InTransit,
            homePlace(status.copy(robotState = RobotState.Returning), null))
        assertEquals(RobotLocation.Unknown, homePlace(null, null))
    }

    @Test
    fun oneActionForEachPlace() {
        assertEquals(HomeAction.Go, homeAction(RobotLocation.PointA, emergencyStopped = false))
        assertEquals(HomeAction.Return, homeAction(RobotLocation.PointB, emergencyStopped = false))
        assertEquals(HomeAction.Wait, homeAction(RobotLocation.InTransit, emergencyStopped = false))
        assertEquals(HomeAction.AskSupervisor, homeAction(RobotLocation.Unknown, emergencyStopped = false))
        // After a shutdown at the Collection area the stop is still on: release it first.
        assertEquals(HomeAction.Release, homeAction(RobotLocation.PointB, emergencyStopped = true))
    }

    @Test
    fun plainWords() {
        assertEquals("At the Base", homePlaceLabel(RobotLocation.PointA))
        assertEquals("At the Collection area", homePlaceLabel(RobotLocation.PointB))
        assertEquals("Returning to Base",
            homeActivityLabel(RobotActivityState(RobotActivity.Running), RobotState.Returning))
        assertEquals("Waiting for the way to clear",
            homeActivityLabel(RobotActivityState(RobotActivity.Blocked), RobotState.Outbound))
    }

    private fun report(
        direction: String = "OF",
        position: Number? = 465,
        reportedAt: Long = now,
        operation: String = "H",
        movingState: String = "OUTBOUND"
    ) = OperatorStatus(
        updatedAtMs = now, supported = true, connected = true, robotState = movingState,
        route = RouteStatus(place = RobotLocation.InTransit),
        trip = parseTripProgress(mapOf(
            "direction" to direction, "step" to 2, "count" to 5, "op" to operation,
            "current" to true, "position" to position, "reportedAt" to reportedAt
        ))
    )

    private fun presentation(operator: OperatorStatus, online: Boolean = true): HomeTrip {
        val activity = resolveRobotActivity(operator, true, now, online, online)
        return homeTrip(null, operator, activity, now, online)
    }

    @Test
    fun reportedTravelMovesTheMarkerInEachDirection() {
        val outbound = presentation(report(position = 465))
        assertTrue(outbound.animate)
        assertTrue(presentation(report(position = 550)).position!! > outbound.position!!)
        val returning = presentation(report(direction = "RF", position = 465, movingState = "RETURNING"))
        assertEquals(0.535f, returning.position!!, 0.0001f)
        assertEquals(false, returning.trailFromBase)
        assertTrue(presentation(report(direction = "RF", position = 550, movingState = "RETURNING"))
            .position!! < returning.position)
        val reverse = presentation(report(direction = "RB", position = 300, movingState = "REVERSING"))
        assertEquals("Retracing to the Collection area", reverse.title)
        assertEquals(0.7f, reverse.position!!, 0.0001f)
    }

    @Test
    fun blockedAndStalePositionStaysAtTheLastReport() {
        val live = presentation(report())
        val held = presentation(report().copy(motionHold = "LiDAR obstacle"))
        assertEquals(HomeTripState.Held, held.state)
        assertEquals(live.position, held.position)
        assertFalse(held.animate)
        val stale = presentation(report(reportedAt = now - 7_000L))
        assertEquals(HomeTripState.LastReported, stale.state)
        assertEquals(live.position, stale.position)
        assertFalse(stale.animate)
        assertEquals(stale.state, presentation(report(), online = false).state)
        val stopped = presentation(report().copy(emergencyStopped = true, robotState = "IDLE"))
        assertEquals(HomeTripState.Held, stopped.state)
        assertEquals(live.position, stopped.position)
        assertFalse(stopped.animate)
    }

    @Test
    fun oldRobotOrInvalidProgressDoesNotInventAMarker() {
        for (position in listOf<Number?>(null, -1, 1000, 2.5)) {
            assertNull(presentation(report(position = position)).position)
        }
        assertNull(presentation(report(reportedAt = now + 8_000L)).position)
        assertNull(presentation(report(direction = "RF")).position)
        assertNull(presentation(report().copy(trip = null)).position)
    }

    @Test
    fun onlyArrivalCompletesTheTrip() {
        val parking = presentation(report(position = 999, operation = "K"))
        assertTrue(parking.position!! < 1f)
        assertTrue(parking.detail.startsWith("Parking"))
        val waiting = presentation(report().copy(robotState = "IDLE", trip = null))
        assertNull(waiting.position)
        val arrived = presentation(report().copy(
            robotState = "IDLE", trip = null,
            route = RouteStatus(place = RobotLocation.PointA, placeSource = "RETURN_COMPLETE")
        ))
        assertEquals(HomeTripState.Parked, arrived.state)
        assertEquals(0f, arrived.position!!, 0f)
        assertEquals(false, arrived.trailFromBase)
        val setByHand = presentation(report().copy(
            robotState = "IDLE", trip = null,
            route = RouteStatus(place = RobotLocation.PointB, placeSource = "OPERATOR")
        ))
        assertNull(setByHand.trailFromBase)
    }
}
