package com.vsekat.space.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun newerOnlyWhenRemoteVersionCodeGreater() {
        assertTrue(UpdateChecker.isNewer(200, 100))
        assertFalse(UpdateChecker.isNewer(100, 100))
        assertFalse(UpdateChecker.isNewer(50, 100))
    }

    @Test
    fun parsesDevUpdateJson() {
        val info = UpdateChecker.parseUpdateJson(
            """{"versionCode":1798472905,"versionName":"dev-6","tag":"dev","channel":"beta","apk":"VSekat-dev.apk","sha256":"abc123"}"""
        )
        assertEquals(1798472905L, info.versionCode)
        assertEquals("dev-6", info.versionName)
        assertEquals("dev", info.tag)
        assertEquals("abc123", info.sha256)
        assertEquals(
            "https://github.com/skynight137/vsekat/releases/download/dev/VSekat-dev.apk",
            info.downloadUrl
        )
    }

    @Test
    fun notifyOncePerVersionOnly() {
        assertTrue(UpdateNotifyPolicy.shouldNotify(200, 0))
        assertTrue(UpdateNotifyPolicy.shouldNotify(200, 100))
        assertFalse(UpdateNotifyPolicy.shouldNotify(200, 200))
        assertFalse(UpdateNotifyPolicy.shouldNotify(100, 200))
    }

    @Test
    fun checkOnOpenThrottledToHourly() {
        val hour = UpdateNotifyPolicy.CHECK_THROTTLE_MS
        assertTrue(UpdateNotifyPolicy.shouldCheck(10_000, 0))
        assertFalse(UpdateNotifyPolicy.shouldCheck(10_000 + hour - 1, 10_000))
        assertTrue(UpdateNotifyPolicy.shouldCheck(10_000 + hour, 10_000))
    }

    @Test
    fun parsesNotesWhenPresent() {
        val info = UpdateChecker.parseUpdateJson(
            """{"versionCode":2,"versionName":"dev-24","tag":"dev","channel":"beta","apk":"VSekat-dev.apk","sha256":"x","notes":"fix: settings"}"""
        )
        assertEquals("fix: settings", info.notes)
    }

    @Test
    fun channelUrlsPointAtOfficialReleasesOnly() {
        assertEquals(
            "https://github.com/skynight137/vsekat/releases/download/dev/update.json",
            UpdateChecker.updateJsonUrl(UpdateChecker.CHANNEL_BETA)
        )
        assertEquals(
            "https://github.com/skynight137/vsekat/releases/latest/download/update.json",
            UpdateChecker.updateJsonUrl(UpdateChecker.CHANNEL_STABLE)
        )
    }
}
