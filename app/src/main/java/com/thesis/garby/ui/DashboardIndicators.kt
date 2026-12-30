package com.thesis.garby.ui

import com.thesis.garby.realtime.DeviceUiState
import com.thesis.garby.realtime.ExecutorThresholds
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.LoadLevel
import com.thesis.garby.realtime.SensorKey
import com.thesis.garby.realtime.SensorReading
import com.thesis.garby.realtime.SensorReadingUiState
import com.thesis.garby.realtime.Severity
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.isFreshTimestamp
import com.thesis.garby.realtime.isUsableBinDistance
import com.thesis.garby.realtime.loadLevel
import java.util.Locale

/** A display summary only. It never participates in dispatch or return readiness. */
data class SectionIndicator(
    val label: String,
    val severity: Severity? = null,
    val kind: SectionIndicatorKind = SectionIndicatorKind.Summary
)

/** Keeps the status symbol independent of its displayed wording. */
enum class SectionIndicatorKind { Summary, Loading, Stale, Unavailable }

/** What the bin card says first (owner, 2026-12-24: plain words for the janitors). */
fun binIndicator(state: DeviceUiState): SectionIndicator {
    val readings = listOf(state.weight, state.level)
    val values = listOf(
        state.weight.liveValue(state) { it >= 0f },
        state.level.liveValue(state, ::isUsableBinDistance)
    )
    val load = values[0]?.let(::loadLevel)
    val alarm = state.alarmCauses()
    return when {
        state.isAtBinFillThreshold() || "bin level" in alarm || "weight" in alarm || load == LoadLevel.AtTrigger ->
            SectionIndicator("Time to empty the bin", Severity.Elevated)
        load == LoadLevel.OutOfRange -> SectionIndicator("The scale needs a check", Severity.High)
        load == LoadLevel.Filling -> SectionIndicator("The bin is getting heavy", Severity.Elevated)
        state.hasFreshBinNoEcho() -> SectionIndicator("The level cannot be seen now", Severity.Elevated)
        isDeeperThanBin(values[1]) -> SectionIndicator("Check the bin and its lid", Severity.Elevated)
        else -> readingAvailability(readings, values, state, "The bin has room",
            "One bin sensor gives no reading")
    }
}

/** An echo from below the bin's floor: the bin is not under the sensor, or its lid is open. */
private fun isDeeperThanBin(level: Float?): Boolean = level != null && level > ExecutorThresholds.BIN_DEPTH_CM * 1.1f

internal fun DeviceUiState.hasFreshBinNoEcho(): Boolean = level.freshReading(this)?.noEcho == true

internal fun DeviceUiState.isAtBinFillThreshold(): Boolean = level.freshReading(this)?.let { echo ->
    !echo.noEcho && isUsableBinDistance(echo.value) && echo.value <= ExecutorThresholds.BIN_FULL_DISTANCE_CM
} == true

/** GARBY's own gas alarm decides; the readings only show that its sensors work. It never says "safe". */
fun airIndicator(state: DeviceUiState): SectionIndicator {
    val readings = listOf(state.mq135, state.mq137, state.mq4)
    val values = readings.map { it.liveValue(state) { value -> value >= 0f } }
    if ("gas" in state.alarmCauses()) return SectionIndicator("Strong gas near the bin", Severity.High)
    return readingAvailability(readings, values, state, "No gas alarm",
        "${values.count { it != null }} of 3 gas sensors work")
}

/** One sensor against the limit GARBY itself uses (owner, 2026-12-31: the plain cards said too little). */
data class TriggerUi(
    val name: String,
    /** Null without a live reading. */
    val value: Float?,
    val shown: String,
    /** How it is, in a word or two. */
    val word: String,
    val left: String,
    val rule: String,
    val severity: Severity?,
    /** Where each colour ends; the last one ends the scale. */
    val scale: List<Pair<Float, Severity>>
)

fun binTriggers(state: DeviceUiState, locale: Locale): List<TriggerUi> {
    val full = ExecutorThresholds.BIN_FULL_DISTANCE_CM
    val heavy = ExecutorThresholds.LOAD_TRIGGER_KG
    val cm = { value: Float -> "${formatDecimal(value, 0, locale)} cm" }
    val kg = { value: Float -> "${formatDecimal(value, 1, locale)} kg" }
    val weighed = { value: Float -> loadLevel(value) != null }
    val level = state.level.liveValue(state, ::isUsableBinDistance)
    val weight = state.weight.liveValue(state, weighed)
    val load = weight?.let(::loadLevel)
    val deeper = isDeeperThanBin(level)
    return listOf(
        TriggerUi(
            "Room above the trash", level, level?.let(cm) ?: "—",
            word = when {
                state.hasFreshBinNoEcho() -> "Not seen"
                level == null -> "No reading"
                level <= full -> "Full"
                deeper -> "Check the bin"
                else -> "Has room"
            },
            left = when {
                state.hasFreshBinNoEcho() -> "The sensor sees nothing. Is the bin full to the top, out of its place or its lid open?"
                level == null -> state.level.missing(state, ::isUsableBinDistance, cm)
                deeper -> "Deeper than the bin: is its lid closed and the bin in its place?"
                level <= full -> "Limit reached: the bin counts as full"
                else -> left(level - full, 1f, cm, "more trash until the bin counts as full")
            },
            rule = "Full at ${cm(full)} or less",
            severity = level?.let { if (it <= full || deeper) Severity.Elevated else Severity.Normal },
            scale = listOf(full to Severity.Elevated, 100f to Severity.Normal)
        ),
        TriggerUi(
            "Weight", weight, weight?.let(kg) ?: "—",
            word = when (load) {
                null -> "No reading"
                LoadLevel.Light -> "Has room"
                LoadLevel.Filling -> "Nearly full"
                LoadLevel.AtTrigger -> "Full"
                LoadLevel.OutOfRange -> "Check the scale"
            },
            left = when {
                weight == null -> state.weight.missing(state, weighed, kg)
                load == LoadLevel.OutOfRange -> "Too heavy to be true: the scale needs a check"
                load == LoadLevel.AtTrigger -> "Limit reached: the bin counts as full"
                else -> left(heavy - weight, 0.1f, kg, "more until the bin counts as full")
            },
            rule = "Full at ${kg(heavy)} or more",
            severity = when (load) {
                null -> null
                LoadLevel.Light -> Severity.Normal
                LoadLevel.Filling, LoadLevel.AtTrigger -> Severity.Elevated
                LoadLevel.OutOfRange -> Severity.High
            },
            scale = listOf(ExecutorThresholds.LOAD_CAUTION_KG to Severity.Normal, heavy to Severity.Elevated,
                heavy * 1.25f to Severity.High)
        )
    )
}

fun gasTriggers(state: DeviceUiState, locale: Locale): List<TriggerUi> = listOf(
    SensorKey.Mq4 to state.mq4, SensorKey.Mq137 to state.mq137, SensorKey.Mq135 to state.mq135
).map { (sensor, reading) ->
    val high = ExecutorThresholds.GAS_HIGH
    val raised = ExecutorThresholds.GAS_RAISED.getValue(sensor)
    val number = { value: Float -> formatDecimal(value, 0, locale) }
    val valid = { value: Float -> value >= 0f }
    val value = reading.liveValue(state, valid)
    TriggerUi(
        sensor.displayName, value, value?.let(number) ?: "—",
        word = when {
            value == null -> "No reading"
            value >= high -> "High"
            value >= raised -> "Raised"
            else -> "Normal"
        },
        left = when {
            value == null -> reading.missing(state, valid, number)
            value >= high -> "Alarm limit reached"
            value >= raised -> "Raised. ${left(high - value, 1f, number, "more until the alarm")}"
            else -> left(raised - value, 1f, number, "more until it counts as raised")
        },
        rule = "Raised at ${number(raised)}, alarm at ${number(high)}",
        severity = value?.let { if (it >= high) Severity.High else if (it >= raised) Severity.Elevated else Severity.Normal },
        scale = listOf(raised to Severity.Normal, high to Severity.Elevated, high * 1.25f to Severity.High)
    )
}

/** The gas alarm looks at the three together: how many are raised, and which is nearest to its limit. */
fun gasSummary(gases: List<TriggerUi>): String {
    val live = gases.filter { it.value != null }
    val nearest = live.maxByOrNull { it.value ?: 0f } ?: return "No gas sensor reports now."
    val raised = live.count { it.severity != Severity.Normal }
    return "$raised of 3 raised. Nearest to the alarm: ${nearest.name.substringBefore(" (")}, ${nearest.shown}."
}

/** Never "0 cm" while the limit is not reached. */
private fun left(amount: Float, step: Float, unit: (Float) -> String, words: String): String =
    "${if (amount < step) "Less than ${unit(step)}" else unit(amount)} $words"

private fun SensorReadingUiState.missing(
    state: DeviceUiState, valid: (Float) -> Boolean, unit: (Float) -> String
): String = reading?.takeIf { valid(it.value) && it.updatedAtMs > 0L }
    ?.let { "No reading now. Last: ${unit(it.value)}, ${formatAgo(state.nowMs - it.updatedAtMs)}" }
    ?: "No reading now"

private fun DeviceUiState.alarmCauses(): List<String> =
    operator?.takeIf { it.connected && it.isFresh(nowMs) && cloudConnected && internetAvailable }
        ?.alarm?.split(",").orEmpty()

/** Uses the very same levels shown on the system tiles, including unknown Pi reports. */
fun systemSectionIndicator(levels: List<HealthLevel>): SectionIndicator {
    if (levels.isEmpty()) return SectionIndicator("No data", kind = SectionIndicatorKind.Unavailable)
    val faults = levels.count { it == HealthLevel.Fault }
    val cautions = levels.count { it == HealthLevel.Caution }
    val healthy = levels.count { it == HealthLevel.Ok }
    return when {
        faults > 0 -> SectionIndicator("$faults ${if (faults == 1) "issue" else "issues"}", Severity.Danger)
        cautions > 0 -> SectionIndicator("$cautions to check", Severity.Elevated)
        healthy == levels.size -> SectionIndicator("$healthy/${levels.size} healthy", Severity.Normal)
        else -> SectionIndicator("$healthy/${levels.size} healthy")
    }
}

private fun SensorReadingUiState.freshReading(state: DeviceUiState): SensorReading? =
    reading?.takeIf { sample ->
        !isLoading && error == null && !isStale && state.cloudConnected && state.internetAvailable &&
            isFreshTimestamp(sample.updatedAtMs, state.nowMs) && sample.value.isFinite()
    }

private fun SensorReadingUiState.liveValue(state: DeviceUiState, valid: (Float) -> Boolean): Float? =
    freshReading(state)?.value?.takeIf(valid)

private fun readingAvailability(
    readings: List<SensorReadingUiState>,
    liveValues: List<Float?>,
    state: DeviceUiState,
    allLive: String,
    someLive: String
): SectionIndicator {
    val live = liveValues.count { it != null }
    return when {
        live == readings.size -> SectionIndicator(allLive, Severity.Normal)
        live > 0 -> SectionIndicator(someLive, Severity.Elevated)
        readings.all { it.isLoading } -> SectionIndicator("Checking…", kind = SectionIndicatorKind.Loading)
        readings.any { sample ->
            sample.reading != null && (sample.isStale || !state.cloudConnected ||
                !state.internetAvailable || !isFreshTimestamp(sample.reading.updatedAtMs, state.nowMs))
        } -> SectionIndicator("Old information", kind = SectionIndicatorKind.Stale)
        else -> SectionIndicator("No information yet", kind = SectionIndicatorKind.Unavailable)
    }
}
