package com.thesis.garby.firestore

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.installations.FirebaseInstallations
import com.thesis.garby.network.NetworkConnectivityManager
import com.thesis.garby.network.watchSessionInternet
import com.thesis.garby.performance.GarbyDispatchers
import com.thesis.garby.realtime.GarbyRealtimeDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Single source of truth for Firebase authentication.
 *
 * The prototype uses Firebase anonymous auth. No password or service
 * credential is embedded in the APK. FirebaseAuth itself owns token refresh;
 * duplicating that lifecycle in application code creates conflicting states.
 *
 * A login lasts until 5 in the morning (LoginDay.kt). An outage, a night's sleep and the daily end
 * all keep the phone's identity, which the supervisor approved once; only Sign out drops it.
 */
class AuthViewModel(app: Application) : AndroidViewModel(app) {

    private companion object {
        const val TAG = "AuthViewModel"
        const val SIGN_IN_TIMEOUT_MS = 15_000L
        const val OFFLINE_MESSAGE = "No internet connection. GARBY opens by itself when it is back."
        const val USER_DISABLED = "ERROR_USER_DISABLED"

        /** After this long in the background the database connection is opened afresh. */
        const val RECONNECT_AFTER_MS = 20_000L
        const val OFFLINE_RECHECK_MS = 3_000L
        const val LOGIN_RECHECK_MS = 20_000L
    }

    private val firebaseAuth = FirebaseAuth.getInstance()
    private val session = loginStore(app)
    private val onScreen = MutableStateFlow(false)
    private var leftScreenAtMs = 0L

    private val _authState = MutableStateFlow<AuthState>(
        if (loggedInToday()) AuthState.Authenticated else AuthState.Unauthenticated
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn.asStateFlow()
    val internetAvailable: StateFlow<Boolean> = NetworkConnectivityManager.isInternetAvailable

    private val _signInError = MutableStateFlow<String?>(null)
    val signInError: StateFlow<String?> = _signInError.asStateFlow()

    private var signInJob: Job? = null
    private var offlineConfirmed = false
    private var sessionClosed = false
    private val sessionEndListeners = linkedSetOf<() -> Unit>()

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val authenticated = auth.currentUser != null
        if (authenticated) {
            // An asynchronous sign-in can finish after its waiting coroutine was cancelled.
            if (offlineConfirmed || sessionClosed) {
                _authState.value = AuthState.Unauthenticated
                _isSigningIn.value = false
                return@AuthStateListener
            }
            _signInError.value = null
            publishMessagingInstallationId()
            // While signIn() is in flight, the coroutine drives the state
            // change so background RTDB warm-up completes before routing.
            if (_isSigningIn.value) return@AuthStateListener
        }
        if (!authenticated && _authState.value is AuthState.Authenticated) clearSessionState()
        _authState.value = if (loggedInToday()) {
            AuthState.Authenticated
        } else {
            AuthState.Unauthenticated
        }
        _isSigningIn.value = false
    }

    init {
        firebaseAuth.addAuthStateListener(authStateListener)
        viewModelScope.launch {
            watchSessionInternet(
                internet = internetAvailable,
                onScreen = onScreen,
                onOnline = {
                    if (offlineConfirmed) resumeSession()
                },
                onOffline = {
                    offlineConfirmed = true
                    endSession(OFFLINE_MESSAGE)
                }
            )
        }
        viewModelScope.launch {
            combine(onScreen, internetAvailable) { shown, online -> shown && !online }.collectLatest { offline ->
                while (offline) {
                    delay(OFFLINE_RECHECK_MS)
                    NetworkConnectivityManager.refresh(getApplication())
                }
            }
        }
        viewModelScope.launch {
            combine(onScreen, _authState) { shown, state -> shown && state is AuthState.Authenticated }
                .collectLatest { open ->
                    // Checked against the clock: a timer stands still while the phone sleeps.
                    while (open) {
                        if (!loggedInToday()) endSession(null)
                        delay(LOGIN_RECHECK_MS)
                    }
                }
        }
    }

    private fun loggedInToday(): Boolean =
        firebaseAuth.currentUser != null && loginIsValid(session.getLong(KEY_LOGIN_AT, 0L), System.currentTimeMillis())

    /** The activity came on screen or left it. */
    fun setOnScreen(shown: Boolean) {
        if (shown) {
            NetworkConnectivityManager.refresh(getApplication())
            if (leftScreenAtMs > 0L && SystemClock.elapsedRealtime() - leftScreenAtMs > RECONNECT_AFTER_MS) {
                GarbyRealtimeDb.reconnect()
            }
        } else {
            leftScreenAtMs = SystemClock.elapsedRealtime()
        }
        onScreen.value = shown
    }

    /** The internet is back: the day's login still holds, so nobody has to press anything. */
    private fun resumeSession() {
        offlineConfirmed = false
        if (_signInError.value == OFFLINE_MESSAGE) _signInError.value = null
        if (!loggedInToday()) return
        sessionClosed = false
        GarbyRealtimeDb.reconnect()
        _authState.value = AuthState.Authenticated
    }

    /** The authenticated UI registers its two activity-scoped workflow resets. */
    fun addSessionEndListener(listener: () -> Unit) {
        sessionEndListeners.add(listener)
    }

    fun removeSessionEndListener(listener: () -> Unit) {
        sessionEndListeners.remove(listener)
    }

    private fun clearSessionState() {
        sessionEndListeners.toList().forEach { it() }
    }

    /** FCM registers this app instance by its Firebase Installation ID; see the messaging service. */
    private fun publishMessagingInstallationId() {
        FirebaseInstallations.getInstance().id.addOnCompleteListener { task ->
            val installationId = if (task.isSuccessful) task.result else null
            if (!installationId.isNullOrBlank()) {
                GarbyRealtimeDb.saveMessagingInstallationId(installationId)
            }
        }
    }

    fun signIn() {
        if (_isSigningIn.value) return
        if (!internetAvailable.value || !NetworkConnectivityManager.isNetworkConnected()) {
            _signInError.value = "This phone is offline. Connect to the internet and try again."
            return
        }
        _signInError.value = null
        _isSigningIn.value = true
        sessionClosed = false

        signInJob?.cancel()
        signInJob = viewModelScope.launch(GarbyDispatchers.background) {
            var authenticated = false
            try {
                withTimeout(SIGN_IN_TIMEOUT_MS) {
                    // A known phone keeps its identity; the service confirms it is still accepted.
                    try {
                        firebaseAuth.currentUser?.getIdToken(true)?.await()
                    } catch (e: FirebaseAuthInvalidUserException) {
                        if (e.errorCode == USER_DISABLED) throw e
                        firebaseAuth.signOut()  // deleted on the server: this phone gets a new identity
                    }
                    if (firebaseAuth.currentUser == null) firebaseAuth.signInAnonymously().await()
                }
                // Warm up Firebase RTDB (lazy init + socket) before the
                // dashboard is routed to, so the transition stays smooth.
                GarbyRealtimeDb.prewarm()
                authenticated = firebaseAuth.currentUser != null
            } catch (_: TimeoutCancellationException) {
                _signInError.value = "Could not connect in time. Check the internet connection and try again."
                authenticated = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidUserException) {
                _signInError.value = "This phone can no longer connect to GARBY. Ask the supervisor."
                authenticated = false
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                _signInError.value = "This phone could not connect to GARBY. Ask the supervisor."
                authenticated = false
            } catch (e: FirebaseAuthException) {
                // The service's own wording is for the log, not for the person holding the phone.
                Log.w(TAG, "Sign-in refused: ${e.errorCode}: ${e.message}")
                _signInError.value = "Could not connect to GARBY. Try again; if it keeps happening, ask the supervisor."
                authenticated = false
            } catch (e: Exception) {
                Log.w(TAG, "Sign-in warm-up error: ${e.message}")
                _signInError.value = "Could not connect. Check the internet connection and try again."
                authenticated = false
            } finally {
                withContext(Dispatchers.Main) {
                    val canEnter = authenticated && !sessionClosed && !offlineConfirmed && internetAvailable.value
                    _authState.value = if (canEnter) {
                        session.edit { putLong(KEY_LOGIN_AT, System.currentTimeMillis()) }
                        publishMessagingInstallationId()
                        AuthState.Authenticated
                    } else {
                        AuthState.Unauthenticated
                    }
                    _isSigningIn.value = false
                }
            }
        }
    }

    /** Ends the day's login. The phone keeps its identity: GARBY's operator list would not know a new one. */
    fun signOut() {
        session.edit { remove(KEY_LOGIN_AT) }
        endSession(null)
    }

    private fun endSession(message: String?) {
        sessionClosed = true
        signInJob?.cancel()
        clearSessionState()
        _signInError.value = message
        _isSigningIn.value = false
        _authState.value = AuthState.Unauthenticated
    }

    override fun onCleared() {
        firebaseAuth.removeAuthStateListener(authStateListener)
        signInJob?.cancel()
    }
}

sealed interface AuthState {
    data object Authenticated : AuthState
    data object Unauthenticated : AuthState
}
