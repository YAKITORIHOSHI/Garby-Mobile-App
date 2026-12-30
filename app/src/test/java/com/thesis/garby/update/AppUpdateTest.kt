package com.thesis.garby.update

import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    private val url = "https://github.com/YAKITORIHOSHI/Garby-Mobile-App/releases/download/most-latest/GarbyMobileApp.apk"
    private val sha = "44dd9c4f".padEnd(64, '0')
    private val notes = "## Install\nInstall version code **10** over the app you have."

    @Test
    fun theReleaseIsReadFromItsNotesAndItsOneApk() {
        assertEquals(AppRelease(10, url, sha), releaseFrom(notes, url, "sha256:$sha"))
        assertEquals(12, releaseFrom("versionCode 12", url, "sha256:$sha")?.versionCode)
        assertNull(releaseFrom("No number here", url, "sha256:$sha")?.versionCode)
        // Nothing is offered that could not be checked after the download.
        assertNull(releaseFrom(notes, url, null))
        assertNull(releaseFrom(notes, url, "sha256:44dd9c4f"))
        assertNull(releaseFrom(notes, "https://example.com/GarbyMobileApp.apk", "sha256:$sha"))
    }

    @Test
    fun onlyANewerOrRebuiltAppIsAnUpdate() {
        val release = AppRelease(10, url, sha)
        assertTrue(isUpdate(release, installedCode = 9, installedSha256 = "f".repeat(64)))
        assertTrue(isUpdate(release, installedCode = 10, installedSha256 = "f".repeat(64)))  // republished
        assertFalse(isUpdate(release, installedCode = 10, installedSha256 = sha))  // this very file
        assertFalse(isUpdate(release, installedCode = 11, installedSha256 = "f".repeat(64)))
        assertTrue(isUpdate(release.copy(versionCode = null), installedCode = 11, installedSha256 = "f".repeat(64)))
    }

    @Test
    fun aDownloadIsKeptOnlyWhenItIsThePublishedFile() {
        val folder = Files.createTempDirectory("garby-update").toFile()
        try {
            val bytes = ByteArray(200_000) { (it % 251).toByte() }
            val digest = sha256(ByteArrayInputStream(bytes))
            val target = folder.resolve("GarbyMobileApp.apk")
            val progress = mutableListOf<Int>()
            saveVerified(ByteArrayInputStream(bytes), bytes.size.toLong(), digest, target) { progress += it }
            assertArrayEquals(bytes, target.readBytes())
            assertEquals(100, progress.last())
            assertEquals(progress.sorted().distinct(), progress)

            assertThrows(IOException::class.java) {
                saveVerified(ByteArrayInputStream(bytes.copyOf(150_000)), bytes.size.toLong(), digest, target) { }
            }
            assertEquals("nothing broken stays behind", 0, folder.listFiles()!!.size)
        } finally {
            folder.deleteRecursively()
        }
    }
}
