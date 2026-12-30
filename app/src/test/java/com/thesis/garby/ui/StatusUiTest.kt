package com.thesis.garby.ui

import com.thesis.garby.realtime.GeneralStatus
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.PartStatus
import com.thesis.garby.realtime.RobotParts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** "Is GARBY OK?": the first sentence of the Status tab. */
class StatusUiTest {
    private fun parts(vararg levels: HealthLevel): RobotParts {
        val all = List(7) { PartStatus(levels.getOrElse(it) { HealthLevel.Ok }, "") }
        return RobotParts(all[0], all[1], all[2], all[3], all[4], all[5], all[6])
    }

    private fun verdict(parts: RobotParts?, fresh: Boolean = true) =
        garbyVerdict(GeneralStatus(loaded = true, reported = true, piFresh = fresh, parts = parts)).short

    private val Verdict.short get() = title to level

    @Test
    fun theWorstPartDecides() {
        assertEquals("Everything works" to HealthLevel.Ok, verdict(parts()))
        assertEquals("One part needs a look" to HealthLevel.Caution, verdict(parts(HealthLevel.Caution)))
        assertEquals("One part does not work" to HealthLevel.Fault,
            verdict(parts(HealthLevel.Caution, HealthLevel.Fault, HealthLevel.Unknown)))
        assertEquals("2 parts do not work" to HealthLevel.Fault,
            verdict(parts(HealthLevel.Fault, HealthLevel.Fault)))
    }

    @Test
    fun missingTextMessagesAreNoReasonToRestartGarby() {
        val searching = PartStatus(HealthLevel.Caution, "Searching for the network")
        val simOnly = garbyVerdict(GeneralStatus(loaded = true, reported = true, piFresh = true,
            parts = parts().copy(sim = searching)))
        assertEquals("GARBY can work", simOnly.title)
        assertFalse(simOnly.advice.contains("power"))
        assertEquals("2 parts need a look" to HealthLevel.Caution, verdict(parts().copy(sim = searching, mpu = searching)))
    }

    @Test
    fun noNewsIsNotAFault() {
        assertEquals("Checking…" to HealthLevel.Unknown, garbyVerdict(GeneralStatus()).short)
        assertEquals("GARBY is not reporting" to HealthLevel.Unknown, verdict(parts(HealthLevel.Fault), fresh = false))
        assertEquals("GARBY is reporting" to HealthLevel.Ok, verdict(null))
    }
}
