package com.vsekat.space.util

import android.content.Context
import android.os.Build
import android.os.StatFs
import androidx.preference.PreferenceManager
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.fake.device.DeviceSpoofManager
import com.vsekat.space.app.AppManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Diagnostics, ParallelX-style, light:
 * - Quick diagnostics: small current-status report only, no log dump.
 * - Record logs: captures only the window between start and stop
 *   (logcat -T <start>), never stale historical logs.
 * - Saved reports live in filesDir/diagnostics, listed in-app.
 */
object Diagnostics {
    private const val KEY_RECORD_START = "diagnostics_record_start_ms"

    fun dir(context: Context): File =
        File(context.filesDir, "diagnostics").apply { mkdirs() }

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()

    private fun stamp(ms: Long): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(ms))

    fun quickReport(context: Context): File {
        val now = System.currentTimeMillis()
        val file = File(dir(context), "quick_${stamp(now)}.txt")
        file.writeText(buildQuickReport(context, now))
        return file
    }

    private fun buildQuickReport(context: Context, now: Long): String = buildString {
        appendLine("VSekat quick diagnostics")
        appendLine("Time: ${Date(now)}")
        try {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            appendLine("App: ${pi.versionName} (${pi.longVersionCode})")
        } catch (_: Exception) {
        }
        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        appendLine("Fingerprint: ${Build.FINGERPRINT}")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        try {
            appendLine("Daemon: ${AppManager.mBlackBoxLoader.daemonEnable()}")
        } catch (_: Exception) {
        }
        try {
            val stat = StatFs(context.filesDir.path)
            appendLine(
                "Storage free: ${stat.availableBytes / 1024 / 1024} MB / " +
                    "${stat.totalBytes / 1024 / 1024} MB"
            )
        } catch (_: Exception) {
        }
        appendLine()
        try {
            val core = BlackBoxCore.get()
            for (user in core.users) {
                appendLine("Space user ${user.id}:")
                appendLine("  GMS installed (trio): ${core.isInstallGms(user.id)}")
                for (pkg in listOf(
                    "com.google.android.gsf",
                    "com.google.android.gms",
                    "com.android.vending"
                )) {
                    appendLine("    $pkg: ${core.isInstalled(pkg, user.id)}")
                }
                try {
                    val p = DeviceSpoofManager.getProfile(user.id)
                    appendLine("  Spoofing: ${p.manufacturer} ${p.model} androidId=${p.androidId}")
                } catch (_: Exception) {
                }
                val guests = try {
                    core.getInstalledPackages(0, user.id).map { it.packageName }
                } catch (_: Exception) {
                    emptyList()
                }
                appendLine("  Guests (${guests.size}): ${guests.joinToString()}")
            }
        } catch (e: Exception) {
            appendLine("Spaces: unavailable (${e.message})")
        }
    }

    fun isRecording(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getLong(KEY_RECORD_START, 0L) > 0L

    fun startRecording(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putLong(KEY_RECORD_START, System.currentTimeMillis()).apply()
    }

    /** Stops recording and writes only the recorded window. Null if not recording. */
    fun stopRecording(context: Context): File? {
        val sp = PreferenceManager.getDefaultSharedPreferences(context)
        val start = sp.getLong(KEY_RECORD_START, 0L)
        if (start <= 0L) return null
        sp.edit().remove(KEY_RECORD_START).apply()
        val file = File(dir(context), "record_${stamp(start)}.txt")
        val since = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date(start))
        file.bufferedWriter().use { out ->
            out.write("VSekat recorded logs\nWindow: ${Date(start)} .. ${Date()}\n\n")
            val process = Runtime.getRuntime()
                .exec(arrayOf("logcat", "-d", "-v", "threadtime", "-T", since))
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { out.write(it); out.newLine() }
            }
        }
        return file
    }
}
