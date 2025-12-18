package com.example.phonecleaner.ui.custom

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.phonecleaner.R

class RectangularIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var pageCount = 4
    private var currentPage = 0
    private var indicatorWidth = 20f
    private var indicatorHeight = 4f
    private var indicatorSpacing = 8f
    private var cornerRadius = 1f

    init {
        // Convert dp to pixels
        val density = context.resources.displayMetrics.density
        indicatorWidth = 70f * density
        indicatorHeight = 10f * density
        indicatorSpacing = 10f * density
        cornerRadius = 10f * density
    }

    private val inactivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.grey_400)
        style = Paint.Style.FILL
    }

    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.blue)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val totalWidth = (pageCount * indicatorWidth) + ((pageCount - 1) * indicatorSpacing)
        val startX = (width - totalWidth) / 2f
        val centerY = height / 2f

        for (i in 0 until pageCount) {
            val left = startX + (i * (indicatorWidth + indicatorSpacing))
            val top = centerY - (indicatorHeight / 2f)
            val right = left + indicatorWidth
            val bottom = top + indicatorHeight

            val rect = RectF(left, top, right, bottom)
            val paint = if (i == currentPage) activePaint else inactivePaint

            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        }
    }

    fun setPageCount(count: Int) {
        pageCount = count
        invalidate()
    }

    fun setCurrentPage(page: Int) {
        currentPage = page
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = (pageCount * indicatorWidth + (pageCount - 1) * indicatorSpacing).toInt()
        val desiredHeight = indicatorHeight.toInt() + paddingTop + paddingBottom

        val width = resolveSize(desiredWidth, widthMeasureSpec)
        val height = resolveSize(desiredHeight, heightMeasureSpec)

        setMeasuredDimension(width, height)
    }
}
