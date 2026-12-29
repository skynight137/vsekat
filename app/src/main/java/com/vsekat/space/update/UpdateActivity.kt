package com.vsekat.space.update

import androidx.appcompat.app.AppCompatActivity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vsekat.space.R

/**
 * Update dialog opened from the new-version notification (or the
 * manual check in Settings). Shows the version and short notes;
 * downloading starts only when the user taps Download & install.
 */
class UpdateActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val info = UpdateInfo(
            versionCode = intent.getLongExtra(EXTRA_VERSION_CODE, 0L),
            versionName = intent.getStringExtra(EXTRA_VERSION_NAME) ?: "",
            tag = intent.getStringExtra(EXTRA_TAG) ?: "",
            channel = intent.getStringExtra(EXTRA_CHANNEL) ?: "",
            apk = intent.getStringExtra(EXTRA_APK) ?: "",
            sha256 = intent.getStringExtra(EXTRA_SHA256) ?: "",
            notes = intent.getStringExtra(EXTRA_NOTES) ?: ""
        )
        if (info.apk.isBlank() || info.tag.isBlank()) {
            finish()
            return
        }
        val message = buildString {
            append(getString(R.string.update_dialog_body, info.versionName))
            if (info.notes.isNotBlank()) {
                append("\n\n")
                append(info.notes)
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.update_available_title, info.versionName))
            .setMessage(message)
            .setPositiveButton(R.string.update_download_install) { _, _ ->
                downloadAndPromptInstall(info)
            }
            .setNegativeButton(R.string.update_later) { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun downloadAndPromptInstall(info: UpdateInfo) {
        if (!UpdateInstaller.canInstall(this)) {
            Toast.makeText(
                this, R.string.update_permission_needed, Toast.LENGTH_LONG
            ).show()
            UpdateInstaller.requestInstallPermission(this)
            finish()
            return
        }
        Toast.makeText(this, R.string.update_downloading, Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val apk = UpdateChecker.downloadAndVerify(this, info)
                runOnUiThread {
                    UpdateInstaller.installWithPrompt(this, apk)
                    finish()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(
                        this,
                        getString(R.string.update_failed, e.message ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }
            }
        }.start()
    }

    companion object {
        private const val EXTRA_VERSION_CODE = "versionCode"
        private const val EXTRA_VERSION_NAME = "versionName"
        private const val EXTRA_TAG = "tag"
        private const val EXTRA_CHANNEL = "channel"
        private const val EXTRA_APK = "apk"
        private const val EXTRA_SHA256 = "sha256"
        private const val EXTRA_NOTES = "notes"

        fun intent(context: Context, info: UpdateInfo): Intent =
            Intent(context, UpdateActivity::class.java).apply {
                putExtra(EXTRA_VERSION_CODE, info.versionCode)
                putExtra(EXTRA_VERSION_NAME, info.versionName)
                putExtra(EXTRA_TAG, info.tag)
                putExtra(EXTRA_CHANNEL, info.channel)
                putExtra(EXTRA_APK, info.apk)
                putExtra(EXTRA_SHA256, info.sha256)
                putExtra(EXTRA_NOTES, info.notes)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun start(context: Context, info: UpdateInfo) {
            context.startActivity(intent(context, info))
        }
    }
}
