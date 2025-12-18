package com.example.phonecleaner.ui.fragments.photo_compression

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentPhotoCompressionBinding
import com.example.phonecleaner.ui.adapters.SelectedImageThumbnailAdapter
import com.example.phonecleaner.ui.viewmodel.PhotoCompressionViewModel
import com.example.phonecleaner.utils.CompressionLevel
import com.example.phonecleaner.utils.formatFileSize
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PhotoCompressionFragment : BaseFragment<FragmentPhotoCompressionBinding>(
    FragmentPhotoCompressionBinding::inflate
) {

    private val viewModel: PhotoCompressionViewModel by viewModels()
    private lateinit var thumbnailAdapter: SelectedImageThumbnailAdapter

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.sliderCompression.addOnChangeListener { _, value, _ ->
            val level = when (value.toInt()) {
                0 -> CompressionLevel.LOW
                1 -> CompressionLevel.MEDIUM
                2 -> CompressionLevel.HIGH
                else -> CompressionLevel.MEDIUM
            }
            viewModel.setCompressionLevel(level)
            updateCompressionLevelUI(level)
        }

        binding.btnCompressSelected.setOnClickListener {
            viewModel.compressSelectedImages()
        }

        // Handle drag divider (optional - for adjusting before/after view)
        // For now, we'll just show both images side by side
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.sliderCompression.setCustomThumbDrawable(R.drawable.slider_thumb_selector)


        // Set selected images from arguments
        arguments?.getSerializable("selectedImages")?.let { images ->
            @Suppress("UNCHECKED_CAST")
            val selectedImages =
                (images as? Array<com.example.phonecleaner.data.model.ImageMetaData>)?.toList() ?: emptyList()
            if (selectedImages.isNotEmpty()) {
                viewModel.setSelectedImagesForCompression(selectedImages)
            }
        }

        setupThumbnailRecyclerView()
        setupObservers()
    }

    private fun setupThumbnailRecyclerView() {
        thumbnailAdapter = SelectedImageThumbnailAdapter { index ->
            viewModel.setCurrentImageIndex(index)
            scrollToCenter(index)
        }

        binding.rvSelectedImages.apply {
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            adapter = thumbnailAdapter
        }
    }

    private fun scrollToCenter(position: Int) {
        val layoutManager = binding.rvSelectedImages.layoutManager as? LinearLayoutManager
        layoutManager?.let { lm ->
            // Wait for layout to complete before scrolling
            binding.rvSelectedImages.post {
                val itemView = lm.findViewByPosition(position)
                if (itemView != null) {
                    // Calculate center position accounting for padding
                    val itemCenter = itemView.left + (itemView.width / 2)
                    val recyclerCenter = binding.rvSelectedImages.width / 2
                    val scrollBy = itemCenter - recyclerCenter
                    binding.rvSelectedImages.smoothScrollBy(scrollBy, 0)
                } else {
                    // If item not laid out yet, scroll to position first
                    lm.scrollToPositionWithOffset(position, 0)
                    binding.rvSelectedImages.post {
                        val itemView = lm.findViewByPosition(position)
                        itemView?.let {
                            val itemCenter = it.left + (it.width / 2)
                            val recyclerCenter = binding.rvSelectedImages.width / 2
                            val scrollBy = itemCenter - recyclerCenter
                            binding.rvSelectedImages.smoothScrollBy(scrollBy, 0)
                        }
                    }
                }
            }
        }
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.selectedImages.collect { images ->
                thumbnailAdapter.updateImages(images)
                if (images.isNotEmpty()) {
                    viewModel.setCurrentImageIndex(0)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.currentImageIndex.collect { index ->
                thumbnailAdapter.setSelectedIndex(index)
                scrollToCenter(index)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.compressionLevel.collect { level ->
                updateCompressionLevelUI(level)
                binding.sliderCompression.value = when (level) {
                    CompressionLevel.LOW -> 0f
                    CompressionLevel.MEDIUM -> 1f
                    CompressionLevel.HIGH -> 2f
                }.toFloat()
                viewModel.loadPreviewForCurrentImage()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.preview.collect { preview ->
                preview?.let {
                    updatePreview(it)
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isCompressing.collect { isCompressing ->
                binding.layoutProgress.progressLayout.isVisible = isCompressing
                binding.btnCompressSelected.isEnabled = !isCompressing
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.compressionProgress.collect { progress ->
                // Update progress if needed
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.compressionComplete.collect { complete ->
                if (complete) {
                    Toast.makeText(context, "Compressed Photos Saved In Pictures/CompressedImages", Toast.LENGTH_SHORT).show()
                    // Simply pop back to previous screen
                    if (findNavController().currentBackStackEntry != null) {
                        try {
                            findNavController().popBackStack()
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.error.collect { error ->
                error?.let {
                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updatePreview(preview: com.example.phonecleaner.ui.viewmodel.CompressionPreview) {
        // Update BeforeAfterView widget
        binding.beforeAfterView.setBackgroundImage(preview.originalUri) {
            // Load callback - image loaded
        }

        // Load compressed preview bitmap or URI
        if (preview.compressedBitmap != null) {
            binding.beforeAfterView.setForegroundImage(preview.compressedBitmap) {
                // Image loaded
            }
        } else {
            // Fallback to original if compressed bitmap is not available
            binding.beforeAfterView.setForegroundImage(preview.originalUri) {
                // Image loaded
            }
        }

        // Update size text views (horizontal layout below before/after view)
        val originalSize = preview.originalSize.formatFileSize()
        val compressedSize = preview.estimatedCompressedSize.formatFileSize()

        binding.tvBeforeSize.text = "Before $originalSize"
        binding.tvAfterSize.text = "After $compressedSize"
    }

    private fun updateCompressionLevelUI(level: CompressionLevel) {
        val selectedColor = requireContext().getColor(R.color.black_second)
        val unselectedColor = requireContext().getColor(R.color.medium_gray)

        binding.tvLow.setTypeface(
            null, if (level == CompressionLevel.LOW) {
                android.graphics.Typeface.BOLD
            } else {
                android.graphics.Typeface.NORMAL
            }
        )
        binding.tvLow.setTextColor(if (level == CompressionLevel.LOW) selectedColor else unselectedColor)
        binding.tvMedium.setTypeface(
            null, if (level == CompressionLevel.MEDIUM) {
                android.graphics.Typeface.BOLD
            } else {
                android.graphics.Typeface.NORMAL
            }
        )
        binding.tvMedium.setTextColor(if (level == CompressionLevel.MEDIUM) selectedColor else unselectedColor)
        binding.tvHigh.setTypeface(
            null, if (level == CompressionLevel.HIGH) {
                android.graphics.Typeface.BOLD
            } else {
                android.graphics.Typeface.NORMAL
            }
        )
        binding.tvHigh.setTextColor(if (level == CompressionLevel.HIGH) selectedColor else unselectedColor)
    }
}
