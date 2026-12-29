package com.vsekat.space.util

import android.content.Context
import android.widget.FrameLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import androidx.annotation.StringRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Material 3 dialog with the small DSL the host UI already used
 * (replaces afollestad material-dialogs, an unmaintained legacy lib).
 * Lightweight: Views + existing material library only.
 */
class M3Dialog(private val context: Context) {
    private val builder = MaterialAlertDialogBuilder(context)
    private var inputField: TextInputEditText? = null
    private var inputCallback: ((M3Dialog, CharSequence) -> Unit)? = null
    private var positiveAction: (() -> Unit)? = null

    fun title(res: Int) { builder.setTitle(res) }
    fun title(text: CharSequence) { builder.setTitle(text) }
    fun message(res: Int) { builder.setMessage(res) }
    fun message(text: CharSequence) { builder.setMessage(text) }
    fun cancelable(cancelable: Boolean) { builder.setCancelable(cancelable) }

    fun input(hintRes: Int, prefill: CharSequence?,
              callback: (M3Dialog, CharSequence) -> Unit) {
        // Proper Material text field: outlined box with floating
        // label and dialog margins. The old raw EditText had zero
        // bottom padding, so its underline struck through the text.
        val field = TextInputEditText(context).apply {
            setText(prefill)
            setSelection(text?.length ?: 0)
            isSingleLine = true
        }
        inputField = field
        val density = context.resources.displayMetrics.density
        val layout = TextInputLayout(
            context, null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            setHint(hintRes)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            addView(field)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                val side = (24 * density).toInt()
                setMargins(side, (8 * density).toInt(), side, 0)
            }
        }
        inputCallback = callback
        builder.setView(FrameLayout(context).apply { addView(layout) })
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
