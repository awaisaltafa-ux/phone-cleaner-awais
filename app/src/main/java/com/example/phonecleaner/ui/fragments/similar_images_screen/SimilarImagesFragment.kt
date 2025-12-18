package com.example.phonecleaner.ui.fragments.similar_images_screen

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.lifecycle.Observer
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentSimilarImagesBinding
import com.example.phonecleaner.ui.adapters.ImageGroupAdapter
import com.example.phonecleaner.ui.viewmodel.ImageViewModel
import com.example.phonecleaner.utils.formatFileSize
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SimilarImagesFragment : BaseFragment<FragmentSimilarImagesBinding>(FragmentSimilarImagesBinding::inflate) {


    private val viewModel: ImageViewModel by viewModels()
    private lateinit var imageGroupAdapter: ImageGroupAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupObservers()
    }


    override fun setUpClickListeners() {
        with(binding) {
            ifvBack.setOnClickListener {
                findNavController().popBackStack()
            }

            // Select All checkbox
            cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked != (viewModel.isAllSelected.value ?: false)) {
                    viewModel.toggleSelectAll()
                }
            }

            // Delete Selected button
            btnDelete.setOnClickListener {
                viewModel.deleteSelectedImages()
            }
        }
    }

    private fun setupUI() {
        // Setup RecyclerView
        imageGroupAdapter = ImageGroupAdapter(
            onImageClick = { groupIndex, imageIndex ->
                // This is called when image is clicked (for preview)
                // Selection is handled by onImageSelectionChange
            },
            onGroupHeaderClick = { groupIndex ->
                viewModel.toggleGroupSelection(groupIndex)
            },
            onImageSelectionChange = { groupIndex, imageIndex, isSelected ->
                // Handle checkbox selection change
                // The ViewModel will toggle the selection state
                // We check current state to avoid unnecessary toggles
                val currentGroups = viewModel.imageGroups.value ?: return@ImageGroupAdapter
                if (groupIndex < currentGroups.size) {
                    val group = currentGroups[groupIndex]
                    if (imageIndex < group.images.size) {
                        val image = group.images[imageIndex]
                        // Only toggle if the state doesn't match
                        if (image.isSelected != isSelected) {
                            viewModel.toggleImageSelection(groupIndex, imageIndex)
                        }
                    }
                }
            }
        )

        binding.recyclerViewImageGroups.apply {
            adapter = imageGroupAdapter
            layoutManager = LinearLayoutManager(context)
        }
    }

    private fun updateSelectionUI(selectedCount: Int) {
        val hasSelection = selectedCount > 0
        binding.clCountAndActions.isVisible = hasSelection

        if (hasSelection) {
            val totalSize = viewModel.selectedImagesSize.value ?: 0L
            binding.tvSelectedCount.text = "$selectedCount SELECTED (${totalSize.formatFileSize()})"
        }
    }

    private fun setupObservers() {
        // Observe image groups
        viewModel.imageGroups.observe(viewLifecycleOwner, Observer { groups ->
            imageGroupAdapter.updateGroups(groups)
            // Update total for only the groups shown on this screen
            val totalCount = groups.sumOf { it.images.size }
            val totalSize = groups.sumOf { it.totalSize }
            binding.tvSummaryInfo.text = "$totalCount TOTAL (${totalSize.formatFileSize()})"
            // Hide loading when groups are loaded
            binding.progressBar.visibility = View.GONE
        })

        // Observe loading state
        viewModel.isLoading.observe(viewLifecycleOwner, Observer { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            // Show/hide RecyclerView based on loading state
            binding.recyclerViewImageGroups.visibility = if (isLoading) View.GONE else View.VISIBLE
        })

        // Observe error state
        viewModel.error.observe(viewLifecycleOwner, Observer { error ->
            error?.let {
                Log.e("SimilarImagesFragment", "Error: $it")
                // Show error message
                Snackbar.make(binding.root, "Error: $it", Snackbar.LENGTH_LONG).show()
                viewModel.clearError()
            }
        })

        // Removed global totals observer; summary is derived from current screen groups

        // Observe selected images count and size
        viewModel.selectedImagesCount.observe(viewLifecycleOwner, Observer { count ->
            viewModel.selectedImagesSize.observe(viewLifecycleOwner, Observer { size ->
                updateSelectionUI(selectedCount = count)
                /*val formattedSize = viewModel.getFormattedStorageSize(size)
                binding.tvSelectedCount.text = "$count SELECTED ($formattedSize)"*/
            })
        })

        // Observe select all state
        viewModel.isAllSelected.observe(viewLifecycleOwner, Observer { isAllSelected ->
            binding.cbSelectAll.isChecked = isAllSelected
        })

        // Observe delete success
        viewModel.deleteSuccess.observe(viewLifecycleOwner, Observer { success ->
            if (success) {
                // Show success message
                Snackbar.make(binding.root, "Images deleted successfully", Snackbar.LENGTH_SHORT).show()
                viewModel.clearDeleteSuccess()
            }
        })
    }
}