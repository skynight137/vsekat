package com.vsekat.space.view.spoof

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.vsekat.space.R
import com.vsekat.space.databinding.ActivityDeviceSpoofingBinding
import com.vsekat.space.util.inflate
import com.vsekat.space.util.toast
import com.vsekat.space.view.base.BaseActivity
import top.niunaijun.blackbox.fake.device.DeviceSpoofManager
import top.niunaijun.blackbox.fake.device.DeviceSpoofProfile

class DeviceSpoofingActivity : BaseActivity() {

    private val viewBinding: ActivityDeviceSpoofingBinding by inflate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(viewBinding.root)
        initToolbar(viewBinding.toolbarLayout.toolbar, R.string.device_spoofing, true)
        bindCurrentProfile()
        initActions()
    }

    private fun bindCurrentProfile() {
        fillFields(DeviceSpoofManager.getProfile(currentUserID()))
    }

    private fun initActions() {
        viewBinding.acceptChangeButton.setOnClickListener {
            val manufacturer = viewBinding.deviceManufacturerEdit.text?.toString().orEmpty().trim()
            val model = viewBinding.deviceModelEdit.text?.toString().orEmpty().trim()
            val androidId = viewBinding.androidIdEdit.text?.toString().orEmpty().trim()

            if (manufacturer.isBlank() || model.isBlank()) {
                toast(R.string.device_spoofing_fill_required)
                return@setOnClickListener
            }
            if (!DeviceSpoofManager.isValidAndroidId(androidId)) {
                toast(R.string.device_spoofing_invalid_android_id)
                return@setOnClickListener
            }

            DeviceSpoofManager.saveUserProfile(currentUserID(), manufacturer, model, androidId)
            fillFields(DeviceSpoofManager.getProfile(currentUserID()))
            toast(R.string.device_spoofing_saved)
        }

        viewBinding.resetDefaultsButton.setOnClickListener {
            DeviceSpoofManager.resetToDefaults(currentUserID())
            bindCurrentProfile()
            toast(R.string.device_spoofing_reset)
        }

        viewBinding.generateButton.setOnClickListener {
            val profile = DeviceSpoofManager.generateAndSave(currentUserID())
            fillFields(profile)
            toast(R.string.spoofing_generated)
        }

        viewBinding.advancedToggleButton.setOnClickListener {
            val section = viewBinding.advancedSection
            section.visibility =
                    if (section.visibility == android.view.View.VISIBLE)
                        android.view.View.GONE else android.view.View.VISIBLE
        }
    }

    private fun fillFields(profile: DeviceSpoofProfile) {
        viewBinding.currentProfile.text =
                "${profile.manufacturer} ${profile.model}\n" +
                "${profile.brand}/${profile.product}/${profile.device}\n" +
                "${profile.fingerprint}\n" +
                "serial ${profile.serial} · android_id ${profile.androidId}"
        viewBinding.deviceManufacturerEdit.setText(profile.manufacturer)
        viewBinding.deviceModelEdit.setText(profile.model)
        viewBinding.androidIdEdit.setText(profile.androidId)
    }

    companion object {
        fun start(context: Context, userId: Int) {
            val intent = Intent(context, DeviceSpoofingActivity::class.java)
            intent.putExtra("userID", userId)
            context.startActivity(intent)
        }
    }
}
