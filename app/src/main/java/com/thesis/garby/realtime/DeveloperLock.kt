package com.thesis.garby.realtime

import java.security.MessageDigest

/**
 * The password of the Controls tab's Developer section (owner, 2026-11-20: "Add password for
 * 'Developer' section"). It keeps the bench tools, route tests and "Where GARBY is" away from
 * everyday use. It is a convenience lock, not access control: the check runs on the phone, and
 * what a phone may ask GARBY to do is still decided by the database rules and the Pi's own gates.
 * Only the SHA-256 digest of the password is in the app, never the word itself.
 */
object DeveloperLock {
    private const val DIGEST = "e110c1fb3c51812e7127f44cb5eef58b580da6cce8fd05bcc8faa1249965a661"

    /** Spaces a phone keyboard adds around the word do not count; the letters must match exactly. */
    fun matches(typed: String): Boolean = matches(typed, DIGEST)

    /** The check itself, against any digest (tests use their own word, never the real one). */
    internal fun matches(typed: String, digest: String): Boolean = sha256(typed.trim()) == digest

    internal fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
