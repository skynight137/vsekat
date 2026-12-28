package com.vsekat.space.util

import android.content.Context
import android.widget.EditText
import androidx.annotation.StringRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Material 3 dialog with the small DSL the host UI already used
 * (replaces afollestad material-dialogs, an unmaintained legacy lib).
 * Lightweight: Views + existing material library only.
 */
class M3Dialog(private val context: Context) {
    private val builder = MaterialAlertDialogBuilder(context)
    private var inputField: EditText? = null
    private var inputCallback: ((M3Dialog, CharSequence) -> Unit)? = null
    private var positiveAction: (() -> Unit)? = null

    fun title(res: Int) { builder.setTitle(res) }
    fun title(text: CharSequence) { builder.setTitle(text) }
    fun message(res: Int) { builder.setMessage(res) }
    fun message(text: CharSequence) { builder.setMessage(text) }
    fun cancelable(cancelable: Boolean) { builder.setCancelable(cancelable) }

    fun input(hintRes: Int, prefill: CharSequence?,
              callback: (M3Dialog, CharSequence) -> Unit) {
        inputField = EditText(context).apply {
            setHint(hintRes)
            setText(prefill)
            setSelection(text.length)
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, 0)
        }
        inputCallback = callback
        builder.setView(inputField)
    }

    fun positiveButton(@StringRes res: Int, action: (() -> Unit)? = null) {
        positiveAction = action
        builder.setPositiveButton(res) { _, _ ->
            val cb = inputCallback
            if (cb != null) cb(this, inputField?.text ?: "") else positiveAction?.invoke()
        }
    }
    fun positiveButton(text: CharSequence, action: (() -> Unit)? = null) {
        positiveAction = action
        builder.setPositiveButton(text) { _, _ ->
            val cb = inputCallback
            if (cb != null) cb(this, inputField?.text ?: "") else positiveAction?.invoke()
        }
    }
    fun negativeButton(@StringRes res: Int, action: (() -> Unit)? = null) {
        builder.setNegativeButton(res) { _, _ -> action?.invoke() }
    }
    fun negativeButton(text: CharSequence, action: (() -> Unit)? = null) {
        builder.setNegativeButton(text) { _, _ -> action?.invoke() }
    }
    fun neutralButton(@StringRes res: Int, action: (() -> Unit)? = null) {
        builder.setNeutralButton(res) { _, _ -> action?.invoke() }
    }

    fun show(block: M3Dialog.() -> Unit) {
        block()
        builder.show()
    }
}
