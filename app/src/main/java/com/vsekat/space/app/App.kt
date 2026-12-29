package com.vsekat.space.app

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.util.Log
import com.vsekat.space.net.PortForwardManager
import com.vsekat.space.update.UpdateChecker
import com.vsekat.space.util.ThemePreference
import top.niunaijun.blackbox.BlackBoxCore


class App : Application() {

    companion object {

        @SuppressLint("StaticFieldLeak")
        @Volatile
        private lateinit var mContext: Context

        @JvmStatic
        fun getContext(): Context {
            return mContext
        }
    }

    override fun attachBaseContext(base: Context?) {
        try {
            super.attachBaseContext(base)

            try {
                BlackBoxCore.get().closeCodeInit()
            } catch (e: Exception) {
                Log.e("App", "Error in closeCodeInit: ${e.message}")
            }

            try {
                BlackBoxCore.get().onBeforeMainApplicationAttach(this, base)
            } catch (e: Exception) {
                Log.e("App", "Error in onBeforeMainApplicationAttach: ${e.message}")
            }

            mContext = base!!

            try {
                AppManager.doAttachBaseContext(base)
            } catch (e: Exception) {
                Log.e("App", "Error in doAttachBaseContext: ${e.message}")
            }

            try {

                BlackBoxCore.get().onAfterMainApplicationAttach(this, base)

            } catch (e: Exception) {

                Log.e("App", "Error in onAfterMainApplicationAttach: ${e.message}")

            }
        } catch (e: Exception) {
            Log.e("App", "Critical error in attachBaseContext: ${e.message}")
            if (base != null) {
                mContext = base
            }
        }
    }

    override fun onCreate() {
        try {
            super.onCreate()

            try {
                ThemePreference.applyFrom(this)
            } catch (e: Exception) {
                Log.e("App", "Error applying theme: ${e.message}")
            }

            try {
                // DNS ad blocking was removed 2026-12-29: drop its stored
                // preference and cancel its leftover filter-update work.
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
                    .edit().remove("ad_block_dns").apply()
                val wm = androidx.work.WorkManager.getInstance(this)
                wm.cancelUniqueWork("blackbox-adblock-filter-even")
                wm.cancelUniqueWork("blackbox-adblock-filter-odd")
            } catch (e: Exception) {
                Log.e("App", "Error cleaning removed ad-block state: ${e.message}")
            }

            try {
                // Check-only updates: cancel the old periodic
                // auto-install work, check on app open instead.
                androidx.work.WorkManager.getInstance(this)
                    .cancelUniqueWork("vsekat_auto_update")
                UpdateChecker.checkOnAppOpen(this)
            } catch (e: Exception) {
                Log.e("App", "Error checking for updates: ${e.message}")
            }

            try {
                // Main process only: guest stub processes must not bind forwards.
                if (BlackBoxCore.get().isMainProcess()) {
                    PortForwardManager.restoreEnabled(this)
                }
            } catch (e: Exception) {
                Log.e("App", "Error restoring port forwards: ${e.message}")
            }

            AppManager.doOnCreate(mContext)
        } catch (e: Exception) {
            Log.e("App", "Error in onCreate: ${e.message}")
        }
    }
}