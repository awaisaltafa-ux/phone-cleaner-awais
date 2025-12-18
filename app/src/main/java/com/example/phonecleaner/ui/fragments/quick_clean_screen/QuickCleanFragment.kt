package com.example.phonecleaner.ui.fragments.quick_clean_screen

import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentQuickCleanBinding
import com.example.phonecleaner.ui.adapters.QuickScanAdapter
import com.example.phonecleaner.ui.viewmodel.QuickScanViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class QuickCleanFragment :
    BaseFragment<FragmentQuickCleanBinding>(FragmentQuickCleanBinding::inflate) {

    private val viewModel: QuickScanViewModel by activityViewModels()
    private lateinit var quickScanAdapter: QuickScanAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
        setupClickListeners()
        
        // Only perform scan if data is not already loaded
        if (viewModel.categories.value.isNullOrEmpty()) {
            viewModel.performQuickScan()
        }
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnFinishCleaning.setOnClickListener {
            showDeleteConfirmation()
        }
    }

    private fun setupRecyclerView() {
        quickScanAdapter = QuickScanAdapter(
            onParentClick = { parentId ->
                viewModel.toggleParentExpansion(parentId)
            },
            onParentSelectionClick = { parentId ->
                viewModel.toggleParentSelection(parentId)
            },
            onChildSelectionClick = { parentId, childFilePath ->
                viewModel.toggleChildSelection(parentId, childFilePath)
            }
        )

        binding.rvQuickScan.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = quickScanAdapter
        }
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.layoutProgress.progressLayout.isVisible = isLoading
        }

        viewModel.categories.observe(viewLifecycleOwner) { categories ->
            quickScanAdapter.submitList(categories)
            updateEmptyState(categories.isEmpty())
            updateDataSections(categories)
        }

        viewModel.selectedSummary.observe(viewLifecycleOwner) { summary ->
            updateSelectedSummary(summary)
        }

        viewModel.dataSizes.observe(viewLifecycleOwner) { dataSizes ->
            // Data sizes can be used for summary if needed
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setupClickListeners() {
        // Additional click listeners if needed
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.layoutNoDataFound.mainCons.isVisible = isEmpty
        binding.rvQuickScan.isVisible = !isEmpty
    }

    private fun updateSelectedSummary(summary: com.example.phonecleaner.data.model.QuickScanSelectedModel) {
        val hasSelection = summary.count > 0
        binding.clCountAndActions.isVisible = hasSelection

        if (hasSelection) {
            val formattedSize = Formatter.formatFileSize(requireContext(), summary.totalSize)
            binding.tvSelectedCount.text = "${summary.count} ${getString(R.string.selected)}($formattedSize)"
        }
    }

    private fun updateDataSections(categories: List<com.example.phonecleaner.data.model.QuickScanParentWithChild>) {
        // Group categories by section (Unnecessary Data vs Need to Review)
        val unnecessaryDataCategories = categories.filter { category ->
            category.parent.parentCategory in listOf(
                com.example.phonecleaner.data.model.QuickScanParentCategory.HIDDEN_CACHES,
                com.example.phonecleaner.data.model.QuickScanParentCategory.VISIBLE_CACHES,
                com.example.phonecleaner.data.model.QuickScanParentCategory.TEMP_FILES,
                com.example.phonecleaner.data.model.QuickScanParentCategory.EMPTY_FOLDERS,
                com.example.phonecleaner.data.model.QuickScanParentCategory.THUMBNAILS,
                com.example.phonecleaner.data.model.QuickScanParentCategory.KEY_CACHE,
                com.example.phonecleaner.data.model.QuickScanParentCategory.INSTALLED_APKS
            )
        }

        val filesToReviewCategories = categories.filter { category ->
            category.parent.parentCategory in listOf(
                com.example.phonecleaner.data.model.QuickScanParentCategory.KEY_TRASH,
                com.example.phonecleaner.data.model.QuickScanParentCategory.DOWNLOADS,
                com.example.phonecleaner.data.model.QuickScanParentCategory.LARGE_OLD_FILES
            )
        }
        
        // The adapter will handle section headers internally
    }

    private fun showDeleteConfirmation() {
        val summary = viewModel.selectedSummary.value
        if (summary != null && summary.count > 0) {
            val formattedSize = Formatter.formatFileSize(requireContext(), summary.totalSize)
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.finish_cleaning))
                .setMessage("Are you sure you want to delete ${summary.count} selected items (${formattedSize})? This action cannot be undone.")
                .setPositiveButton("Delete") { _, _ ->
                    viewModel.deleteSelectedFiles()
                    Toast.makeText(context, "Files deleted successfully", Toast.LENGTH_SHORT)
                        .show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        } else {
            Toast.makeText(context, "No items selected", Toast.LENGTH_SHORT).show()
        }
    }
}
