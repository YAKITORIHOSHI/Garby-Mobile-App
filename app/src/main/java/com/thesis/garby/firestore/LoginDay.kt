package com.thesis.garby.firestore

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Everybody starts the day on the start page: a login ends at 5 in the morning (owner, 2026-12-24). */
private val LOGIN_ENDS_AT: LocalTime = LocalTime.of(5, 0)

/** The phone's clock may be corrected by a moment right after the login. */
private const val CLOCK_CORRECTION_MS = 60_000L

fun loginEndsAtMs(loginAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val login = Instant.ofEpochMilli(loginAtMs).atZone(zone)
    val day = if (login.toLocalTime() < LOGIN_ENDS_AT) login.toLocalDate() else login.toLocalDate().plusDays(1)
    return day.atTime(LOGIN_ENDS_AT).atZone(zone).toInstant().toEpochMilli()
}

fun loginIsValid(loginAtMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    loginAtMs > 0L && nowMs >= loginAtMs - CLOCK_CORRECTION_MS && nowMs < loginEndsAtMs(loginAtMs, zone)

/** When the last login began; gone after "Sign out". */
internal const val KEY_LOGIN_AT = "loginAt"

internal fun loginStore(context: Context): SharedPreferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)
