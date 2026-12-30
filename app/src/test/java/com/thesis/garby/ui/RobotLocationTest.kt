package com.thesis.garby.ui

import com.thesis.garby.realtime.RobotLocation
import org.junit.Assert.*
import org.junit.Test

class RobotLocationTest {
    @Test
    fun absentOrUnknownLocationCannotBecomePointA() {
        assertNull(RobotLocation.fromWire(null))
        assertEquals(RobotLocation.Unknown, RobotLocation.fromWire("OTHER"))
        assertEquals(RobotLocation.PointA, RobotLocation.fromWire("POINT_A"))
        assertEquals(RobotLocation.PointB, RobotLocation.fromWire("POINT_B"))
        assertEquals(RobotLocation.InTransit, RobotLocation.fromWire("IN_TRANSIT"))
    }
}
