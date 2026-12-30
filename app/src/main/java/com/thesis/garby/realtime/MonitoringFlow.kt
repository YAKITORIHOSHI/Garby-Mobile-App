package com.thesis.garby.realtime

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update

/** One inexpensive time source; the gateway shares it only while screens are observing. */
internal fun monitoringClock(nowMs: () -> Long = System::currentTimeMillis): Flow<Long> = flow {
    while (currentCoroutineContext().isActive) {
        emit(nowMs())
        delay(RtdbConstants.RETURN_TICK_MS)
    }
}.conflate()

/**
 * Multiple screens share one listener, which detaches as soon as the last observer leaves.
 * Reset replay on stop: resuming must await a new callback before showing live readiness.
 * Share failures as values internally so each observer's normal error handling still runs.
 */
internal fun <T> Flow<T>.shareWhileObserved(scope: CoroutineScope): Flow<T> =
    monitoringResults().shareLatestWhileObserved(scope).map { it.getOrThrow() }

internal fun <T> Flow<T>.monitoringResults(): Flow<Result<T>> =
    map<T, Result<T>> { Result.success(it) }.reattaching { error -> emit(Result.failure(error)) }

private val REATTACH_DELAYS_MS = longArrayOf(1_000L, 2_000L, 5_000L, 10_000L)

/**
 * Attaches a listener again for as long as somebody observes it; [onFailure] says what to show
 * meanwhile. After a night asleep the phone's sign-in has expired and the server ends each
 * listener once. They stayed ended, so the app never recovered (owner, 2026-12-24).
 */
internal fun <T> Flow<T>.reattaching(onFailure: suspend FlowCollector<T>.(Throwable) -> Unit): Flow<T> = flow {
    var failures = 0
    emitAll(onEach { failures = 0 }.retryWhen { error, _ ->
        if (error is CancellationException) return@retryWhen false
        onFailure(error)
        delay(REATTACH_DELAYS_MS[failures.coerceAtMost(REATTACH_DELAYS_MS.lastIndex)])
        failures++
        true
    })
}

internal fun <T> Flow<T>.shareLatestWhileObserved(scope: CoroutineScope): Flow<T> =
    this
        // Override shareIn's default buffered queue too. A slow screen needs the newest
        // status, not dozens of previously decoded snapshots after it catches up.
        .conflate()
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
            replay = 1
        )

/** Replace the active Firebase listeners so they synchronize again without reconnecting the app. */
internal class MonitoringRefresh {
    private val requests = MutableStateFlow(0L)

    fun request() = requests.update { it + 1L }

    suspend fun observe(subscribe: suspend () -> Unit) {
        requests.collectLatest { subscribe() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> results(subscribe: () -> Flow<T>): Flow<Result<T>> =
        requests.flatMapLatest { subscribe().monitoringResults() }.buffer(0)
}
