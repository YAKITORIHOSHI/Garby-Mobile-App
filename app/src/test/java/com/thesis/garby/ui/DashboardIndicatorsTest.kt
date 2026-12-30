package com.thesis.garby.ui

import com.thesis.garby.realtime.ConnectionState
import com.thesis.garby.realtime.DeviceUiState
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.SensorReading
import com.thesis.garby.realtime.SensorReadingUiState
import com.thesis.garby.realtime.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardIndicatorsTest {
    private val now = 1_800_000_000_000L

    private fun reading(value: Float, ageMs: Long = 0L, stale: Boolean = false, noEcho: Boolean = false) = SensorReadingUiState(
        reading = SensorReading(value, "", "", now - ageMs, noEcho = noEcho),
        isLoading = false,
        isStale = stale
    )

    private fun liveState() = DeviceUiState(
        connection = ConnectionState.Connected,
        weight = reading(2f),
        level = reading(105f),
        mq135 = reading(100f),
        mq137 = reading(100f),
        mq4 = reading(100f),
        nowMs = now
    )

    @Test
    fun completeFreshReadingsAreRequiredForAPositiveSummary() {
        val state = liveState()
        assertEquals(Severity.Normal, binIndicator(state).severity)
        assertEquals(Severity.Normal, airIndicator(state).severity)
        assertNotEquals(Severity.Normal, binIndicator(state.copy(level = reading(999f))).severity)
        assertNotEquals(Severity.Normal, airIndicator(state.copy(mq4 = reading(-1f))).severity)
    }

    @Test
    fun binNoEchoRequiresAnExplicitFreshReport() {
        val state = liveState()
        val noEcho = state.copy(level = reading(999f, noEcho = true))
        assertEquals(SectionIndicator("The level cannot be seen now", Severity.Elevated), binIndicator(noEcho))
        assertNotEquals("The level cannot be seen now", binIndicator(state.copy(level = reading(999f))).label)
        assertNotEquals("The level cannot be seen now", binIndicator(noEcho.copy(nowMs = now + 91_000L)).label)
        assertNotEquals("The level cannot be seen now", binIndicator(noEcho.copy(internetAvailable = false)).label)
        assertEquals("Time to empty the bin", binIndicator(noEcho.copy(level = reading(3f))).label)
    }

    @Test
    fun garbysOwnAlarmIsShownWhileItReports() {
        fun alarmed(alarm: String?, ageMs: Long = 0L, connected: Boolean = true) = liveState().copy(
            operator = OperatorStatus(updatedAtMs = now - ageMs, connected = connected, alarm = alarm))
        assertEquals("The bin has room", binIndicator(alarmed("")).label)
        assertEquals("No gas alarm", airIndicator(alarmed(null)).label)
        assertEquals("Time to empty the bin", binIndicator(alarmed("weight,gas")).label)
        assertEquals("Time to empty the bin", binIndicator(alarmed("bin level")).label)
        assertEquals(SectionIndicator("Strong gas near the bin", Severity.High), airIndicator(alarmed("bin level,gas")))
        assertEquals("No gas alarm", airIndicator(alarmed("gas", ageMs = 60_000L)).label)
        assertEquals("No gas alarm", airIndicator(alarmed("gas", connected = false)).label)
    }

    @Test
    fun aStaleGasReadingIsExcludedFromTheLiveCount() {
        val state = liveState().copy(mq4 = reading(900f, stale = true))
        val indicator = airIndicator(state)
        assertEquals("2 of 3 gas sensors work", indicator.label)
        assertEquals(Severity.Elevated, indicator.severity)
    }

    @Test
    fun anElevatedGasReadingDoesNotCreateAValidatedAlarm() {
        val state = liveState().copy(mq4 = reading(700f), mq137 = reading(-1f))
        assertEquals(SectionIndicator("2 of 3 gas sensors work", Severity.Elevated), airIndicator(state))
    }

    @Test
    fun fillThresholdIncludesNinetyCentimetresAndRequiresAFreshUsableEcho() {
        val atThreshold = liveState().copy(level = reading(90f))
        assertEquals(SectionIndicator("Time to empty the bin", Severity.Elevated), binIndicator(atThreshold))
        for (noFill in listOf(
            atThreshold.copy(level = reading(90.01f)),
            atThreshold.copy(level = reading(0f)),
            atThreshold.copy(level = reading(999f, noEcho = true)),
            atThreshold.copy(level = reading(89f, stale = true)),
            atThreshold.copy(level = reading(89f, ageMs = 91_000L)),
            atThreshold.copy(connection = ConnectionState.Disconnected)
        )) {
            assertNotEquals("Time to empty the bin", binIndicator(noFill).label)
        }
    }

    @Test
    fun dispatchWeightIsDistinctFromAnInvalidReading() {
        val indicator = binIndicator(liveState().copy(weight = reading(4f)))
        assertEquals("Time to empty the bin", indicator.label)
        assertEquals(Severity.Elevated, indicator.severity)
        assertEquals("The scale needs a check", binIndicator(liveState().copy(weight = reading(20.01f))).label)
    }

    @Test
    fun offlineAndDisconnectedSnapshotsCannotLookLive() {
        val state = liveState()
        for (offline in listOf(
            state.copy(internetAvailable = false),
            state.copy(connection = ConnectionState.Disconnected)
        )) {
            assertEquals("Old information", binIndicator(offline).label)
            assertNull(airIndicator(offline).severity)
        }
    }

    @Test
    fun timestampExpiryIsCheckedEvenBeforeTheNextFreshnessUpdate() {
        val state = liveState().copy(
            weight = reading(4f, ageMs = 91_000L),
            level = reading(30f, ageMs = -31_000L)
        )
        assertEquals(SectionIndicatorKind.Stale, binIndicator(state).kind)
    }

    @Test
    fun unavailableAndNonFiniteValuesNeverCountAsLive() {
        val state = liveState().copy(weight = reading(Float.NaN), level = reading(999f))
        assertEquals(SectionIndicatorKind.Unavailable, binIndicator(state).kind)
        val air = state.copy(mq135 = reading(Float.POSITIVE_INFINITY), mq137 = reading(-1f), mq4 = reading(-1f))
        assertEquals(SectionIndicatorKind.Unavailable, airIndicator(air).kind)
    }

    @Test
    fun loadingIsDistinctFromUnavailable() {
        assertEquals(SectionIndicatorKind.Loading, airIndicator(DeviceUiState(nowMs = now)).kind)
        val missing = SensorReadingUiState(isLoading = false)
        assertEquals(SectionIndicatorKind.Unavailable, binIndicator(liveState().copy(weight = missing, level = missing)).kind)
    }

    @Test
    fun systemIssuesTakePriorityAndUnknownHealthCannotProduceAnAllClear() {
        assertEquals(
            SectionIndicator("1 issue", Severity.Danger),
            systemSectionIndicator(listOf(HealthLevel.Fault, HealthLevel.Caution, HealthLevel.Unknown))
        )
        assertEquals(
            SectionIndicator("1 to check", Severity.Elevated),
            systemSectionIndicator(listOf(HealthLevel.Caution, HealthLevel.Unknown))
        )
        assertEquals(SectionIndicator("1/2 healthy"), systemSectionIndicator(listOf(HealthLevel.Ok, HealthLevel.Unknown)))
        assertEquals(
            SectionIndicator("2/2 healthy", Severity.Normal),
            systemSectionIndicator(listOf(HealthLevel.Ok, HealthLevel.Ok))
        )
    }
}
