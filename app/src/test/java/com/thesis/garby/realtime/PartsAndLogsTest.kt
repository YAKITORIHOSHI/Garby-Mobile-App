package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Activity tab's general status and the Logs tab (owner, 2026-11-19). */
class PartsAndLogsTest {
    private val now = 1_800_000_000_000L

    private fun part(state: String, detail: String) = mapOf("state" to state, "detail" to detail)

    private val wireParts = mapOf(
        "pi" to mapOf(
            "lidar" to part("fault", "Not connected: plug in its USB cable and power"),
            "sensors" to part("ok", "Level and gas readings arriving")
        ),
        "mcu" to mapOf(
            "link" to part("ok", "Bluetooth link up"),
            "sim" to part("caution", "Starting"),
            "mpu" to part("ok", "Heading valid and reaching the executor"),
            "motors" to part("ok", "Step outputs ready (no driver feedback is wired)"),
            "loadCell" to part("unknown", "No recent report from the executor")
        )
    )

    @Test
    fun partsKeepThePisStatesAndWords() {
        val parts = parseParts(wireParts)!!
        assertEquals(HealthLevel.Fault, parts.lidar.level)
        assertTrue(parts.lidar.detail.startsWith("Not connected"))
        assertEquals(HealthLevel.Ok, parts.sensors.level)
        assertEquals(HealthLevel.Caution, parts.sim.level)
        assertEquals(HealthLevel.Unknown, parts.loadCell.level)
        assertEquals(HealthLevel.Fault, worstLevel(listOf(parts.lidar.level, parts.sensors.level)))
        assertEquals(HealthLevel.Caution,
            worstLevel(listOf(parts.sim.level, parts.mpu.level, parts.motors.level)))
    }

    @Test
    fun oldPiSoftwareAndMalformedPartsAreNotReportedNeverOk() {
        assertNull(parseParts(null))
        val parts = parseParts(mapOf("pi" to mapOf("lidar" to part("great", "Scanning"))))!!
        assertEquals(HealthLevel.Unknown, parts.lidar.level)    // unknown state word
        assertEquals(HealthLevel.Unknown, parts.sim.level)      // missing entirely
        assertEquals("Not reported", parts.sim.detail)
        assertEquals(HealthLevel.Unknown, parsePart(mapOf("state" to "ok")).level)  // no words
    }

    @Test
    fun aStaleMirrorShowsLastKnownWordsAsUnknown() {
        val status = OperatorStatus(updatedAtMs = now - OperatorLimits.STATUS_STALE_AFTER_MS - 1,
            parts = parseParts(wireParts))
        val general = resolveGeneralStatus(status, loaded = true, nowMs = now)
        assertFalse(general.piFresh)
        assertEquals(HealthLevel.Unknown, general.parts!!.sensors.level)
        assertEquals("Last known: Level and gas readings arriving", general.parts.sensors.detail)
        val fresh = resolveGeneralStatus(status.copy(updatedAtMs = now - 1_000L), true, now)
        assertTrue(fresh.piFresh)
        assertEquals(HealthLevel.Ok, fresh.parts!!.sensors.level)
        assertFalse(resolveGeneralStatus(null, true, now).reported)
    }

    @Test
    fun logSlotsAreOrderedBySequenceWhicheverShapeTheDatabaseReturns() {
        fun line(seq: Int, level: String) = mapOf("seq" to seq.toLong(), "level" to level, "text" to "line $seq")
        // A ring: slot 0 holds the newest line after a wrap.
        val asMap = mapOf("0" to line(200, "E"), "198" to line(198, "I"), "199" to line(199, "W"))
        assertEquals(listOf(198L, 199L, 200L), parseLogLines(asMap).map { it.seq })
        val asList = listOf(line(3, "I"), null, line(1, "W"), "junk", mapOf("seq" to 9L))
        val lines = parseLogLines(asList)
        assertEquals(listOf(1L, 3L), lines.map { it.seq })
        assertEquals(LogLevel.Warning, lines.first().level)
        assertTrue(parseLogLines(null).isEmpty())
    }

    @Test
    fun filtersKeepWarningsAndErrors() {
        assertTrue(LogFilter.All.accepts(LogLevel.Info))
        assertFalse(LogFilter.Warnings.accepts(LogLevel.Info))
        assertTrue(LogFilter.Warnings.accepts(LogLevel.Error))
        assertFalse(LogFilter.Errors.accepts(LogLevel.Warning))
    }

    private fun lines(vararg seqs: Long) = seqs.map { LogLine(it, LogLevel.Info, "line $it") }

    @Test
    fun clearHidesWhatWasReceivedAndShowsNewLines() {
        val run = 1_700_000_000_000L
        val mark = clearMarkFor(lines(5, 6, 7), run)
        assertEquals(LogClearMark(run, 7), mark)
        assertTrue(linesAfterClear(lines(5, 6, 7), mark, run).isEmpty())
        assertEquals(listOf(8L, 9L), linesAfterClear(lines(6, 7, 8, 9), mark, run).map { it.seq })
        assertNull(clearMarkFor(emptyList(), run))
        assertEquals(3, linesAfterClear(lines(1, 2, 3), null, run).size)
    }

    @Test
    fun aRestartedPiNumbersFromOneSoAnOldClearHidesNothing() {
        val mark = LogClearMark(piStartedAtMs = 1_000L, seq = 150)
        // The mirror already names the new run: its lines 1..180 are all new.
        assertEquals(180, linesAfterClear((1L..180L).map { LogLine(it, LogLevel.Info, "") }, mark, 2_000L).size)
        // The mirror still names the old run, but the numbers fell below the mark.
        assertEquals(3, linesAfterClear(lines(1, 2, 3), mark, 1_000L).size)
        // Unknown start times fall back to the numbers alone.
        assertEquals(listOf(151L), linesAfterClear(lines(150, 151), mark, 0L).map { it.seq })
        assertEquals(listOf(151L), linesAfterClear(lines(150, 151), mark.copy(piStartedAtMs = 0L), 2_000L).map { it.seq })
    }

    @Test
    fun copyGivesTheShownLinesOldestFirst() {
        val shown = listOf(LogLine(1, LogLevel.Info, "a"), LogLine(2, LogLevel.Error, "b"))
        assertEquals("a\nb", logClipboardText(shown))
        assertEquals("", logClipboardText(emptyList()))
    }
}
