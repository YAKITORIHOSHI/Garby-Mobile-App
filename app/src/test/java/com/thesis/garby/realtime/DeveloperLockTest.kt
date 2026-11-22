package com.thesis.garby.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Developer section's password check (owner, 2026-11-20). The real password is not written
 * here: the repository is public and the app keeps only its digest. These tests use a word of
 * their own.
 */
class DeveloperLockTest {
    private val word = "open-the-bench"
    private val digest = DeveloperLock.sha256(word)

    @Test
    fun theDigestIsSha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", DeveloperLock.sha256("abc"))
    }

    @Test
    fun theRightWordOpensIt() {
        assertTrue(DeveloperLock.matches(word, digest))
        // A phone keyboard's leading or trailing space does not count.
        assertTrue(DeveloperLock.matches(" $word ", digest))
    }

    @Test
    fun anythingElseKeepsItLocked() {
        for (typed in listOf("", " ", "open", "Open-the-bench", "OPEN-THE-BENCH", "open the bench", "${word}x")) {
            assertFalse(typed, DeveloperLock.matches(typed, digest))
        }
        // The app's own password is none of these.
        for (typed in listOf("", "garby", "password", "1234", word)) assertFalse(typed, DeveloperLock.matches(typed))
    }
}
