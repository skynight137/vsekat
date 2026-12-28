package com.vsekat.space.widget

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.vsekat.space.R

/**
 * Minimal in-house loading/empty overlay (replaces nukc StateView).
 * Sits on top of content: loading/empty show the overlay,
 * content hides it.
 */
class StateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val progress = ProgressBar(context).apply {
        layoutParams = LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER
        )
    }
    private val emptyText = TextView(context).apply {
        layoutParams = LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER
        )
        text = context.getString(R.string.state_empty)
        setTextColor(context.getColor(R.color.secondary_text))
        textSize = 15f
    }

    init {
        addView(progress)
        addView(emptyText)
        visibility = GONE
    }

    fun showLoading() {
        progress.visibility = VISIBLE
        emptyText.visibility = GONE
        visibility = VISIBLE
    }

    fun showEmpty() {
        progress.visibility = GONE
        emptyText.visibility = VISIBLE
        visibility = VISIBLE
    }

    fun showContent() {
        visibility = GONE
    }
}
