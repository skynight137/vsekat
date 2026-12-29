package com.vsekat.space.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostVersionSyncTest {

    @Test
    fun syncsOnlyWhenHostIsNewer() {
        assertTrue(HostVersionSync.needsSync(200L, 100L))
        assertFalse(HostVersionSync.needsSync(100L, 100L))
        assertFalse(HostVersionSync.needsSync(100L, 200L))
    }

    @Test
    fun localFileGuestWithoutHostOriginalIsLeftAlone() {
        assertFalse(HostVersionSync.needsSync(null, 100L))
        assertFalse(HostVersionSync.needsSync(200L, null))
        assertFalse(HostVersionSync.needsSync(null, null))
    }
}
