package com.vsekat.space.view.main

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import top.niunaijun.blackbox.core.system.DaemonService
import android.util.Log
import java.io.File
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.BActivityThread
import top.niunaijun.blackbox.app.configuration.AppLifecycleCallback
import top.niunaijun.blackbox.app.configuration.ClientConfiguration
import top.niunaijun.blackbox.fake.device.DeviceSpoofManager
import com.vsekat.space.app.App
import com.vsekat.space.app.AppFreezeButtonManager
import com.vsekat.space.app.AppFreezeManager
import com.vsekat.space.app.rocker.RockerManager
import com.vsekat.space.biz.cache.AppSharedPreferenceDelegate


class BlackBoxLoader {

    private var mHideRoot by AppSharedPreferenceDelegate(App.getContext(), false)

    private var mDaemonEnable by AppSharedPreferenceDelegate(App.getContext(), false)
    private var mShowShortcutPermissionDialog by AppSharedPreferenceDelegate(App.getContext(), true)

    
    private var mUseVpnNetwork by AppSharedPreferenceDelegate(App.getContext(), false)

    private var mDisableFlagSecure by AppSharedPreferenceDelegate(App.getContext(), false)

    fun hideRoot(): Boolean {
        return try {
            mHideRoot
        } catch (e: Exception) {
            Log.e(TAG, "Error getting hideRoot: ${e.message}")
            false
        }
    }

    fun invalidHideRoot(hideRoot: Boolean) {
        try {
            this.mHideRoot = hideRoot
        } catch (e: Exception) {
            Log.e(TAG, "Error setting hideRoot: ${e.message}")
        }
    }

    fun disableFlagSecure(): Boolean {
        return try {
            mDisableFlagSecure
        } catch (e: Exception) {
            Log.e(TAG, "Error getting disableFlagSecure: ${e.message}")
            false
        }
    }

    fun invalidDisableFlagSecure(disable: Boolean) {
        try {
            this.mDisableFlagSecure = disable
        } catch (e: Exception) {
            Log.e(TAG, "Error setting disableFlagSecure: ${e.message}")
        }
    }

    fun daemonEnable(): Boolean {
        return try {
            mDaemonEnable
        } catch (e: Exception) {
            Log.e(TAG, "Error getting daemonEnable: ${e.message}")
            false
        }
    }

    fun invalidDaemonEnable(enable: Boolean) {
        try {
            this.mDaemonEnable = enable
            val ctx = App.getContext()
            val intent = Intent(ctx, DaemonService::class.java)
                .putExtra(DaemonService.EXTRA_FOREGROUND, enable)
            if (enable) {
                ContextCompat.startForegroundService(ctx, intent)
            } else {
                // Demote now: foreground notification must disappear
                // immediately, not after an app restart.
                intent.action = DaemonService.ACTION_DEMOTE
                ctx.startService(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error setting daemonEnable: ${e.message}")
        }
    }

    fun showShortcutPermissionDialog(): Boolean {
        return try {
            mShowShortcutPermissionDialog
        } catch (e: Exception) {
            Log.e(TAG, "Error getting showShortcutPermissionDialog: ${e.message}")
            true
        }
    }

    fun invalidShortcutPermissionDialog(show: Boolean) {
        try {
            this.mShowShortcutPermissionDialog = show
        } catch (e: Exception) {
            Log.e(TAG, "Error setting showShortcutPermissionDialog: ${e.message}")
        }
    }

    // Legacy stub VPN (no packet forwarding, no provider) — removed from UI.
    // Always off; setter only clears any persisted value from older builds.
    fun useVpnNetwork(): Boolean = false

    fun invalidUseVpnNetwork(enable: Boolean) {
        try {
            this.mUseVpnNetwork = false
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing useVpnNetwork: ${e.message}")
        }
    }

    fun getBlackBoxCore(): BlackBoxCore {
        return try {
            BlackBoxCore.get()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting BlackBoxCore: ${e.message}")
            throw e
        }
    }

    fun addLifecycleCallback() {
        try {
            BlackBoxCore.get()
                    .addAppLifecycleCallback(
                            object : AppLifecycleCallback() {
                                override fun beforeCreateApplication(
                                        packageName: String?,
                                        processName: String?,
                                        context: Context?,
                                        userId: Int
                                ) {
                                    try {
                                        DeviceSpoofManager.applyToCurrentProcess(userId)
                                        Log.d(
                                                TAG,
                                                "beforeCreateApplication: pkg $packageName, processName $processName,userID:${BActivityThread.getUserId()}"
                                        )
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in beforeCreateApplication: ${e.message}")
                                    }
                                }

                                override fun beforeApplicationOnCreate(
                                        packageName: String?,
                                        processName: String?,
                                        application: Application?,
                                        userId: Int
                                ) {
                                    try {
                                        Log.d(
                                                TAG,
                                                "beforeApplicationOnCreate: pkg $packageName, processName $processName"
                                        )
                                    } catch (e: Exception) {
                                        Log.e(
                                                TAG,
                                                "Error in beforeApplicationOnCreate: ${e.message}"
                                        )
                                    }
                                }

                                override fun afterApplicationOnCreate(
                                        packageName: String?,
                                        processName: String?,
                                        application: Application?,
                                        userId: Int
                                ) {
                                    try {
                                        Log.d(
                                                TAG,
                                                "afterApplicationOnCreate: pkg $packageName, processName $processName"
                                        )
                                        RockerManager.init(application, userId)
                                    } catch (e: Exception) {
                                        Log.e(
                                                TAG,
                                                "Error in afterApplicationOnCreate: ${e.message}"
                                        )
                                    }
                                }

                                override fun onStoragePermissionNeeded(
                                        packageName: String?,
                                        userId: Int
                                ): Boolean {
                                    try {
                                        Log.w(
                                                TAG,
                                                "Storage permission needed for launching: $packageName"
                                        )
                                        
                                        
                                        
                                        val intent =
                                                android.content.Intent(
                                                        "com.vsekat.space.REQUEST_STORAGE_PERMISSION"
                                                )
                                        intent.putExtra("package_name", packageName)
                                        intent.putExtra("user_id", userId)
                                        intent.setPackage(App.getContext().packageName)
                                        App.getContext().sendBroadcast(intent)
                                        
                                        
                                        
                                        
                                        
                                        return false
                                    } catch (e: Exception) {
                                        Log.e(
                                                TAG,
                                                "Error in onStoragePermissionNeeded: ${e.message}"
                                        )
                                        return false
                                    }
                                }

                                override fun onActivityStarted(activity: android.app.Activity) {
                                    try {
                                        AppFreezeButtonManager.sync(activity)
                                        AppFreezeManager.onActivityStarted(
                                                BActivityThread.getAppPackageName(),
                                                BActivityThread.getUserId()
                                        )
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in onActivityStarted: ${e.message}")
                                    }
                                }

                                override fun onActivityResumed(activity: android.app.Activity) {
                                    try {
                                        AppFreezeButtonManager.sync(activity)
                                        AppFreezeManager.onActivityResumed(
                                                BActivityThread.getAppPackageName(),
                                                BActivityThread.getUserId()
                                        )
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in onActivityResumed: ${e.message}")
                                    }
                                }

                                override fun onActivityStopped(activity: android.app.Activity) {
                                    try {
                                        AppFreezeManager.onActivityStopped(
                                                BActivityThread.getAppPackageName(),
                                                BActivityThread.getUserId(),
                                                activity.isChangingConfigurations
                                        )
                                        if (!activity.isChangingConfigurations) {
                                            AppFreezeButtonManager.remove(activity)
                                        }
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in onActivityStopped: ${e.message}")
                                    }
                                }

                                override fun onActivityCreated(
                                        activity: android.app.Activity,
                                        savedInstanceState: android.os.Bundle?
                                ) {
                                    try {
                                        AppFreezeButtonManager.sync(activity)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in onActivityCreated: ${e.message}")
                                    }
                                }

                                override fun onActivityDestroyed(activity: android.app.Activity) {
                                    try {
                                        AppFreezeButtonManager.remove(activity)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error in onActivityDestroyed: ${e.message}")
                                    }
                                }
                            }
                    )
        } catch (e: Exception) {
            Log.e(TAG, "Error adding lifecycle callback: ${e.message}")
        }
    }

    fun attachBaseContext(context: Context) {
        try {
            BlackBoxCore.get()
                    .doAttachBaseContext(
                            context,
                            object : ClientConfiguration() {
                                override fun getHostPackageName(): String {
                                    return try {
                                        context.packageName
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error getting package name: ${e.message}")
                                        "unknown"
                                    }
                                }

                                override fun isHideRoot(): Boolean {
                                    return try {
                                        mHideRoot
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error checking hideRoot: ${e.message}")
                                        false
                                    }
                                }

                                override fun isEnableDaemonService(): Boolean {
                                    return try {
                                        mDaemonEnable
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error checking daemonEnable: ${e.message}")
                                        false
                                    }
                                }

                                override fun isUseVpnNetwork(): Boolean = false

                                override fun isDisableFlagSecure(): Boolean {
                                    return try {
                                        mDisableFlagSecure
                                    } catch (e: Exception) {
                                        Log.e(TAG, "Error checking disableFlagSecure: ${e.message}")
                                        false
                                    }
                                }

                                override fun requestInstallPackage(
                                        file: File?,
                                        userId: Int
                                ): Boolean {
                                    // Guest asked to install an APK (e.g. Sky
                                    // Browser self-update ACTION_VIEW). Install
                                    // into this virtual space, never hand it to
                                    // the host system installer. This used to
                                    // return false unconditionally, so the
                                    // intent fell through to the host installer
                                    // with a mangled uri and the guest saw
                                    // "Could not open install prompt".
                                    if (file == null || !file.exists()) {
                                        Log.w(TAG, "requestInstallPackage: file missing")
                                        return false
                                    }
                                    val packageInfo =
                                            context.packageManager.getPackageArchiveInfo(
                                                    file.absolutePath, 0)
                                    if (packageInfo == null) {
                                        Log.w(TAG, "requestInstallPackage: not an APK")
                                        return false
                                    }
                                    Thread {
                                        val result = try {
                                            BlackBoxCore.get()
                                                    .installPackageAsUser(file, userId)
                                        } catch (e: Exception) {
                                            Log.e(TAG, "Guest install failed", e)
                                            null
                                        }
                                        Log.i(TAG, "Guest install ${packageInfo.packageName} " +
                                                "user $userId: ${result?.success} ${result?.msg}")
                                        android.os.Handler(android.os.Looper.getMainLooper())
                                                .post {
                                                    android.widget.Toast.makeText(
                                                            context,
                                                            if (result?.success == true)
                                                                "Installed ${packageInfo.packageName} in space"
                                                            else
                                                                "Install failed: ${result?.msg}",
                                                            android.widget.Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                    }.start()
                                    return true
                                }
                            }
                    )
        } catch (e: Exception) {
            Log.e(TAG, "Error in attachBaseContext: ${e.message}")
        }
    }

    fun doOnCreate(context: Context) {
        try {
            BlackBoxCore.get().doCreate()

            
            try {
                BlackBoxCore.get().addServiceAvailableCallback {
                    Log.d(TAG, "Services became available, triggering app list refresh")
                    
                    
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error registering service available callback: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in doOnCreate: ${e.message}")
        }
    }

    companion object {
        val TAG: String = BlackBoxLoader::class.java.simpleName
    }
}
