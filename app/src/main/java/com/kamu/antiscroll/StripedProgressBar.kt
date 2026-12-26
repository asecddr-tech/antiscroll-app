package com.kamu.antiscroll

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.max

class StripedProgressBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var progressPercent: Int = 0
    private var stripeOffset: Float = 0f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#ECEFF1")
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFFFFF")
    }

    private val fillBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#16A34A")
    }

    private val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#4ADE80")
    }

    private val outerRect = RectF()
    private val innerRect = RectF()
    private val fillRect = RectF()
    private val clipPath = Path()
    private val stripePath = Path()

    private var animator: ValueAnimator? = null

    fun setProgress(percent: Int) {
        progressPercent = percent.coerceIn(0, 100)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startStripeAnimation()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun startStripeAnimation() {
        animator?.cancel()
        val stripePeriod = dp(28f)
        animator = ValueAnimator.ofFloat(0f, stripePeriod).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                stripeOffset = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val strokeW = dp(2f)
        borderPaint.strokeWidth = strokeW

        val halfStroke = strokeW / 2f
        val outerRadius = h / 2f
        outerRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)

        canvas.drawRoundRect(outerRect, outerRadius, outerRadius, borderPaint)

        val inset = dp(2.5f)
        innerRect.set(inset, inset, w - inset, h - inset)
        val innerRadius = max(0f, innerRect.height() / 2f)
        canvas.drawRoundRect(innerRect, innerRadius, innerRadius, trackPaint)

        if (progressPercent <= 0) return

        val fillWidth = innerRect.width() * (progressPercent / 100f)
        if (fillWidth <= 0f) return

        fillRect.set(innerRect.left, innerRect.top, innerRect.left + fillWidth, innerRect.bottom)
        val fillRadius = max(0f, fillRect.height() / 2f)

        clipPath.reset()
        clipPath.addRoundRect(fillRect, fillRadius, fillRadius, Path.Direction.CW)

        canvas.save()
        canvas.clipPath(clipPath)

        canvas.drawRect(fillRect, fillBasePaint)

        val period = dp(28f)
        val stripeWidth = dp(11f)
        val slant = dp(10f)
        val startX = fillRect.left - period * 2f + stripeOffset

        var x = startX
        while (x < fillRect.right + period) {
            stripePath.reset()
            stripePath.moveTo(x, fillRect.bottom + 2f)
            stripePath.lineTo(x + stripeWidth, fillRect.bottom + 2f)
            stripePath.lineTo(x + stripeWidth + slant, fillRect.top - 2f)
            stripePath.lineTo(x + slant, fillRect.top - 2f)
            stripePath.close()
            canvas.drawPath(stripePath, stripePaint)
            x += period
        }

        canvas.restore()
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
