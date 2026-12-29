package com.vsekat.space.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.preference.PreferenceManager
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Check-only updates (Xi design, as in Sky): VSekat checks when
 * the app opens and notifies once per new version; the user
 * decides whether to download/install. Nothing installs by
 * itself. Source is only our official releases:
 * github.com/skynight137/vsekat. Beta = rolling `dev` prerelease,
 * Stable = Latest official release (may not exist yet).
 * sha256 from update.json is verified before the install prompt.
 */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val tag: String,
    val channel: String,
    val apk: String,
    val sha256: String,
    val notes: String = ""
) {
    val downloadUrl: String
        get() = "$RELEASES/download/$tag/$apk"

    companion object {
        const val RELEASES = "https://github.com/skynight137/vsekat/releases"
    }
}

sealed class UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val installedVersionCode: Long) : UpdateCheckResult()
    object StableUnavailable : UpdateCheckResult()
    data class Failed(val message: String) : UpdateCheckResult()
}

object UpdateChecker {
    // Key name kept from the old auto-update toggle so the user's
    // existing on/off choice carries over; it now gates the
    // check-on-open notification only.
    const val KEY_AUTO_UPDATE = "auto_update"
    private const val KEY_LAST_CHECK_MS = "update_last_check_ms"
    private const val KEY_LAST_NOTIFIED = "update_last_notified_version"
    const val KEY_CHANNEL = "update_channel"
    const val CHANNEL_BETA = "beta"
    const val CHANNEL_STABLE = "stable"

    fun isAutoUpdateEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(KEY_AUTO_UPDATE, true)

    fun channel(context: Context): String =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(KEY_CHANNEL, CHANNEL_BETA) ?: CHANNEL_BETA

    fun updateJsonUrl(channel: String): String = when (channel) {
        CHANNEL_STABLE -> "${UpdateInfo.RELEASES}/latest/download/update.json"
        else -> "${UpdateInfo.RELEASES}/download/dev/update.json"
    }

    fun installedVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    /** Pure version comparison, unit-tested. */
    fun isNewer(remoteVersionCode: Long, installedVersionCode: Long): Boolean =
        remoteVersionCode > installedVersionCode

    /** Pure update.json parser, unit-tested. */
    fun parseUpdateJson(json: String): UpdateInfo {
        val obj = JSONObject(json)
        return UpdateInfo(
            versionCode = obj.getLong("versionCode"),
            versionName = obj.optString("versionName", ""),
            tag = obj.getString("tag"),
            channel = obj.optString("channel", ""),
            apk = obj.getString("apk"),
            sha256 = obj.optString("sha256", ""),
            notes = obj.optString("notes", "")
        )
    }

    fun check(context: Context): UpdateCheckResult {
        val channel = channel(context)
        return try {
            val body = httpGet(updateJsonUrl(channel))
                ?: return if (channel == CHANNEL_STABLE) {
                    UpdateCheckResult.StableUnavailable
                } else {
                    UpdateCheckResult.Failed("update.json not found")
                }
            val info = parseUpdateJson(body)
            val installed = installedVersionCode(context)
            if (isNewer(info.versionCode, installed)) {
                UpdateCheckResult.Available(info)
            } else {
                UpdateCheckResult.UpToDate(installed)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun httpGet(url: String): String? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.instanceFollowRedirects = true
        return try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                null
            } else if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Download the APK to cache and verify sha256. Throws on mismatch. */
    fun downloadAndVerify(context: Context, info: UpdateInfo): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, info.apk)
        val conn = URL(info.downloadUrl).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        try {
            check(conn.responseCode in 200..299) { "HTTP ${conn.responseCode}" }
            conn.inputStream.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
        if (info.sha256.isNotBlank()) {
            val actual = sha256Hex(out)
            check(actual.equals(info.sha256, ignoreCase = true)) {
                "sha256 mismatch: expected ${info.sha256}, got $actual"
            }
        }
        return out
    }

    /**
     * Triggered when the app opens: throttled check, one
     * notification per new version, never a download or install.
     */
    fun checkOnAppOpen(context: Context) {
        // App also runs in stub/guest processes; only the main
        // process checks and notifies.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val process = android.app.Application.getProcessName()
            if (process != null && process != context.packageName) return
        }
        if (!isAutoUpdateEnabled(context)) return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val now = System.currentTimeMillis()
        if (!UpdateNotifyPolicy.shouldCheck(
                now, prefs.getLong(KEY_LAST_CHECK_MS, 0L)
            )
        ) return
        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()
        Thread {
            val result = check(context)
            if (result is UpdateCheckResult.Available &&
                UpdateNotifyPolicy.shouldNotify(
                    result.info.versionCode,
                    prefs.getLong(KEY_LAST_NOTIFIED, 0L)
                )
            ) {
                UpdateInstaller.notifyUpdateAvailable(context, result.info)
                prefs.edit()
                    .putLong(KEY_LAST_NOTIFIED, result.info.versionCode)
                    .apply()
            }
        }.start()
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** Pure check/notify gating, unit-tested. */
object UpdateNotifyPolicy {
    const val CHECK_THROTTLE_MS = 60L * 60L * 1000L

    fun shouldCheck(nowMs: Long, lastCheckMs: Long): Boolean =
        lastCheckMs <= 0L || nowMs - lastCheckMs >= CHECK_THROTTLE_MS

    /** Notify once per version: only for a version never notified. */
    fun shouldNotify(versionCode: Long, lastNotifiedVersionCode: Long): Boolean =
        versionCode > lastNotifiedVersionCode
}
