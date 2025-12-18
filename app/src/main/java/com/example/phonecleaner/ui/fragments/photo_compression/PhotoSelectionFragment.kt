package com.example.phonecleaner.ui.fragments.photo_compression

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentPhotoSelectionBinding
import com.example.phonecleaner.ui.adapters.ImageItemAdapter
import com.example.phonecleaner.ui.viewmodel.PhotoCompressionViewModel
import com.example.phonecleaner.utils.ImageCompressionUtil
import com.example.phonecleaner.utils.formatFileSize
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PhotoSelectionFragment : BaseFragment<FragmentPhotoSelectionBinding>(
    FragmentPhotoSelectionBinding::inflate
) {
    
    private val viewModel: PhotoCompressionViewModel by viewModels()
    private lateinit var imageAdapter: ImageItemAdapter
    
    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }
        
        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            viewModel.selectAll(isChecked)
        }
        
        binding.btnCompress.setOnClickListener {
            val selectedImages = viewModel.selectedImages.value
            if (selectedImages.isNotEmpty()) {
                // Navigate to compression screen with selected images
                val bundle = android.os.Bundle().apply {
                    putSerializable("selectedImages", selectedImages.toTypedArray())
                }
                findNavController().navigate(
                    R.id.photoCompressionFragment,
                    bundle
                )
            } else {
                Toast.makeText(context, "Please select at least one image", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
    }
    
    private fun setupRecyclerView() {
        imageAdapter = ImageItemAdapter(
            onImageClick = { image ->
                // Image click is handled by the adapter to open in external app
                // No additional action needed here
            },
            onSelectionChange = { image, isSelected ->
                viewModel.toggleImageSelection(image)
            }
        )
        
        binding.rvImages.apply {
            layoutManager = GridLayoutManager(context, 3)
            adapter = imageAdapter
        }
    }
    
    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.images.collect { images ->
                imageAdapter.updateImages(images)
                updateTotalCount(images)
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.selectedImages.collect { selected ->
                // Update adapter selection state
                val selectedPaths = selected.map { it.path }.toSet()
                viewModel.images.value.forEach { image ->
                    imageAdapter.updateItemSelection(
                        image.path,
                        selectedPaths.contains(image.path)
                    )
                }
                
                val totalSize = viewModel.totalSelectedSize.value
                binding.tvSelectedCount.text = "${selected.size} SELECTED (${totalSize.formatFileSize()})"
                binding.clCountAndActions.isVisible = selected.isNotEmpty()
                updateSelectAllCheckbox(selected.size, imageAdapter.itemCount)
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.totalSelectedSize.collect { size ->
                val selectedCount = viewModel.selectedImages.value.size
                binding.tvSelectedCount.text = "$selectedCount SELECTED (${size.formatFileSize()})"
            }
        }
        
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isLoading.collect { isLoading ->
                binding.layoutProgress.progressLayout.isVisible = isLoading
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
    
    private fun updateTotalCount(images: List<com.example.phonecleaner.data.model.ImageMetaData>) {
        val totalSize = images.sumOf { it.size }
        binding.tvSummaryInfo.text = "${images.size} TOTAL (${totalSize.formatFileSize()})"
    }
    
    private fun updateSelectAllCheckbox(selectedCount: Int, totalCount: Int) {
        binding.cbSelectAll.apply {
            setOnCheckedChangeListener(null)
            isChecked = selectedCount == totalCount && totalCount > 0
            setOnCheckedChangeListener { _, isChecked ->
                viewModel.selectAll(isChecked)
            }
        }
    }
}

