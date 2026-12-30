package com.thesis.garby.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal const val OFFLINE_CONFIRMATION_MS = 8_000L

/**
 * An outage counts only while the app is on screen: Android cuts a sleeping phone's apps off, and
 * the connection needs a few seconds after the phone is unlocked (owner, 2026-12-24). A handoff
 * between networks may briefly lose validation too. Recovery cancels a pending end of session.
 */
internal suspend fun watchSessionInternet(
    internet: Flow<Boolean>,
    onScreen: Flow<Boolean>,
    confirmationMs: Long = OFFLINE_CONFIRMATION_MS,
    onOnline: () -> Unit,
    onOffline: () -> Unit
) {
    combine(internet, onScreen) { online, shown -> if (online) true else if (shown) false else null }
        .distinctUntilChanged().collectLatest { online ->
            when (online) {
                true -> onOnline()
                false -> {
                    delay(confirmationMs)
                    onOffline()
                }
                null -> Unit
            }
        }
}
