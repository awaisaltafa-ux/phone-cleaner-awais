package com.example.phonecleaner.core.whatsapp

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

class GlowingSegmentedProgressBar @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class Segment(
        val label: String,
        val sizeGB: Double,
        val color: Int,
        val iconResId: Int = 0
    )

    private val segments = mutableListOf<Segment>()
    private var totalGB = 0.0

    private val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        alpha = 80          // ~30% opacity for the halo
    }

    private val rectF = RectF()
    private var glowRadiusPx = 0f
    private var barHeightPx = 0f

    init {
        val dp = resources.displayMetrics.density
        glowRadiusPx = 12f * dp
        barHeightPx = 24f * dp
    }

    /** Call this from the fragment after you have the sizes */
    fun setSegments(list: List<Segment>) {
        segments.clear()
        segments.addAll(list)
        totalGB = segments.sumOf { it.sizeGB }.coerceAtLeast(0.001)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = (barHeightPx + paddingTop + paddingBottom).roundToInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), desiredHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (segments.isEmpty()) return

        val width = width.toFloat()
        val height = height.toFloat()
        val cy = height / 2f
        var startX = 0f
        val corner = barHeightPx / 2f

        segments.forEach { seg ->
            val segWidth = (seg.sizeGB / totalGB * width).toFloat()
            val endX = startX + segWidth

            // ---- Glow ----
            rectF.set(
                startX - glowRadiusPx,
                cy - barHeightPx / 2f - glowRadiusPx,
                endX + glowRadiusPx,
                cy + barHeightPx / 2f + glowRadiusPx
            )
            glowPaint.color = seg.color
            canvas.drawRoundRect(rectF, corner + glowRadiusPx, corner + glowRadiusPx, glowPaint)

            // ---- Solid bar ----
            rectF.set(startX, cy - barHeightPx / 2f, endX, cy + barHeightPx / 2f)
            solidPaint.color = seg.color
            canvas.drawRoundRect(rectF, corner, corner, solidPaint)

            startX = endX
        }
    }
}