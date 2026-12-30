package com.thesis.garby

import com.thesis.garby.update.UpdateState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one line on the start page (owner, 2026-12-24): what stops the person comes first. */
class StartStatusTest {
    private fun status(
        update: UpdateState = UpdateState.Done,
        loggedIn: Boolean = false,
        signingIn: Boolean = false,
        error: String? = null,
        internet: Boolean = true
    ) = startStatus(loggedIn, signingIn, error, internet, update)

    @Test
    fun thePageGoesFromTheCheckToTheLoginToTheApp() {
        assertEquals(StartStatusKind.Working, status(UpdateState.Checking).kind)
        assertEquals(40, status(UpdateState.Downloading(40)).percent)
        assertTrue(status(UpdateState.Ready(File("new.apk"))).text.contains("Install"))
        assertTrue(status().text.contains("Start Garby"))
        assertTrue(status(signingIn = true).text.contains("Connecting"))
        assertTrue(status(loggedIn = true).text.contains("Opening"))
    }

    @Test
    fun whatStopsThePersonIsSaidFirst() {
        assertEquals(StartStatusKind.Offline, status(UpdateState.Checking, internet = false).kind)
        assertEquals("No login", status(UpdateState.Checking, error = "No login").text)
        assertEquals("Ask the supervisor", status(UpdateState.Refused("Ask the supervisor"), loggedIn = true).text)
        // An earlier login problem does not hide that the new version waits for a press.
        assertEquals(StartStatusKind.Fine, status(UpdateState.Ready(File("new.apk")), error = "No login").kind)
    }
}
