package com.vsekat.space.data

import android.util.Log
import top.niunaijun.blackbox.BlackBoxCore

/**
 * Clone version sync (ParallelX model, Xi): guests do not self-update
 * from inside the space. The original app is updated outside VSekat;
 * on list refresh each guest whose host original is newer is updated
 * to the host APK via install-by-system, preserving space data and
 * the spoofing profile (both live outside the package record).
 * Guests installed from a local file with no host original are left
 * exactly as they are.
 */
object HostVersionSync {
    private const val TAG = "HostVersionSync"

    // pkg@hostVersion already attempted this process; a failed sync
    // must not retry on every list refresh.
    private val attempted = mutableSetOf<String>()

    private fun versionCodeOf(info: android.content.pm.PackageInfo): Long =
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()

    fun needsSync(hostVersionCode: Long?, virtualVersionCode: Long?): Boolean =
        hostVersionCode != null && virtualVersionCode != null &&
                hostVersionCode > virtualVersionCode

    /** Returns how many guests were synced to a newer host version. */
    fun syncOutdatedGuests(userId: Int): Int {
        val core = BlackBoxCore.get()
        val guests = try {
            core.getInstalledApplications(0, userId) ?: return 0
        } catch (e: Exception) {
            Log.w(TAG, "Guest list unavailable for sync: ${e.message}")
            return 0
        }
        var synced = 0
        for (guest in guests) {
            val pkg = guest.packageName ?: continue
            if (pkg == BlackBoxCore.getHostPkg()) continue
            val hostVersion = try {
                versionCodeOf(BlackBoxCore.getPackageManager().getPackageInfo(pkg, 0))
            } catch (e: Exception) {
                null // No host original (local-file guest): leave as is.
            } ?: continue
            val virtualVersion = try {
                BlackBoxCore.getBPackageManager()
                        .getPackageInfo(pkg, 0, userId)?.let { versionCodeOf(it) }
            } catch (e: Exception) {
                null
            }
            if (!needsSync(hostVersion, virtualVersion)) continue
            if (!attempted.add("$pkg@$hostVersion")) continue
            Log.i(TAG, "Syncing $pkg user $userId: virtual $virtualVersion -> host $hostVersion")
            val result = try {
                core.installPackageAsUser(pkg, userId)
            } catch (e: Exception) {
                Log.e(TAG, "Sync failed for $pkg", e)
                null
            }
            if (result?.success == true) {
                synced++
            } else {
                Log.w(TAG, "Sync failed for $pkg: ${result?.msg}")
            }
        }
        return synced
    }
}
