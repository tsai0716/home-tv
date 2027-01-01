package com.example.mytvboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.sin
import kotlin.random.Random

class CutePetView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
    private val cheekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FB7185") }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FDE047")
        textSize = 36f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private var floatOffset = 0f
    private var isBlinking = false
    private var moodIndex = 0
    private val moods = listOf("♪ 心情超好", "♥ 歡迎回家", "★ 陪你看電視", "zzZ 慵懶模式", "✦ 今天也要開心")
    private val colors = listOf("#38BDF8", "#A78BFA", "#34D399", "#FBBF24", "#F472B6")

    private val handler = Handler(Looper.getMainLooper())

    private val floatAnimator = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 2800L
        repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            val angle = it.animatedValue as Float
            floatOffset = sin(angle) * 14f
            invalidate()
        }
    }

    private val behaviorRunnable = object : Runnable {
        override fun run() {
            isBlinking = true
            invalidate()
            handler.postDelayed({
                isBlinking = false
                invalidate()
            }, 180L)

            if (Random.nextInt(100) < 35) {
                moodIndex = (moodIndex + 1) % moods.size
                bodyPaint.color = Color.parseColor(colors[moodIndex])
            }
            handler.postDelayed(this, Random.nextLong(2200L, 4500L))
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        floatAnimator.start()
        handler.post(behaviorRunnable)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        floatAnimator.cancel()
        handler.removeCallbacks(behaviorRunnable)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f + 15f + floatOffset
        val radius = 72f

        canvas.drawCircle(cx, cy - radius - 14f, 14f, bodyPaint)
        canvas.drawRect(cx - 4f, cy - radius - 14f, cx + 4f, cy - radius + 4f, bodyPaint)
        canvas.drawCircle(cx, cy, radius, bodyPaint)

        canvas.drawOval(cx - 52f, cy + 4f, cx - 28f, cy + 18f, cheekPaint)
        canvas.drawOval(cx + 28f, cy + 4f, cx + 52f, cy + 18f, cheekPaint)

        if (isBlinking) {
            eyePaint.strokeWidth = 6f
            canvas.drawLine(cx - 34f, cy - 8f, cx - 16f, cy - 8f, eyePaint)
            canvas.drawLine(cx + 16f, cy - 8f, cx + 34f, cy - 8f, eyePaint)
        } else {
            canvas.drawCircle(cx - 25f, cy - 10f, 10f, eyePaint)
            canvas.drawCircle(cx + 25f, cy - 10f, 10f, eyePaint)
            canvas.drawCircle(cx - 28f, cy - 13f, 3.5f, whitePaint)
            canvas.drawCircle(cx + 22f, cy - 13f, 3.5f, whitePaint)
        }

        eyePaint.style = Paint.Style.STROKE
        eyePaint.strokeWidth = 5f
        canvas.drawArc(cx - 14f, cy - 2f, cx + 14f, cy + 18f, 15f, 150f, false, eyePaint)
        eyePaint.style = Paint.Style.FILL

        canvas.drawText(moods[moodIndex], cx, cy - radius - 34f, textPaint)
    }
}
