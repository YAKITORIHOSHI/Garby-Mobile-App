package com.thesis.garby.ui

import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.OperatorCommand
import com.thesis.garby.realtime.OperatorCommandStatus
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.RouteStatus
import com.thesis.garby.realtime.TripPose
import com.thesis.garby.realtime.parseTripProgress
import com.thesis.garby.realtime.plainHold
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
        fun action(place: RobotLocation, stopped: Boolean = false, underway: Boolean = false) =
            homeAction(place, stopped, underway)
        assertEquals(HomeAction.Go, action(RobotLocation.PointA))
        assertEquals(HomeAction.Return, action(RobotLocation.PointB))
        assertEquals(HomeAction.Wait, action(RobotLocation.InTransit, underway = true))
        assertEquals(HomeAction.AskSupervisor, action(RobotLocation.Unknown))
        // Ended half way, GARBY does not arrive: "wait for GARBY" kept people waiting for nothing.
        assertEquals(HomeAction.AskSupervisor, action(RobotLocation.InTransit))
        // After a shutdown at the Collection area the stop is still on: that comes first.
        assertEquals(HomeAction.AfterStop, action(RobotLocation.PointB, stopped = true))
        assertEquals(HomeAction.AfterStop, action(RobotLocation.InTransit, stopped = true, underway = true))
    }

    @Test
    fun whatToDoNextFitsWhatIsPossible() {
        fun text(action: HomeAction, state: String = "IDLE", online: Boolean = true, reports: Boolean = true) =
            nextStepText(action, OperatorStatus(robotState = state), online, reports)
        assertTrue(text(HomeAction.AskSupervisor, "FAULT").contains("red STOP"))
        assertTrue(text(HomeAction.AskSupervisor).contains("supervisor"))
        // At the Base the robot releases an earlier STOP for a full bin: the app may not promise that it holds.
        fun stopped(place: RobotLocation) =
            nextStepText(HomeAction.AfterStop, OperatorStatus(emergencyStopped = true, route = RouteStatus(place = place)), true, true)
        assertTrue(stopped(RobotLocation.PointA).contains("Turn GARBY off before you work on it"))
        assertFalse(stopped(RobotLocation.PointB).contains("starts a trip"))
        // Switched off at the Base, Home still said "You can also send it now".
        for (action in HomeAction.entries) {
            assertTrue(text(action, reports = false).contains("Switch it on"))
            assertTrue(text(action, online = false, reports = false).contains("internet"))
        }
        assertTrue(text(HomeAction.Go).contains("send it now"))
    }

    @Test
    fun theReasonsForWaitingAreInPlainWords() {
        // Every reason the Pi sends (final_w_serial.py, holds and obstacle_hold_reason).
        val technical = Regex("LiDAR|MPU|UART|BLE|VL53|sweep|clearance|sonar|scan|path", RegexOption.IGNORE_CASE)
        for (hold in listOf("LiDAR obstacle", "MPU not ready", "Stale LiDAR data", "Waiting for LiDAR",
            "Waiting for path data", "Confirming clearance", "BLE link unavailable", "Controller UART unavailable",
            "Invalid path data", "Path sequence error", "Front distance obstacle",
            "Chair leg or foot near the path (front distance)",
            "Looking closely at a low object ahead (front distance)",
            "Something low is moving near the path (front distance)", "VL53L1X unavailable",
            "Checking low front clearance", "Motor outputs unavailable", "Turn sweep blocked", "Turn sweep unknown",
            "Confirming turn clearance", "Obstacle behind (backing)", "Rear clearance unknown",
            "Confirming rear clearance", "Parking: waiting for two fresh rear-wall scans",
            "Parking: rear-wall scans do not agree", "Parking: rear alignment needs checking",
            "Parking: waiting until it is safe behind", "Front clearance blocked (0.62 m)",
            "Side clearance blocked (LEFT BAND)", "Rear clearance blocked (0.31 m)",
            "Rear travel clearance blocked (BOX)")) {
            assertFalse(hold, technical.containsMatchIn(plainHold(hold)))
        }
        assertEquals("Something is behind GARBY", plainHold("Obstacle behind (backing)"))
        assertEquals("Something is in front of GARBY", plainHold("Front clearance blocked (0.62 m)"))
        assertEquals("Something is too close beside GARBY", plainHold("Side clearance blocked (LEFT BAND)"))
        assertEquals("Something new", plainHold("Something new"))
    }

    @Test
    fun whatBecameOfARequestIsSaidInPlainWords() {
        fun outcome(action: String, status: OperatorCommandStatus, ageMs: Long = 0L) =
            homeOutcomeText(OperatorCommand("id", now - ageMs, "op", action, status, null), now)
        assertEquals("Sending to GARBY…", outcome("CONTINUE", OperatorCommandStatus.Pending))
        assertTrue(outcome("CONTINUE", OperatorCommandStatus.Pending, 600_000L)!!.startsWith("GARBY did not get it"))
        assertEquals("Done.", outcome("CONTINUE", OperatorCommandStatus.Accepted))
        assertTrue(outcome("PI_SHUTDOWN", OperatorCommandStatus.Accepted)!!.contains("Wait 20 seconds"))
        assertNull(homeOutcomeText(null, now))
    }

    private fun report(
        direction: String = "OF",
        position: Number? = 465,
        reportedAt: Long = now,
        operation: String = "H",
        movingState: String = "OUTBOUND",
        step: Int = 2
    ) = OperatorStatus(
        updatedAtMs = now, supported = true, connected = true, robotState = movingState,
        route = RouteStatus(place = RobotLocation.InTransit),
        trip = parseTripProgress(mapOf(
            "direction" to direction, "step" to step, "count" to 5, "op" to operation,
            "current" to true, "position" to position, "reportedAt" to reportedAt
        ))
    )

    private fun presentation(operator: OperatorStatus, online: Boolean = true): HomeTrip {
        val activity = resolveRobotActivity(operator, true, now, online, online)
        return homeTrip(null, operator, activity, now, online)
    }

    @Test
    fun reportedTravelMovesGarbyInEachDirection() {
        val outbound = presentation(report(position = 465))
        assertEquals("Going to the Collection area", outbound.title)
        assertEquals("Straight ahead for 23 m. Then it turns left and parks.", outbound.detail)
        assertEquals(TripMove.Straight to 2, outbound.move to outbound.step)
        assertTrue(outbound.animate)
        assertEquals(false, outbound.toBase)
        assertEquals("24 m to go", outbound.distance)
        assertEquals("about 1 min", outbound.time)
        assertTrue(presentation(report(position = 550)).pose!!.along > outbound.pose!!.along)
        val returning = presentation(report(direction = "RF", position = 465, movingState = "RETURNING"))
        assertEquals("Going back to the Base", returning.title)
        assertEquals(1f - outbound.pose.along, returning.pose!!.along, 0.0001f)
        assertEquals(true, returning.toBase)
        val reverse = presentation(report(direction = "RB", position = 300, movingState = "REVERSING"))
        assertEquals("Going back to the Collection area", reverse.title)
        assertEquals("Driving back along the hallway for 13 m.", reverse.detail)
        assertEquals(TripMove.Straight to 2, reverse.move to reverse.step)
        assertEquals("13 m to go", reverse.distance)
    }

    @Test
    fun thePartsOfATripCountInTheOrderGarbyDrivesThem() {
        fun part(direction: String, state: String, step: Int, op: String) =
            presentation(report(direction, 500, operation = op, movingState = state, step = step)).let { it.step to it.move }
        assertEquals(0 to TripMove.Straight, part("OF", "OUTBOUND", 0, "S"))
        assertEquals(1 to TripMove.Turn, part("OF", "OUTBOUND", 1, "L"))
        assertEquals(4 to TripMove.Park, part("RF", "RETURNING", 4, "K"))
        // Reverse to start: the last parts of the route come first.
        assertEquals(0 to TripMove.Straight, part("OB", "REVERSING", 4, "S"))
        assertEquals(4 to TripMove.Park, part("OB", "REVERSING", 0, "S"))
        assertEquals(2 to TripMove.Held, presentation(report().copy(motionHold = "LiDAR obstacle")).let { it.step to it.move })
    }

    @Test
    fun blockedAndStalePositionStaysAtTheLastReport() {
        val live = presentation(report())
        val held = presentation(report().copy(motionHold = "LiDAR obstacle"))
        assertEquals(HomeTripState.Held, held.state)
        assertEquals("Something is too close to GARBY.", held.detail)
        assertEquals("waiting", held.time)
        assertEquals(live.pose, held.pose)
        assertFalse(held.animate)
        val stale = presentation(report(reportedAt = now - 7_000L))
        assertEquals(HomeTripState.LastReported, stale.state)
        assertEquals(live.pose, stale.pose)
        assertEquals("", stale.time)
        assertFalse(stale.animate)
        val offline = presentation(report(), online = false)
        assertEquals(stale.state, offline.state)
        assertEquals("GARBY is not reporting now.", offline.detail)
        val stopped = presentation(report().copy(emergencyStopped = true, robotState = "IDLE"))
        assertEquals(HomeTripState.Stopped, stopped.state)
        assertEquals("stopped", stopped.time)
        assertEquals(live.pose, stopped.pose)
        assertFalse(stopped.animate)
        val ended = presentation(report().copy(robotState = "IDLE"))
        assertEquals("On the way", ended.title)
        assertEquals("The trip was ended here.", ended.detail)
    }

    @Test
    fun oldRobotOrInvalidProgressDoesNotInventAPlace() {
        for (position in listOf<Number?>(null, -1, 1000, 2.5)) {
            assertNull(presentation(report(position = position)).pose)
        }
        assertNull(presentation(report(reportedAt = now + 8_000L)).pose)
        assertNull(presentation(report(direction = "RF")).pose)
        assertNull(presentation(report().copy(trip = null)).pose)
    }

    @Test
    fun onlyTheReportedPlaceParksGarby() {
        val parking = presentation(report(position = 999, operation = "K", step = 4))
        assertTrue(parking.pose!!.across < 1f)
        assertEquals("Backing into its place.", parking.detail)
        assertNull(presentation(report().copy(robotState = "IDLE", trip = null)).pose)
        val arrived = presentation(report().copy(
            robotState = "IDLE", trip = null,
            route = RouteStatus(place = RobotLocation.PointA, placeSource = "RETURN_COMPLETE")
        ))
        assertEquals(HomeTripState.Parked, arrived.state)
        assertEquals("At the Base", arrived.title)
        assertEquals(TripPose.AtBase, arrived.pose)
        assertNull(arrived.toBase)
        val away = presentation(report().copy(robotState = "IDLE", trip = null,
            route = RouteStatus(place = RobotLocation.PointB)), online = false)
        assertEquals("Last seen at the Collection area", away.title)
    }

    @Test
    fun timesAreRoundedLikeNavigation() {
        assertEquals("about 10 s", aboutTime(3))
        assertEquals("about 50 s", aboutTime(47))
        assertEquals("about 1 min", aboutTime(70))
        assertEquals("about 2 min", aboutTime(100))
    }

    @Test
    fun garbysNoseTurnsTheShortWay() {
        assertEquals(-90f, nearestTurn(0f, -90f), 0.001f)
        // Backed into the Base its nose points down again: no full turn on the map.
        assertEquals(-270f, nearestTurn(-270f, 90f), 0.001f)
        assertEquals(10f, nearestTurn(-10f, 370f), 0.001f)
    }
}
