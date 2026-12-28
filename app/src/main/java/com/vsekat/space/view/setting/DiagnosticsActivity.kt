package com.vsekat.space.view.setting

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vsekat.space.R
import com.vsekat.space.databinding.ActivityDiagnosticsBinding
import com.vsekat.space.util.Diagnostics
import com.vsekat.space.util.inflate
import com.vsekat.space.util.toast
import com.vsekat.space.view.base.BaseActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DiagnosticsActivity : BaseActivity() {

    private val viewBinding: ActivityDiagnosticsBinding by inflate()
    private var files: List<File> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.diagnostics_title, true)
        initActions()
        viewBinding.deleteAll.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.diagnostics_delete_all)
                .setMessage(R.string.diagnostics_delete_all_message)
                .setPositiveButton(R.string.delete) { _, _ ->
                    files.forEach { it.delete() }
                    refresh()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        viewBinding.list.setOnItemClickListener { _, _, position, _ ->
            files.getOrNull(position)?.let { showFile(it) }
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refreshRecordButton()
        refresh()
    }

    // Quick report + record start/stop live here too, not only in
    // Settings, so logs stay reachable even if Settings is broken.
    private fun initActions() {
        viewBinding.quick.setOnClickListener {
            Thread {
                val file = try {
                    Diagnostics.quickReport(this)
                } catch (_: Exception) {
                    null
                }
                runOnUiThread {
                    if (file != null) {
                        toast(getString(R.string.diagnostics_saved, file.name))
                        refresh()
                    } else {
                        toast(R.string.share_logs_failed)
                    }
                }
            }.start()
        }
        viewBinding.record.setOnClickListener {
            if (Diagnostics.isRecording(this)) {
                Thread {
                    val file = try {
                        Diagnostics.stopRecording(this)
                    } catch (_: Exception) {
                        null
                    }
                    runOnUiThread {
                        refreshRecordButton()
                        if (file != null) {
                            toast(getString(R.string.diagnostics_saved, file.name))
                            refresh()
                        } else {
                            toast(R.string.share_logs_failed)
                        }
                    }
                }.start()
            } else {
                Diagnostics.startRecording(this)
                refreshRecordButton()
                toast(R.string.diagnostics_recording)
            }
        }
        refreshRecordButton()
    }

    private fun refreshRecordButton() {
        viewBinding.record.setText(
            if (Diagnostics.isRecording(this)) R.string.diagnostics_record_stop
            else R.string.diagnostics_record
        )
    }

    private fun refresh() {
        files = Diagnostics.list(this)
        viewBinding.empty.visibility = if (files.isEmpty()) View.VISIBLE else View.GONE
        viewBinding.list.adapter = object : ArrayAdapter<File>(
            this, android.R.layout.simple_list_item_2, android.R.id.text1, files
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent)
                val file = files[position]
                val kind = if (file.name.startsWith("quick_")) {
                    getString(R.string.diagnostics_quick)
                } else {
                    getString(R.string.diagnostics_record)
                }
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(Date(file.lastModified()))
                view.findViewById<TextView>(android.R.id.text1).text = "$kind · $time"
                view.findViewById<TextView>(android.R.id.text2).text =
                    "${file.name} · ${file.length() / 1024} KB"
                return view
            }
        }
    }

    private fun showFile(file: File) {
        val preview = try {
            file.readText().take(8000)
        } catch (_: Exception) {
            ""
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(file.name)
            .setMessage(preview)
            .setPositiveButton(R.string.share) { _, _ -> share(file) }
            .setNeutralButton(R.string.delete) { _, _ ->
                file.delete()
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun share(file: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    getString(R.string.share_logs_chooser_title)
                )
            )
        } catch (_: Exception) {
            toast(R.string.share_logs_failed)
        }
    }

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, DiagnosticsActivity::class.java))
        }
    }
}
