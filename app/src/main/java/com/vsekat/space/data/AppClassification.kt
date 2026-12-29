package com.vsekat.space.data

import android.content.pm.ApplicationInfo

/**
 * Add App picker classification: All / User / System.
 *
 * System = bundled with the device. That is FLAG_SYSTEM, but an
 * updated bundled app (e.g. Chrome updated from Play) may only carry
 * FLAG_UPDATED_SYSTEM_APP, so both flags count. Bundled internal apps
 * (msa and friends) can also be recognised by a sourceDir on a system
 * partition. A user-installed app lives under /data/app and carries
 * neither flag, so it stays User-only.
 */
object AppClassification {

    const val FILTER_ALL = 0
    const val FILTER_USER = 1
    const val FILTER_SYSTEM = 2

    private val systemPartitionPrefixes = listOf(
            "/system/",
            "/system_ext/",
            "/product/",
            "/vendor/",
            "/odm/",
            "/apex/"
    )

    fun isSystemApp(flags: Int, sourceDir: String?): Boolean {
        if ((flags and ApplicationInfo.FLAG_SYSTEM) != 0) return true
        if ((flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) return true
        val dir = sourceDir ?: return false
        return systemPartitionPrefixes.any { dir.startsWith(it) }
    }

    // No launcher requirement: the System index lists every bundled
    // package, including non-launcher components (Analytics, WebView,
    // Setup, shared libraries), matching ParallelX. Cloning one may
    // still fail honestly at install/launch time.
    fun matchesFilter(filter: Int, isSystemApp: Boolean): Boolean = when (filter) {
        FILTER_USER -> !isSystemApp
        FILTER_SYSTEM -> isSystemApp
        else -> true
    }
}
