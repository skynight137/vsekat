package com.vsekat.space.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import com.vsekat.space.R

/**
 * Minimal in-house corner ribbon label (replaces Othershe
 * CornerLabelView): a filled triangle in the top-start corner
 * with short rotated text (e.g. "XP").
 */
class CornerLabelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var bgColor = Color.RED
    private var labelText = ""
    private var labelColor = Color.WHITE

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.CornerLabelView)
        bgColor = a.getColor(R.styleable.CornerLabelView_bg_color, bgColor)
        labelText = a.getString(R.styleable.CornerLabelView_text) ?: ""
        labelColor = a.getColor(R.styleable.CornerLabelView_text_color, labelColor)
        a.recycle()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        bgPaint.color = bgColor
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(0f, h)
            close()
        }
        canvas.drawPath(path, bgPaint)
        if (labelText.isNotEmpty()) {
            textPaint.color = labelColor
            textPaint.textSize = h * 0.34f
            canvas.save()
            canvas.rotate(-45f, w * 0.32f, h * 0.32f)
            canvas.drawText(labelText, w * 0.32f, h * 0.40f, textPaint)
            canvas.restore()
        }
    }
}
