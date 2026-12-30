package com.thesis.garby.realtime

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MonitoringFlowTest {
    @Test
    fun refreshReplacesOneSharedListenerAndKeepsItsObservers() = runTest {
        var active = 0
        var attachments = 0
        val refresh = MonitoringRefresh()
        val shared = refresh.results {
            callbackFlow {
                assertEquals(0, active)
                active++
                trySend(++attachments)
                awaitClose { active-- }
            }
        }.shareLatestWhileObserved(backgroundScope)
        val seen = List(2) { mutableListOf<Int>() }
        val collectors = seen.map { values ->
            backgroundScope.launch { shared.collect { values += it.getOrThrow() } }
        }
        runCurrent()
        seen.forEach { assertEquals(listOf(1), it) }

        refresh.request()
        refresh.request()
        runCurrent()
        seen.forEach { assertEquals(listOf(1, 2), it) }
        assertEquals(1, active)

        collectors.forEach { it.cancel() }
        runCurrent()
        refresh.request()
        runCurrent()
        assertEquals(0, active)
        assertEquals(2, attachments)
    }

    @Test
    fun refreshCanRecoverAfterAListenerIsCancelledByFirebase() = runTest {
        val refresh = MonitoringRefresh()
        var attempts = 0
        val values = mutableListOf<String>()
        backgroundScope.launch {
            refresh.results {
                flow {
                    if (++attempts == 1) error("Permission denied")
                    emit("Live reading")
                }
            }.collect { values += it.getOrElse { error -> error.message.orEmpty() } }
        }
        runCurrent()
        assertEquals(listOf("Permission denied"), values)

        refresh.request()
        runCurrent()
        assertEquals(listOf("Permission denied", "Live reading"), values)
    }

    @Test
    fun threeScreensShareOneClockAndTheClockStopsWithTheLastObserver() = runTest {
        var reads = 0
        val clock = monitoringClock { reads++; testScheduler.currentTime }
            .shareWhileObserved(backgroundScope)
        val seen = List(3) { mutableListOf<Long>() }
        val collectors = seen.map { values ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                clock.collect { values.add(it) }
            }
        }
        runCurrent()
        assertEquals(1, reads)
        advanceTimeBy(3_001)
        runCurrent()
        assertEquals(4, reads) // one producer, not one timer for each screen
        seen.forEach { assertEquals(listOf(0L, 1_000L, 2_000L, 3_000L), it) }
        collectors.forEach { it.cancel() }
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(4, reads)
        val resumed = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            clock.collect { resumed.add(it) }
        }
        runCurrent()
        assertEquals(listOf(testScheduler.currentTime), resumed) // no stale replay on resume
        assertEquals(5, reads)
    }

    @Test
    fun slowObserverSkipsObsoleteTelemetryDuringABurst() = runTest {
        val startBurst = CompletableDeferred<Unit>()
        val resumeObserver = CompletableDeferred<Unit>()
        val shared = flow {
            emit(0)
            startBurst.await()
            for (value in 1..1000) emit(value)
        }.shareWhileObserved(backgroundScope)
        val values = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            shared.collect {
                values.add(it)
                if (it == 0) {
                    startBurst.complete(Unit)
                    resumeObserver.await()
                }
            }
        }
        runCurrent()
        assertEquals(listOf(0), values)
        resumeObserver.complete(Unit)
        runCurrent()
        assertEquals(listOf(0, 1000), values)
    }

    @Test
    fun dashboardAndReturnShareListenerAndResumeWithFreshCallback() = runTest {
        var attachments = 0
        var active = 0
        val shared = callbackFlow {
            active++
            trySend(++attachments)
            awaitClose { active-- }
        }.shareWhileObserved(backgroundScope)

        val dashboardValues = mutableListOf<Int>()
        val returnValues = mutableListOf<Int>()
        val first = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            shared.collect { dashboardValues.add(it) }
        }
        val second = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            shared.collect { returnValues.add(it) }
        }
        runCurrent()
        assertEquals(1, attachments)
        assertEquals(1, active)
        assertEquals(listOf(1), dashboardValues)
        assertEquals(listOf(1), returnValues)

        first.cancel()
        runCurrent()
        assertEquals(1, active)
        second.cancel()
        runCurrent()
        assertEquals(0, active)

        val resumedValues = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            shared.collect { resumedValues.add(it) }
        }
        runCurrent()
        assertEquals(2, attachments)
        assertEquals(listOf(2), resumedValues) // no cached "live" value from session 1
    }

    @Test
    fun sharedListenerFailureReachesBothObserversInsteadOfLeavingLiveCachedState() = runTest {
        var producer: ProducerScope<Int>? = null
        val shared = callbackFlow {
            producer = this
            awaitClose { }
        }.shareWhileObserved(backgroundScope)
        val errors = mutableListOf<Throwable>()
        repeat(2) {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                shared.catch { errors.add(it) }.collect { }
            }
        }
        runCurrent()
        val failure = IllegalStateException("permission denied")
        producer!!.close(failure)
        runCurrent()
        assertEquals(2, errors.size)
        // Coroutine stack-trace recovery can copy exceptions at suspension boundaries.
        errors.forEach {
            assertEquals(failure.javaClass, it.javaClass)
            assertEquals(failure.message, it.message)
        }
    }

    @Test
    fun aListenerTheServerEndedOvernightAttachesAgainByItself() = runTest {
        var attempts = 0
        val shared = MonitoringRefresh().results {
            callbackFlow {
                // The phone's sign-in expired while it slept: the server refuses the listen once.
                if (++attempts == 1) close(IllegalStateException("Permission denied")) else trySend("Live")
                awaitClose { }
            }
        }.shareLatestWhileObserved(backgroundScope)
        // The alert watcher observes for as long as the app's process lives, so opening a screen
        // again never restarted the listener.
        backgroundScope.launch { shared.collect { } }
        val screen = mutableListOf<String>()
        backgroundScope.launch { shared.collect { screen += it.getOrElse { error -> error.message.orEmpty() } } }
        runCurrent()
        assertEquals(listOf("Permission denied"), screen)
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(listOf("Permission denied", "Live"), screen)
    }

    @Test
    fun attachingAgainWaitsLongerEachTimeAndStartsOverAfterAReading() = runTest {
        val attempts = mutableListOf<Long>()
        var refused = true
        backgroundScope.launch {
            flow {
                attempts += testScheduler.currentTime
                if (refused) error("refused")
                emit(1)
                error("ended")
            }.reattaching { }.collect { }
        }
        advanceTimeBy(29_000)
        runCurrent()
        assertEquals(listOf(0L, 1_000L, 3_000L, 8_000L, 18_000L, 28_000L), attempts)
        refused = false
        advanceTimeBy(10_500)
        runCurrent()
        assertEquals(listOf(38_000L, 39_000L), attempts.drop(6))
    }
}
