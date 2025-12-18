package com.example.phonecleaner.ui.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.util.AttributeSet
import android.widget.FrameLayout

class ClipFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    
    private var clipWidth: Int = -1
    
    fun setClipWidth(width: Int) {
        if (clipWidth != width) {
            clipWidth = width
            invalidate()
        }
    }
    
    override fun dispatchDraw(canvas: Canvas) {
        if (clipWidth > 0 && clipWidth < width) {
            canvas.save()
            canvas.clipRect(0, 0, clipWidth, height)
            super.dispatchDraw(canvas)
            canvas.restore()
        } else {
            super.dispatchDraw(canvas)
        }
    }
}

