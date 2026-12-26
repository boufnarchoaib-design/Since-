package com.since.timetracker.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test
    fun newerVersions() {
        assertTrue(Versions.isNewer("v1.2.0", "1.1.0"))
        assertTrue(Versions.isNewer("1.10.0", "1.9.9"))
        assertTrue(Versions.isNewer("2.0", "1.9.9"))
        assertTrue(Versions.isNewer("1.2.1", "1.2"))
    }

    @Test
    fun sameOrOlderVersions() {
        assertFalse(Versions.isNewer("v1.2.0", "1.2.0"))
        assertFalse(Versions.isNewer("1.2", "1.2.0"))
        assertFalse(Versions.isNewer("1.1.9", "1.2.0"))
    }

    @Test
    fun unreadableVersionsAreNeverNewer() {
        assertFalse(Versions.isNewer("latest", "1.2.0"))
        assertFalse(Versions.isNewer("", "1.2.0"))
    }
}
