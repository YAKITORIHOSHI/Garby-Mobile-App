package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RobotAlertsTest {
    private var now = 1_800_000_000_000L
    private val tracker = RobotAlertTracker()

    private fun status(
        state: String = "IDLE",
        hold: String = "",
        leg: String = "",
        stopped: Boolean = false,
        connected: Boolean = true,
        fresh: Boolean = true,
    ) = OperatorStatus(
        updatedAtMs = if (fresh) now else now - OperatorLimits.STATUS_STALE_AFTER_MS - 1,
        supported = true, connected = connected, emergencyStopped = stopped,
        robotState = state, motionHold = hold, routeLeg = leg)

    private fun feed(
        report: OperatorStatus?,
        arrival: RouteArrival? = null,
        online: Boolean = true,
        cloud: Boolean = true,
    ) = tracker.update(report, arrival, now, online, cloud)

    private fun shown(events: List<AlertEvent>) = events.filterIsInstance<AlertEvent.Show>().map { it.alert }
    private fun cleared(events: List<AlertEvent>) = events.filterIsInstance<AlertEvent.Clear>().map { it.kind }

    private fun hold(report: OperatorStatus, seconds: Int): List<AlertEvent> {
        val events = mutableListOf<AlertEvent>()
        repeat(seconds) {
            now += 1_000
            events += feed(report.copy(updatedAtMs = now))
        }
        return events
    }

    @Test
    fun theFirstReportOnlySetsWhatIsTrueNow() {
        for (report in listOf(status("AT_DESTINATION"), status("FAULT"), status("IDLE", stopped = true),
                status("OUTBOUND"))) {
            assertTrue(RobotAlertTracker().update(report, RouteArrival(RobotLocation.PointB, now), now,
                phoneOnline = true, cloudConnected = true).isEmpty())
        }
    }

    @Test
    fun aRouteStartIsAnnouncedWithItsDirection() {
        feed(status("IDLE"))
        assertEquals("GARBY is on its way", shown(feed(status("OUTBOUND"))).single().title)
        feed(status("AT_DESTINATION"))
        assertEquals("GARBY is returning to base", shown(feed(status("RETURNING"))).single().title)
        feed(status("IDLE"))
        val reverse = shown(feed(status("REVERSING", leg = "Return step 5 of 7: long hallway (way back)"))).single()
        assertEquals(AlertKind.Departed, reverse.kind)
        assertTrue(reverse.text.contains("to the collection point"))
        assertTrue(shown(feed(status("REVERSING", leg = "Return step 5 of 7: long hallway (way back)"))).isEmpty())
    }

    @Test
    fun reachedPointsComeFromTheExecutorsCompletedRoutes() {
        feed(status("OUTBOUND"), RouteArrival(RobotLocation.PointA, now - 60_000))
        now += 1_000
        val atB = shown(feed(status("AT_DESTINATION"), RouteArrival(RobotLocation.PointB, now)))
        assertEquals(listOf("GARBY reached the collection point"), atB.map { it.title })
        assertTrue(shown(feed(status("AT_DESTINATION"), RouteArrival(RobotLocation.PointB, now))).isEmpty())
        feed(status("RETURNING"), RouteArrival(RobotLocation.PointB, now))
        now += 1_000
        val atA = shown(feed(status("IDLE"), RouteArrival(RobotLocation.PointA, now)))
        assertEquals(listOf("GARBY is back at base"), atA.map { it.title })
        assertTrue(atA.all { it.kind == AlertKind.Arrived })
    }

    @Test
    fun reverseToStartAnnouncesWhereItEnded() {
        feed(status("IDLE", stopped = true))
        feed(status("REVERSING", leg = "Outbound step 4 of 7: calibration bumps (way back)"))
        val done = shown(feed(status("IDLE"))).single()
        assertEquals(AlertKind.Arrived, done.kind)
        assertTrue(done.text.contains("back at base"))
        // A reverse stopped by the operator has not arrived anywhere.
        feed(status("REVERSING", leg = "Outbound step 2 of 7: straight (way back)"))
        assertTrue(shown(feed(status("IDLE", stopped = true))).none { it.kind == AlertKind.Arrived })
    }

    @Test
    fun aHoldOfTenSecondsDuringARouteIsBlockedAndClearsWhenItMovesOn() {
        feed(status("OUTBOUND"))
        val held = status("OUTBOUND", hold = "Front clearance blocked (FRONT_BOX)",
            leg = "Outbound step 3 of 7: left turn")
        // The first held report starts the clock: the eleventh, ten seconds later, is news.
        assertTrue(shown(hold(held, 10)).isEmpty())
        val blocked = shown(hold(held, 1)).single()
        assertEquals(AlertKind.Blocked, blocked.kind)
        assertTrue(blocked.text.startsWith("Front clearance blocked (FRONT_BOX)."))
        assertTrue(blocked.text.contains("Step: Outbound step 3 of 7: left turn."))
        assertTrue(shown(hold(held, 5)).isEmpty())
        // The release in progress keeps the reason; another reason replaces it.
        assertTrue(shown(hold(held.copy(motionHold = "Confirming clearance"), 2)).isEmpty())
        assertEquals("Obstacle behind (backing).",
            shown(hold(held.copy(motionHold = "Obstacle behind (backing)", routeLeg = ""), 1))
                .single().text.substringBefore(" GARBY"))
        assertEquals(listOf(AlertKind.Blocked), cleared(feed(status("OUTBOUND"))))
        assertTrue(cleared(feed(status("OUTBOUND"))).isEmpty())
    }

    @Test
    fun shortHoldsParkingCorrectionsAndHoldsOutsideARouteAreNotBlocked() {
        feed(status("RETURNING"))
        for (second in 0 until 30) {
            now += 1_000
            val text = if (second % 5 == 4) "" else "Confirming clearance"
            assertTrue(shown(feed(status("RETURNING", hold = text))).isEmpty())
        }
        assertTrue(shown(hold(status("RETURNING", hold = "Parking: aligning square to the rear wall"), 20)).isEmpty())
        assertTrue(shown(hold(status("IDLE", hold = "Waiting for path data"), 20)).isEmpty())
        assertTrue(shown(hold(status("AT_DESTINATION", hold = "LiDAR obstacle"), 20)).isEmpty())
    }

    @Test
    fun theEmergencyStopIsAnnouncedAndClearedOnRelease() {
        feed(status("OUTBOUND", hold = "LiDAR obstacle"))
        hold(status("OUTBOUND", hold = "LiDAR obstacle"), 12)
        val stop = feed(status("IDLE", stopped = true))
        assertEquals(listOf(AlertKind.EmergencyStop), shown(stop).map { it.kind })
        assertTrue(AlertKind.Blocked in cleared(stop))
        assertTrue(shown(feed(status("IDLE", stopped = true))).isEmpty())
        assertEquals(listOf(AlertKind.EmergencyStop), cleared(feed(status("IDLE"))))
    }

    @Test
    fun theStopLatchedByAPiRestartIsNotNews() {
        feed(status("IDLE"))
        now += 40_000
        feed(status("IDLE", fresh = false))
        now += 1_000
        assertTrue(shown(feed(status("IDLE", stopped = true))).isEmpty())
    }

    @Test
    fun aRouteFaultIsAnnouncedOnceAndClearedWhenItEnds() {
        feed(status("RETURNING"))
        assertEquals(listOf(AlertKind.RouteFault), shown(feed(status("FAULT"))).map { it.kind })
        assertTrue(shown(feed(status("FAULT"))).isEmpty())
        assertEquals(listOf(AlertKind.RouteFault), cleared(feed(status("IDLE"))))
    }

    @Test
    fun aLostControllerLinkDuringARouteIsAnnouncedAfterTenSeconds() {
        feed(status("OUTBOUND"))
        val down = status("UNKNOWN", connected = false)
        assertTrue(shown(hold(down, 10)).isEmpty())
        assertEquals(listOf(AlertKind.ControllersLost), shown(hold(down, 1)).map { it.kind })
        assertTrue(shown(hold(down, 5)).isEmpty())
        // Back: the alert clears and nothing that happened in the gap is announced as a change.
        val back = feed(status("OUTBOUND"))
        assertEquals(listOf(AlertKind.ControllersLost), cleared(back))
        assertTrue(shown(back).isEmpty())
        // Idle, a dropped link is not news.
        feed(status("IDLE"))
        assertTrue(shown(hold(status("UNKNOWN", connected = false), 30)).isEmpty())
    }

    @Test
    fun aSilentPiDuringARouteIsAnnouncedUnlessThePhoneIsTheOneOffline() {
        feed(status("RETURNING"))
        now += 31_000
        assertTrue(feed(status("RETURNING", fresh = false), online = false).isEmpty())
        assertTrue(feed(status("RETURNING", fresh = false), cloud = false).isEmpty())
        assertEquals(listOf(AlertKind.PiSilent), shown(feed(status("RETURNING", fresh = false))).map { it.kind })
        assertTrue(shown(feed(null)).isEmpty())
        val back = feed(status("RETURNING"))
        assertEquals(listOf(AlertKind.PiSilent), cleared(back))
        assertTrue(shown(back).isEmpty())
        // Parked or idle, a Pi switched off is not news.
        feed(status("AT_DESTINATION"))
        now += 31_000
        assertTrue(shown(feed(status("AT_DESTINATION", fresh = false))).isEmpty())
    }

    @Test
    fun theReverseDirectionIsReadFromTheRouteStep() {
        assertEquals(true, reverseTowardBase("Outbound step 3 of 7: left turn (way back)"))
        assertEquals(false, reverseTowardBase("Return step 5 of 7: long hallway (way back)"))
        assertEquals(false, reverseTowardBase(
            "Return step 2 of 7: straight (way back) · station step, station walls ignored"))
        assertNull(reverseTowardBase("Return step 5 of 7: long hallway"))
        assertNull(reverseTowardBase(""))
    }
}
