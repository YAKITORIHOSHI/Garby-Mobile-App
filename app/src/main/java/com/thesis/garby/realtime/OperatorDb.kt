package com.thesis.garby.realtime

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.thesis.garby.network.NetworkConnectivityManager
import com.thesis.garby.performance.GarbyDispatchers
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/** What became of a request this phone tried to write. */
sealed interface OperatorSubmission {
    data class Sent(val requestId: String) : OperatorSubmission
    data class NotSent(val message: String) : OperatorSubmission
    data class Unconfirmed(val message: String) : OperatorSubmission
}

/** What one map lease renewal achieved. */
enum class MapLease { Held, NotAnOperator, Failed }

internal enum class SweepLeaseUpdate { Start, Renew, Release }
internal enum class SweepLeaseResult { Held, Occupied, Denied, Unconfirmed }

/**
 * Realtime Database access for phone control and the LiDAR map. Listeners live only while a
 * screen collects them; the map lease is written only while the map is on screen.
 */
object OperatorDb {
    private const val TAG = "GarbyOperator"
    private val validDeviceId = Regex("^[A-Za-z0-9_-]{1,64}$")
    private val monitoringScope by lazy { CoroutineScope(SupervisorJob() + GarbyDispatchers.background) }
    internal val controlsRefresh = MonitoringRefresh()
    private val sharedOperatorStatus by lazy {
        controlsRefresh.results { observeOperatorStatus(RtdbConstants.DEFAULT_DEVICE_ID) }
            .shareLatestWhileObserved(monitoringScope)
    }

    /** The database rules accept requests and map leases only from listed accounts. */
    const val NOT_AN_OPERATOR =
        "This phone cannot control GARBY yet. Nothing was sent. Ask the supervisor to set it up."

    private val database by lazy {
        try {
            FirebaseDatabase.getInstance(RtdbConstants.DATABASE_URL)
        } catch (_: Exception) {
            FirebaseDatabase.getInstance()
        }
    }

    private fun DataSnapshot.string(key: String): String? =
        (child(key).value as? String)?.takeIf { it.isNotBlank() }

    private fun DataSnapshot.bool(key: String): Boolean? = child(key).value as? Boolean

    private fun DataSnapshot.long(key: String): Long? = (child(key).value as? Number)?.toLong()

    private fun DataSnapshot.double(key: String): Double? = (child(key).value as? Number)?.toDouble()

    private fun snapshots(path: String): Flow<DataSnapshot> = callbackFlow {
        val ref = database.getReference(path)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }.conflate()

    private fun requireValid(deviceId: String) {
        require(validDeviceId.matches(deviceId)) { "Invalid device id" }
    }

    /** The Pi's mirror of its Controls tab; null until the Pi has written one. */
    fun operatorStatus(deviceId: String = RtdbConstants.DEFAULT_DEVICE_ID): Flow<OperatorStatus?> =
        operatorStatusUpdates(deviceId).map { it.getOrThrow() }

    internal fun operatorStatusUpdates(deviceId: String): Flow<Result<OperatorStatus?>> {
        requireValid(deviceId)
        return if (deviceId == RtdbConstants.DEFAULT_DEVICE_ID) sharedOperatorStatus
        else controlsRefresh.results { observeOperatorStatus(deviceId) }
    }

    private fun observeOperatorStatus(deviceId: String): Flow<OperatorStatus?> {
        return snapshots("devices/$deviceId/operator").map { extractStatus(it) }
            .distinctUntilChanged().conflate().flowOn(GarbyDispatchers.background)
    }

    internal fun extractStatus(snapshot: DataSnapshot): OperatorStatus? {
        if (!snapshot.exists()) return null
        val launcher = snapshot.child("launcher")
        return OperatorStatus(
            updatedAtMs = snapshot.long("updatedAt") ?: 0L,
            supported = snapshot.bool("supported") ?: false,
            connected = snapshot.bool("connected") ?: false,
            pending = snapshot.bool("pending") ?: false,
            emergencyStopped = snapshot.bool("emergencyStopped"),
            ultrasonicEnabled = snapshot.bool("ultrasonicEnabled"),
            frontRangeState = FrontRangeState.fromWire(snapshot.string("frontRangeState")),
            canConfigure = snapshot.bool("canConfigure") ?: false,
            canRelease = snapshot.bool("canRelease") ?: false,
            canContinue = snapshot.bool("canContinue") ?: false,
            canReverse = snapshot.bool("canReverse") ?: false,
            canReset = snapshot.bool("canReset") ?: false,
            canPowerPi = snapshot.bool("canPowerPi"),
            message = snapshot.string("message").orEmpty(),
            robotState = snapshot.string("robotState").orEmpty(),
            frontReadOnly = snapshot.bool("frontReadOnly") ?: false,
            backReadOnly = snapshot.bool("backReadOnly") ?: false,
            sideReadOnly = snapshot.bool("sideReadOnly") ?: false,
            readOnlyAllowed = snapshot.bool("readOnlyAllowed") ?: false,
            motionHold = snapshot.string("motionHold").orEmpty(),
            zones = snapshot.string("zones").orEmpty(),
            routeLeg = snapshot.string("routeLeg").orEmpty(),
            people = (snapshot.long("people") ?: 0L).toInt(),
            objects = (snapshot.long("objects") ?: 0L).toInt(),
            developerEnabled = snapshot.bool("developerEnabled") ?: false,
            developerPending = snapshot.bool("developerPending") ?: false,
            developerResult = snapshot.string("developerResult").orEmpty(),
            developerMessage = snapshot.string("developerMessage").orEmpty(),
            developerBlocked = snapshot.string("developerBlocked").orEmpty(),
            developerRun = extractRun(snapshot.child("developerRun")),
            launcherMode = launcher.string("mode").orEmpty(),
            launcherStartedAtMs = launcher.long("startedAt") ?: 0L,
            software = launcher.string("software").orEmpty(),
            boards = launcher.child("boards").children.joinToString { "${it.key} ${it.value}" },
            bootStart = launcher.bool("bootStart"),
            parts = parseParts(snapshot.child("parts").value),
            route = parseRouteStatus(snapshot.child("route").value),
            trip = parseTripProgress(snapshot.child("trip").value),
            phoneNudgeHold = snapshot.bool("phoneNudgeHold") == true,
            runStartLimits = snapshot.long("runStartLimits")?.toInt() ?: 1,
            alarm = snapshot.child("automation").string("alarm"),
            alarmWaits = snapshot.child("automation").string("waiting").orEmpty()
        )
    }

    /** The Pi's RunStart tab; null from robot software that does not publish it. */
    private fun extractRun(run: DataSnapshot): DeveloperRun? {
        if (!run.exists()) return null
        return DeveloperRun(
            known = run.bool("known") ?: false,
            place = RunPlace.fromWire(run.string("place")),
            running = run.bool("running") ?: false,
            waitingRelease = run.bool("waitingRelease") ?: false,
            mode = run.string("mode").orEmpty(),
            message = run.string("message").orEmpty(),
            steps = parseRunSteps(run.string("steps")),
            step = (run.long("step") ?: 0L).toInt(),
            done = run.long("done")?.toInt(),
            speed = run.long("speed")?.toInt(),
            accel = run.long("accel")?.toInt(),
            runningStep = run.long("runningStep")?.toInt()
        )
    }

    /** The one operator request and what the Pi made of it. */
    fun operatorCommand(deviceId: String = RtdbConstants.DEFAULT_DEVICE_ID): Flow<OperatorCommand?> {
        requireValid(deviceId)
        return snapshots("devices/$deviceId/commands/operator").map { extractCommand(it) }
            .conflate().flowOn(GarbyDispatchers.background)
    }

    private fun extractCommand(snapshot: DataSnapshot): OperatorCommand? {
        if (!snapshot.exists()) return null
        return OperatorCommand(
            requestId = snapshot.string("requestId").orEmpty(),
            requestedAtMs = snapshot.long("requestedAt") ?: 0L,
            requestedBy = snapshot.string("requestedBy").orEmpty(),
            action = snapshot.string("action").orEmpty(),
            status = OperatorCommandStatus.fromWire(snapshot.string("status")),
            reason = snapshot.string("reason")
        )
    }

    /** The newest published scan; null until one arrives or when it cannot be decoded. */
    fun mapFrame(deviceId: String = RtdbConstants.DEFAULT_DEVICE_ID): Flow<MapFrame?> {
        requireValid(deviceId)
        return snapshots("devices/$deviceId/map/frame").map { extractFrame(it) }
            .conflate().flowOn(GarbyDispatchers.background)
    }

    internal fun frontRangeSweepFrames(deviceId: String): Flow<FrontRangeSweepFrame?> {
        requireValid(deviceId)
        return snapshots("devices/$deviceId/map/frontRange").map { decodeFrontRangeSweep(it.value) }
            .conflate().flowOn(GarbyDispatchers.background)
    }

    internal suspend fun writeFrontRangeSweepLease(
        deviceId: String, id: String, uid: String, update: SweepLeaseUpdate
    ): SweepLeaseResult {
        requireValid(deviceId)
        val expiresAt = GarbyRealtimeDb.serverNowMs() + 3_500L
        val ref = database.getReference("devices/$deviceId/commands/frontRangeMap")
        return withTimeoutOrNull(1_500L) {
            suspendCancellableCoroutine { continuation ->
                ref.runTransaction(object : Transaction.Handler {
                    override fun doTransaction(data: MutableData): Transaction.Result {
                        if (!continuation.isActive) return Transaction.abort()
                        // An empty local cache can precede a live server value. Let the
                        // transaction compare it before a renew or release decides ownership.
                        if (data.value == null && update != SweepLeaseUpdate.Start) return Transaction.success(data)
                        val now = GarbyRealtimeDb.serverNowMs()
                        val previousExpiry = (data.child("expiresAt").value as? Number)?.toLong() ?: 0L
                        val ours = data.child("id").value == id && data.child("by").value == uid
                        when (update) {
                            SweepLeaseUpdate.Start -> {
                                if (previousExpiry > now || expiresAt <= now) return Transaction.abort()
                                data.value = mapOf("id" to id, "by" to uid, "expiresAt" to expiresAt)
                            }
                            SweepLeaseUpdate.Renew -> {
                                if (!ours || previousExpiry <= now || expiresAt <= previousExpiry) {
                                    return Transaction.abort()
                                }
                                data.child("expiresAt").value = expiresAt
                            }
                            SweepLeaseUpdate.Release -> {
                                if (!ours) return Transaction.abort()
                                data.value = null
                            }
                        }
                        return Transaction.success(data)
                    }

                    override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                        if (continuation.isActive) continuation.resume(when {
                            error?.code == DatabaseError.PERMISSION_DENIED -> SweepLeaseResult.Denied
                            error != null -> SweepLeaseResult.Unconfirmed
                            committed && (update == SweepLeaseUpdate.Release || snapshot?.child("id")?.value == id) ->
                                SweepLeaseResult.Held
                            else -> SweepLeaseResult.Occupied
                        })
                    }
                }, false)
            }
        } ?: SweepLeaseResult.Unconfirmed
    }

    /** Sleeping maps retain only this scalar listener, rather than a decoded scan/snapshot. */
    fun mapTimestamp(deviceId: String = RtdbConstants.DEFAULT_DEVICE_ID): Flow<Long> {
        requireValid(deviceId)
        return snapshots("devices/$deviceId/map/frame/at")
            .map { (it.value as? Number)?.toLong() ?: 0L }
            .distinctUntilChanged().flowOn(GarbyDispatchers.background)
    }

    private fun extractFrame(snapshot: DataSnapshot): MapFrame? {
        if (!snapshot.exists() || snapshot.long("v") != 1L) return null
        val distances = decodeDistances(snapshot.string("d")) ?: return null
        return MapFrame(
            seq = snapshot.long("seq") ?: 0L,
            atMs = snapshot.long("at") ?: 0L,
            ageMs = (snapshot.long("ageMs") ?: 0L).toInt(),
            distancesCm = distances,
            markers = decodeMarkers(snapshot.child("m").value),
            zones = snapshot.string("z").orEmpty(),
            path = snapshot.string("p").orEmpty(),
            hold = snapshot.string("hold").orEmpty(),
            wallLeftCm = snapshot.double("wl"),
            wallRightCm = snapshot.double("wr"),
            headingDeg = snapshot.double("h"),
            frontRange = decodeFrontRange(snapshot.child("frontRange").value)
        )
    }

    /** The Pi's log lines (Logs page), oldest first; written only while a lease is held. */
    fun logLines(deviceId: String = RtdbConstants.DEFAULT_DEVICE_ID): Flow<List<LogLine>> {
        requireValid(deviceId)
        return snapshots("devices/$deviceId/logs/lines").map { parseLogLines(it.value) }
            .conflate().flowOn(GarbyDispatchers.background)
    }

    /**
     * Tell the Pi somebody is watching the map. Failure only means no frames arrive, and a write
     * that times out never ends the caller's renewal loop.
     */
    suspend fun renewMapLease(deviceId: String, uid: String): MapLease =
        renewLease(deviceId, "map", uid)

    /** The same for the Logs page: the Pi writes its log only while this lease is fresh. */
    suspend fun renewLogLease(deviceId: String, uid: String): MapLease =
        renewLease(deviceId, "logs", uid)

    private suspend fun renewLease(deviceId: String, name: String, uid: String): MapLease {
        requireValid(deviceId)
        return try {
            withTimeout(RtdbConstants.WRITE_TIMEOUT_MS.milliseconds) {
                suspendCancellableCoroutine<MapLease> { continuation ->
                    database.getReference("devices/$deviceId/commands/$name").setValue(
                        mapOf("leaseAt" to ServerValue.TIMESTAMP, "by" to uid),
                        DatabaseReference.CompletionListener { error, _ ->
                            if (error != null) Log.w(TAG, "Lease $name not renewed: ${error.message}")
                            if (continuation.isActive) continuation.resume(leaseOutcome(error))
                        }
                    )
                }
            }
        } catch (_: TimeoutCancellationException) {
            Log.w(TAG, "Lease $name not confirmed in time")
            MapLease.Failed
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Lease $name not renewed", error)
            MapLease.Failed
        }
    }

    private fun leaseOutcome(error: DatabaseError?): MapLease = when {
        error == null -> MapLease.Held
        error.code == DatabaseError.PERMISSION_DENIED -> MapLease.NotAnOperator
        else -> MapLease.Failed
    }

    /** Keep the ordinary three-argument API alongside configured developer requests. */
    suspend fun send(deviceId: String, uid: String, action: OperatorAction): OperatorSubmission =
        send(deviceId, uid, action, sensors = null, fast = null)

    /** Bench tests and nudges: no RunStart list. */
    suspend fun send(deviceId: String, uid: String, action: OperatorAction, sensors: Int?, fast: Boolean?): OperatorSubmission =
        send(deviceId, uid, action, sensors, fast, run = null)

    internal suspend fun writeNudgeLease(deviceId: String, lease: PhoneNudgeLease, update: NudgeLeaseUpdate): Boolean {
        requireValid(deviceId)
        val expiresAt = GarbyRealtimeDb.serverNowMs() + OperatorLimits.PHONE_NUDGE_LEASE_MS
        val ref = database.getReference("devices/$deviceId/commands/nudge")
        return withTimeoutOrNull(1000L) {
            suspendCancellableCoroutine { continuation ->
                ref.runTransaction(object : Transaction.Handler {
                    override fun doTransaction(data: MutableData): Transaction.Result {
                        if (!continuation.isActive) return Transaction.abort()
                        val now = GarbyRealtimeDb.serverNowMs()
                        val live = ((data.child("expiresAt").value as? Number)?.toLong() ?: 0L) > now
                        val ours = data.child("sessionId").value == lease.sessionId && data.child("by").value == lease.uid
                        data.value = when (update) {
                            NudgeLeaseUpdate.Start -> {
                                if (live || now >= expiresAt) return Transaction.abort()
                                mapOf("sessionId" to lease.sessionId, "by" to lease.uid,
                                    "direction" to lease.action.wire.takeLast(1), "fast" to lease.fast,
                                    "startedAt" to lease.startedAtMs, "expiresAt" to expiresAt)
                            }
                            NudgeLeaseUpdate.Renew -> {
                                if (!ours || !live || now >= expiresAt) return Transaction.abort()
                                data.child("expiresAt").value = expiresAt
                                return Transaction.success(data)
                            }
                            NudgeLeaseUpdate.Release -> {
                                if (!ours) return Transaction.abort()
                                null
                            }
                        }
                        return Transaction.success(data)
                    }

                    override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                        if (continuation.isActive) continuation.resume(error == null && committed)
                    }
                }, false)
            }
        } ?: false
    }

    /**
     * Write one operator request. The transaction refuses to overwrite a request the Pi is still
     * working on, except for an emergency stop, which always goes through. [run] is Start run's
     * list (`program`, `speed`, `accel`); nothing else carries those fields.
     */
    suspend fun send(
        deviceId: String,
        uid: String,
        action: OperatorAction,
        sensors: Int?,
        fast: Boolean?,
        run: RunProgram?
    ): OperatorSubmission {
        requireValid(deviceId)
        require(uid.isNotBlank())
        if (!NetworkConnectivityManager.isNetworkConnected()) {
            return OperatorSubmission.NotSent("This phone is offline. Nothing was sent.")
        }
        val requestId = UUID.randomUUID().toString().replace("-", "")
        var attempted = false
        try {
            return withTimeout(RtdbConstants.WRITE_TIMEOUT_MS.milliseconds) {
                val ref = database.getReference("devices/$deviceId/commands/operator")
                attempted = true
                suspendCancellableCoroutine<OperatorSubmission> { continuation ->
                    ref.runTransaction(object : Transaction.Handler {
                        override fun doTransaction(data: MutableData): Transaction.Result {
                            val replaceable = canReplaceOperatorCommand(
                                action = action,
                                existingStatus = data.child("status").value as? String,
                                existingRequestedAtMs = (data.child("requestedAt").value as? Number)?.toLong(),
                                exists = data.value != null,
                                nowMs = GarbyRealtimeDb.serverNowMs(),
                                existingAction = data.child("action").value as? String
                            )
                            if (!continuation.isActive || !replaceable) return Transaction.abort()
                            val payload = mutableMapOf<String, Any>(
                                "version" to 1,
                                "requestId" to requestId,
                                "requestedAt" to ServerValue.TIMESTAMP,
                                "requestedBy" to uid,
                                "action" to action.wire,
                                "status" to "pending"
                            )
                            if (sensors != null) payload["sensors"] = sensors
                            if (fast != null) payload["fast"] = fast
                            if (run != null) {
                                payload["program"] = run.wire
                                payload["speed"] = run.speed
                                payload["accel"] = run.accel
                            }
                            data.value = payload
                            return Transaction.success(data)
                        }

                        override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                            if (!continuation.isActive) return
                            when {
                                // Refused by the rules: nothing reached GARBY.
                                error?.code == DatabaseError.PERMISSION_DENIED ->
                                    continuation.resume(OperatorSubmission.NotSent(NOT_AN_OPERATOR))
                                error != null -> continuation.resumeWithException(error.toException())
                                !committed -> continuation.resume(OperatorSubmission.NotSent(
                                    "GARBY is still handling the previous request. Nothing was sent."))
                                snapshot?.string("requestId") == requestId ->
                                    continuation.resume(OperatorSubmission.Sent(requestId))
                                else -> continuation.resume(OperatorSubmission.Unconfirmed(
                                    "The request was not confirmed. Check GARBY before trying again."))
                            }
                        }
                    }, false) // Never show a local, unsent request as written.
                }
            }
        } catch (error: CancellationException) {
            if (error !is TimeoutCancellationException) throw error
        } catch (error: Exception) {
            Log.w(TAG, "Operator request failed", error)
        }
        return if (attempted) {
            OperatorSubmission.Unconfirmed("Delivery was not confirmed. Check GARBY before trying again.")
        } else {
            OperatorSubmission.NotSent("Nothing was sent.")
        }
    }
}

/**
 * Keep only the current scan. After ten seconds without a new usable acquisition, detach the
 * large frame listener and watch only its timestamp. A fresh timestamp wakes it automatically.
 * The caller owns the small publication lease so a recovered Pi can still wake a sleeping map.
 */
suspend fun observeMapSession(
    frames: () -> Flow<MapFrame?>,
    timestamps: () -> Flow<Long>,
    nowMs: () -> Long,
    onFrame: (MapFrame) -> Unit,
    onSleep: () -> Unit
) {
    var lastAt = 0L
    var lastSeq = -1L
    while (true) {
        coroutineScope {
            val updates = Channel<MapFrame>(Channel.CONFLATED)
            val collector = launch {
                var observedAt = lastAt
                var observedSeq = lastSeq
                try {
                    frames().collect { frame ->
                        if (frame != null && !frame.isStale(nowMs()) &&
                            (frame.atMs != observedAt || frame.seq != observedSeq)
                        ) {
                            observedAt = frame.atMs
                            observedSeq = frame.seq
                            updates.send(frame)
                        }
                    }
                } finally {
                    updates.close()
                }
            }
            try {
                while (true) {
                    val frame = withTimeoutOrNull(OperatorLimits.MAP_SLEEP_AFTER_MS) {
                        updates.receiveCatching().getOrNull()
                    } ?: break
                    lastAt = frame.atMs
                    lastSeq = frame.seq
                    onFrame(frame)
                }
            } finally {
                collector.cancelAndJoin()
                updates.cancel()
            }
        }
        onSleep()
        timestamps().first { stamp ->
            stamp > 0L && stamp != lastAt &&
                nowMs() - stamp in -30_000L..OperatorLimits.MAP_STALE_AFTER_MS
        }
    }
}
