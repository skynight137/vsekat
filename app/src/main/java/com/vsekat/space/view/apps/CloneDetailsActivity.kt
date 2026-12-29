package com.vsekat.space.view.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import android.text.InputType
import android.widget.Switch
import com.vsekat.space.R
import com.vsekat.space.net.PortForwardConfig
import com.vsekat.space.net.PortForwardManager
import com.vsekat.space.net.PortForwardStore
import top.niunaijun.blackbox.core.env.BEnvironment
import top.niunaijun.blackbox.fake.device.DeviceSpoofManager
import top.niunaijun.blackbox.fake.device.DeviceSpoofProfile
import java.io.File
import java.util.Locale

/**
 * Clone details for one guest in one space: real storage
 * breakdown from the virtual paths, and this space's spoofing
 * identity with Randomize/Reset. Only identity surfaces that are
 * actually applied to the guest are shown (Build fields,
 * fingerprint, serial, Android ID, WiFi MAC via the wifi hook,
 * Bluetooth MAC via the IBluetoothManager hook).
 */
class CloneDetailsActivity : AppCompatActivity() {

    private lateinit var packageName: String
    private var userId: Int = 0
    private lateinit var storageRows: MutableMap<String, TextView>
    private lateinit var deviceRows: MutableMap<String, TextView>
    private lateinit var advancedSection: LinearLayout
    private val advancedEdits = mutableMapOf<String, EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: run { finish(); return }
        userId = intent.getIntExtra(EXTRA_USER_ID, 0)
        val appName = intent.getStringExtra(EXTRA_NAME) ?: packageName
        title = getString(R.string.clone_details_title)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        root.addView(headerCard(appName))
        storageRows = mutableMapOf()
        root.addView(storageCard())
        deviceRows = mutableMapOf()
        root.addView(deviceCard())
        root.addView(portForwardCard())
        setContentView(ScrollView(this).apply { addView(root) })

        refreshDeviceInfo()
        refreshStorage()
    }

    override fun onResume() {
        super.onResume()
        // Back from Advanced manual edit: show the saved values.
        if (::deviceRows.isInitialized) refreshDeviceInfo()
    }

    private fun headerCard(appName: String): MaterialCardView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val icon = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        }
        try {
            icon.setImageDrawable(packageManager.getApplicationIcon(packageName))
        } catch (_: Exception) {
            icon.setImageResource(R.mipmap.ic_launcher)
        }
        row.addView(icon)
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
        }
        texts.addView(text(appName, 18f, bold = true))
        texts.addView(text(
            getString(R.string.clone_details_version, versionName()), 14f))
        texts.addView(text(packageName, 12f))
        row.addView(texts)
        return card(row)
    }

    private fun storageCard(): MaterialCardView {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.addView(text(getString(R.string.clone_details_storage), 16f, bold = true))
        for (key in listOf("total", "app", "data", "cache")) {
            val label = when (key) {
                "total" -> R.string.clone_details_total
                "app" -> R.string.clone_details_app_size
                "data" -> R.string.clone_details_user_data
                else -> R.string.clone_details_cache
            }
            storageRows[key] = addRow(col, getString(label))
        }
        return card(col)
    }

    private fun deviceCard(): MaterialCardView {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.addView(text(
            getString(R.string.clone_details_device_info, userId), 16f, bold = true))
        for ((key, label) in listOf(
            "android_id" to R.string.clone_details_android_id,
            "bluetooth_mac" to R.string.clone_details_bluetooth_mac,
            "wifi_mac" to R.string.clone_details_wifi_mac,
            "serial" to R.string.clone_details_serial,
            "model" to R.string.clone_details_model,
            "fingerprint" to R.string.clone_details_fingerprint
        )) {
            deviceRows[key] = addRow(col, getString(label))
        }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        buttons.addView(Button(this).apply {
            text = getString(R.string.clone_details_randomize)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                DeviceSpoofManager.generateAndSave(userId)
                refreshDeviceInfo()
                toast(R.string.spoofing_generated)
            }
        })
        buttons.addView(Button(this).apply {
            text = getString(R.string.clone_details_reset)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                DeviceSpoofManager.resetToDefaults(userId)
                refreshDeviceInfo()
                toast(R.string.spoofing_generated)
            }
        })
        col.addView(buttons)
        // Advanced manual edit inline, right below Device Info — no jump
        // to the old Spoofing screen (removed; this is the only path).
        advancedSection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        // Every applied identity field is manually editable here.
        for ((key, label) in listOf(
            "manufacturer" to R.string.device_spoofing_manufacturer,
            "brand" to R.string.device_spoofing_brand,
            "model" to R.string.device_spoofing_model,
            "device" to R.string.device_spoofing_device,
            "product" to R.string.device_spoofing_product,
            "fingerprint" to R.string.device_spoofing_fingerprint,
            "serial" to R.string.device_spoofing_serial,
            "android_id" to R.string.device_spoofing_android_id,
            "wifi_mac" to R.string.device_spoofing_wifi_mac,
            "bluetooth_mac" to R.string.device_spoofing_bluetooth_mac
        )) {
            advancedEdits[key] = advancedField(advancedSection, label)
        }
        advancedSection.addView(Button(this).apply {
            text = getString(R.string.device_spoofing_accept_change)
            setOnClickListener { saveAdvanced() }
        })
        col.addView(Button(this).apply {
            text = getString(R.string.clone_details_advanced)
            setOnClickListener {
                val show = advancedSection.visibility != View.VISIBLE
                advancedSection.visibility = if (show) View.VISIBLE else View.GONE
                if (show) fillAdvancedFields()
            }
        })
        col.addView(advancedSection)
        col.addView(Button(this).apply {
            text = getString(R.string.clone_details_copy)
            setOnClickListener { copyDeviceInfo() }
        })
        return card(col)
    }

    private fun portForwardCard(): MaterialCardView {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.addView(text(getString(R.string.port_forward_title), 16f, bold = true))
        col.addView(text(getString(R.string.port_forward_hint), 12f))
        val existing = PortForwardStore.forGuest(this, packageName, userId)
            .firstOrNull()
        val hostEdit = portField(col, R.string.port_forward_host_port,
            existing?.hostPort)
        val guestEdit = portField(col, R.string.port_forward_guest_port,
            existing?.guestPort)
        val lanSwitch = Switch(this).apply {
            text = getString(R.string.port_forward_lan)
            isChecked = existing?.lan ?: false
        }
        col.addView(lanSwitch)
        val status = text("", 14f)
        col.addView(status)
        fun currentConfig(enabled: Boolean): PortForwardConfig? {
            val host = hostEdit.text?.toString()?.toIntOrNull()
            val guest = guestEdit.text?.toString()?.toIntOrNull()
            if (host == null || guest == null || host == guest
                || !PortForwardConfig.isValidPort(host)
                || !PortForwardConfig.isValidPort(guest)) return null
            return PortForwardConfig(packageName, userId, host, guest,
                lanSwitch.isChecked, enabled)
        }
        lateinit var toggle: Button
        fun refreshStatus() {
            val config = currentConfig(enabled = true)
            val running = config != null && PortForwardManager.isRunning(config)
            status.text = if (running && config != null) {
                getString(R.string.port_forward_running,
                    if (config.lan) "0.0.0.0" else "127.0.0.1",
                    config.hostPort, config.guestPort)
            } else {
                getString(R.string.port_forward_stopped)
            }
            toggle.text = getString(
                if (running) R.string.port_forward_stop
                else R.string.port_forward_start)
        }
        // One toggle button: label is the action it will take.
        toggle = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                val probe = currentConfig(enabled = true)
                if (probe == null) {
                    toast(R.string.port_forward_invalid)
                    return@setOnClickListener
                }
                if (PortForwardManager.isRunning(probe)) {
                    val config = currentConfig(enabled = false) ?: probe
                    PortForwardManager.stop(config)
                    PortForwardStore.upsert(this@CloneDetailsActivity, config)
                    refreshStatus()
                } else {
                    Thread {
                        val error = PortForwardManager.start(
                            this@CloneDetailsActivity, probe)
                        if (error == null) {
                            PortForwardStore.upsert(
                                this@CloneDetailsActivity, probe)
                        }
                        runOnUiThread {
                            if (error != null) {
                                toast(getString(
                                    R.string.port_forward_failed, error))
                            }
                            refreshStatus()
                        }
                    }.start()
                }
            }
        }
        col.addView(toggle)
        refreshStatus()
        return card(col)
    }

    private fun portField(parent: LinearLayout, labelRes: Int, value: Int?): EditText {
        parent.addView(text(getString(labelRes), 12f).apply {
            setPadding(0, dp(12), 0, 0)
        })
        val edit = EditText(this).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_NUMBER
            if (value != null) setText(value.toString())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        parent.addView(edit)
        return edit
    }

    private fun advancedField(parent: LinearLayout, labelRes: Int): EditText {
        parent.addView(text(getString(labelRes), 12f).apply {
            setPadding(0, dp(12), 0, 0)
        })
        val edit = EditText(this).apply {
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        parent.addView(edit)
        return edit
    }

    private fun fillAdvancedFields() {
        val p = DeviceSpoofManager.getProfile(userId)
        val values = mapOf(
            "manufacturer" to p.manufacturer, "brand" to p.brand,
            "model" to p.model, "device" to p.device,
            "product" to p.product, "fingerprint" to p.fingerprint,
            "serial" to p.serial, "android_id" to p.androidId,
            "wifi_mac" to p.wifiMac, "bluetooth_mac" to p.bluetoothMac
        )
        for ((key, value) in values) advancedEdits[key]?.setText(value)
    }

    private fun saveAdvanced() {
        fun value(key: String) = advancedEdits[key]?.text?.toString().orEmpty().trim()
        val manufacturer = value("manufacturer")
        val brand = value("brand")
        val model = value("model")
        val device = value("device")
        val product = value("product")
        val fingerprint = value("fingerprint")
        val serial = value("serial")
        val androidId = value("android_id")
        val wifiMac = value("wifi_mac")
        val bluetoothMac = value("bluetooth_mac")
        if (manufacturer.isBlank() || model.isBlank()) {
            toast(R.string.device_spoofing_fill_required); return
        }
        for ((label, codename) in listOf(
            R.string.device_spoofing_brand to brand,
            R.string.device_spoofing_device to device,
            R.string.device_spoofing_product to product)) {
            if (!DeviceSpoofManager.isValidCodename(codename)) {
                toast(getString(R.string.device_spoofing_invalid_codename,
                    getString(label))); return
            }
        }
        if (!DeviceSpoofManager.isValidFingerprint(fingerprint)) {
            toast(R.string.device_spoofing_invalid_fingerprint); return
        }
        if (!DeviceSpoofManager.isValidSerial(serial)) {
            toast(R.string.device_spoofing_invalid_serial); return
        }
        if (!DeviceSpoofManager.isValidAndroidId(androidId)) {
            toast(R.string.device_spoofing_invalid_android_id); return
        }
        if (!DeviceSpoofManager.isValidMac(wifiMac)) {
            toast(getString(R.string.device_spoofing_invalid_mac,
                getString(R.string.device_spoofing_wifi_mac))); return
        }
        if (!DeviceSpoofManager.isValidMac(bluetoothMac)) {
            toast(getString(R.string.device_spoofing_invalid_mac,
                getString(R.string.device_spoofing_bluetooth_mac))); return
        }
        DeviceSpoofManager.saveUserProfile(userId, DeviceSpoofProfile(
            manufacturer, brand, model, device, product, fingerprint,
            serial, androidId, wifiMac, bluetoothMac))
        refreshDeviceInfo()
        fillAdvancedFields()
        toast(R.string.device_spoofing_saved)
    }

    private fun refreshDeviceInfo() {
        val profile = DeviceSpoofManager.getProfile(userId)
        deviceRows["model"]?.text = "${profile.manufacturer} ${profile.model}"
        deviceRows["fingerprint"]?.text = profile.fingerprint
        deviceRows["android_id"]?.text = profile.androidId
        deviceRows["serial"]?.text = profile.serial
        deviceRows["wifi_mac"]?.text = profile.wifiMac
        deviceRows["bluetooth_mac"]?.text = profile.bluetoothMac
        if (::advancedSection.isInitialized
            && advancedSection.visibility == View.VISIBLE) {
            fillAdvancedFields()
        }
    }

    private fun copyDeviceInfo() {
        val profile = DeviceSpoofManager.getProfile(userId)
        val text = listOf(
            "Space: $userId",
            "Model: ${profile.manufacturer} ${profile.model}",
            "Brand/Device/Product: ${profile.brand}/${profile.device}/${profile.product}",
            "Fingerprint: ${profile.fingerprint}",
            "Android Id: ${profile.androidId}",
            "Serial: ${profile.serial}",
            "Bluetooth Mac: ${profile.bluetoothMac}",
            "Wifi Mac: ${profile.wifiMac}"
        ).joinToString("\n")
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("VSekat device info", text))
        toast(R.string.clone_details_copied)
    }

    private fun refreshStorage() {
        Thread {
            val cache = cacheDirs().sumOf { sizeOf(it) }
            val data = sizeOf(BEnvironment.getDataDir(packageName, userId)) +
                sizeOf(BEnvironment.getDeDataDir(packageName, userId)) +
                sizeOf(BEnvironment.getExternalDataDir(packageName, userId)) - cache
            val app = sizeOf(BEnvironment.getAppDir(packageName))
            runOnUiThread {
                storageRows["cache"]?.text = formatBytes(cache)
                storageRows["data"]?.text = formatBytes(maxOf(data, 0L))
                storageRows["app"]?.text = formatBytes(app)
                storageRows["total"]?.text =
                    formatBytes(app + maxOf(data, 0L) + cache)
            }
        }.start()
    }

    private fun cacheDirs(): List<File> = listOf(
        BEnvironment.getDataCacheDir(packageName, userId),
        File(BEnvironment.getDataDir(packageName, userId), "code_cache"),
        File(BEnvironment.getDeDataDir(packageName, userId), "cache"),
        File(BEnvironment.getDeDataDir(packageName, userId), "code_cache"),
        BEnvironment.getExternalDataCacheDir(packageName, userId)
    )

    private fun versionName(): String = try {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }

    private fun sizeOf(file: File): Long =
        if (file.isFile) file.length()
        else file.listFiles()?.sumOf { sizeOf(it) } ?: 0L

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            value /= 1024
            unit = u
            if (value < 1024) break
        }
        return String.format(Locale.US, "%.2f %s", value, unit)
    }

    private fun card(content: android.view.View): MaterialCardView =
        MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(
                ContextCompat.getColor(this@CloneDetailsActivity, R.color.surface))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
            addView(content)
        }

    private fun addRow(parent: LinearLayout, label: String): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(10))
        }
        row.addView(text(label, 14f).apply {
            layoutParams = LinearLayout.LayoutParams(dp(110),
                LinearLayout.LayoutParams.WRAP_CONTENT)
        })
        val value = text("…", 14f).apply {
            gravity = Gravity.END
            setTextIsSelectable(true)
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(value)
        parent.addView(row)
        return value
    }

    private fun text(value: String, sizeSp: Float, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = sizeSp
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun toast(resId: Int) =
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_PACKAGE = "packageName"
        private const val EXTRA_USER_ID = "userId"
        private const val EXTRA_NAME = "appName"

        fun start(context: Context, packageName: String, userId: Int, appName: String) {
            context.startActivity(Intent(context, CloneDetailsActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE, packageName)
                putExtra(EXTRA_USER_ID, userId)
                putExtra(EXTRA_NAME, appName)
            })
        }
    }
}
