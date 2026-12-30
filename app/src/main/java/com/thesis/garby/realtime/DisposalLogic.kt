package com.thesis.garby.realtime

enum class DisposalStatus {
    Pending, Dispatching, Accepted, Failed, Unconfirmed, Unknown;

    companion object {
        fun fromWire(value: String?): DisposalStatus = when (value) {
            "pending" -> Pending
            "dispatching" -> Dispatching
            "accepted" -> Accepted
            "failed" -> Failed
            "unconfirmed" -> Unconfirmed
            else -> Unknown
        }
    }
}

data class DisposalCommand(
    val requestId: String,
    val requestedAtMs: Long,
    val requestedBy: String,
    val status: DisposalStatus,
    val reason: String? = null
) {
    val unresolved: Boolean get() = status == DisposalStatus.Pending ||
        status == DisposalStatus.Dispatching || status == DisposalStatus.Unknown
}

data class DisposalUiState(
    val command: DisposalCommand? = null,
    val loaded: Boolean = false,
    val submitting: Boolean = false,
    val notice: String? = null,
    val error: String? = null,
    val noticeRequestId: String? = null
) {
    /** A late server report resolves only the uncertainty for that exact request. */
    fun withCommand(incoming: DisposalCommand?): DisposalUiState {
        val resolved = incoming?.requestId == noticeRequestId &&
            incoming != null && incoming.status != DisposalStatus.Unknown
        return copy(command = incoming, loaded = true, error = null,
            notice = if (resolved) null else notice,
            noticeRequestId = if (resolved) null else noticeRequestId)
    }

    fun withSubmission(result: DisposalSubmission): DisposalUiState = when (result) {
        is DisposalSubmission.Sent -> copy(
            // A listener may already have delivered the controller's outcome.
            command = command?.takeIf { it.requestId == result.command.requestId ||
                it.requestedAtMs > result.command.requestedAtMs } ?: result.command,
            notice = null, noticeRequestId = null)
        is DisposalSubmission.NotSent -> copy(notice = result.message, noticeRequestId = null)
        is DisposalSubmission.Unconfirmed -> {
            val alreadyReported = command?.requestId == result.requestId &&
                command.status != DisposalStatus.Unknown
            copy(notice = if (alreadyReported) null else result.message,
                noticeRequestId = if (alreadyReported) null else result.requestId)
        }
    }
}

/** Sensor thresholds intentionally play no part. The Pi and MCU recheck current eligibility. */
fun disposalBlockReason(
    status: DeviceStatus?,
    cloudConnected: Boolean,
    internetAvailable: Boolean,
    disposal: DisposalUiState,
    nowMs: Long,
    operator: OperatorStatus? = null,
    operatorLoaded: Boolean = true
): String? = when {
    !internetAvailable -> "Connect this phone to the internet."
    !cloudConnected -> "Connecting to GARBY…"
    !disposal.loaded || disposal.error != null -> "Checking the last request…"
    disposal.submitting -> "Sending to GARBY…"
    disposal.command?.unresolved == true -> "GARBY has not answered the last request yet."
    status == null || !isFreshTimestamp(status.lastSeenMs, nowMs) -> "GARBY is not reporting. Is it switched on?"
    routeRequestBlockReason(operator, operatorLoaded, nowMs, returning = false) != null ->
        routeRequestBlockReason(operator, operatorLoaded, nowMs, returning = false)
    status.robotState != RobotState.Idle -> "GARBY must be parked at the Base."
    status.bleConnected != true -> "GARBY's parts are still connecting. Wait a moment."
    status.manualDisposalReady != true || status.manualDisposalUpdatedAtMs <= 0L ||
        nowMs - status.manualDisposalUpdatedAtMs !in -5_000L..15_000L ->
        "GARBY is getting ready. Wait a moment."
    else -> null
}

fun disposalMessage(command: DisposalCommand?, nowMs: Long): String? = command?.let {
    when (it.status) {
        DisposalStatus.Pending, DisposalStatus.Dispatching ->
            if (nowMs - it.requestedAtMs > 45_000L) {
                "GARBY has not answered. Check GARBY before you try again."
            } else "Sent. Waiting for GARBY to start."
        DisposalStatus.Accepted -> "GARBY took the trip."
        DisposalStatus.Unconfirmed -> "GARBY did not answer. Check GARBY before you try again."
        DisposalStatus.Unknown -> "The last request cannot be read. Check GARBY."
        DisposalStatus.Failed -> when (it.reason) {
            "emergency_stop", "EMERGENCY_STOP" -> "Not started: the red STOP is on."
            "not_ready", "NOT_READY", "NOT_IDLE" -> "Not started: GARBY was not ready."
            "invalid_or_expired_request" -> "Not started: the request came too late."
            "ROUTE_FAULT" -> "Not started: GARBY needs the supervisor."
            "MOTORS_UNAVAILABLE" -> "Not started: the motors are not ready."
            else -> "Not started. Check GARBY before you try again."
        }
    }
}

sealed interface DisposalSubmission {
    data class Sent(val command: DisposalCommand) : DisposalSubmission
    data class NotSent(val message: String) : DisposalSubmission
    data class Unconfirmed(val message: String, val requestId: String) : DisposalSubmission
}

/** Used on every Firebase transaction retry, including a competing phone's write. */
fun canReplaceDisposal(
    expectedId: String?, currentId: String?, currentStatus: String?, exists: Boolean
): Boolean = currentId == expectedId && (!exists || currentStatus == "accepted" ||
    currentStatus == "failed" || currentStatus == "unconfirmed")
