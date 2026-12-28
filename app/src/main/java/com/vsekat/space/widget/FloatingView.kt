package com.vsekat.space.widget

import android.app.Activity
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Minimal in-house draggable floating view (replaces the
 * floatingview AAR, which had no source in the repo).
 * Drag to move; on release it snaps ("magnet") to the nearest
 * horizontal edge of its parent.
 */
open class FloatingMagnetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private var canMove = true
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0f
    private var startY = 0f
    private var dragging = false

    fun setCanMove(canMove: Boolean) {
        this.canMove = canMove
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!canMove) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = x
                startY = y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (abs(dx) > 8 || abs(dy) > 8) dragging = true
                if (dragging) {
                    x = startX + dx
                    y = startY + dy
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) snapToEdge()
                dragging = false
            }
        }
        return true
    }

    private fun snapToEdge() {
        val parent = parent as? ViewGroup ?: return
        val targetX = if (x + width / 2f < parent.width / 2f) {
            0f
        } else {
            (parent.width - width).toFloat()
        }
        animate().x(targetX).setDuration(180).start()
    }
}

/** Singleton holder that attaches the floating view to activities. */
class FloatingView private constructor() {

    var view: FloatingMagnetView? = null
        private set

    fun customView(view: FloatingMagnetView): FloatingView {
        this.view = view
        return this
    }

    fun attach(activity: Activity) {
        val floating = view ?: return
        val decor = activity.window?.decorView as? ViewGroup ?: return
        (floating.parent as? ViewGroup)?.removeView(floating)
        val params = floating.layoutParams ?: FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        decor.addView(floating, params)
    }

    fun detach(activity: Activity) {
        val floating = view ?: return
        val decor = activity.window?.decorView as? ViewGroup ?: return
        if (floating.parent === decor) {
            decor.removeView(floating)
        }
    }

    companion object {
        private val instance = FloatingView()

        @JvmStatic
        fun get(): FloatingView = instance
    }
}
