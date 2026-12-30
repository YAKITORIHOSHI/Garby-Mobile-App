package com.thesis.garby.notifications

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.thesis.garby.firestore.KEY_LOGIN_AT
import com.thesis.garby.firestore.loginStore
import com.thesis.garby.network.NetworkConnectivityManager
import com.thesis.garby.performance.GarbyDispatchers
import com.thesis.garby.realtime.AlertEvent
import com.thesis.garby.realtime.ConnectionState
import com.thesis.garby.realtime.GarbyRealtimeDb
import com.thesis.garby.realtime.OperatorDb
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RobotAlertTracker
import com.thesis.garby.realtime.RouteArrival
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch

/**
 * Posts GARBY's alerts (realtime/RobotAlerts.kt) for as long as a user is signed in, whichever
 * screen is open or none: it lives with the app's process, not with a screen. Android can still
 * stop a backgrounded app; the alerts then start again when it is opened. Reaching a phone whose
 * app is closed needs a push sent by the Pi, which does not exist yet.
 *
 * Display only, like the mirror it reads: it never writes to the database or the robot.
 */
object RobotAlertWatcher {
    private const val TAG = "GarbyAlerts"
    private const val RETRY_MS = 15_000L

    private val scope by lazy { CoroutineScope(SupervisorJob() + GarbyDispatchers.background) }

    @Volatile
    private var job: Job? = null

    /** Idempotent. Called once at process start; it follows sign-in and sign-out by itself. */
    fun start(context: Context) {
        val app = context.applicationContext
        synchronized(this) {
            if (job?.isActive == true) return
            job = scope.launch {
                signedInUser(app).collectLatest { uid ->
                    if (uid.isEmpty()) GarbyNotificationHelper.cancelAlerts(app) else watch(app)
                }
            }
        }
    }

    private suspend fun watch(context: Context) {
        val tracker = RobotAlertTracker()
        try {
            combine(
                OperatorDb.operatorStatus().retrying("Operator status"),
                GarbyRealtimeDb.deviceStatus().map { it.lastArrival }.retrying("Device status"),
                GarbyRealtimeDb.connectionState.map { it is ConnectionState.Connected },
                NetworkConnectivityManager.isInternetAvailable,
                GarbyRealtimeDb.monitoringTimeMs
            ) { status: OperatorStatus?, arrival: RouteArrival?, cloud: Boolean, online: Boolean, _: Long ->
                tracker.update(status, arrival, GarbyRealtimeDb.serverNowMs(), online, cloud)
            }.collect { events ->
                events.forEach { event ->
                    when (event) {
                        is AlertEvent.Show -> GarbyNotificationHelper.showAlert(context, event.alert)
                        is AlertEvent.Clear -> GarbyNotificationHelper.cancelAlert(context, event.kind)
                    }
                }
            }
        } finally {
            // Signed out (or the process is going): what was shown no longer follows the robot.
            GarbyNotificationHelper.cancelAlerts(context)
        }
    }

    /** A listener the database cancelled (rules, a token refresh) is tried again, not lost. */
    private fun <T> Flow<T>.retrying(what: String): Flow<T> = retryWhen { cause, _ ->
        if (cause is CancellationException) return@retryWhen false
        Log.w(TAG, "$what stream failed; retrying", cause)
        delay(RETRY_MS)
        true
    }

    /** Empty after "Sign out", which keeps the phone's Firebase user. */
    private fun signedInUser(context: Context): Flow<String> = callbackFlow {
        val auth = FirebaseAuth.getInstance()
        val login = loginStore(context)
        fun update() {
            trySend(if (login.contains(KEY_LOGIN_AT)) auth.currentUser?.uid.orEmpty() else "")
        }
        val onUser = FirebaseAuth.AuthStateListener { update() }
        val onLogin = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> update() }
        auth.addAuthStateListener(onUser)
        login.registerOnSharedPreferenceChangeListener(onLogin)
        awaitClose {
            auth.removeAuthStateListener(onUser)
            login.unregisterOnSharedPreferenceChangeListener(onLogin)
        }
    }.distinctUntilChanged().conflate()
}
