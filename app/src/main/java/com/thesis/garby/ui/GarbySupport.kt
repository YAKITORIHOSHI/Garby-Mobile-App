package com.thesis.garby.ui

/**
 * Customer support (owner, 2026-11-20): one address, opened in the phone's own email app from
 * the Start screen and the "How to use GARBY" guide. The button shows [label], not the address.
 */
object GarbySupport {
    const val address = "garby039@gmail.com"
    const val label = "Contact Customer Support"
    const val subject = "GARBY support"

    /** A mailto link (RFC 6068) to [address] with [subject] filled in. */
    val mailto: String = "mailto:$address?subject=${percentEncode(subject)}"

    /** Percent-encodes everything but RFC 3986 unreserved characters, as UTF-8. */
    internal fun percentEncode(text: String): String = buildString {
        text.toByteArray(Charsets.UTF_8).forEach { byte ->
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (code < 0x80 && (char.isLetterOrDigit() || char in "-._~")) append(char)
            else append('%').append("%02X".format(code))
        }
    }
}
