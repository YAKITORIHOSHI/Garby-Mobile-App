package com.thesis.garby

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.thesis.garby.network.NetworkConnectivityManager
import com.thesis.garby.performance.GarbyDispatchers
import com.thesis.garby.realtime.ConnectionState
import com.thesis.garby.realtime.DeveloperLock
import com.thesis.garby.realtime.FrontRangeSweepFrame
import com.thesis.garby.realtime.GarbyRealtimeDb
import com.thesis.garby.realtime.GeneralStatus
import com.thesis.garby.realtime.resolveGeneralStatus
import com.thesis.garby.realtime.LogClearMark
import com.thesis.garby.realtime.LogLine
import com.thesis.garby.realtime.MapFrame
import com.thesis.garby.realtime.clearMarkFor
import com.thesis.garby.realtime.MapLease
import com.thesis.garby.realtime.MonitoringRefresh
import com.thesis.garby.realtime.NudgeLeaseUpdate
import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.OperatorCommand
import com.thesis.garby.realtime.OperatorCommandStatus
import com.thesis.garby.realtime.OperatorDb
import com.thesis.garby.realtime.OperatorLimits
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.OperatorSubmission
import com.thesis.garby.realtime.PhoneNudgeLease
import com.thesis.garby.realtime.RtdbConstants
import com.thesis.garby.realtime.RunProgram
import com.thesis.garby.realtime.SweepLeaseResult
import com.thesis.garby.realtime.SweepLeaseUpdate
import com.thesis.garby.realtime.frontRangeSweepBlockReason
import com.thesis.garby.realtime.observeMapSession
import com.thesis.garby.realtime.operatorBlockReason
import com.thesis.garby.realtime.runStartLimitsBlock
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.reattaching
import com.thesis.garby.ui.StopButtonState
import com.thesis.garby.ui.homeOutcomeText
import com.thesis.garby.ui.stopButtonState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/** Everything the bottom bar and the Home, Map and Developer tabs draw of the robot's controls. */
data class OperatorUiState(
    val status: OperatorStatus? = null,
    /** False until the first answer from the database, so "no data" is not shown as "not running". */
    val statusLoaded: Boolean = false,
    val command: OperatorCommand? = null,
    val frame: MapFrame? = null,
    val frameLoaded: Boolean = false,
    val mapSleeping: Boolean = false,
    val mapError: String? = null,
    val nowMs: Long = System.currentTimeMillis(),
    val online: Boolean = true,
    val cloudConnected: Boolean = false,
    val sending: OperatorAction? = null,
    val notice: String? = null,
    /** This phone's account ID: what the owner adds to the robot's operator list. */
    val uid: String = "",
    /** The database refused this phone's map lease: it is not on the operator list. */
    val mapRefused: Boolean = false,
    /** The Pi's log, oldest first, while the Logs page is on screen (2026-11-19). */
    val logs: List<LogLine> = emptyList(),
    val logsLoaded: Boolean = false,
    val logsRefused: Boolean = false,
    val logsError: String? = null,
    /** The operator's Clear on this phone; kept when the tab closes, never written anywhere. */
    val logsClearedThrough: LogClearMark? = null,
    val heldNudge: OperatorAction? = null
)

internal data class FrontRangeSweepUiState(
    val active: Boolean = false,
    val frame: FrontRangeSweepFrame? = null,
    val message: String? = null
)

internal fun OperatorUiState.sweepBlocked(now: Long = nowMs): String? =
    frontRangeSweepBlockReason(status, now, online, cloudConnected, sending != null || heldNudge != null)

/** The requests Home offers besides its two trips. */
val HOME_REQUESTS = listOf(OperatorAction.Continue, OperatorAction.Reverse, OperatorAction.Release,
    OperatorAction.PiShutdown, OperatorAction.PiReboot)

/** Home observes this projection rather than map frames or the complete operator state. */
data class HomeControls(
    /** Why each of [HOME_REQUESTS] cannot be sent now; null when it can. */
    val blocked: Map<OperatorAction, String?> = HOME_REQUESTS.associateWith { "Waiting for GARBY to report." },
    val sending: OperatorAction? = null,
    /** What became of [last], a request of the last two minutes. */
    val outcome: String? = null,
    val last: OperatorAction? = null
)

internal fun homeControls(state: OperatorUiState): HomeControls {
    val last = state.command?.takeIf { state.nowMs - it.requestedAtMs < 120_000L }
    val action = state.sending ?: OperatorAction.fromWire(last?.action)
    return HomeControls(
        blocked = HOME_REQUESTS.associateWith {
            if (it == OperatorAction.PiReboot && state.status?.bootStart == false) {
                "GARBY does not start again by itself. Ask the supervisor."
            } else {
                operatorBlockReason(it, state.status, state.nowMs, state.online, state.sending != null, state.cloudConnected)
            }
        },
        sending = state.sending,
        outcome = if (state.sending != null) null else state.notice ?: homeOutcomeText(last, state.nowMs),
        last = action?.takeIf { it in HOME_REQUESTS }
    )
}

/** Map frames and clock ticks cannot redraw navigation unless the stop button actually changes. */
internal fun Flow<OperatorUiState>.stopButtonStates(): Flow<StopButtonState> = map { state ->
    val command = state.command?.takeIf { it.action == OperatorAction.Estop.wire }
    stopButtonState(
        emergencyStopped = state.status?.emergencyStopped,
        statusFresh = state.status.isFresh(state.nowMs),
        sendingStop = state.sending == OperatorAction.Estop,
        stopRequestOpen = command != null &&
            (command.status == OperatorCommandStatus.Pending || command.status == OperatorCommandStatus.Claimed) &&
            state.nowMs - command.requestedAtMs < 30_000L,
        online = state.online,
        controllersOnline = state.status?.let { it.connected && it.supported } == true,
        cloudConnected = state.cloudConnected
    )
}.distinctUntilChanged().conflate()

/**
 * Activity-scoped, so the stop button under every tab and the Developer tab share one state.
 * Listeners run only while [observeWhileVisible] / [observeMapWhileVisible] are being collected.
 */
class OperatorViewModel : ViewModel() {
    private val deviceId = RtdbConstants.DEFAULT_DEVICE_ID
    private val _uiState = MutableStateFlow(OperatorUiState())
    val uiState: StateFlow<OperatorUiState> = _uiState.asStateFlow()
    // The Developer section's password (DeveloperLock, owner 2026-11-20): open until the app is
    // closed or Lock is pressed. Shared by every tab, so leaving Controls does not lock it again.
    private val _developerUnlocked = MutableStateFlow(false)
    val developerUnlocked: StateFlow<Boolean> = _developerUnlocked.asStateFlow()
    val homeControls: StateFlow<HomeControls> = uiState.map(::homeControls)
        .distinctUntilChanged().conflate().flowOn(GarbyDispatchers.background)
        .stateIn(viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0), HomeControls())
    val stopState: StateFlow<StopButtonState> = uiState.stopButtonStates()
        .flowOn(GarbyDispatchers.background)
        .stateIn(viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
            StopButtonState.PiUnavailable)
    /** The Status tab's parts (2026-11-19): redrawn only when a part changes. */
    val generalStatus: StateFlow<GeneralStatus> = uiState.map { state ->
        resolveGeneralStatus(state.status, state.statusLoaded, state.nowMs)
    }.distinctUntilChanged().conflate().flowOn(GarbyDispatchers.background)
        .stateIn(viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
            GeneralStatus())
    private var sendJob: Job? = null
    private var nudgeJob: Job? = null
    private var frontRangeSweepJob: Job? = null
    private val _frontRangeSweep = MutableStateFlow(FrontRangeSweepUiState())
    internal val frontRangeSweep = _frontRangeSweep.asStateFlow()
    private val mapRefresh = MonitoringRefresh()
    private val logsRefresh = MonitoringRefresh()

    fun refreshMap() = mapRefresh.request()
    fun refreshLogs() = logsRefresh.request()

    /** Status, last request and a clock, for as long as the app is on screen. */
    suspend fun observeWhileVisible() {
        coroutineScope {
            _uiState.update { it.copy(cloudConnected = false, nowMs = now()) }
            launch(GarbyDispatchers.background) {
                GarbyRealtimeDb.connectionState.collect { connection: ConnectionState ->
                    _uiState.update { it.copy(cloudConnected = connection is ConnectionState.Connected) }
                }
            }
            launch(GarbyDispatchers.background) {
                OperatorDb.operatorStatusUpdates(deviceId).collect { result ->
                    result.exceptionOrNull()?.let { Log.w(TAG, "Operator status stream failed", it) }
                    _uiState.update { it.copy(status = result.getOrNull(), statusLoaded = true, nowMs = now()) }
                }
            }
            launch(GarbyDispatchers.background) {
                OperatorDb.controlsRefresh.results { OperatorDb.operatorCommand(deviceId) }
                    .collect { result ->
                        result.exceptionOrNull()?.let { Log.w(TAG, "Operator command stream failed", it) }
                        _uiState.update { it.copy(command = result.getOrNull(), nowMs = now()) }
                    }
            }
            launch(GarbyDispatchers.background) {
                NetworkConnectivityManager.isInternetAvailable.collect { available ->
                    _uiState.update { it.copy(online = available, nowMs = now()) }
                }
            }
            launch(GarbyDispatchers.background) {
                userIds().collect { uid -> _uiState.update { it.copy(uid = uid, nowMs = now()) } }
            }
            launch(GarbyDispatchers.background) {
                GarbyRealtimeDb.monitoringTimeMs.collect {
                    _uiState.update { it.copy(nowMs = now()) }
                }
            }
        }
    }

    /** Full scans are retained only while visible and receiving updates. */
    suspend fun observeMapWhileVisible() {
        try {
            mapRefresh.observe { observeMap() }
        } finally {
            _uiState.update {
                it.copy(frame = null, frameLoaded = false, mapSleeping = false, mapError = null)
            }
        }
    }

    private suspend fun observeMap() {
        _uiState.update { it.copy(mapSleeping = false, mapError = null) }
        try {
            coroutineScope {
                launch(GarbyDispatchers.background) {
                    GarbyRealtimeDb.connectionState.collectLatest { connection: ConnectionState ->
                        if (connection is ConnectionState.Connected) {
                            while (true) {
                                val uid = FirebaseAuth.getInstance().currentUser?.uid
                                val lease = if (uid.isNullOrBlank()) MapLease.Failed
                                    else OperatorDb.renewMapLease(deviceId, uid)
                                // A failed write says nothing about the list; keep the last answer.
                                if (lease != MapLease.Failed) {
                                    _uiState.update { it.copy(mapRefused = lease == MapLease.NotAnOperator) }
                                }
                                delay(OperatorLimits.MAP_LEASE_RENEW_MS.milliseconds)
                            }
                        }
                    }
                }
                launch(GarbyDispatchers.background) {
                    observeMapSession(
                        frames = { OperatorDb.mapFrame(deviceId).reattaching { error -> onMapFailure(error) } },
                        timestamps = { OperatorDb.mapTimestamp(deviceId).reattaching { error -> onMapFailure(error) } },
                        nowMs = ::now,
                        onFrame = { frame: MapFrame ->
                            _uiState.update {
                                it.copy(frame = frame, frameLoaded = true, mapSleeping = false,
                                    mapError = null, nowMs = now())
                            }
                        },
                        onSleep = {
                            _uiState.update { it.copy(frame = null, frameLoaded = true, mapSleeping = true) }
                        }
                    )
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onMapFailure(error)
        }
    }

    private fun onMapFailure(error: Throwable) {
        Log.w(TAG, "Map stream failed", error)
        _uiState.update {
            it.copy(frame = null, frameLoaded = true, mapSleeping = true, mapError = "Map connection unavailable")
        }
    }

    /** The Pi's log, leased like the map: it is written only while this tab is on screen. */
    suspend fun observeLogsWhileVisible() {
        try {
            logsRefresh.observe { observeLogs() }
        } finally {
            _uiState.update { it.copy(logs = emptyList(), logsLoaded = false, logsError = null) }
        }
    }

    private suspend fun observeLogs() {
        _uiState.update { it.copy(logsError = null) }
        try {
            coroutineScope {
                launch(GarbyDispatchers.background) {
                    GarbyRealtimeDb.connectionState.collectLatest { connection: ConnectionState ->
                        if (connection is ConnectionState.Connected) {
                            while (true) {
                                val uid = FirebaseAuth.getInstance().currentUser?.uid
                                val lease = if (uid.isNullOrBlank()) MapLease.Failed
                                    else OperatorDb.renewLogLease(deviceId, uid)
                                if (lease != MapLease.Failed) {
                                    _uiState.update { it.copy(logsRefused = lease == MapLease.NotAnOperator) }
                                }
                                delay(OperatorLimits.LOG_LEASE_RENEW_MS.milliseconds)
                            }
                        }
                    }
                }
                launch(GarbyDispatchers.background) {
                    OperatorDb.logLines(deviceId).reattaching { error -> onLogsFailure(error) }.collect { lines: List<LogLine> ->
                        _uiState.update { it.copy(logs = lines, logsLoaded = true, logsError = null) }
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onLogsFailure(error)
        }
    }

    private fun onLogsFailure(error: Throwable) {
        Log.w(TAG, "Log stream failed", error)
        _uiState.update { it.copy(logsLoaded = true, logsError = "Log connection unavailable") }
    }

    /** Send [action] after rechecking the gate with the newest state. */
    fun send(action: OperatorAction, sensors: Int? = null, fast: Boolean? = null) {
        submit(action, sensors, fast, run = null)
    }

    /** Start run of the RunStart list typed on the phone. */
    fun startRun(program: RunProgram) {
        submit(OperatorAction.DevRunStart, sensors = null, fast = null, run = program)
    }

    internal fun startFrontRangeSweep() {
        if (!_developerUnlocked.value || _frontRangeSweep.value.active) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        val blocked = _uiState.value.sweepBlocked(now())
        if (blocked != null) {
            _frontRangeSweep.value = FrontRangeSweepUiState(message = blocked)
            return
        }
        val id = UUID.randomUUID().toString().take(8)
        _frontRangeSweep.value = FrontRangeSweepUiState(active = true)
        frontRangeSweepJob = viewModelScope.launch {
            var message: String? = null
            try {
                when (OperatorDb.writeFrontRangeSweepLease(deviceId, id, uid, SweepLeaseUpdate.Start)) {
                    SweepLeaseResult.Held -> message = monitorFrontRangeSweep(id, uid)
                    SweepLeaseResult.Occupied -> message = "Another phone holds the sweep. Try again when it ends."
                    SweepLeaseResult.Denied -> message = "Sweep access was denied. Check operator access and the Firebase rules."
                    SweepLeaseResult.Unconfirmed -> message = "The cloud did not confirm the sweep request."
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Front-range sweep stream ended", error)
                message = "Cannot read sweep data. Check the cloud connection and Firebase rules."
            } finally {
                try {
                    withContext(NonCancellable) {
                        OperatorDb.writeFrontRangeSweepLease(deviceId, id, uid, SweepLeaseUpdate.Release)
                    }
                } catch (error: Exception) {
                    Log.w(TAG, "Front-range sweep release could not be confirmed", error)
                } finally {
                    _frontRangeSweep.value = FrontRangeSweepUiState(message = message)
                }
            }
        }
    }

    private suspend fun monitorFrontRangeSweep(id: String, uid: String): String = coroutineScope {
        val startedAt = SystemClock.elapsedRealtime()
        val listener = launch(GarbyDispatchers.background) {
            OperatorDb.frontRangeSweepFrames(deviceId).collect { frame ->
                if (frame?.sessionId == id && frame.isFresh(now())) {
                    _frontRangeSweep.update { current ->
                        if (frame.atMs >= (current.frame?.atMs ?: 0L)) current.copy(frame = frame) else current
                    }
                }
            }
        }
        try {
            var ended: String? = null
            while (ended == null) {
                delay(1_000L)
                val time = now()
                val frame = _frontRangeSweep.value.frame
                ended = when {
                    !_developerUnlocked.value || FirebaseAuth.getInstance().currentUser?.uid != uid ->
                        "Sweep ended. Reopen Developer to start it again."
                    frame == null && SystemClock.elapsedRealtime() - startedAt >= 7_000L ->
                        "No sweep readings arrived. Check the Pi and MCU versions and the VL53L1X connection."
                    frame != null && time - frame.atMs >= 4_000L -> "The sweep stopped sending readings."
                    else -> _uiState.value.sweepBlocked(time)
                }
                if (ended == null && OperatorDb.writeFrontRangeSweepLease(deviceId, id, uid, SweepLeaseUpdate.Renew) !=
                    SweepLeaseResult.Held) ended = "The sweep lease ended. Start again to resume."
            }
            ended
        } finally {
            listener.cancel()
        }
    }

    internal fun stopFrontRangeSweep() {
        frontRangeSweepJob?.cancel()
    }

    fun beginNudgeHold(action: OperatorAction, fast: Boolean) {
        val state = _uiState.value
        if (!action.isNudge || !_developerUnlocked.value || state.heldNudge != null ||
            state.status?.phoneNudgeHold != true || state.status.emergencyStopped != false) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: return
        if (operatorBlockReason(action, state.status, now(), NetworkConnectivityManager.isNetworkConnected(),
                busy = state.sending != null, cloudConnected = state.cloudConnected) != null) return
        stopFrontRangeSweep()
        val lease = PhoneNudgeLease(UUID.randomUUID().toString().replace("-", ""), uid, action, fast, now())
        _uiState.update { it.copy(heldNudge = action, notice = null) }
        nudgeJob = viewModelScope.launch {
            try {
                if (!OperatorDb.writeNudgeLease(deviceId, lease, NudgeLeaseUpdate.Start)) {
                    _uiState.update { it.copy(notice = "Could not start the hold. Let go and try again.") }
                    return@launch
                }
                while (true) {
                    delay(OperatorLimits.PHONE_NUDGE_REFRESH_MS)
                    val current = _uiState.value
                    val robot = current.status
                    if (!_developerUnlocked.value || FirebaseAuth.getInstance().currentUser?.uid != uid ||
                        !current.cloudConnected || !NetworkConnectivityManager.isNetworkConnected() ||
                        robot?.phoneNudgeHold != true || !robot.isFresh(now()) || !robot.connected ||
                        !robot.supported || robot.emergencyStopped != false) break
                    if (!OperatorDb.writeNudgeLease(deviceId, lease, NudgeLeaseUpdate.Renew)) {
                        _uiState.update { it.copy(notice = "The nudge hold ended. Let go before trying again.") }
                        break
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Nudge hold failed", error)
                _uiState.update { it.copy(notice = "The nudge hold ended because the connection was interrupted.") }
            } finally {
                try {
                    withContext(NonCancellable) {
                        OperatorDb.writeNudgeLease(deviceId, lease, NudgeLeaseUpdate.Release)
                    }
                } catch (error: Exception) {
                    Log.w(TAG, "Nudge release could not be confirmed", error)
                } finally {
                    _uiState.update { it.copy(heldNudge = null) }
                }
            }
        }
    }

    fun endNudgeHold(action: OperatorAction? = null) {
        if (action == null || _uiState.value.heldNudge == action) nudgeJob?.cancel()
    }

    private fun submit(action: OperatorAction, sensors: Int?, fast: Boolean?, run: RunProgram?) {
        if (action == OperatorAction.DevRunStart && run == null) return  // only with its list
        // A stop never waits for the request still being written: it may overtake it.
        val preempts = action == OperatorAction.Estop || action.stopsDeveloperMotion
        if (preempts) {
            endNudgeHold()
            stopFrontRangeSweep()
        }
        if (sendJob?.isActive == true && !preempts) return
        val state = _uiState.value
        val blocked = if (state.heldNudge != null && !preempts) {
            "Let go of the nudge arrow first."
        } else operatorBlockReason(
            action, state.status, now(), NetworkConnectivityManager.isNetworkConnected(),
            busy = state.sending != null && !preempts,
            cloudConnected = state.cloudConnected
        ) ?: runStartLimitsBlock(run, state.status)
        val uid = FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() }
        if (blocked != null || uid == null) {
            _uiState.update { it.copy(notice = blocked ?: "The login ended. Press Start Garby again.") }
            return
        }
        stopFrontRangeSweep()
        _uiState.update { it.copy(sending = action, notice = null) }
        sendJob = viewModelScope.launch(GarbyDispatchers.background) {
            try {
                val result = if (sensors == null && fast == null && run == null) {
                    OperatorDb.send(deviceId, uid, action)
                } else {
                    OperatorDb.send(deviceId, uid, action, sensors, fast, run)
                }
                val notice = when (result) {
                    is OperatorSubmission.Sent -> null
                    is OperatorSubmission.NotSent -> result.message
                    is OperatorSubmission.Unconfirmed -> result.message
                }
                _uiState.update { it.copy(notice = notice) }
            } finally {
                _uiState.update { if (it.sending == action) it.copy(sending = null) else it }
            }
        }
    }

    fun clearNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    /** True when [typed] is the Developer password; the section then stays open. */
    fun unlockDeveloper(typed: String): Boolean {
        val matches = DeveloperLock.matches(typed)
        if (matches) _developerUnlocked.value = true
        return matches
    }

    fun lockDeveloper() {
        endNudgeHold()
        stopFrontRangeSweep()
        _developerUnlocked.value = false
    }

    /** Hides the Pi's lines received so far, on this phone only; new lines keep appearing. */
    fun clearLogs() {
        _uiState.update { state ->
            val mark = clearMarkFor(state.logs, state.status?.launcherStartedAtMs ?: 0L)
            if (mark == null) state else state.copy(logsClearedThrough = mark)
        }
    }

    /** Undoes [clearLogs]: every line the Pi still holds is shown again. */
    fun showClearedLogs() {
        _uiState.update { it.copy(logsClearedThrough = null) }
    }

    fun onSignedOut() {
        endNudgeHold()
        sendJob?.cancel()
        _uiState.value = OperatorUiState()
    }

    private fun userIds(): Flow<String> = callbackFlow {
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { current ->
            trySend(current.currentUser?.uid.orEmpty())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged().conflate()

    private fun now(): Long = GarbyRealtimeDb.serverNowMs()

    private companion object {
        const val TAG = "GarbyOperatorVM"
    }
}
