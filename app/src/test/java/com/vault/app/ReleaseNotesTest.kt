package com.vault.app

import com.vault.app.data.ReleaseNotes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    @Test
    fun shouldShowReleaseNotes_firstLaunch_returnsTrue() {
        assertTrue(
            ReleaseNotes.shouldShowReleaseNotes(
                lastSeenVersionCode = -1L,
                lastSeenVersionName = null,
                currentVersionCode = 1L,
                currentVersionName = "1.0.0"
            )
        )
    }

    @Test
    fun shouldShowReleaseNotes_sameVersion_returnsFalse() {
        assertFalse(
            ReleaseNotes.shouldShowReleaseNotes(
                lastSeenVersionCode = 1L,
                lastSeenVersionName = "1.0.0",
                currentVersionCode = 1L,
                currentVersionName = "1.0.0"
            )
        )
    }

    @Test
    fun shouldShowReleaseNotes_versionCodeOrNameUpdated_returnsTrue() {
        assertTrue(
            ReleaseNotes.shouldShowReleaseNotes(
                lastSeenVersionCode = 1L,
                lastSeenVersionName = "1.0.0",
                currentVersionCode = 2L,
                currentVersionName = "1.0.0"
            )
        )
        assertTrue(
            ReleaseNotes.shouldShowReleaseNotes(
                lastSeenVersionCode = 1L,
                lastSeenVersionName = "1.0.0",
                currentVersionCode = 1L,
                currentVersionName = "1.0.1"
            )
        )
    }

    @Test
    fun versions_containsCurrentVersionEntry() {
        assertTrue(ReleaseNotes.versions.any { it.versionName == ReleaseNotes.CURRENT_VERSION_NAME })
        assertTrue(ReleaseNotes.versions.first().sections.isNotEmpty())
    }
}
