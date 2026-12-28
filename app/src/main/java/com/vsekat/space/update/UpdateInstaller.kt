package com.vsekat.space.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.vsekat.space.R
import java.io.File

/**
 * Installs a verified update APK. On Android 12+ uses a
 * PackageInstaller session with USER_ACTION_NOT_REQUIRED
 * (silent self-update) once the install permission has been
 * granted once; falls back to the system install prompt
 * whenever Android requires user action.
 */
object UpdateInstaller {

    const val ACTION_INSTALL_STATUS = "com.vsekat.space.UPDATE_INSTALL_STATUS"
    private const val CHANNEL_ID = "vsekat_updates"

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(context: Context, apk: File, info: UpdateInfo) {
        if (!canInstall(context)) {
            notify(
                context,
                context.getString(R.string.update_permission_needed_title),
                context.getString(R.string.update_permission_needed, info.versionName)
            )
            requestInstallPermission(context)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            installSilent(context, apk, info)
        } else {
            installWithPrompt(context, apk)
        }
    }

    private fun installSilent(context: Context, apk: File, info: UpdateInfo) {
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(context.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(
                        PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED
                    )
                }
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("vsekat-update", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val statusIntent = Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(ACTION_INSTALL_STATUS)
                val pending = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    statusIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
            }
            notify(
                context,
                context.getString(R.string.update_installing_title),
                context.getString(R.string.update_installing, info.versionName)
            )
        } catch (e: Exception) {
            // Silent path refused: fall back to the system prompt.
            installWithPrompt(context, apk)
        }
    }

    fun installWithPrompt(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun notify(context: Context, title: String, text: String) {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.update_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(4711, notification)
        } catch (_: SecurityException) {
            Toast.makeText(context, "$title: $text", Toast.LENGTH_LONG).show()
        }
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (confirm != null) context.startActivity(confirm)
            }
            PackageInstaller.STATUS_SUCCESS -> {
                UpdateInstaller.notify(
                    context,
                    context.getString(R.string.update_done_title),
                    context.getString(R.string.update_done)
                )
            }
            else -> {
                val message =
                    intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
                UpdateInstaller.notify(
                    context,
                    context.getString(R.string.update_failed_title),
                    context.getString(R.string.update_failed, message)
                )
            }
        }
    }
}
