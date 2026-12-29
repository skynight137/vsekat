package com.vsekat.space.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.vsekat.space.R
import com.vsekat.space.app.App
import com.vsekat.space.app.AppManager
import com.vsekat.space.bean.AppInfo
import com.vsekat.space.util.ContextUtil.openAppSystemSettings
import com.vsekat.space.view.main.ShortcutActivity

object ShortcutUtil {
    private const val TAG = "ShortcutUtil"

    fun createShortcut(context: Context, userID: Int, info: AppInfo) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            toast(R.string.cannot_create_shortcut)
            return
        }
        // Space suffix with a separator: "Lemur Browser 0", never
        // glued ("Lemur Browser0").
        val labelName = "${info.name} $userID"
        val component = ComponentName(context, ShortcutActivity::class.java)
        M3Dialog(context).show {
            title(res = R.string.app_shortcut)
            input(
                hintRes = R.string.shortcut_name,
                prefill = labelName
            ) { _, input ->
                // MIUI's launcher crashed (makeUniquelyShortcutKey NPE
                // on a null CharSequence) converting our pin request:
                // it derives the shortcut key from fields we left
                // unset. Set every field a launcher may read —
                // activity component, LAUNCHER category, non-empty
                // short/long labels, icon (never null), and legacy
                // name extras — and never hand it an empty label.
                val label = input.toString().trim().ifEmpty { labelName }
                val intent = Intent(context, ShortcutActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(component)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                    .putExtra("pkg", info.packageName)
                    .putExtra("userId", userID)
                    .putExtra(Intent.EXTRA_SHORTCUT_NAME, label)
                val icon = try {
                    info.icon?.let { IconCompat.createWithBitmap(it.toBitmap()) }
                } catch (e: Exception) {
                    Log.w(TAG, "Guest icon unusable: ${e.message}")
                    null
                } ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher)
                val shortcutInfo = ShortcutInfoCompat.Builder(
                    context, "${info.packageName}:$userID"
                )
                    .setActivity(component)
                    .setIntent(intent)
                    .setShortLabel(label)
                    .setLongLabel(label)
                    .setIcon(icon)
                    .build()
                val requested = try {
                    ShortcutManagerCompat.requestPinShortcut(
                        context, shortcutInfo, null
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "requestPinShortcut failed", e)
                    false
                }
                if (requested) {
                    showAllowPermissionDialog(context)
                } else {
                    toast(R.string.cannot_create_shortcut)
                }
            }
            positiveButton(R.string.done)
            negativeButton(R.string.cancel)
        }
    }

    private fun showAllowPermissionDialog(context: Context) {
        if (!AppManager.mBlackBoxLoader.showShortcutPermissionDialog()) {
            return
        }
        M3Dialog(context).show {
            title(R.string.try_add_shortcut)
            message(R.string.add_shortcut_fail_msg)
            positiveButton(R.string.done)
            negativeButton(R.string.permission_setting) {
                App.getContext().openAppSystemSettings()
            }
            neutralButton(R.string.no_reminders) {
                AppManager.mBlackBoxLoader.invalidShortcutPermissionDialog(false)
            }
        }
    }
}
