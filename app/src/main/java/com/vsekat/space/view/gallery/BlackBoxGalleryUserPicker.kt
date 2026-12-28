package com.vsekat.space.view.gallery

import android.content.Context
import android.util.Log
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vsekat.space.R
import com.vsekat.space.app.AppManager
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.core.system.user.BUserInfo

object BlackBoxGalleryUserPicker {
    private const val TAG = "BlackBoxGalleryUserPicker"

    fun show(
        context: Context,
        onSelected: (Int) -> Unit,
        onCancelled: (() -> Unit)? = null
    ): Boolean {
        val users = try {
            val core = BlackBoxCore.get()
            core.users.ifEmpty { listOf(core.createUser(0)) }
        } catch (error: Exception) {
            Log.e(TAG, "Could not load or create the default BlackBox profile", error)
            return false
        }
        val labels = users.map { labelForUser(it) }.toTypedArray()
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.blackbox_gallery_choose_user)
            .setItems(labels) { _, which ->
                users.getOrNull(which)?.let { onSelected(it.id) }
            }
            .setNegativeButton(R.string.cancel) { _, _ -> onCancelled?.invoke() }
            .setOnCancelListener { onCancelled?.invoke() }
            .show()
        return true
    }

    fun subtitleForUser(userId: Int): String {
        return AppManager.mRemarkSharedPreferences.getString("Remark$userId", null)
            ?.takeIf { it.isNotBlank() }
            ?: "User $userId"
    }

    private fun labelForUser(user: BUserInfo): String {
        val remark = AppManager.mRemarkSharedPreferences.getString("Remark${user.id}", null)
            ?.takeIf { it.isNotBlank() }
        val fallbackName = user.name?.takeIf { it.isNotBlank() } ?: "User ${user.id}"
        return if (remark != null && remark != fallbackName) {
            "$remark ($fallbackName)"
        } else {
            remark ?: fallbackName
        }
    }
}
