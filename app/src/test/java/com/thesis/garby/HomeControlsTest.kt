package com.thesis.garby

import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.OperatorCommand
import com.thesis.garby.realtime.OperatorCommandStatus
import com.thesis.garby.realtime.OperatorStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home's STOP and power buttons (owner, 2026-12-24): each is ready or says why not. */
class HomeControlsTest {
    private val now = 1_766_500_000_000L
    private val stopped = OperatorStatus(updatedAtMs = now, supported = true, connected = true, emergencyStopped = true,
        canContinue = true, canReverse = true, canRelease = true, canConfigure = true, canPowerPi = true, bootStart = true)

    private fun controls(status: OperatorStatus?, command: OperatorCommand? = null, sending: OperatorAction? = null) =
        homeControls(OperatorUiState(status = status, statusLoaded = true, command = command, sending = sending,
            nowMs = now, online = true, cloudConnected = true))

    @Test
    fun aConfirmedStopOpensEveryChoice() {
        val blocked = controls(stopped).blocked
        assertEquals(HOME_REQUESTS.toSet(), blocked.keys)
        for (action in HOME_REQUESTS) assertNull(action.name, blocked[action])
        // Without the STOP each says what to do first.
        for ((action, reason) in controls(stopped.copy(emergencyStopped = false, canContinue = false,
            canReverse = false, canRelease = false, canPowerPi = false)).blocked) {
            assertTrue(action.name, !reason.isNullOrBlank())
        }
        for (reason in controls(null).blocked.values) assertNotNull(reason)
    }

    @Test
    fun aRestartThatDoesNotComeBackIsNotOfferedOnHome() {
        val blocked = controls(stopped.copy(bootStart = false)).blocked
        assertTrue(blocked[OperatorAction.PiReboot].orEmpty().contains("supervisor"))
        assertNull(blocked[OperatorAction.PiShutdown])
    }

    @Test
    fun theAnswerShowsForTwoMinutesUnderItsOwnButtons() {
        fun failed(action: OperatorAction, ageMs: Long) = OperatorCommand(requestId = "r1", requestedAtMs = now - ageMs,
            requestedBy = "phone", action = action.wire, status = OperatorCommandStatus.Failed, reason = null)
        val recent = controls(stopped, failed(OperatorAction.Continue, 5_000L))
        assertEquals(OperatorAction.Continue, recent.last)
        assertNotNull(recent.outcome)
        assertNull(controls(stopped, failed(OperatorAction.Continue, 121_000L)).outcome)
        // A developer request belongs to the Developer tab.
        assertNull(controls(stopped, failed(OperatorAction.DevTestF, 5_000L)).last)
        // While the next one is on its way the old answer is gone.
        assertNull(controls(stopped, failed(OperatorAction.Continue, 5_000L), OperatorAction.Reverse).outcome)
    }
}
