package com.thesis.garby.realtime

import java.util.Base64
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phone control of the robot (2026-11-14). The Pi mirrors what its monitor's Controls tab knows
 * to `devices/<id>/operator`, takes one request at a time from `devices/<id>/commands/operator`
 * through the same gate its own buttons use, and publishes a compact LiDAR frame to
 * `devices/<id>/map/frame` while an app holds a lease in `devices/<id>/commands/map`.
 *
 * Everything in this file is plain Kotlin so the rules can be unit-tested on the JVM.
 */

/** An operator action as the Pi names it. */
enum class OperatorAction(val wire: String, val label: String) {
    Estop("ESTOP", "Emergency stop"),
    Release("RELEASE", "Release stop"),
    Continue("CONTINUE", "Continue run"),
    Reverse("REVERSE", "Reverse to start"),
    SonarOn("SONAR_ON", "Enable ToF + servo checks"),
    SonarOff("SONAR_OFF", "Disable ToF + servo checks"),
    FrontReadOnlyOn("FRONT_READONLY_ON", "Front LiDAR read-only"),
    FrontReadOnlyOff("FRONT_READONLY_OFF", "Enable front LiDAR checks"),
    BackReadOnlyOn("BACK_READONLY_ON", "Rear LiDAR read-only"),
    BackReadOnlyOff("BACK_READONLY_OFF", "Enable rear LiDAR checks"),
    SideReadOnlyOn("SIDE_READONLY_ON", "Side LiDAR read-only"),
    SideReadOnlyOff("SIDE_READONLY_OFF", "Enable side LiDAR checks"),
    Reboot("REBOOT", "Restart Pi and controllers"),
    // The Pi alone (owner, 2026-11-18): `sudo systemctl reboot|poweroff`.
    PiReboot("PI_REBOOT", "Reboot Raspberry Pi"),
    PiShutdown("PI_SHUTDOWN", "Shut down Raspberry Pi"),
    // Developer actions:
    DevPlaceBase("DEV_PLACE_BASE", "Garby is at the Base"),
    DevPlaceCollection("DEV_PLACE_COLLECTION", "Garby is at the Collection area"),
    DevRouteToCollection("DEV_ROUTE_TO_COLLECTION", "Test Base → Collection area"),
    DevRouteToBase("DEV_ROUTE_TO_BASE", "Test Collection area → Base"),
    DevTestF("DEV_TEST_F", "Forward ~5\u00A0cm"),
    DevTestB("DEV_TEST_B", "Backward ~5\u00A0cm"),
    DevTestL("DEV_TEST_L", "Turn left 10°"),
    DevTestR("DEV_TEST_R", "Turn right 10°"),
    DevTestL90("DEV_TEST_L90", "Turn left 90°"),
    DevTestR90("DEV_TEST_R90", "Turn right 90°"),
    DevTestM1("DEV_TEST_M1", "Motor 1 only"),
    DevTestM2("DEV_TEST_M2", "Motor 2 only"),
    DevTestSensors("DEV_TEST_I", "Check sensors (no movement)"),
    DevCancel("DEV_CANCEL", "Stop test"),
    DevRunStart("DEV_RUN_START", "Start RunStart list"),
    DevRunContinue("DEV_RUN_CONTINUE", "Continue RunStart list"),
    DevRunUndo("DEV_RUN_UNDO", "Reverse RunStart to start"),
    DevRunClear("DEV_RUN_CLEAR", "Discard saved list"),
    // These commands are short taps. Holding an arrow uses a separate renewable lease.
    DevHoldW("DEV_HOLD_W", "Nudge forward"),
    DevHoldS("DEV_HOLD_S", "Nudge backward"),
    DevHoldA("DEV_HOLD_A", "Nudge spin left"),
    DevHoldD("DEV_HOLD_D", "Nudge spin right"),
    DevHoldStop("DEV_HOLD_STOP", "Stop nudge");

    val isDeveloperAction: Boolean get() = wire.startsWith("DEV_")

    val isPlaceAction: Boolean get() = this == DevPlaceBase || this == DevPlaceCollection
    val isRouteTest: Boolean get() = this == DevRouteToCollection || this == DevRouteToBase

    /** A finite bench test: the only requests that carry the sensor selection. */
    val isBenchTest: Boolean get() = wire.startsWith("DEV_TEST_")

    /** A remote-drive nudge: the only requests that carry Normal/Fast. */
    val isNudge: Boolean get() = this == DevHoldW || this == DevHoldS || this == DevHoldA || this == DevHoldD

    /** The Pi refuses a turn test unless the gyro (MPU) is selected. */
    val isTurnTest: Boolean get() = this == DevTestL || this == DevTestR || this == DevTestL90 || this == DevTestR90

    /** Shuts down or reboots the Pi alone; allowed without a controller link (the Pi latches the stop). */
    val isPiPower: Boolean get() = this == PiReboot || this == PiShutdown

    /** Stops a developer motion: never held back by an unfinished developer request. */
    val stopsDeveloperMotion: Boolean get() = this == DevCancel || this == DevHoldStop

    companion object {
        fun fromWire(value: String?): OperatorAction? = entries.firstOrNull { it.wire == value }
    }
}

enum class OperatorCommandStatus(val wire: String) {
    Pending("pending"),
    Claimed("claimed"),
    Accepted("accepted"),
    Failed("failed"),
    Unconfirmed("unconfirmed"),
    Unknown("");

    val finished: Boolean get() = this == Accepted || this == Failed || this == Unconfirmed

    companion object {
        fun fromWire(value: String?): OperatorCommandStatus =
            entries.firstOrNull { it.wire.isNotEmpty() && it.wire == value } ?: Unknown
    }
}

/** The extra fields a request carries: the sensor selection (LiDAR 1, MPU 2, sonar 4) for bench
 *  tests only, Normal/Fast for nudges only. Every other request sends neither, so it still
 *  passes database rules that predate the developer controls. */
fun requestFields(action: OperatorAction, sensorMask: Int, fast: Boolean): Pair<Int?, Boolean?> =
    Pair(if (action.isBenchTest) sensorMask else null, if (action.isNudge) fast else null)

/** Where the robot's saved RunStart list stands, as the Pi's RunStart tab reports it. */
enum class RunPlace(val wire: String) {
    Unknown("unknown"), None("none"), Start("start"), Partway("partway"), End("end");

    companion object {
        fun fromWire(value: String?): RunPlace = entries.firstOrNull { it.wire == value } ?: Unknown
    }
}

/** One step of a RunStart list: F/B/L/R/C and its step count. */
data class RunStep(val op: Char, val steps: Int) {
    val name: String get() = when (op) {
        'F' -> "Forward"
        'B' -> "Backward"
        'L' -> "Turn left"
        'R' -> "Turn right"
        'C' -> "Bump calibrate"
        else -> "Step"
    }
}

/** "F4000,L980" from the Pi; anything malformed gives no steps rather than a guess. */
fun parseRunSteps(text: String?): List<RunStep> {
    if (text.isNullOrBlank()) return emptyList()
    val items = text.split(',')
    if (items.size > RunLimits.MAX_STEPS) return emptyList()
    return items.map { item ->
        val count = item.drop(1).toIntOrNull()
        if (item.isEmpty() || item[0] !in RunLimits.OPS || count == null || count !in 1..RunLimits.MAX_STEP) {
            return emptyList()
        }
        RunStep(item[0], count)
    }
}

/** RunStart bounds for new lists. */
object RunLimits {
    const val MAX_STEPS = 20
    const val MAX_STEP = 650_000
    const val MIN_SPEED = 2351
    const val MAX_SPEED = 10_000
    const val MIN_ACCEL = 100
    const val MAX_ACCEL = 8500
    const val DEFAULT_SPEED = 2351
    const val DEFAULT_ACCEL = 4800

    /** In the Pi window's order: Forward, Backward, Turn left, Turn right, Bump calibrate. */
    val OPS = listOf('F', 'B', 'L', 'R', 'C')
}

/** A list ready for Start run: what the Pi's RunStart tab sends the robot. */
data class RunProgram(val steps: List<RunStep>, val speed: Int, val accel: Int) {
    /** "F4000,L980", as the Pi reads it. */
    val wire: String get() = steps.joinToString(",") { "${it.op}${it.steps}" }
}

internal fun runStartLimitsBlock(program: RunProgram?, status: OperatorStatus?): String? {
    if (program == null || (status?.runStartLimits ?: 1) >= 2) return null
    return if (program.speed > 8000 || program.steps.any { it.steps > 100_000 }) {
        "Update GARBY’s Pi and both controllers for the higher RunStart limits."
    } else null
}

/** One row as typed: what it does and its step count (digits only). */
data class RunDraftRow(val op: Char = 'F', val steps: String = "")

/** The typed rows as a list to send, or the Pi window's words for what is wrong. */
sealed interface RunDraftCheck {
    data class Ready(val program: RunProgram) : RunDraftCheck
    data class Problem(val reason: String) : RunDraftCheck
}

/** The Pi window's own checks (`_run_collect`, `run_program`), in its words. */
fun checkRunDraft(rows: List<RunDraftRow>, speedText: String, accelText: String): RunDraftCheck {
    if (rows.isEmpty()) return RunDraftCheck.Problem("Add at least one step.")
    if (rows.size > RunLimits.MAX_STEPS) return RunDraftCheck.Problem("At most ${RunLimits.MAX_STEPS} steps.")
    val steps = rows.mapIndexed { index, row ->
        val number = index + 1
        val text = row.steps.trim()
        if (row.op !in RunLimits.OPS) return RunDraftCheck.Problem("Step $number: choose what it does.")
        if (text.isEmpty() || !text.all { it in '0'..'9' }) {
            return RunDraftCheck.Problem("Step $number: enter the number of steps (1–${RunLimits.MAX_STEP}).")
        }
        val count = text.toIntOrNull()
        if (count == null || count !in 1..RunLimits.MAX_STEP) {
            return RunDraftCheck.Problem("Step $number: steps must be a whole number from 1 to ${RunLimits.MAX_STEP}.")
        }
        RunStep(row.op, count)
    }
    val values = listOf("Max speed" to speedText, "Acceleration" to accelText).map { (name, raw) ->
        val text = raw.trim()
        if (text.isEmpty() || !text.all { it in '0'..'9' }) return RunDraftCheck.Problem("$name: enter a whole number.")
        text.toIntOrNull() ?: -1
    }
    val (speed, accel) = values
    if (speed !in RunLimits.MIN_SPEED..RunLimits.MAX_SPEED) {
        return RunDraftCheck.Problem("Max speed must be a whole number from ${RunLimits.MIN_SPEED} to " +
            "${RunLimits.MAX_SPEED} steps/s.")
    }
    if (accel !in RunLimits.MIN_ACCEL..RunLimits.MAX_ACCEL) {
        return RunDraftCheck.Problem("Acceleration must be a whole number from ${RunLimits.MIN_ACCEL} to " +
            "${RunLimits.MAX_ACCEL} steps/s².")
    }
    return RunDraftCheck.Ready(RunProgram(steps, speed, accel))
}

/** The rows kept across rotation as "F4000,L,R90"; the step field takes digits only. */
fun encodeRunDraft(rows: List<RunDraftRow>): String = rows.joinToString(",") { "${it.op}${it.steps}" }

fun decodeRunDraft(text: String): List<RunDraftRow> =
    text.split(',').mapNotNull { item ->
        item.firstOrNull()?.takeIf { it in RunLimits.OPS }?.let { op ->
            RunDraftRow(op, item.drop(1).filter { it in '0'..'9' }.take(6))
        }
    }.take(RunLimits.MAX_STEPS).ifEmpty { listOf(RunDraftRow()) }

/** The saved RunStart list and its place (Pi `PHONEDEV-20261118`). Lists are made and started
 *  in the Pi's Developer window; the phone can continue, reverse or discard one. */
data class DeveloperRun(
    val known: Boolean = false,
    val place: RunPlace = RunPlace.Unknown,
    val running: Boolean = false,
    val waitingRelease: Boolean = false,
    /** "P" started, "C" continuing, "U" reversing; empty when not moving. */
    val mode: String = "",
    val message: String = "",
    val steps: List<RunStep> = emptyList(),
    /** Zero-based step the saved list stands at, with [done] steps of it driven. */
    val step: Int = 0,
    val done: Int? = null,
    val speed: Int? = null,
    val accel: Int? = null,
    /** Zero-based step a moving list is driving. */
    val runningStep: Int? = null
) {
    val hasSaved: Boolean
        get() = steps.isNotEmpty() &&
            (place == RunPlace.Start || place == RunPlace.Partway || place == RunPlace.End)
}

/** The single operator request in `commands/operator`. */
data class OperatorCommand(
    val requestId: String,
    val requestedAtMs: Long,
    val requestedBy: String,
    val action: String,
    val status: OperatorCommandStatus,
    val reason: String?
)

internal data class PhoneNudgeLease(
    val sessionId: String,
    val uid: String,
    val action: OperatorAction,
    val fast: Boolean,
    val startedAtMs: Long
)

internal enum class NudgeLeaseUpdate { Start, Renew, Release }

/**
 * The Pi's mirror of its Controls tab. Null booleans mean the controller has not confirmed the
 * value: unknown is never shown as released, enabled or allowed.
 */
data class OperatorStatus(
    val updatedAtMs: Long = 0L,
    val supported: Boolean = false,
    val connected: Boolean = false,
    val pending: Boolean = false,
    val emergencyStopped: Boolean? = null,
    val ultrasonicEnabled: Boolean? = null,
    val frontRangeState: FrontRangeState? = null,
    val canConfigure: Boolean = false,
    val canRelease: Boolean = false,
    val canContinue: Boolean = false,
    val canReverse: Boolean = false,
    val canReset: Boolean = false,
    /** Shut down / reboot the Pi alone now; null from Pi software older than `DANGER-20261118`. */
    val canPowerPi: Boolean? = null,
    val message: String = "",
    val robotState: String = "",
    val frontReadOnly: Boolean = false,
    val backReadOnly: Boolean = false,
    val sideReadOnly: Boolean = false,
    val readOnlyAllowed: Boolean = false,
    val motionHold: String = "",
    val zones: String = "",
    val routeLeg: String = "",
    val people: Int = 0,
    val objects: Int = 0,
    val developerEnabled: Boolean = false,
    val developerPending: Boolean = false,
    val developerResult: String = "",
    /** The Developer window's own words: the running or last test, and why none can start. */
    val developerMessage: String = "",
    val developerBlocked: String = "",
    /** Null from Pi software older than `PHONEDEV-20261118`. */
    val developerRun: DeveloperRun? = null,
    val launcherMode: String = "",
    val launcherStartedAtMs: Long = 0L,
    val software: String = "",
    /** The firmware each controller reported since the Pi started ("executor X, S3 bridge Y"). */
    val boards: String = "",
    /** Whether the Pi's boot service starts GARBY again after a reboot; null when unknown. */
    val bootStart: Boolean? = null,
    /** The Status tab's parts; null from Pi software older than `STATUS-20261119`. */
    val parts: RobotParts? = null,
    /** Null only when the Pi has not published the location-aware route contract. */
    val route: RouteStatus? = null,
    val trip: TripProgress? = null,
    val phoneNudgeHold: Boolean = false,
    val runStartLimits: Int = 1,
    /** What the buzzer sounds for ("bin level,weight,gas"), "" for nothing; null from older robot software. */
    val alarm: String? = null,
    /** Why a full bin has not sent GARBY off by itself; empty when nothing waits. */
    val alarmWaits: String = ""
)

object OperatorLimits {
    const val PHONE_NUDGE_LEASE_MS = 1500L
    const val PHONE_NUDGE_REFRESH_MS = 250L
    /** The Pi rewrites its mirror at least every 10 s; three misses make it stale. */
    const val STATUS_STALE_AFTER_MS = 30_000L

    /** A request the Pi has not finished after this long may be replaced. */
    const val COMMAND_REPLACE_AFTER_MS = 30_000L

    /** The Pi refuses anything but a stop older than 20 s; show it as lost a little later. */
    const val COMMAND_LOST_AFTER_MS = 25_000L

    /** A map frame older than this is drawn greyed and labelled stale. */
    const val MAP_STALE_AFTER_MS = 3_000L

    /** Release scan data and its listener after ten seconds without a new valid scan. */
    const val MAP_SLEEP_AFTER_MS = 10_000L

    /** The Pi publishes while a lease is under 45 s old. */
    const val MAP_LEASE_RENEW_MS = 20_000L

    /** The Logs page renews its lease as the map does; the Pi drops it after 45 s. */
    const val LOG_LEASE_RENEW_MS = 20_000L
}

fun OperatorStatus?.isFresh(nowMs: Long): Boolean =
    this != null && updatedAtMs > 0L &&
        nowMs - updatedAtMs in -FUTURE_TOLERANCE_MS..OperatorLimits.STATUS_STALE_AFTER_MS

private const val FUTURE_TOLERANCE_MS = 30_000L

/**
 * Why [action] cannot be sent now, or null when it can. The phone's stop requires a reporting
 * Pi and a live controller link; once online it can preempt any other pending action.
 */
fun operatorBlockReason(
    action: OperatorAction,
    status: OperatorStatus?,
    nowMs: Long,
    online: Boolean,
    busy: Boolean,
    cloudConnected: Boolean = true
): String? {
    if (!online) return "This phone is offline."
    if (!cloudConnected) return "This phone is not connected to GARBY online. Check the internet connection."
    if (!status.isFresh(nowMs)) return "GARBY is not reporting. Is it switched on?"
    status!!
    // The Pi alone needs no controller link: without one it latches the stop itself.
    if (action.isPiPower) return piPowerBlockReason(status, busy)
    // "Where GARBY is" sets the Pi's own record (2026-11-19 evening): no controller link needed.
    if (action.isPlaceAction) return placeBlockReason(status, busy)
    if (!status.connected) return "GARBY's parts are still connecting. Wait a moment."
    if (!status.supported) return "GARBY is getting ready. Wait a moment."
    if (action == OperatorAction.Estop) return null
    // A developer stop is never held back by the request it stops.
    if (action == OperatorAction.DevHoldStop) return null
    if (action == OperatorAction.DevCancel) return if (status.developerPending) null else "No test is running."
    if (busy) return "Another request is being sent."
    if (status.pending) return "GARBY is still busy with the last request."
    return when (action) {
        OperatorAction.Release ->
            if (status.canRelease) null else stopNeeded(status)
        OperatorAction.Continue ->
            if (status.canContinue) null
            else if (status.emergencyStopped == true) "There is no stopped trip to continue."
            else stopNeeded(status)
        OperatorAction.Reverse ->
            if (status.canReverse) null
            else if (status.emergencyStopped == true) "There is no stopped trip to go back on."
            else stopNeeded(status)
        OperatorAction.Reboot ->
            if (status.canReset) null else "Press the red STOP first."
        OperatorAction.SonarOn, OperatorAction.SonarOff ->
            if (status.canConfigure) null else "Only while GARBY is not on a trip."
        OperatorAction.FrontReadOnlyOn, OperatorAction.FrontReadOnlyOff,
        OperatorAction.BackReadOnlyOn, OperatorAction.BackReadOnlyOff,
        OperatorAction.SideReadOnlyOn, OperatorAction.SideReadOnlyOff ->
            if (status.readOnlyAllowed) null else "Read-only is not permitted on this robot."
        OperatorAction.Estop -> null
        else -> if (action.isDeveloperAction) developerBlockReason(action, status) else null
    }
}

/** "GARBY is at the Base / Collection area": the Pi's route-place record, set by hand. */
private fun placeBlockReason(status: OperatorStatus, busy: Boolean): String? {
    if (busy) return "Another request is being sent."
    val route = status.route ?: return "Update GARBY's robot software for place and route controls."
    return if (route.canSetPlace) null else route.setPlaceBlocked.ifBlank { "Set the place when GARBY has stopped." }
}

/**
 * The Pi's Developer window rules. Tests and nudges follow its own readiness (idle, no
 * emergency stop, controllers ready for tests). RunStart follows its RunStart tab: Continue
 * while the list is at its start or part-way, Reverse while part-way or at its end, either one
 * also while the emergency stop is latched and releasable (the Pi releases it first), Discard
 * whenever a list is saved and not moving.
 */
private fun developerBlockReason(action: OperatorAction, status: OperatorStatus): String? {
    val notReady = status.developerBlocked.ifBlank { "Developer tests are not available right now." }
    if (action.isRouteTest) {
        // The Pi checks the rest (idle, link, no pending start) and answers in plain words.
        val route = status.route ?: return "Update GARBY's robot software for place and route controls."
        if (!route.canSetPlace) return route.setPlaceBlocked.ifBlank { "GARBY must be stopped first." }
        if (status.emergencyStopped == true) return "The emergency stop is on. Release it first."
        if (status.developerPending) return "A test is running. Stop test ends it."
        return null
    }
    if (action == OperatorAction.DevRunStart) {
        // The Pi window's Start run: ready, and the rows not locked by a moving or part-way list.
        val run = status.developerRun ?: return "Update GARBY's robot software for RunStart from the phone."
        if (run.running || run.waitingRelease) return "The list is moving. Stop test stops it."
        if (run.place == RunPlace.Partway) {
            return "A list stands part-way. Continue run, Reverse to start or Discard saved first."
        }
        if (status.developerPending) return "A test is running. Stop test ends it."
        return if (status.developerEnabled) null else notReady
    }
    if (action == OperatorAction.DevRunContinue || action == OperatorAction.DevRunUndo ||
        action == OperatorAction.DevRunClear
    ) {
        val run = status.developerRun ?: return "Update GARBY's robot software for RunStart from the phone."
        if (!run.known) return "Waiting for the robot to report its saved list."
        if (run.running || run.waitingRelease) return "The list is moving. Stop test stops it."
        if (!run.hasSaved) return "No saved list. Lists are made in the Pi's Developer window."
        if (action == OperatorAction.DevRunClear) return null
        if (action == OperatorAction.DevRunContinue && run.place == RunPlace.End) {
            return "The list finished. Reverse to start can take it back."
        }
        if (action == OperatorAction.DevRunUndo && run.place == RunPlace.Start) return "The list is at its start."
        if (status.developerPending) return "A test is running."
        if (status.developerEnabled) return null
        if (status.emergencyStopped == true && status.canRelease) return null
        return notReady
    }
    if (status.developerPending) return "A test is running. Stop test ends it."
    return if (status.developerEnabled) null else notReady
}

/** The Pi's own rule (`can_power_pi`): GARBY parked, or the emergency stop on and confirmed. */
private fun piPowerBlockReason(status: OperatorStatus, busy: Boolean): String? {
    val allowed = status.canPowerPi
        ?: return "Update GARBY's robot software to turn it off from the phone."
    if (busy) return "Another request is being sent."
    if (allowed) return null
    if (status.pending) return "GARBY is still busy with the last request."
    if (status.connected && status.emergencyStopped != true) {
        return if (status.supported) "Press the red STOP first, or wait until GARBY is parked."
        else "GARBY is getting ready. Wait a moment."
    }
    // What is left on the Pi's side is its stop storage; its message says so.
    return status.message.ifBlank { "The Pi cannot keep the emergency stop latched." }
}

private fun stopNeeded(status: OperatorStatus): String =
    if (status.emergencyStopped == true) "Wait until GARBY has stopped completely."
    else "Only after the red STOP."

/**
 * Whether a new request may replace what is in `commands/operator`. A stop always may. Anything
 * else waits for the previous request to finish, unless the Pi has clearly not picked it up.
 */
fun canReplaceOperatorCommand(
    action: OperatorAction,
    existingStatus: String?,
    existingRequestedAtMs: Long?,
    exists: Boolean,
    nowMs: Long,
    existingAction: String? = null
): Boolean {
    if (action == OperatorAction.Estop || !exists) return true
    if (OperatorCommandStatus.fromWire(existingStatus).finished) return true
    // Stop test / Stop nudge may overtake the developer request it stops: unclaimed, that
    // request never runs; claimed, the Pi has already finished acting on it.
    if (action.stopsDeveloperMotion && existingAction?.startsWith("DEV_") == true) return true
    val requestedAt = existingRequestedAtMs ?: return true
    return nowMs - requestedAt > OperatorLimits.COMMAND_REPLACE_AFTER_MS
}

/** What the last request came to, in the operator's words. */
fun operatorOutcomeText(command: OperatorCommand?, nowMs: Long): String? {
    if (command == null) return null
    val action = OperatorAction.fromWire(command.action)
    val label = action?.label ?: command.action
    val age = nowMs - command.requestedAtMs
    return when (command.status) {
        OperatorCommandStatus.Pending ->
            if (age > OperatorLimits.COMMAND_LOST_AFTER_MS) "$label: GARBY did not pick it up."
            else "$label: sent, waiting for GARBY."
        OperatorCommandStatus.Claimed -> "$label: received, waiting for the controllers."
        OperatorCommandStatus.Accepted -> when {
            action?.isPlaceAction == true -> "$label: last known place saved. Nothing moves."
            action?.isRouteTest == true -> "$label: route start taken by GARBY's Pi. Follow Home for progress."
            // A developer request is accepted when the Pi takes it; how it went comes after.
            action?.isDeveloperAction == true -> "$label: taken by GARBY's Pi. Bench status shows how it goes."
            action == OperatorAction.PiShutdown ->
                "$label: the Pi is shutting down. Wait about 20 seconds before switching the robot's power off."
            action == OperatorAction.PiReboot ->
                "$label: the Pi is restarting. The emergency stop stays on."
            else -> "$label: confirmed by the controllers."
        }
        OperatorCommandStatus.Failed -> "$label: refused" + reasonText(command.reason)
        OperatorCommandStatus.Unconfirmed -> "$label: not confirmed" + reasonText(command.reason) +
            " Check GARBY before trying again."
        OperatorCommandStatus.Unknown -> null
    }
}

private fun reasonText(reason: String?): String = when (reason?.trim().orEmpty()) {
    "" -> "."
    "expired_request" -> " (it arrived too late)."
    "invalid_request", "unknown_action" -> " (this app and the robot software do not match)."
    "not_permitted" -> " (not permitted on this robot)."
    "NO_ROUTE" -> " (no stopped route)."
    "NOT_IDLE" -> " (GARBY is not idle)."
    "NOT_STOPPED" -> " (the emergency stop is not latched)."
    "stop_requested_controller_unconfirmed" -> " (the Pi asked for the stop; the controllers did not answer)."
    "controller_result_unverified" -> " (the controllers did not answer)."
    "developer_tests_unavailable" -> " (this robot software takes no developer tests from the phone)."
    "pi_power_unavailable" -> " (this robot software cannot shut down or reboot the Pi from the phone)."
    else -> " (${reason!!.trim().take(120).trimEnd('.')})."
}

// ---------------------------------------------------------------------------------------------
// LiDAR map frame
// ---------------------------------------------------------------------------------------------

enum class MarkerKind { Person, Moving, Object, Door }

enum class FrontRangeState {
    Ready, Fault, Off;

    companion object {
        fun fromWire(value: Any?): FrontRangeState? = when (value) {
            "ready" -> Ready
            "fault" -> Fault
            "off" -> Off
            else -> null
        }
    }
}

private const val FRONT_RANGE_MAX_AGE_MS = 1_600L
val FRONT_RANGE_BEARINGS = listOf(-70, -48, -24, 0, 24, 48, 70)
internal val FRONT_RANGE_PROFILE_BEARINGS = (-70..70 step 10).toList()

/** A place the executor's look mapped (2026-12-04): cm forward and left of the ToF sensor. */
data class FrontRangePoint(val forwardCm: Int, val leftCm: Int, val post: Boolean)

data class FrontRangeScan(
    val state: FrontRangeState,
    val ageMs: Long,
    val frontCm: Float,
    val distancesMm: List<Int>,
    val nudge: String?,
    val profileMm: List<Int>? = null,
    val mappedPoints: List<FrontRangePoint> = emptyList()
) {
    val aheadMm: Int get() = profileMm?.get(7) ?: distancesMm[3]

    internal fun surfaceSegments(): List<Pair<Int, Int>> {
        val profile = profileMm ?: return emptyList()
        val stepRadians = Math.toRadians(10.0)
        return (0 until profile.lastIndex).mapNotNull { index ->
            if (frontRangeSurfaceIsContinuous(profile[index], profile[index + 1], stepRadians)) index to index + 1
            else null
        }
    }

    fun isFresh(nowMs: Long, publishedAtMs: Long): Boolean =
        (nowMs - publishedAtMs).coerceAtLeast(0) + ageMs <= FRONT_RANGE_MAX_AGE_MS
}

fun decodeFrontRange(raw: Any?): FrontRangeScan? {
    val fields = raw as? Map<*, *> ?: return null
    val state = FrontRangeState.fromWire(fields["state"]) ?: return null
    val age = (fields["ageMs"] as? Number)?.toDouble() ?: return null
    val frontCm = (fields["frontCm"] as? Number)?.toDouble() ?: return null
    if (age !in 0.0..FRONT_RANGE_MAX_AGE_MS.toDouble() || age != age.toLong().toDouble() ||
        frontCm !in 0.0..150.0) return null
    val mm = decodeFrontRangeReadings(fields["mm"], FRONT_RANGE_BEARINGS.size) ?: return null
    val profile = decodeFrontRangeReadings(fields["p"], FRONT_RANGE_PROFILE_BEARINGS.size)
    val nudge = when (val value = fields["nudge"]) {
        null, "" -> null
        "left", "right" -> value as String
        else -> return null
    }
    if (state != FrontRangeState.Ready && (nudge != null || mm.any { it != -1 })) return null
    return FrontRangeScan(state, age.toLong(), frontCm.toFloat(), mm, nudge,
        profile.takeIf { state == FrontRangeState.Ready },
        if (state == FrontRangeState.Ready) decodeFrontRangePoints(fields["o"]) else emptyList())
}

/** Up to 8 [forward, left, post] triples; a damaged list shows nothing. */
private fun decodeFrontRangePoints(raw: Any?): List<FrontRangePoint> {
    val rows = raw as? List<*> ?: return emptyList()
    if (rows.size > 8) return emptyList()
    return rows.map { row ->
        val values = (row as? List<*>)?.map { (it as? Number)?.toDouble() } ?: return emptyList()
        if (values.size != 3 || values.any { it == null || it != it.toInt().toDouble() }) return emptyList()
        val (forward, left, post) = values.map { it!!.toInt() }
        if (forward !in -60..130 || left !in -150..150 || post !in 0..1) return emptyList()
        FrontRangePoint(forward, left, post == 1)
    }
}

private fun decodeFrontRangeReadings(raw: Any?, size: Int): List<Int>? {
    val readings = raw as? List<*> ?: return null
    if (readings.size != size) return null
    return readings.map {
        val number = (it as? Number)?.toDouble() ?: return null
        if (number !in -1.0..4000.0 || number != number.toInt().toDouble()) return null
        number.toInt()
    }
}

/** A marked thing in the robot's frame: centimetres forward and to the left, cm/s velocity. */
data class MapMarker(
    val forwardCm: Int,
    val leftCm: Int,
    val kind: MarkerKind,
    val vxCmS: Int,
    val vyCmS: Int
)

/** One published scan. [distancesCm] holds 360 values, 0 = no return; index 0 is straight ahead
 *  and the index grows counter-clockwise (to the robot's left). */
class MapFrame(
    val seq: Long,
    val atMs: Long,
    val ageMs: Int,
    val distancesCm: IntArray,
    val markers: List<MapMarker>,
    val zones: String,
    val path: String,
    val hold: String,
    val wallLeftCm: Double?,
    val wallRightCm: Double?,
    val headingDeg: Double?,
    val frontRange: FrontRangeScan? = null
) {
    fun isStale(nowMs: Long): Boolean =
        nowMs - atMs !in -FUTURE_TOLERANCE_MS..OperatorLimits.MAP_STALE_AFTER_MS

    val people: Int get() = markers.count { it.kind == MarkerKind.Person }
    val movers: Int get() = markers.count { it.kind == MarkerKind.Moving }
    val objects: Int get() = markers.count { it.kind == MarkerKind.Object }
    val doors: Int get() = markers.count { it.kind == MarkerKind.Door }
}

/** 360 little-endian unsigned 16-bit centimetres, base64. Null for anything else. */
fun decodeDistances(encoded: String?): IntArray? {
    if (encoded.isNullOrBlank()) return null
    val bytes = try {
        Base64.getDecoder().decode(encoded)
    } catch (_: IllegalArgumentException) {
        return null
    }
    if (bytes.size != 720) return null
    return IntArray(360) { index ->
        (bytes[2 * index].toInt() and 0xFF) or ((bytes[2 * index + 1].toInt() and 0xFF) shl 8)
    }
}

/** `[[forward cm, left cm, kind, vx, vy], ...]`; malformed entries are dropped, not guessed. */
fun decodeMarkers(raw: Any?): List<MapMarker> {
    val list = raw as? List<*> ?: return emptyList()
    return list.mapNotNull { entry ->
        val fields = (entry as? List<*>)?.map { (it as? Number)?.toInt() } ?: return@mapNotNull null
        if (fields.size != 5 || fields.any { it == null }) return@mapNotNull null
        val kind = when (fields[2]) {
            1 -> MarkerKind.Person
            2 -> MarkerKind.Moving
            3 -> MarkerKind.Object
            4 -> MarkerKind.Door
            else -> return@mapNotNull null
        }
        MapMarker(fields[0]!!, fields[1]!!, kind, fields[3]!!, fields[4]!!)
    }.take(16)
}

/** Robot-frame position of the return at [degree]: (forward cm, left cm). */
fun mapPointCm(degree: Int, distanceCm: Int): Pair<Float, Float> {
    val radians = Math.toRadians(degree.toDouble())
    return Pair((distanceCm * cos(radians)).toFloat(), (distanceCm * sin(radians)).toFloat())
}

/** "1 likely person · 2 objects", or null when nothing is marked. */
fun markerSummary(people: Int, movers: Int, objects: Int, doors: Int = 0): String? {
    val parts = buildList {
        if (people > 0) add(if (people == 1) "1 likely person" else "$people likely people")
        if (movers > 0) add(if (movers == 1) "1 moving object" else "$movers moving objects")
        if (objects > 0) add(if (objects == 1) "1 object" else "$objects objects")
        if (doors > 0) add(if (doors == 1) "1 open door" else "$doors open doors")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
