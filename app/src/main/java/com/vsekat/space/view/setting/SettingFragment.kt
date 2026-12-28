package com.vsekat.space.view.setting

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.preference.ListPreference
import androidx.preference.PreferenceManager
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import top.niunaijun.blackbox.BlackBoxCore
import com.vsekat.space.R
import com.vsekat.space.app.AppFreezeManager
import com.vsekat.space.app.AppManager
import com.vsekat.space.update.UpdateCheckResult
import com.vsekat.space.update.UpdateChecker
import com.vsekat.space.update.UpdateInstaller
import com.vsekat.space.update.UpdateWorker
import com.vsekat.space.util.ThemePreference
import com.vsekat.space.util.toast
import com.vsekat.space.view.gms.GmsManagerActivity
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingFragment : PreferenceFragmentCompat() {

    // Collapsible categories: remembered expand state, closed by default
    // except General. Search forces matching categories open and restores
    // the remembered state when cleared.
    private val expandedState = mutableMapOf<String, Boolean>()
    private var searching = false

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setPadding(0, 0, 0, 24)
        listView.clipToPadding = false
        setDividerHeight(0)
        initCollapsibleCategories()
    }

    private fun categories(): List<PreferenceCategory> {
        val screen = preferenceScreen ?: return emptyList()
        return (0 until screen.preferenceCount)
                .map { screen.getPreference(it) }
                .filterIsInstance<PreferenceCategory>()
    }

    private fun initCollapsibleCategories() {
        val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
        for (cat in categories()) {
            val key = cat.key ?: continue
            val expanded = sp.getBoolean("settings_expanded_$key", key == "cat_general")
            expandedState[key] = expanded
            // PreferenceCategory is not selectable by default; without this
            // the header row never receives clicks and collapsible is dead.
            cat.isSelectable = true
            applyCategoryVisibility(cat, expanded)
            cat.setOnPreferenceClickListener {
                if (searching) return@setOnPreferenceClickListener true
                val now = !(expandedState[key] ?: false)
                expandedState[key] = now
                sp.edit().putBoolean("settings_expanded_$key", now).apply()
                applyCategoryVisibility(cat, now)
                true
            }
        }
    }

    private fun applyCategoryVisibility(cat: PreferenceCategory, expanded: Boolean) {
        for (i in 0 until cat.preferenceCount) {
            cat.getPreference(i).isVisible = expanded
        }
        val base = cat.title?.toString()?.removeSuffix("  ▾")?.removeSuffix("  ▸")
        cat.title = base + if (expanded) "  ▾" else "  ▸"
    }

    /** Returns number of matching settings; blank query restores state. */
    fun filterSettings(query: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            searching = false
            for (cat in categories()) {
                cat.isVisible = true
                applyCategoryVisibility(cat, expandedState[cat.key] ?: false)
            }
            return -1
        }
        searching = true
        var matches = 0
        for (cat in categories()) {
            var catMatches = 0
            for (i in 0 until cat.preferenceCount) {
                val pref = cat.getPreference(i)
                val hit = (pref.title?.toString()?.lowercase()?.contains(q) == true) ||
                        (pref.summary?.toString()?.lowercase()?.contains(q) == true)
                pref.isVisible = hit
                if (hit) catMatches++
            }
            cat.isVisible = catMatches > 0
            if (catMatches > 0) {
                val base = cat.title?.toString()?.removeSuffix("  ▾")?.removeSuffix("  ▸")
                cat.title = base + "  ▾"
            }
            matches += catMatches
        }
        return matches
    }


    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.setting, rootKey)

        initGms()

        initThemeMode()
        initAutoUpdate()

        initHostSigningFallback()
        initInstantFreezeButton()

        invalidHideState {
            val rootHidePreference: Preference = (findPreference("root_hide")!!)
            val hideRoot = AppManager.mBlackBoxLoader.hideRoot()
            rootHidePreference.setDefaultValue(hideRoot)
            rootHidePreference
        }

        invalidHideState {
            val daemonPreference: Preference = (findPreference("daemon_enable")!!)
            val mDaemonEnable = AppManager.mBlackBoxLoader.daemonEnable()
            daemonPreference.setDefaultValue(mDaemonEnable)
            daemonPreference
        }

        invalidHideState {
            val disableFlagSecurePreference: Preference = (findPreference("disable_flag_secure")!!)
            val mDisableFlagSecure = AppManager.mBlackBoxLoader.disableFlagSecure()
            disableFlagSecurePreference.setDefaultValue(mDisableFlagSecure)
            disableFlagSecurePreference
        }

        initSendLogs()
        initAboutLinks()
    }

    private fun initHostSigningFallback() {
        val pref = findPreference<SwitchPreferenceCompat>("host_signing_fallback") ?: return

        // Ensure UI reflects persisted value.
        try {
            val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
            pref.isChecked = sp.getBoolean(pref.key, false)
        } catch (_: Exception) {
        }

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                toast(R.string.restart_module)
                return@setOnPreferenceChangeListener true
            }

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.host_signing_fallback_dialog_title)
                .setMessage(R.string.host_signing_fallback_dialog_message)
                .setPositiveButton(R.string.enable) { _, _ ->
                    programmaticChange = true
                    try {
                        pref.isChecked = true
                    } finally {
                        programmaticChange = false
                    }
                    toast(R.string.restart_module)
                }
                .setNegativeButton(R.string.cancel) { _, _ ->
                    programmaticChange = true
                    try {
                        pref.isChecked = false
                    } finally {
                        programmaticChange = false
                    }
                }
                .show()

            // Cancel immediate enabling; we'll apply it if the user confirms.
            false
        }
    }

    private fun initInstantFreezeButton() {
        val pref = findPreference<SwitchPreferenceCompat>("freeze_app_instantly") ?: return
        pref.isChecked = AppFreezeManager.isInstantFreezeButtonEnabled()

        var programmaticChange = false
        pref.setOnPreferenceChangeListener { _, newValue ->
            if (programmaticChange) {
                return@setOnPreferenceChangeListener true
            }

            val enable = (newValue == true)
            if (!enable) {
                AppFreezeManager.setInstantFreezeButtonEnabled(false)
                return@setOnPreferenceChangeListener true
            }

            MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.freeze_app_instantly_dialog_title)
                    .setMessage(R.string.freeze_app_instantly_dialog_message)
                    .setPositiveButton(R.string.enable) { _, _ ->
                        AppFreezeManager.setInstantFreezeButtonEnabled(true)
                        programmaticChange = true
                        try {
                            pref.isChecked = true
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .setNegativeButton(R.string.cancel) { _, _ ->
                        programmaticChange = true
                        try {
                            pref.isChecked = false
                        } finally {
                            programmaticChange = false
                        }
                    }
                    .show()

            false
        }
    }

    private fun initThemeMode() {
        val themePref = findPreference<ListPreference>(ThemePreference.KEY) ?: return

        // Reflect the migrated value (legacy dark_mode -> Dark/Follow system).
        try {
            themePref.value = ThemePreference.resolve(requireContext())
        } catch (_: Exception) {
        }

        themePref.setOnPreferenceChangeListener { _, newValue ->
            ThemePreference.apply(newValue as? String ?: ThemePreference.SYSTEM)
            // Apply immediately.
            activity?.recreate()
            true
        }
    }

    private fun initAutoUpdate() {
        val toggle = findPreference<SwitchPreferenceCompat>(UpdateChecker.KEY_AUTO_UPDATE)
        toggle?.setOnPreferenceChangeListener { _, newValue ->
            if (newValue == true) {
                UpdateWorker.schedule(requireContext())
            } else {
                UpdateWorker.cancel(requireContext())
            }
            true
        }
        findPreference<Preference>("check_update")?.setOnPreferenceClickListener {
            val ctx = requireContext()
            toast(R.string.update_checking)
            Thread {
                val message = try {
                    when (val result = UpdateChecker.check(ctx)) {
                        is UpdateCheckResult.Available -> {
                            val apk = UpdateChecker.downloadAndVerify(ctx, result.info)
                            activity?.runOnUiThread {
                                UpdateInstaller.install(ctx, apk, result.info)
                            }
                            getString(R.string.update_available, result.info.versionName)
                        }
                        is UpdateCheckResult.UpToDate ->
                            getString(R.string.update_up_to_date)
                        is UpdateCheckResult.StableUnavailable ->
                            getString(R.string.update_stable_unavailable)
                        is UpdateCheckResult.Failed ->
                            getString(R.string.update_failed, result.message)
                    }
                } catch (e: Exception) {
                    getString(R.string.update_failed, e.message ?: "")
                }
                activity?.runOnUiThread { toast(message) }
            }.start()
            true
        }
    }

    private fun initGms() {
        val gmsManagerPreference: Preference = (findPreference("gms_manager")!!)

        if (BlackBoxCore.get().isSupportGms) {

            gmsManagerPreference.setOnPreferenceClickListener {
                GmsManagerActivity.start(requireContext())
                true
            }
        } else {
            gmsManagerPreference.summary = getString(R.string.no_gms)
            gmsManagerPreference.isEnabled = false
        }
    }

    private fun invalidHideState(block: () -> Preference) {
        val pref = block()
        pref.setOnPreferenceChangeListener { preference, newValue ->
            val tmpHide = (newValue == true)
            when (preference.key) {
                "root_hide" -> {

                    AppManager.mBlackBoxLoader.invalidHideRoot(tmpHide)
                }
                "daemon_enable" -> {
                    AppManager.mBlackBoxLoader.invalidDaemonEnable(tmpHide)
                }
                "disable_flag_secure" -> {
                    AppManager.mBlackBoxLoader.invalidDisableFlagSecure(tmpHide)
                }
            }

            toast(R.string.restart_module)
            return@setOnPreferenceChangeListener true
        }
    }
    private fun initSendLogs() {
        val sendLogsPreference: Preference? = findPreference("send_logs")
        sendLogsPreference?.setOnPreferenceClickListener {
            it.isEnabled = false
            toast(R.string.share_logs_preparing)
            Thread {
                try {
                    val logFile = buildShareableLogFile()
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        shareLogFile(logFile)
                    }
                } catch (_: Exception) {
                    activity?.runOnUiThread {
                        sendLogsPreference.isEnabled = true
                        toast(R.string.share_logs_failed)
                    }
                }
            }.start()
            true
        }
    }

    private fun initAboutLinks() {
        val linkMap = mapOf(
            "about_owner" to "https://github.com/Black00Z",
            "about_newblackbox" to "https://github.com/ALEX5402/NewBlackbox",
            "about_virtualapp" to "https://github.com/asLody/VirtualApp",
            "about_virtualapk" to "https://github.com/didi/VirtualAPK",
            "about_dobby" to "https://github.com/jmpews/Dobby",
            "about_xdl" to "https://github.com/hexhacking/xDL",
            "about_blackreflection" to "https://github.com/CodingGay/BlackReflection",
        )

        for ((key, url) in linkMap) {
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                openLink(url)
                true
            }
        }

        findPreference<Preference>("about_ai_note")?.isSelectable = false
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast(R.string.share_logs_failed)
        }
    }

    private fun buildShareableLogFile(): File {
        val context = requireContext()
        val outDir = File(context.cacheDir, "shared_logs")
        if (!outDir.exists()) {
            outDir.mkdirs()
        }

        val fileName = "vsekat_log_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.txt"
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            val header = buildString {
                append("Caption: Manual Log Share from Settings\n\n")
                append(getDeviceInfoString())
                append("\n\n--- LOGCAT ---\n")
            }
            fos.write(header.toByteArray(StandardCharsets.UTF_8))

            val process = Runtime.getRuntime().exec("logcat -d -v threadtime")
            process.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val len = input.read(buffer)
                    if (len <= 0) break
                    fos.write(buffer, 0, len)
                }
            }
        }
        return outFile
    }

    private fun shareLogFile(file: File) {
        val context = requireContext()
        val authority = context.packageName + ".fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "VSekat debug logs")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.share_logs_chooser_title)))
    }

    private fun getDeviceInfoString(): String {
        return buildString {
            append("DEVICE INFORMATION\n")
            append("------------------\n")
            append("Android Version: ").append(Build.VERSION.RELEASE).append("\n")
            append("SDK Level: ").append(Build.VERSION.SDK_INT).append("\n")
            append("Build ID: ").append(Build.ID).append("\n")
            append("Build Display: ").append(Build.DISPLAY).append("\n")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                append("Security Patch: ").append(Build.VERSION.SECURITY_PATCH).append("\n")
            }
            append("Manufacturer: ").append(Build.MANUFACTURER).append("\n")
            append("Brand: ").append(Build.BRAND).append("\n")
            append("Model: ").append(Build.MODEL).append("\n")
            append("Device: ").append(Build.DEVICE).append("\n")
            append("Product: ").append(Build.PRODUCT).append("\n")
            append("Board: ").append(Build.BOARD).append("\n")
            append("Hardware: ").append(Build.HARDWARE).append("\n")
            append("Supported ABIs: ").append(Build.SUPPORTED_ABIS.joinToString()).append("\n")
        }
    }
}
