package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripProgressTest {
    private val now = 1_763_000_000_000L

    private fun trip(direction: String, step: Int, op: String, position: Int?, steps: Any? = listOf(56, 0, 4184, 0, 82)) =
        parseTripProgress(mapOf("direction" to direction, "step" to step, "count" to 5, "op" to op,
            "current" to true, "position" to position, "reportedAt" to now, "stepsCm" to steps))!!

    private fun assertPose(along: Float, across: Float, heading: Float, trip: TripProgress) {
        val pose = tripPose(trip)!!
        assertEquals("along", along, pose.along, 0.01f)
        assertEquals("across", across, pose.across, 0.06f)
        assertEquals("heading", heading, pose.heading, 0.01f)
    }

    @Test
    fun theOutboundTripLeavesTheBaseWallDrivesTheHallwayAndBacksIntoTheOtherWall() {
        assertPose(0f, 0f, 90f, trip("OF", 0, "S", 0))
        assertPose(0f, 0.5f, 0f, trip("OF", 1, "L", 13))
        assertPose(0.5f, 0.5f, 0f, trip("OF", 2, "H", 497))
        assertPose(1f, 0.5f, -90f, trip("OF", 3, "L", 981))
        assertPose(1f, 0.76f, -90f, trip("OF", 4, "K", 991))
    }

    @Test
    fun theReturnIsTheOutboundTripTurnedHalfRound() {
        assertPose(1f, 1f, -90f, trip("RF", 0, "S", 0))
        assertPose(0.5f, 0.5f, -180f, trip("RF", 2, "H", 497))
        assertPose(0f, 0.24f, -270f, trip("RF", 4, "K", 991))
    }

    @Test
    fun goingBackDrivesForwardWithItsNoseTowardWhereItStarted() {
        assertPose(1f, 0.76f, -90f, trip("OB", 4, "K", 991))
        assertPose(0.5f, 0.5f, -180f, trip("OB", 2, "H", 497))
        assertPose(0f, 0.25f, -90f, trip("OB", 0, "S", 6))
    }

    @Test
    fun whatIsLeftCountsDownInTheDirectionOfTravel() {
        assertEquals(4322, trip("OF", 0, "S", 0).leftCm)
        assertEquals(2174, trip("RF", 2, "H", 497).leftCm)
        assertEquals(2148, trip("OB", 2, "H", 497).leftCm)
        // Like the last logged trips: about 24 s to leave, turn twice and park, the hallway between.
        assertEquals(117, trip("OF", 0, "S", 0).secondsLeft)
        assertTrue(trip("OF", 2, "H", 900).secondsLeft!! < trip("OF", 2, "H", 100).secondsLeft!!)
        assertEquals(6, trip("OF", 4, "K", 999).secondsLeft)
        assertNull(trip("OF", 2, "H", null).leftCm)
    }

    @Test
    fun aRobotThatDoesNotSendItsLengthsUsesTheKnownRoute() {
        for (steps in listOf(null, "56", listOf(1, 2), listOf(56, 0, -3, 0, 82), listOf(0, 0, 0, 0, 0))) {
            assertEquals(4322, trip("OF", 0, "S", 0, steps).leftCm)
        }
        assertEquals(600, trip("OF", 0, "S", 0, listOf(100, 0, 400, 0, 100)).leftCm)
    }
}
