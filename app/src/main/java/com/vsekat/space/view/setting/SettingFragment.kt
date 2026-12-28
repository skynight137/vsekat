package com.vsekat.space.view.setting

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.preference.ListPreference
import androidx.preference.PreferenceManager
import androidx.preference.Preference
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

class SettingFragment : PreferenceFragmentCompat() {

    // Collapsible sections. Headers are plain Preferences (key cat_*),
    // NOT PreferenceCategory: a category header row does not reliably
    // receive taps, which left sections stuck collapsed live. State is
    // applied in onCreatePreferences, before the list first renders, so
    // opening Settings shows the remembered state with no
    // expand-then-collapse flicker. Search forces matching sections
    // open; clearing restores the remembered state.
    private data class Section(val header: Preference, val children: MutableList<Preference>)

    private var sections: List<Section> = emptyList()
    private lateinit var sectionsState: SettingsSectionsState
    private val searchMatches = mutableMapOf<String, Boolean>()

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setPadding(0, 0, 0, 24)
        listView.clipToPadding = false
        setDividerHeight(0)
    }

    private fun initCollapsibleSections() {
        val screen = preferenceScreen ?: return
        val built = mutableListOf<Section>()
        for (i in 0 until screen.preferenceCount) {
            val pref = screen.getPreference(i)
            if (pref.key?.startsWith("cat_") == true) {
                built.add(Section(pref, mutableListOf()))
            } else {
                built.lastOrNull()?.children?.add(pref)
            }
        }
        sections = built
        val sp = PreferenceManager.getDefaultSharedPreferences(requireContext())
        sectionsState = SettingsSectionsState(
            sections.associate { section ->
                val key = section.header.key
                key to sp.getBoolean("settings_expanded_$key", key == "cat_general")
            }
        )
        for (section in sections) {
            section.header.isSelectable = true
            section.header.setOnPreferenceClickListener {
                val key = section.header.key
                val now = sectionsState.toggle(key)
                    ?: return@setOnPreferenceClickListener true
                sp.edit().putBoolean("settings_expanded_$key", now).apply()
                applySections()
                true
            }
        }
        applySections()
    }

    private fun applySections() {
        for (section in sections) {
            val key = section.header.key
            val hasMatch = section.children.any { searchMatches[it.key] == true }
            section.header.isVisible = sectionsState.headerVisible(hasMatch)
            section.header.summary = sectionsState.chevron(key)
            for (child in section.children) {
                child.isVisible =
                    sectionsState.childVisible(key, searchMatches[child.key] == true)
            }
        }
    }

    /** Returns number of matching settings; blank query restores state. */
    fun filterSettings(query: String): Int {
        if (!::sectionsState.isInitialized) return -1
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            sectionsState.setSearching(false)
            searchMatches.clear()
            applySections()
            return -1
        }
        sectionsState.setSearching(true)
        var matches = 0
        for (section in sections) {
            for (child in section.children) {
                val hit = (child.title?.toString()?.lowercase()?.contains(q) == true) ||
                        (child.summary?.toString()?.lowercase()?.contains(q) == true)
                searchMatches[child.key] = hit
                if (hit) matches++
            }
        }
        applySections()
        return matches
    }


    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.setting, rootKey)

        initCollapsibleSections()
        initGms()

        initThemeMode()
        initAutoUpdate()

        initHostSigningFallback()
        initInstantFreezeButton()

        invalidHideState {
            val rootHidePreference: Preference = (findPreference("root_hide")!!)
            val hideRoot = AppManager.mBlackBoxLoader.hideRoot()
            (rootHidePreference as? SwitchPreferenceCompat)?.isChecked = hideRoot
            rootHidePreference
        }

        invalidHideState {
            val daemonPreference: Preference = (findPreference("daemon_enable")!!)
            val mDaemonEnable = AppManager.mBlackBoxLoader.daemonEnable()
            (daemonPreference as? SwitchPreferenceCompat)?.isChecked = mDaemonEnable
            daemonPreference
        }

        invalidHideState {
            val disableFlagSecurePreference: Preference = (findPreference("disable_flag_secure")!!)
            val mDisableFlagSecure = AppManager.mBlackBoxLoader.disableFlagSecure()
            (disableFlagSecurePreference as? SwitchPreferenceCompat)?.isChecked = mDisableFlagSecure
            disableFlagSecurePreference
        }

        initDiagnostics()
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

            // Daemon applies immediately; the others need a restart.
            if (preference.key != "daemon_enable") toast(R.string.restart_module)
            return@setOnPreferenceChangeListener true
        }
    }
    private fun initDiagnostics() {
        val ctx = requireContext()
        findPreference<Preference>("diagnostics_quick")?.setOnPreferenceClickListener {
            Thread {
                val file = try {
                    com.vsekat.space.util.Diagnostics.quickReport(ctx)
                } catch (_: Exception) {
                    null
                }
                activity?.runOnUiThread {
                    if (file != null) {
                        toast(getString(R.string.diagnostics_saved, file.name))
                        DiagnosticsActivity.start(ctx)
                    } else {
                        toast(R.string.share_logs_failed)
                    }
                }
            }.start()
            true
        }
        val recordPref = findPreference<Preference>("diagnostics_record")
        fun refreshRecord() {
            val recording = com.vsekat.space.util.Diagnostics.isRecording(ctx)
            recordPref?.title = getString(
                if (recording) R.string.diagnostics_record_stop else R.string.diagnostics_record
            )
            recordPref?.summary = getString(
                if (recording) R.string.diagnostics_recording else R.string.diagnostics_record_summary
            )
        }
        refreshRecord()
        recordPref?.setOnPreferenceClickListener {
            if (com.vsekat.space.util.Diagnostics.isRecording(ctx)) {
                Thread {
                    val file = try {
                        com.vsekat.space.util.Diagnostics.stopRecording(ctx)
                    } catch (_: Exception) {
                        null
                    }
                    activity?.runOnUiThread {
                        refreshRecord()
                        if (file != null) {
                            toast(getString(R.string.diagnostics_saved, file.name))
                            DiagnosticsActivity.start(ctx)
                        } else {
                            toast(R.string.share_logs_failed)
                        }
                    }
                }.start()
            } else {
                com.vsekat.space.util.Diagnostics.startRecording(ctx)
                refreshRecord()
                toast(R.string.diagnostics_recording)
            }
            true
        }
        findPreference<Preference>("diagnostics_logs")?.setOnPreferenceClickListener {
            DiagnosticsActivity.start(ctx)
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

}
