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
import java.util.Locale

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
    fun fillThresholdIncludesFortyCentimetresAndRequiresAFreshUsableEcho() {
        val atThreshold = liveState().copy(level = reading(40f))
        assertEquals(SectionIndicator("Time to empty the bin", Severity.Elevated), binIndicator(atThreshold))
        for (noFill in listOf(
            atThreshold.copy(level = reading(40.01f)),
            atThreshold.copy(level = reading(0f)),
            atThreshold.copy(level = reading(999f, noEcho = true)),
            atThreshold.copy(level = reading(39f, stale = true)),
            atThreshold.copy(level = reading(39f, ageMs = 91_000L)),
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
    fun triggersSayWhatIsLeftUntilTheRobotsLimit() {
        fun bin(level: Float, weight: Float) =
            binTriggers(liveState().copy(level = reading(level), weight = reading(weight)), Locale.ENGLISH)
        assertEquals(listOf("43 cm", "3.2 kg"), bin(43f, 3.2f).map { it.shown })
        assertEquals(listOf("3 cm more trash until the bin counts as full", "0.8 kg more until the bin counts as full"),
            bin(43f, 3.2f).map { it.left })
        assertEquals(listOf("Less than 1 cm more trash until the bin counts as full",
            "Less than 0.1 kg more until the bin counts as full"), bin(40.4f, 3.97f).map { it.left })
        assertEquals(List(2) { "Limit reached: the bin counts as full" }, bin(40f, 4f).map { it.left })
        assertEquals(Severity.High, bin(43f, 20.01f).last().severity)
        // The owner's screenshot of 2026-12-31 said "Full" here, at the 90 cm limit of December 3.
        assertEquals("Has room" to Severity.Normal, bin(66f, 0f).first().let { it.word to it.severity })
        // Farther than the bin is deep: not a bin with room (owner's room, 2026-12-31: 60 to 138 cm by turns).
        assertEquals("Has room", bin(110f, 0f).first().word)
        assertEquals("Check the bin" to Severity.Elevated, bin(110.1f, 0f).first().let { it.word to it.severity })
        assertEquals("Check the bin and its lid", binIndicator(liveState().copy(level = reading(129f), weight = reading(1f))).label)

        val gas = gasTriggers(liveState().copy(mq4 = reading(250f), mq137 = reading(450f), mq135 = reading(700f)), Locale.ENGLISH)
        assertEquals(listOf("150 more until it counts as raised", "Raised. 250 more until the alarm", "Alarm limit reached"),
            gas.map { it.left })
        assertEquals(listOf(Severity.Normal, Severity.Elevated, Severity.High), gas.map { it.severity })
        assertEquals("Raised at 500, alarm at 700", gas.last().rule)
        assertEquals("2 of 3 raised. Nearest to the alarm: Air quality, 700.", gasSummary(gas))
    }

    @Test
    fun aTriggerNeverShowsAnOldReadingAsLive() {
        val old = liveState().copy(level = reading(999f, noEcho = true), mq4 = SensorReadingUiState(isLoading = false),
            weight = reading(0f, ageMs = 26 * 86_400_000L, stale = true))
        val (level, weight) = binTriggers(old, Locale.ENGLISH)
        assertEquals("The sensor sees nothing. Is the bin full to the top, out of its place or its lid open?", level.left)
        assertEquals("—" to "No reading now. Last: 0.0 kg, 26 d ago", weight.shown to weight.left)
        assertEquals("No reading now", gasTriggers(old, Locale.ENGLISH).first().left)
        for (trigger in listOf(level, weight, gasTriggers(old, Locale.ENGLISH).first())) {
            assertNull(trigger.value)
            assertNull(trigger.severity)
        }
        assertEquals("No gas sensor reports now.", gasSummary(gasTriggers(old, Locale.ENGLISH).take(1)))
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
