package com.thesis.garby.firestore

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginDayTest {
    private val zone = ZoneId.of("Asia/Manila")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun aLoginEndsAtTheNextFiveInTheMorning() {
        assertEquals(at("2026-12-25T05:00:00"), loginEndsAtMs(at("2026-12-24T07:30:00"), zone))
        assertEquals(at("2026-12-25T05:00:00"), loginEndsAtMs(at("2026-12-24T05:00:00"), zone))
        assertEquals(at("2026-12-25T05:00:00"), loginEndsAtMs(at("2026-12-24T23:59:59"), zone))
        // After midnight the same morning's five o'clock still comes first.
        assertEquals(at("2026-12-24T05:00:00"), loginEndsAtMs(at("2026-12-24T04:59:59"), zone))
    }

    @Test
    fun theLoginHoldsUntilThenAndNotAfter() {
        val login = at("2026-12-24T07:30:00")
        assertTrue(loginIsValid(login, login, zone))
        assertTrue(loginIsValid(login, at("2026-12-25T04:59:59"), zone))
        assertFalse(loginIsValid(login, at("2026-12-25T05:00:00"), zone))
        assertFalse(loginIsValid(login, at("2026-12-28T12:00:00"), zone))
    }

    @Test
    fun noLoginOrAClockSetBackIsNotALogin() {
        val login = at("2026-12-24T07:30:00")
        assertFalse(loginIsValid(0L, login, zone))
        assertTrue(loginIsValid(login, login - 5_000L, zone))  // a small clock correction
        assertFalse(loginIsValid(login, at("2026-12-23T12:00:00"), zone))
    }
}
