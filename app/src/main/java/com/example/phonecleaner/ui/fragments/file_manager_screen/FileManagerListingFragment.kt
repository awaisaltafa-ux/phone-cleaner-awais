package com.example.phonecleaner.ui.fragments.file_manager_screen

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FilterBy
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.databinding.FragmentFileManagerListingBinding
import com.example.phonecleaner.ui.adapters.FileManagerFileAdapter
import com.example.phonecleaner.ui.dialogs.FileManagerFilterBottomSheet
import com.example.phonecleaner.ui.viewmodel.FileManagerListingViewModel
import com.example.phonecleaner.utils.ImageCompressionUtil
import com.example.phonecleaner.utils.formatFileSize
import com.example.phonecleaner.utils.navigateFragment
import com.example.phonecleaner.utils.openFileInExternalApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class FileManagerListingFragment :
    BaseFragment<FragmentFileManagerListingBinding>(FragmentFileManagerListingBinding::inflate) {

    private val viewModel: FileManagerListingViewModel by viewModels()
    private val args: FileManagerListingFragmentArgs by navArgs()

    private lateinit var fileAdapter: FileManagerFileAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
        loadData()
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cvFilter.setOnClickListener {
            showFilterBottomSheet()
        }

        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            fileAdapter.selectAllFromViewModel(isChecked)
            viewModel.selectAll(isChecked)
        }

        binding.btnDelete.setOnClickListener {
            showDeleteConfirmation()
        }


    }

    private fun setupRecyclerView() {
        fileAdapter = FileManagerFileAdapter(
            onItemClick = { file ->
                // Open file in external app for preview
                openFileInExternalApp(requireContext(), file.filePath)
            },
            onSelectionChange = { file, isSelected ->
                fileAdapter.updateItemSelection(file.filePath, isSelected)
                viewModel.updateItemSelection(file.filePath, isSelected)
                updateSelectAllCheckbox()
            }
        )

        binding.rvFileList.apply {
            layoutManager = GridLayoutManager(context, 3)
            adapter = fileAdapter
        }
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.layoutProgress.progressLayout.isVisible = isLoading
            binding.progress.isVisible = isLoading
        }

        viewModel.fileItems.observe(viewLifecycleOwner) { files ->
            updateTotalCount(files)
            fileAdapter.submitList(files)
            updateEmptyState(files.isEmpty())
        }

        viewModel.selectedFilesCount.observe(viewLifecycleOwner) { count ->
            updateSelectionUI(count)
        }

        viewModel.totalSelectedSize.observe(viewLifecycleOwner) { totalSize ->
            val count = viewModel.selectedFilesCount.value ?: 0
            val formattedSize =
                android.text.format.Formatter.formatFileSize(requireContext(), totalSize)
            binding.tvSelectedCount.text = "$count SELECTED ($formattedSize)"
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun updateTotalCount(files: List<FileManagerModel>) {
        val totalSize = files.sumOf { it.fileSize }
        binding.tvSummaryInfo.text = "${files.size} TOTAL (${totalSize.formatFileSize()})"
    }

    private fun loadData() {
        val fileType = try {
            FileType.valueOf(args.fileType)
        } catch (e: Exception) {
            FileType.ALL_FILES
        }

        val filterBy = try {
            FilterBy.valueOf(args.filterBy)
        } catch (e: Exception) {
            FilterBy.ALL
        }

        val folderType = try {
            FolderType.valueOf(args.folderType)
        } catch (e: Exception) {
            FolderType.ALL_FOLDER
        }

        val sortBy = try {
            SortBy.valueOf(args.sortBy)
        } catch (e: Exception) {
            SortBy.SIZE
        }

        val showOnly = try {
            ShowOnly.valueOf(args.showOnly)
        } catch (e: Exception) {
            ShowOnly.ALL
        }

        // Set screen title
        binding.tvTitle.text = getScreenTitle(fileType, filterBy)

        // Update filter text
        updateFilterText(fileType, filterBy, folderType, sortBy, showOnly)

        // Load file data
        viewModel.loadFileListingData(fileType, filterBy, folderType, sortBy, showOnly)
    }

    private fun getScreenTitle(fileType: FileType, filterBy: FilterBy): String {
        return when {
            filterBy != FilterBy.ALL -> "${fileType.name} - ${filterBy.name}"
            else -> fileType.name
        }
    }

    private fun updateFilterText(
        fileType: FileType,
        filterBy: FilterBy,
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ) {
        val filterText = buildString {
            append(fileType.name)
            if (filterBy != FilterBy.ALL) {
                append(" / ${filterBy.name}")
            }
            append(" / ${folderType.name}")
            append(" / ${sortBy.name}")
            if (showOnly != ShowOnly.ALL) {
                append(" / ${showOnly.name}")
            }
        }
        binding.tvFilterText.text = filterText
    }

    private fun showFilterBottomSheet() {
        val currentFileType = viewModel.currentFileType.value ?: FileType.ALL_FILES
        val currentFilterBy = viewModel.currentFilterBy.value ?: FilterBy.ALL
        val currentFolderType = viewModel.currentFolderType.value ?: FolderType.ALL_FOLDER
        val currentSortBy = viewModel.currentSortBy.value ?: SortBy.SIZE
        val currentShowOnly = viewModel.currentShowOnly.value ?: ShowOnly.ALL

        val filterBottomSheet = FileManagerFilterBottomSheet.newInstance(
            currentFileType = currentFileType,
            currentFilterBy = currentFilterBy,
            currentFolderType = currentFolderType,
            currentSortBy = currentSortBy,
            currentShowOnly = currentShowOnly
        ) { fileType, filterBy, folderType, sortBy, showOnly ->
            // Apply new filters
            viewModel.loadFileListingData(fileType, filterBy, folderType, sortBy, showOnly)

            // Update UI
            binding.tvTitle.text = getScreenTitle(fileType, filterBy)
            updateFilterText(fileType, filterBy, folderType, sortBy, showOnly)
        }

        filterBottomSheet.show(parentFragmentManager, "FileManagerFilter")
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.layoutNoDataFound.mainCons.isVisible = isEmpty
        binding.rvFileList.isVisible = !isEmpty
    }

    private fun updateSelectionUI(selectedCount: Int) {
        val hasSelection = selectedCount > 0
//        binding.emptyView.isVisible = !hasSelection
        binding.clCountAndActions.isVisible = hasSelection

        if (hasSelection) {
            val totalSize = viewModel.totalSelectedSize.value ?: 0L
            val formattedSize =
                android.text.format.Formatter.formatFileSize(requireContext(), totalSize)
            binding.tvSelectedCount.text = "$selectedCount SELECTED ($formattedSize)"
        }
    }

    private fun updateSelectAllCheckbox() {
        val totalItems = fileAdapter.itemCount
        val selectedItems = fileAdapter.getSelectedCount()

        binding.cbSelectAll.apply {
            isChecked = selectedItems == totalItems && totalItems > 0
            setOnCheckedChangeListener(null) // Remove listener temporarily
            setOnCheckedChangeListener { _, isChecked ->
                fileAdapter.selectAllFromViewModel(isChecked)
                viewModel.selectAll(isChecked)
            }
        }
    }

    private fun showDeleteConfirmation() {
        val selectedFiles = viewModel.getSelectedFiles()
        if (selectedFiles.isNotEmpty()) {
            // Show confirmation dialog
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Delete Files")
                .setMessage("Are you sure you want to delete ${selectedFiles.size} selected files?")
                .setPositiveButton("Delete") { _, _ ->
                    viewModel.deleteSelectedFiles()
//                    navigateFragment(R.id.fileManagerListingFragment, R.id.fileManagerFragment)
                    findNavController().popBackStack()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }


}
