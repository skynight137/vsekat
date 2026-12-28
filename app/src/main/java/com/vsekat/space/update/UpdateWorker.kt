package com.vsekat.space.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vsekat.space.R
import java.util.concurrent.TimeUnit

/**
 * Periodic full auto-update: check, download, verify sha256,
 * install (silent on Android 12+ after one-time permission,
 * prompt fallback otherwise).
 */
class UpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!UpdateChecker.isAutoUpdateEnabled(applicationContext)) {
            return Result.success()
        }
        return try {
            when (val result = UpdateChecker.check(applicationContext)) {
                is UpdateCheckResult.Available -> {
                    val apk = UpdateChecker.downloadAndVerify(
                        applicationContext, result.info
                    )
                    UpdateInstaller.install(applicationContext, apk, result.info)
                    Result.success()
                }
                else -> Result.success()
            }
        } catch (e: Exception) {
            UpdateInstaller.notify(
                applicationContext,
                applicationContext.getString(R.string.update_failed_title),
                applicationContext.getString(
                    R.string.update_failed, e.message ?: ""
                )
            )
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "vsekat_auto_update"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(
                12, TimeUnit.HOURS
            ).setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
