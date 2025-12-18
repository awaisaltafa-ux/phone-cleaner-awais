package com.example.phonecleaner.core.cleanguide

import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.FileManagerCategoryItem
import com.example.phonecleaner.data.model.FileManagerChartDataModel
import com.example.phonecleaner.data.model.FileManagerSummaryModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.databinding.FragmentCleanGuideBinding
import com.example.phonecleaner.databinding.FragmentFileManagerBinding
import com.example.phonecleaner.ui.adapters.FileManagerCategoryAdapter
import com.example.phonecleaner.ui.fragments.file_manager_screen.FileManagerFragmentDirections
import com.example.phonecleaner.ui.fragments.tools_screen.ToolsFragmentDirections
import com.example.phonecleaner.ui.viewmodel.FileManagerViewModel
import com.example.phonecleaner.utils.formatFileSize
import com.example.phonecleaner.utils.navigateFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CleanGuideFragment :
    BaseFragment<FragmentCleanGuideBinding>(FragmentCleanGuideBinding::inflate) {

    private val viewModel: FileManagerViewModel by viewModels()
    private lateinit var categoryAdapter: FileManagerCategoryAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
        setupChart()
        // Only load data if not already loaded (cached in ViewModel)
        // Check if data already exists in LiveData to avoid unnecessary loading
        if (viewModel.chartData.value == null || viewModel.summaryData.value == null) {
            viewModel.loadFileManagerData()
        }
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.csLargFiles.setOnClickListener {

            navigateToFileListing(
                fileType = FileType.ALL_FILES,
                showOnly = ShowOnly.LARGE_FILES
            )
        }
        binding.csUnusedFiles.setOnClickListener {
            navigateFragment(R.id.cleanguideFragment, R.id.unusedFileFragment)

        }
    }

    private fun setupRecyclerView() {
        categoryAdapter = FileManagerCategoryAdapter { categoryItem ->
            navigateToFileListing(categoryItem)
        }

        binding.rvFileManagerCategories.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = categoryAdapter
        }
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.layoutProgress.progressLayout.isVisible = isLoading
        }

        viewModel.chartData.observe(viewLifecycleOwner) { chartData ->
            updateChart(chartData)
        }

        viewModel.summaryData.observe(viewLifecycleOwner) { summaryData ->
            updateSummaryTexts(summaryData)
        }

        viewModel.categoryItems.observe(viewLifecycleOwner) { categories ->
            categoryAdapter.submitList(categories)
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun setupChart() {
        // No setup needed for horizontal bar chart
    }

    private fun updateChart(chartData: FileManagerChartDataModel) {
        // Update total text
        val totalSizeFormatted = Formatter.formatFileSize(
            requireContext(),
            chartData.combinedTotalSize
        )
        binding.tvTotalStoredUsed.text = "$totalSizeFormatted ${getString(R.string.total_used)}"

        // Calculate percentages for horizontal bar
        val totalSize = chartData.combinedTotalSize.toFloat()
        if (totalSize > 0) {
            val videoWeight =
                (chartData.videoFilesSize.toFloat() / totalSize * 100f).coerceAtLeast(0f)
            val imageWeight =
                (chartData.imageFilesSize.toFloat() / totalSize * 100f).coerceAtLeast(0f)
            val audioWeight =
                (chartData.audioFilesSize.toFloat() / totalSize * 100f).coerceAtLeast(0f)

            // Update horizontal bar segments using layout weight
            val videoParams = binding.barVideo.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, videoWeight)
            videoParams.width = 0
            videoParams.weight = videoWeight
            binding.barVideo.layoutParams = videoParams

            val imageParams = binding.barImage.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, imageWeight)
            imageParams.width = 0
            imageParams.weight = imageWeight
            binding.barImage.layoutParams = imageParams

            val audioParams = binding.barAudio.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, audioWeight)
            audioParams.width = 0
            audioParams.weight = audioWeight
            binding.barAudio.layoutParams = audioParams

            // Show/hide segments based on whether they have data
            binding.barVideo.visibility = if (videoWeight > 0) View.VISIBLE else View.GONE
            binding.barImage.visibility = if (imageWeight > 0) View.VISIBLE else View.GONE
            binding.barAudio.visibility = if (audioWeight > 0) View.VISIBLE else View.GONE
        }

        // Update legend texts

        binding.tvVideo.text =
            "${chartData.videoFilesSize.formatFileSize()} ${getString(R.string.videos)}"
        binding.tvImage.text =
            "${chartData.imageFilesSize.formatFileSize()} ${getString(R.string.images)}"
        binding.tvOther.text =
            "${chartData.audioFilesSize.formatFileSize()} ${getString(R.string.audio)}"
    }

    private fun updateSummaryTexts(summaryData: FileManagerSummaryModel) {
        // Update summary information if needed
        // This can be used to show additional statistics
    }

    private fun navigateToFileListing(
        fileType: FileType,
        filterBy: String = "ALL",
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ) {
        try {
            // Use bundle for navigation since we're navigating from ToolsFragment
            val bundle = Bundle().apply {
                putString("fileType", fileType.name)
                putString("filterBy", filterBy)
                putString("folderType", folderType.name)
                putString("sortBy", sortBy.name)
                putString("showOnly", showOnly.name)
            }
            findNavController().navigate(R.id.fileManagerListingFragment, bundle)
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to navigate: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun navigateToAppListing(listingType: String) {
        try {
            val timeInterval = "weekly"

            // Try to use Safe Args if available
            val action =
                ToolsFragmentDirections.actionToolsFragmentToAppManagerListingFragment(
                    listingType,
                    timeInterval
                )
            findNavController().navigate(action)
        } catch (e: Exception) {
            // Fallback navigation using bundle if Safe Args is not generated yet
            try {
                val timeInterval = "weekly"

                val bundle = Bundle().apply {
                    putString("listingType", listingType)
                    putString("timeInterval", timeInterval)
                }
                findNavController().navigate(R.id.appManagerListingFragment, bundle)
            } catch (e2: Exception) {
                Toast.makeText(context, "Navigate to $listingType", Toast.LENGTH_SHORT).show()
            }
        }
    }


    private fun navigateToFileListing(categoryItem: FileManagerCategoryItem) {

        try {
            // Try to use Safe Args if available
            val action =
                FileManagerFragmentDirections.actionFileManagerFragmentToFileManagerListingFragment(
                    fileType = categoryItem.fileType.name,
                    filterBy = "ALL",
                    folderType = "ALL_FOLDER",
                    sortBy = "SIZE",
                    showOnly = "ALL"
                )
            findNavController().navigate(action)
        } catch (e: Exception) {
            // Fallback navigation using bundle if Safe Args is not generated yet
            try {
                val bundle = Bundle().apply {
                    putString("fileType", categoryItem.fileType.name)
                    putString("filterBy", "ALL")
                    putString("folderType", "ALL_FOLDER")
                    putString("sortBy", "SIZE")
                    putString("showOnly", "ALL")
                }
                findNavController().navigate(R.id.fileManagerListingFragment, bundle)
            } catch (e2: Exception) {
                Toast.makeText(context, "Navigate to ${categoryItem.title}", Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }
}