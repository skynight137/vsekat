package com.vsekat.space.data

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppClassificationTest {

    @Test
    fun updatedBundledChromeIsSystem() {
        // Chrome bundled with the device, updated from Play: may carry
        // only FLAG_UPDATED_SYSTEM_APP and a /data/app sourceDir.
        val isSystem = AppClassification.isSystemApp(
                ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,
                "/data/app/~~x/com.android.chrome-y/base.apk"
        )
        assertTrue(isSystem)
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_SYSTEM, isSystem))
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_ALL, isSystem))
        assertFalse(AppClassification.matchesFilter(AppClassification.FILTER_USER, isSystem))
    }

    @Test
    fun bundledInternalAppIsSystem() {
        assertTrue(AppClassification.isSystemApp(
                ApplicationInfo.FLAG_SYSTEM, "/product/app/MSA/MSA.apk"))
        assertTrue(AppClassification.isSystemApp(0, "/system/app/Internal/Internal.apk"))
        assertTrue(AppClassification.isSystemApp(0, "/vendor/app/Internal/Internal.apk"))
    }

    @Test
    fun userInstalledAppIsUserOnly() {
        val isSystem = AppClassification.isSystemApp(
                0, "/data/app/~~x/com.example.app-y/base.apk")
        assertFalse(isSystem)
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_USER, isSystem))
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_ALL, isSystem))
        assertFalse(AppClassification.matchesFilter(AppClassification.FILTER_SYSTEM, isSystem))
    }

    @Test
    fun systemPackageWithoutLauncherIsIndexed() {
        // Analytics/WebView/Setup-style bundled packages have no
        // launcher; ParallelX System lists them, so must we.
        val isSystem = AppClassification.isSystemApp(
                ApplicationInfo.FLAG_SYSTEM, "/product/app/Analytics/Analytics.apk")
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_SYSTEM, isSystem))
        assertTrue(AppClassification.matchesFilter(AppClassification.FILTER_ALL, isSystem))
        assertFalse(AppClassification.matchesFilter(AppClassification.FILTER_USER, isSystem))
    }
}
