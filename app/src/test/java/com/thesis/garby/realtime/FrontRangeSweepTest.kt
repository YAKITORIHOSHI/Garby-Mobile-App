package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontRangeSweepTest {
    private val frame = mapOf(
        "v" to 1L, "id" to "0123abcd", "at" to 100600L, "bin" to 16L,
        "p" to listOf(listOf(0L, 564L, 300L), listOf(8L, 0L, 200L), listOf(16L, -1L, 0L))
    )

    @Test
    fun decodesPiFrameInRightToLeftOrderAndKeepsMissingDistinct() {
        val scan = checkNotNull(decodeFrontRangeSweep(frame))
        assertEquals("0123abcd", scan.sessionId)
        assertEquals(listOf(-64, 0, 64), scan.points.map { it.bearingDeg })
        assertEquals(listOf(564, 0, -1), scan.points.map { it.mm })
        assertEquals(64, scan.latest.bearingDeg)
        assertEquals(1_300L, scan.pointAgeMs(scan.points.first(), 101600L))
        assertTrue(scan.isFresh(101849L))
        assertFalse(scan.isFresh(101850L))
        assertFalse(scan.isFresh(100099L))
    }

    @Test
    fun rejectsMalformedRowsAndRequiresTheLatestBearing() {
        assertNull(decodeFrontRangeSweep(frame + ("v" to 2L)))
        assertNull(decodeFrontRangeSweep(frame + ("id" to "ABCDEF12")))
        assertNull(decodeFrontRangeSweep(frame + ("bin" to 9L)))
        for (rows in listOf(
            listOf(listOf(16L, 4001L, 0L)),
            listOf(listOf(16L, 50.5, 0L)),
            listOf(listOf(16L, -1L, 2L)),
            listOf(listOf(16L, -1L, 0L), listOf(16L, 725L, 10L)),
            listOf(listOf(16L, 123L, 0L), listOf(8L, 0L, 4001L))
        )) {
            assertNull(decodeFrontRangeSweep(frame + ("p" to rows)))
        }
    }

    @Test
    fun decodesDetailedProfileAndFallsBackToOlderBearings() {
        val profile = mapOf("at" to 100650L, "bin" to 17L,
            "p" to listOf(listOf(17L, 515L, 0L), listOf(16L, 750L, 60L), listOf(15L, 0L, 100L)))
        val scan = checkNotNull(decodeFrontRangeSweep(frame + ("profile" to profile)))
        assertEquals(4, scan.stepDeg)
        assertEquals(listOf(-4, 0, 4), scan.points.map { it.bearingDeg })
        assertEquals(4, scan.latest.bearingDeg)
        assertEquals(100650L, scan.atMs)
        val fallback = checkNotNull(decodeFrontRangeSweep(frame + ("profile" to (profile + ("bin" to 33L)))))
        assertEquals(8, fallback.stepDeg)
        assertEquals(64, fallback.latest.bearingDeg)
    }

    @Test
    fun contoursFollowFreshSurfacesAndBreakAtClearGapsAndDepthChanges() {
        val profile = mapOf("at" to 100650L, "bin" to 18L, "p" to listOf(
            listOf(5L, 1890L, 3990L), listOf(6L, 1890L, 3940L), // expired endpoint
            listOf(10L, 1190L, 350L), listOf(11L, 1180L, 300L), // background wall
            listOf(12L, 515L, 250L), listOf(13L, 505L, 210L),   // chair at a different depth
            listOf(14L, 0L, 175L), listOf(15L, 525L, 140L),     // no return
            listOf(17L, 530L, 100L), listOf(18L, 533L, 0L),     // missing 16
            listOf(19L, 532L, 350L)                            // older sweep
        ))
        val scan = checkNotNull(decodeFrontRangeSweep(mapOf("v" to 1L, "id" to "0123abcd", "profile" to profile)))
        val segments = scan.surfaceSegments(100670L).map { (right, left) -> right.bearingDeg to left.bearingDeg }
        assertEquals(listOf(-24 to -20, -16 to -12, 4 to 8), segments)
        assertTrue(scan.surfaceSegments(101900L).isEmpty())
    }

    @Test
    fun sweepNeedsAStoppedIdleRobotAndConfirmedControlsWithoutRequiringLidar() {
        val now = 100600L
        val ready = OperatorStatus(updatedAtMs = now, supported = true, connected = true,
            emergencyStopped = true, ultrasonicEnabled = true, canConfigure = true, robotState = "IDLE")
        fun blocked(status: OperatorStatus, busy: Boolean = false) =
            frontRangeSweepBlockReason(status, now, online = true, cloudConnected = true, busy = busy)

        assertNull(blocked(ready))
        assertNotNull(blocked(ready.copy(emergencyStopped = null)))
        // Released, GARBY is ready to run: no sweep (owner, 2026-12-03).
        assertEquals("Press the red STOP first: the sweep runs only while GARBY is stopped.",
            blocked(ready.copy(emergencyStopped = false)))
        assertNotNull(blocked(ready.copy(ultrasonicEnabled = false)))
        assertNotNull(blocked(ready.copy(robotState = "TESTING")))
        assertNotNull(blocked(ready.copy(connected = false)))
        assertNotNull(blocked(ready, busy = true))
    }
}
