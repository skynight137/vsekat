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
