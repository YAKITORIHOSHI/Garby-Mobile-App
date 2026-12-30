package com.thesis.garby.update

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thesis.garby.network.NetworkConnectivityManager
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface UpdateState {
    data object Checking : UpdateState
    data class Downloading(val percent: Int) : UpdateState

    /** Downloaded and checked: Android's installer asks the person to confirm. */
    data class Ready(val apk: File) : UpdateState
    data class Refused(val message: String) : UpdateState

    /** Nothing newer, no answer, or the person went on: the start page lets them in. */
    data object Done : UpdateState
}

/**
 * Checks the app's published release at every start (owner, 2026-12-24) and downloads a newer one.
 * It never keeps anybody out: without an answer in time the start page goes on, and "Skip" ends it.
 */
class AppUpdateViewModel(app: Application) : AndroidViewModel(app) {
    private companion object {
        const val TAG = "GarbyUpdate"
        const val CHECK_TIMEOUT_MS = 5_000L

        /** Back from a short outage the operator needs GARBY, not another check. */
        const val RECHECK_AFTER_MS = 3_600_000L
        const val OTHER_SIGNER = "A new version is out, but this phone has a test copy that cannot update itself. " +
            "Ask the supervisor to remove this app and install GARBY again."
    }

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Checking)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null
    private var checkedAtMs = 0L

    /** Called whenever the start page opens: with the app, and when the day's login has ended. */
    fun check() {
        if (job?.isActive == true) return
        if (checkedAtMs > 0L && SystemClock.elapsedRealtime() - checkedAtMs < RECHECK_AFTER_MS) return
        _state.value = UpdateState.Checking
        job = viewModelScope.launch {
            NetworkConnectivityManager.isInternetAvailable.first { it }
            checkedAtMs = SystemClock.elapsedRealtime()
            _state.value = try {
                findUpdate()
            } catch (error: IOException) {
                Log.w(TAG, "The update could not be downloaded; the next start tries again", error)
                UpdateState.Done
            }
        }
    }

    /** "Skip for now": the next start asks again. */
    fun skip() {
        job?.cancel()
        _state.value = UpdateState.Done
    }

    private suspend fun findUpdate(): UpdateState {
        val context = getApplication<Application>()
        val folder = updateFolder(context)
        // Its own job: a stuck connection must not hold the start page beyond the time limit.
        val answer = viewModelScope.async(Dispatchers.IO) {
            runCatching {
                fetchRelease()?.takeIf { isUpdate(it, installedCode(context), installedSha256(context)) }
                    .also { if (it == null) folder.deleteRecursively() }
            }.onFailure { Log.i(TAG, "No answer about updates: ${it.message}") }.getOrNull()
        }
        val release = withTimeoutOrNull(CHECK_TIMEOUT_MS) { answer.await() } ?: return UpdateState.Done
        _state.value = UpdateState.Downloading(0)
        return withContext(Dispatchers.IO) {
            val apk = File(folder.apply { mkdirs() }, "GarbyMobileApp.apk")
            // Android may restart the app when the person first allows it to install: no second download.
            if (!apk.exists() || apk.inputStream().use(::sha256) != release.sha256) {
                download(release, apk) { percent ->
                    ensureActive()  // "Skip" ends the download here
                    _state.update { if (it is UpdateState.Downloading) UpdateState.Downloading(percent) else it }
                }
            }
            when (val check = checkApk(context, apk)) {
                ApkCheck.Installable -> UpdateState.Ready(apk)
                // A test copy of the published version itself has nothing to catch up on.
                ApkCheck.OtherSigner ->
                    if (release.versionCode == installedCode(context)) UpdateState.Done else UpdateState.Refused(OTHER_SIGNER)
                ApkCheck.Older, ApkCheck.NotThisApp -> {
                    Log.w(TAG, "The published app is not an update for this phone: $check")
                    UpdateState.Done
                }
            }
        }
    }
}

/** Runs right after an update is installed, also when nobody opens the app: the installer goes. */
class UpdateInstalledReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) updateFolder(context).deleteRecursively()
    }
}
