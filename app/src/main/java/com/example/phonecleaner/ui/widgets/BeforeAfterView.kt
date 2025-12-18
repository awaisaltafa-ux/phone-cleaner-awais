package com.example.phonecleaner.ui.widgets

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.AttributeSet
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import androidx.constraintlayout.utils.widget.ImageFilterView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.Guideline
import coil.load
import com.example.phonecleaner.R
import com.google.android.material.imageview.ShapeableImageView
import java.io.File

class BeforeAfterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private lateinit var backgroundImage: ShapeableImageView
    private lateinit var foregroundImage: ShapeableImageView
    private lateinit var sliderBar: View
    private lateinit var sliderImage: ImageFilterView
    private lateinit var seekBar: SeekBar
    private lateinit var target: ClipFrameLayout
    private lateinit var guideline: Guideline

    private var currentProgress = 500 // Start at 50% (500/1000)

    init {
        View.inflate(context, R.layout.widget_before_after, this)

        backgroundImage = findViewById(R.id.background_image)
        foregroundImage = findViewById(R.id.foreground_image)
        sliderBar = findViewById(R.id.slider_bar)
        sliderImage = findViewById(R.id.slider_image)
        seekBar = findViewById(R.id.sbImageSeek)
        target = findViewById(R.id.target)
        guideline = findViewById(R.id.guideline)

        seekBar.max = 1000
        seekBar.progress = currentProgress

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentProgress = progress
                setImageWidth(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun setImageWidth(progress: Int) {
        if (progress <= 0) return

        val totalWidth = width
        if (totalWidth <= 0) return

        val targetWidth = (totalWidth * progress / 1000).coerceAtLeast(0).coerceAtMost(totalWidth)

        // Use custom clipping instead of changing container width
        // This keeps the foreground image at full size and just clips what's visible
        target.setClipWidth(targetWidth)

        // Position slider bar and icon at the clip edge using translation
        // Slider bar should be at the exact edge
        sliderBar.translationX = targetWidth.toFloat()
        // Center the slider image on the edge (translate by width minus half image size)
        // Get slider image width in pixels
//        val sliderImageWidthPx = (64f * resources.displayMetrics.density).toInt()
//        val sliderImageHalfWidth = sliderImageWidthPx / 2
        sliderImage.translationX = (targetWidth).toFloat().coerceAtLeast(0f)


    }

    fun setBackgroundImage(image: Any, onLoadComplete: () -> Unit = {}) {
        when (image) {
            is String -> {
                backgroundImage.load(Uri.parse(image)) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is Uri -> {
                backgroundImage.load(image) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is File -> {
                backgroundImage.load(Uri.fromFile(image)) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is Bitmap -> {
                backgroundImage.setImageBitmap(image)
                onLoadComplete()
            }

            is Int -> {
                backgroundImage.setImageResource(image)
                onLoadComplete()
            }

            else -> onLoadComplete()
        }
    }

    fun setForegroundImage(image: Any, onLoadComplete: () -> Unit = {}) {
        when (image) {
            is String -> {
                foregroundImage.load(Uri.parse(image)) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is Uri -> {
                foregroundImage.load(image) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is File -> {
                foregroundImage.load(Uri.fromFile(image)) {
                    crossfade(true)
                    listener(
                        onSuccess = { _, _ -> onLoadComplete() },
                        onError = { _, _ -> onLoadComplete() }
                    )
                }
            }

            is Bitmap -> {
                foregroundImage.setImageBitmap(image)
                onLoadComplete()
            }

            is Int -> {
                foregroundImage.setImageResource(image)
                onLoadComplete()
            }

            else -> onLoadComplete()
        }
    }


    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) {
            setImageWidth(currentProgress)
        }
    }
}

