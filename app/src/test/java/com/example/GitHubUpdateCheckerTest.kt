package com.example

import com.example.data.network.GitHubUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun newerPatchVersionIsDetected() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("V1.0.5", "1.0.4"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.1.0", "1.0.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.1.0", "1.1.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("2.0", "1.9.9"))
    }

    @Test
    fun sameOrOlderVersionIsNotAnUpdate() {
        assertFalse(GitHubUpdateChecker.isNewerVersion("V1.0.5", "1.0.5"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("V1.0.4", "1.0.5"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("1.0", "1.0.0"))
    }

    @Test
    fun malformedTagIsNotAnUpdate() {
        assertFalse(GitHubUpdateChecker.isNewerVersion("latest", "1.0.5"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("", "1.0.5"))
    }

    @Test
    fun sha256IsExtractedFromReleaseNotes() {
        val hash = "a".repeat(64)
        assertEquals(hash, GitHubUpdateChecker.extractSha256("SHA-256: $hash"))
        assertNull(GitHubUpdateChecker.extractSha256("no hash here"))
    }
}
