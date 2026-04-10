package io.github.martinezanthony.qslider.hud

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import io.github.martinezanthony.qslider.R
import kotlin.math.min

/*
 * circular progress arc with a numeric value at its center.
 * Used as the circle-style feedback indicator when adjusting brightness or volume.
 */
class CircleFeedbackView(context: Context) : View(context) {

    private var progress: Float = 0f
    private var currentValue: Int = 0
    private val ovalRect = RectF()

    private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.hud_background)
        style = Paint.Style.FILL
    }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary_blue)
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(6f)
        strokeCap = Paint.Cap.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.white)
        textSize = dpToPx(18f)
        textAlign = Paint.Align.CENTER
    }

    fun updateProgress(value: Int, max: Int) {
        currentValue = value
        progress = if (max > 0) value.toFloat() / max.toFloat() else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val centerY = height / 2f
        val outerRadius = min(centerX, centerY)

        canvas.drawCircle(centerX, centerY, outerRadius, outerPaint)

        val ringRadius = outerRadius - arcPaint.strokeWidth / 2f
        ovalRect.set(
            centerX - ringRadius, centerY - ringRadius,
            centerX + ringRadius, centerY + ringRadius
        )
        canvas.drawArc(ovalRect, -90f, progress * 360f, false, arcPaint)

        val fm = textPaint.fontMetrics
        val baselineY = centerY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(currentValue.toString(), centerX, baselineY, textPaint)
    }

    private fun dpToPx(dp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, resources.displayMetrics)
}