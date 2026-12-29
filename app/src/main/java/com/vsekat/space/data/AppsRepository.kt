package com.vsekat.space.data

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.MutableLiveData
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.env.BEnvironment
import top.niunaijun.blackbox.utils.AbiUtils
import com.vsekat.space.R
import com.vsekat.space.app.AppManager
import com.vsekat.space.bean.AppInfo
import com.vsekat.space.bean.InstalledAppBean
import com.vsekat.space.util.MemoryManager
import com.vsekat.space.util.getString


class AppsRepository {
    val TAG: String = "AppsRepository"

    companion object {
        // Shared across fragment instances: returning to home used to
        // rescan every space (icon+label reload per app, host-version
        // sync, binder list) several times in parallel. Cache the
        // built list per space keyed by package+sourceDir+sort order;
        // a refresh then costs one binder list call and reuses
        // icons/labels unless something actually changed.
        private val vmCache = mutableMapOf<Int, Pair<String, List<AppInfo>>>()
        private val vmInFlight = mutableSetOf<Int>()
        private val previewCache = mutableMapOf<String, AppInfo>()
        private var previewInFlight = false
        private val lastHostSyncMs = mutableMapOf<Int, Long>()
        private const val HOST_SYNC_THROTTLE_MS = 5 * 60 * 1000L
    }
    private var mInstalledList = mutableListOf<AppInfo>()
    private val pickerDiagnosticPackages = setOf(
            "org.cromite.cromite",
            "org.cromite.webview_shell"
    )

    
    private fun safeLoadAppLabel(applicationInfo: ApplicationInfo): String {
        return try {
            BlackBoxCore.getPackageManager().getApplicationLabel(applicationInfo).toString()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load label for ${applicationInfo.packageName}: ${e.message}")
            applicationInfo.packageName 
        }
    }

    
    private fun safeLoadAppIcon(
            applicationInfo: ApplicationInfo
    ): android.graphics.drawable.Drawable? {
        return try {
            
            if (MemoryManager.shouldSkipIconLoading()) {
                Log.w(
                        TAG,
                        "Memory usage high (${MemoryManager.getMemoryUsagePercentage()}%), skipping icon for ${applicationInfo.packageName}"
                )
                return null
            }

            val icon = BlackBoxCore.getPackageManager().getApplicationIcon(applicationInfo)

            
            if (icon is android.graphics.drawable.BitmapDrawable) {
                val bitmap = icon.bitmap
                
                if (bitmap.width > 96 || bitmap.height > 96) {
                    try {
                        val scaledBitmap =
                                android.graphics.Bitmap.createScaledBitmap(bitmap, 96, 96, true)
                        android.graphics.drawable.BitmapDrawable(
                                BlackBoxCore.getPackageManager()
                                        .getResourcesForApplication(applicationInfo.packageName),
                                scaledBitmap
                        )
                    } catch (e: Exception) {
                        Log.w(
                                TAG,
                                "Failed to scale icon for ${applicationInfo.packageName}: ${e.message}"
                        )
                        icon
                    }
                } else {
                    icon
                }
            } else {
                icon
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load icon for ${applicationInfo.packageName}: ${e.message}")
            null 
        }
    }

    fun previewInstallList() {
        synchronized(previewCache) {
            if (previewInFlight) return
            previewInFlight = true
        }
        try {
            synchronized(mInstalledList) {
                // QUERY_ALL_PACKAGES (manifest) lifts Android 11+
                // package-visibility filtering; MATCH_DISABLED_COMPONENTS
                // keeps disabled bundled packages in the System index.
                val queryFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    PackageManager.MATCH_DISABLED_COMPONENTS
                } else {
                    0
                }
                val installedApplications: List<ApplicationInfo> =
                        BlackBoxCore.getPackageManager().getInstalledApplications(queryFlags)
                val installedList = mutableListOf<AppInfo>()
                val foundDiagnosticPackages = mutableSetOf<String>()

                for (installedApplication in installedApplications) {
                    try {
                        val packageName = installedApplication.packageName
                        val diagnose = packageName in pickerDiagnosticPackages
                        if (diagnose) {
                            foundDiagnosticPackages.add(packageName)
                            Log.i(
                                    TAG,
                                    "Installed-app picker candidate: package=$packageName, " +
                                            "flags=0x${installedApplication.flags.toString(16)}, " +
                                            "sourceDir=${installedApplication.sourceDir}, " +
                                            "splitCount=${installedApplication.splitSourceDirs?.size ?: 0}"
                            )
                        }

                        val file = File(installedApplication.sourceDir)

                        val isSystemApp = AppClassification.isSystemApp(
                                installedApplication.flags,
                                installedApplication.sourceDir
                        )
                        val abiSupported = AbiUtils.isSupportPackage(
                                file,
                                installedApplication.splitSourceDirs
                        )
                        if (diagnose) {
                            Log.i(
                                    TAG,
                                    "Installed-app picker ABI result: package=$packageName, " +
                                            "host64Bit=${BlackBoxCore.is64Bit()}, supported=$abiSupported, " +
                                            "baseApkExists=${file.isFile}, baseApkReadable=${file.canRead()}"
                            )
                        }
                        // System index is complete: ABI support gates
                        // user apps only, never hides a bundled package.
                        if (!abiSupported && !isSystemApp) {
                            if (diagnose) {
                                Log.w(TAG, "Installed-app picker excluded $packageName: ABI check failed")
                            }
                            continue
                        }

                        
                        if (BlackBoxCore.get().isBlackBoxApp(installedApplication.packageName)) {
                            Log.d(
                                    TAG,
                                    "Filtering out BlackBox app: ${installedApplication.packageName}"
                            )
                            continue
                        }

                        val isXpModule = false

                        // Reuse label/icon/ABI result while the APK
                        // file is unchanged; Add App reopening must
                        // not re-decode every icon on the device.
                        val cacheKey = packageName + "|" + installedApplication.sourceDir +
                                "|" + file.length() + "|" + file.lastModified()
                        val info = synchronized(previewCache) { previewCache[cacheKey] }
                                ?: AppInfo(
                                        safeLoadAppLabel(installedApplication),
                                        safeLoadAppIcon(
                                                installedApplication
                                        ),
                                        installedApplication.packageName,
                                        installedApplication.sourceDir,
                                        isXpModule,
                                        isSystemApp = isSystemApp
                                ).also {
                                    synchronized(previewCache) { previewCache[cacheKey] = it }
                                }
                        installedList.add(info)
                        if (diagnose) {
                            Log.i(TAG, "Installed-app picker included $packageName")
                        }
                    } catch (e: Exception) {
                        if (installedApplication.packageName in pickerDiagnosticPackages) {
                            Log.e(TAG, "Installed-app picker failed for ${installedApplication.packageName}", e)
                        } else {
                            Log.e(
                                    TAG,
                                    "Error processing app ${installedApplication.packageName}: ${e.message}"
                            )
                        }
                    }
                }
                (pickerDiagnosticPackages - foundDiagnosticPackages).forEach { packageName ->
                    Log.w(
                            TAG,
                            "Installed-app picker: host PackageManager did not return $packageName"
                    )
                }
                installedList.sortWith(
                        compareBy<AppInfo> { it.name.lowercase() }
                                .thenBy { it.packageName }
                )
                this.mInstalledList.clear()
                this.mInstalledList.addAll(installedList)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in previewInstallList: ${e.message}")
        } finally {
            synchronized(previewCache) { previewInFlight = false }
        }
    }

    fun getInstalledAppList(
            userID: Int,
            loadingLiveData: MutableLiveData<Boolean>,
            appsLiveData: MutableLiveData<List<InstalledAppBean>>
    ) {
        try {
            loadingLiveData.postValue(true)
            synchronized(mInstalledList) {
                val blackBoxCore = BlackBoxCore.get()
                Log.d(TAG, mInstalledList.joinToString(","))
                val newInstalledList =
                        mInstalledList.map {
                            InstalledAppBean(
                                    it.name,
                                    it.icon, 
                                    it.packageName,
                                    it.sourceDir,
                                    blackBoxCore.isInstalled(it.packageName, userID),
                                    it.isSystemApp
                            )
                        }
                appsLiveData.postValue(newInstalledList)
                loadingLiveData.postValue(false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in getInstalledAppList: ${e.message}")
            loadingLiveData.postValue(false)
            appsLiveData.postValue(emptyList())
        }
    }

    fun getVmInstallList(userId: Int, appsLiveData: MutableLiveData<List<AppInfo>>) {
        synchronized(vmCache) {
            if (!vmInFlight.add(userId)) {
                // Duplicate refresh for the same space while a scan is
                // running: serve the cache, never scan twice in parallel.
                vmCache[userId]?.let { appsLiveData.postValue(it.second) }
                return
            }
        }
        try {
            
            if (MemoryManager.isMemoryCritical()) {
                Log.w(
                        TAG,
                        "Memory critical (${MemoryManager.getMemoryUsagePercentage()}%), forcing garbage collection"
                )
                MemoryManager.forceGarbageCollectionIfNeeded()
            }

            val blackBoxCore = BlackBoxCore.get()

            // Clone follows the host original: sync guests whose host
            // app was updated outside VSekat before listing them.
            // Throttled: this walks every guest with binder calls and
            // ran on every list refresh.
            val nowMs = System.currentTimeMillis()
            val lastSync = synchronized(vmCache) { lastHostSyncMs[userId] ?: 0L }
            if (nowMs - lastSync >= HOST_SYNC_THROTTLE_MS) {
                synchronized(vmCache) { lastHostSyncMs[userId] = nowMs }
                HostVersionSync.syncOutdatedGuests(userId)
            }

            val users = blackBoxCore.users
            Log.d(TAG, "getVmInstallList: userId=$userId, total users=${users.size}")
            users.forEach { user -> Log.d(TAG, "User: id=${user.id}, name=${user.name}") }

            val sortListData = AppManager.mRemarkSharedPreferences.getString("AppList$userId", "")
            val sortList = sortListData?.split(",")

            
            var applicationList: List<ApplicationInfo>? = null
            var retryCount = 0
            val maxRetries = 3

            while (applicationList == null && retryCount < maxRetries) {
                try {
                    applicationList = blackBoxCore.getInstalledApplications(0, userId)
                    if (applicationList == null) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Attempt ${retryCount + 1} returned null, retrying..."
                        )
                        retryCount++
                        Thread.sleep(100) 
                    }
                } catch (e: Exception) {
                    Log.e(
                            TAG,
                            "getVmInstallList: Error getting applications on attempt ${retryCount + 1}: ${e.message}"
                    )
                    retryCount++
                    if (retryCount < maxRetries) {
                        Thread.sleep(200) 
                    }
                }
            }

            
            if (applicationList == null) {
                Log.e(
                        TAG,
                        "getVmInstallList: applicationList is null for userId=$userId after $maxRetries attempts"
                )
                appsLiveData.postValue(emptyList())
                return
            }

            
            Log.d(
                    TAG,
                    "getVmInstallList: userId=$userId, applicationList.size=${applicationList.size}"
            )
            if (applicationList.isNotEmpty()) {
                Log.d(TAG, "First app: ${applicationList.first().packageName}")
            } else {
                Log.w(TAG, "getVmInstallList: No applications found for userId=$userId")
            }

            val signature = applicationList.joinToString(",") {
                it.packageName + "|" + (it.sourceDir ?: "")
            } + "#" + (sortListData ?: "")
            synchronized(vmCache) {
                val cached = vmCache[userId]
                if (cached != null && cached.first == signature) {
                    appsLiveData.postValue(cached.second)
                    return
                }
            }

            val appInfoList = mutableListOf<AppInfo>()

            
            val sortedApplicationList =
                    if (!sortList.isNullOrEmpty()) {
                        try {
                            applicationList.sortedWith(AppsSortComparator(sortList))
                        } catch (e: Exception) {
                            Log.e(TAG, "getVmInstallList: Error sorting applications: ${e.message}")
                            applicationList 
                        }
                    } else {
                        applicationList
                    }

            
            sortedApplicationList.forEachIndexed { index, applicationInfo ->
                try {
                    
                    if (index > 0 && index % 25 == 0) {
                        if (MemoryManager.isMemoryCritical()) {
                            Log.w(TAG, "Memory critical during processing, forcing GC")
                            MemoryManager.forceGarbageCollectionIfNeeded()
                        }
                    }

                    
                    if (applicationInfo == null) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Skipping null applicationInfo at index $index"
                        )
                        return@forEachIndexed
                    }

                    
                    if (applicationInfo.packageName.isNullOrBlank()) {
                        Log.w(
                                TAG,
                                "getVmInstallList: Skipping app with null/blank package name at index $index"
                        )
                        return@forEachIndexed
                    }

                    val info =
                            AppInfo(
                                    safeLoadAppLabel(applicationInfo),
                                    safeLoadAppIcon(
                                            applicationInfo
                                    ), 
                                    applicationInfo.packageName,
                                    applicationInfo.sourceDir ?: "",
                                    false
                            )

                    appInfoList.add(info)

                    
                    if (index > 0 && index % 50 == 0) {
                        Log.d(
                                TAG,
                                "getVmInstallList: Processed $index/${sortedApplicationList.size} apps - ${MemoryManager.getMemoryInfo()}"
                        )
                    }
                } catch (e: Exception) {
                    Log.e(
                            TAG,
                            "getVmInstallList: Error processing app at index $index (${applicationInfo?.packageName}): ${e.message}"
                    )
                    
                }
            }

            Log.d(
                    TAG,
                    "getVmInstallList: processed ${appInfoList.size} apps - ${MemoryManager.getMemoryInfo()}"
            )

            
            
            if (appInfoList.isEmpty()) {
                Log.d(
                        TAG,
                        "getVmInstallList: No virtual apps found for userId=$userId, showing empty list (correct for new users)"
                )
            } else {
                Log.d(
                        TAG,
                        "getVmInstallList: Showing ${appInfoList.size} virtual apps for userId=$userId"
                )
            }

            
            synchronized(vmCache) { vmCache[userId] = signature to appInfoList }
            try {
                appsLiveData.postValue(appInfoList)
            } catch (e: Exception) {
                Log.e(TAG, "getVmInstallList: Error posting to LiveData: ${e.message}")
                
                try {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        try {
                            appsLiveData.postValue(appInfoList)
                        } catch (e2: Exception) {
                            Log.e(
                                    TAG,
                                    "getVmInstallList: Fallback posting also failed: ${e2.message}"
                            )
                        }
                    }
                } catch (e3: Exception) {
                    Log.e(
                            TAG,
                            "getVmInstallList: Could not schedule fallback posting: ${e3.message}"
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in getVmInstallList: ${e.message}")
            try {
                appsLiveData.postValue(emptyList())
            } catch (e2: Exception) {
                Log.e(TAG, "getVmInstallList: Error posting empty list: ${e2.message}")
            }
        } finally {
            synchronized(vmCache) { vmInFlight.remove(userId) }
        }
    }

    fun installApk(source: String, userId: Int, resultLiveData: MutableLiveData<String>) {
        try {
            val normalizedSource = normalizeApkSource(source)
            val parsedUri = runCatching { Uri.parse(normalizedSource) }.getOrNull()
            val scheme = parsedUri?.scheme
            val looksLikeApkPath =
                    normalizedSource.endsWith(".apk", ignoreCase = true) ||
                            normalizedSource.contains(".apk?", ignoreCase = true) ||
                            normalizedSource.endsWith(".apks", ignoreCase = true) ||
                            normalizedSource.contains(".apks?", ignoreCase = true)
            val localFile = if (scheme.isNullOrEmpty()) File(normalizedSource) else null
            val isLocalFilePath = localFile?.exists() == true || looksLikeApkPath
            val isContentOrFileUri = scheme == ContentResolver.SCHEME_CONTENT || scheme == ContentResolver.SCHEME_FILE

            Log.i(
                TAG,
                "installApk: userId=$userId scheme=${scheme ?: "<none>"} " +
                    "isContentOrFileUri=$isContentOrFileUri isLocalFilePath=$isLocalFilePath " +
                    "source=$normalizedSource"
            )

            
            if (normalizedSource.contains("blackbox") ||
                            normalizedSource.contains("niunaijun") ||
                            normalizedSource.contains("vspace") ||
                            normalizedSource.contains("virtual")
            ) {
                
                try {
                    val blackBoxCore = BlackBoxCore.get()
                    val hostPackageName = BlackBoxCore.getHostPkg()

                    // For local file paths we can pre-check the archive; for content/file Uris the core
                    // install path will still reject the host package after parsing.
                    if (isLocalFilePath) {
                        val file = localFile ?: File(normalizedSource)
                        if (file.exists()) {
                            val packageInfo =
                                    BlackBoxCore.getPackageManager()
                                            .getPackageArchiveInfo(file.absolutePath, 0)
                            if (packageInfo != null && packageInfo.packageName == hostPackageName) {
                                resultLiveData.postValue(
                                        "Cannot install VSekat from within VSekat. This would create infinite recursion and is not allowed for security reasons."
                                )
                                return
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not verify if this is BlackBox app: ${e.message}")
                }
            }

            val blackBoxCore = BlackBoxCore.get()

            val installResult = when {
                isContentOrFileUri && parsedUri != null -> {
                    blackBoxCore.installPackageAsUser(parsedUri, userId)
                }

                isLocalFilePath -> {
                    val file = localFile ?: File(normalizedSource)
                    blackBoxCore.installPackageAsUser(file, userId)
                }

                else -> {
                    // Treat as package-name cloning (installed-on-host -> install-by-system).
                    blackBoxCore.installPackageAsUser(normalizedSource, userId)
                }
            }

            if (installResult.success) {
                updateAppSortList(userId, installResult.packageName, true)
                resultLiveData.postValue(getString(R.string.install_success))
            } else {
                resultLiveData.postValue(getString(R.string.install_fail, installResult.msg))
            }
            scanUser()
        } catch (e: Exception) {
            Log.e(TAG, "Error installing APK: ${e.message}")
            resultLiveData.postValue("Installation failed: ${e.message}")
        }
    }

    internal fun normalizeApkSource(source: String): String {
        val s = source.trim()
        if (s.isEmpty()) return s

        // Some pickers/providers return malformed forms like:
        // - "content:/authority/..." (missing second slash)
        // - "/content:/authority/..." (File.absolutePath of the malformed form)
        if (s.startsWith("/content:/")) {
            return "content://" + s.removePrefix("/content:/")
        }
        if (s.startsWith("content:/") && !s.startsWith("content://")) {
            return "content://" + s.removePrefix("content:/")
        }
        if (s.startsWith("/file:/")) {
            return "file:///" + s.removePrefix("/file:/")
        }
        if (s.startsWith("file:/") && !s.startsWith("file://")) {
            return "file:///" + s.removePrefix("file:/")
        }
        return s
    }

    fun unInstall(packageName: String, userID: Int, resultLiveData: MutableLiveData<String>) {
        try {
            BlackBoxCore.get().uninstallPackageAsUser(packageName, userID)
            updateAppSortList(userID, packageName, false)
            scanUser()
            resultLiveData.postValue(getString(R.string.uninstall_success))
        } catch (e: Exception) {
            Log.e(TAG, "Error uninstalling APK: ${e.message}")
            resultLiveData.postValue("Uninstallation failed: ${e.message}")
        }
    }

    fun launchApk(packageName: String, userId: Int, launchLiveData: MutableLiveData<Boolean>) {
        try {
            val result = BlackBoxCore.get().launchApk(packageName, userId)
            launchLiveData.postValue(result)
        } catch (e: Exception) {
            Log.e(TAG, "Error launching APK: ${e.message}")
            launchLiveData.postValue(false)
        }
    }

    fun clearApkData(packageName: String, userID: Int, resultLiveData: MutableLiveData<String>) {
        try {
            BlackBoxCore.get().clearPackage(packageName, userID)
            resultLiveData.postValue(getString(R.string.clear_success))
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing APK data: ${e.message}")
            resultLiveData.postValue("Clear failed: ${e.message}")
        }
    }

    /**
     * Clear only this guest's cache in this space: internal cache,
     * code_cache, device-encrypted cache/code_cache, and external cache.
     * Paths come from the engine's BEnvironment (the same layout the
     * guest sees as cacheDir/codeCacheDir/externalCacheDir). Data,
     * login, shared_prefs, databases and files are never touched.
     * The guest is stopped first so it cannot rewrite cache mid-delete.
     */
    fun clearApkCache(packageName: String, userID: Int, resultLiveData: MutableLiveData<String>) {
        try {
            BlackBoxCore.get().stopPackage(packageName, userID)
            val cacheDirs = listOf(
                BEnvironment.getDataCacheDir(packageName, userID),
                File(BEnvironment.getDataDir(packageName, userID), "code_cache"),
                File(BEnvironment.getDeDataDir(packageName, userID), "cache"),
                File(BEnvironment.getDeDataDir(packageName, userID), "code_cache"),
                BEnvironment.getExternalDataCacheDir(packageName, userID)
            )
            var freed = 0L
            for (dir in cacheDirs) {
                freed += deleteContents(dir)
            }
            resultLiveData.postValue(
                getString(R.string.clear_cache_success, formatBytes(freed))
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing APK cache: ${e.message}")
            resultLiveData.postValue(
                getString(R.string.clear_cache_failed, e.message ?: "unknown")
            )
        }
    }

    /** Delete everything inside [dir] (keeping the dir); return bytes freed. */
    private fun deleteContents(dir: File): Long {
        if (!dir.isDirectory) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += sizeOf(child)
            child.deleteRecursively()
        }
        return freed
    }

    private fun sizeOf(file: File): Long {
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            value /= 1024
            unit = u
            if (value < 1024) break
        }
        return String.format(java.util.Locale.US, "%.1f %s", value, unit)
    }

    
    private fun scanUser() {
        try {
            val blackBoxCore = BlackBoxCore.get()
            val userList = blackBoxCore.users

            if (userList.isEmpty()) {
                return
            }

            val id = userList.last().id

            // Never auto-delete the main space (user 0), even
            // when it is empty: that once journaled user 0 as
            // pending deletion and blocked every install.
            if (id != 0 && blackBoxCore.getInstalledApplications(0, id).isEmpty()) {
                blackBoxCore.deleteUser(id)
                AppManager.mRemarkSharedPreferences.edit().apply {
                    remove("Remark$id")
                    remove("AppList$id")
                    apply()
                }
                scanUser()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in scanUser: ${e.message}")
        }
    }

    
    private fun updateAppSortList(userID: Int, pkg: String, isAdd: Boolean) {
        try {
            val savedSortList = AppManager.mRemarkSharedPreferences.getString("AppList$userID", "")

            val sortList = linkedSetOf<String>()
            if (savedSortList != null) {
                sortList.addAll(savedSortList.split(","))
            }

            if (isAdd) {
                sortList.add(pkg)
            } else {
                sortList.remove(pkg)
            }

            AppManager.mRemarkSharedPreferences.edit().apply {
                putString("AppList$userID", sortList.joinToString(","))
                apply()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating app sort list: ${e.message}")
        }
    }

    
    fun updateApkOrder(userID: Int, dataList: List<AppInfo>) {
        try {
            AppManager.mRemarkSharedPreferences.edit().apply {
                putString("AppList$userID", dataList.joinToString(",") { it.packageName })
                apply()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating APK order: ${e.message}")
        }
    }
}
