package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThresholdsTest {

    @Test
    fun binDistanceRequiresAPositiveEchoInRange() {
        assertFalse(isUsableBinDistance(Float.NaN))
        assertFalse(isUsableBinDistance(0f))
        assertFalse(isUsableBinDistance(999f))
        assertTrue(isUsableBinDistance(40f))
        assertEquals(90f, ExecutorThresholds.BIN_FULL_DISTANCE_CM)
    }

    @Test
    fun loadLevelsUseTheFourKilogramTrigger() {
        assertEquals(LoadLevel.Light, loadLevel(2.99f))
        assertEquals(LoadLevel.Filling, loadLevel(3.0f))
        assertEquals(LoadLevel.Filling, loadLevel(3.99f))
        assertEquals(LoadLevel.AtTrigger, loadLevel(4.0f))
        assertEquals(LoadLevel.AtTrigger, loadLevel(20.0f))
        assertEquals(LoadLevel.OutOfRange, loadLevel(20.01f))
        assertNull(loadLevel(-1f))
        assertEquals(4.0f, ExecutorThresholds.LOAD_TRIGGER_KG)
    }
}
