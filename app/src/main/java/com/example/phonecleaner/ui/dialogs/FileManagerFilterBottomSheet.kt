package com.example.phonecleaner.ui.dialogs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FilterBy
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.databinding.BottomSheetFileManagerFilterBinding
import com.example.phonecleaner.ui.adapters.FilterAdapter
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class FileManagerFilterBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetFileManagerFilterBinding? = null
    private val binding get() = _binding!!

    private lateinit var fileTypeAdapter: FilterAdapter
    private lateinit var filterByAdapter: FilterAdapter
    private lateinit var folderTypeAdapter: FilterAdapter
    private lateinit var sortByAdapter: FilterAdapter
    private lateinit var showOnlyAdapter: FilterAdapter

    private var onFilterApplied: ((FileType, FilterBy, FolderType, SortBy, ShowOnly) -> Unit)? = null

    companion object {
        fun newInstance(
            currentFileType: FileType,
            currentFilterBy: FilterBy,
            currentFolderType: FolderType,
            currentSortBy: SortBy,
            currentShowOnly: ShowOnly,
            onFilterApplied: (FileType, FilterBy, FolderType, SortBy, ShowOnly) -> Unit
        ): FileManagerFilterBottomSheet {
            return FileManagerFilterBottomSheet().apply {
                this.onFilterApplied = onFilterApplied
                // Pass current values through arguments
                arguments = Bundle().apply {
                    putString("fileType", currentFileType.name)
                    putString("filterBy", currentFilterBy.name)
                    putString("folderType", currentFolderType.name)
                    putString("sortBy", currentSortBy.name)
                    putString("showOnly", currentShowOnly.name)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetFileManagerFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerViews()
        setupClickListeners()
        loadCurrentFilters()
    }

    private fun setupRecyclerViews() {
        // File Type
        fileTypeAdapter = FilterAdapter { selectedItem ->
            // Handle file type selection
            updateFileTypeSelection(selectedItem)
        }
        binding.rvFileType.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = fileTypeAdapter
        }

        // Filter By
        filterByAdapter = FilterAdapter { selectedItem ->
            // Handle filter by selection
            updateFilterBySelection(selectedItem)
        }
        binding.rvFilterBy.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = filterByAdapter
        }

        // Folder Type
        folderTypeAdapter = FilterAdapter { selectedItem ->
            // Handle folder type selection
            updateFolderTypeSelection(selectedItem)
        }
        binding.rvFolderType.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = folderTypeAdapter
        }

        // Sort By
        sortByAdapter = FilterAdapter { selectedItem ->
            // Handle sort by selection
            updateSortBySelection(selectedItem)
        }
        binding.rvSortBy.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = sortByAdapter
        }

        // Show Only
        showOnlyAdapter = FilterAdapter { selectedItem ->
            // Handle show only selection
            updateShowOnlySelection(selectedItem)
        }
        binding.rvShowOnly.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = showOnlyAdapter
        }

        loadFilterOptions()
    }

    private fun loadFilterOptions() {
        // File Type options
        val fileTypeOptions = listOf(
            FilterOption("Videos", FileType.VIDEO.name),
            FilterOption("Images", FileType.IMAGE.name),
            FilterOption("Audio", FileType.AUDIO.name),
            FilterOption("Documents", FileType.DOCUMENT.name),
            FilterOption("All Files", FileType.ALL_FILES.name)
        )
        fileTypeAdapter.submitList(fileTypeOptions)

        // Filter By options
        val filterByOptions = listOf(
            FilterOption("All", FilterBy.ALL.name),
            FilterOption("Duplicate", FilterBy.DUPLICATE.name),
            FilterOption("Similar", FilterBy.SIMILAR.name),
            FilterOption("Blur", FilterBy.BLUR.name)
        )
        filterByAdapter.submitList(filterByOptions)

        // Folder Type options
        val folderTypeOptions = listOf(
            FilterOption("All Folder", FolderType.ALL_FOLDER.name),
            FilterOption("Camera", FolderType.CAMERA.name),
            FilterOption("Downloads", FolderType.DOWNLOADS.name),
            FilterOption("Screenshots", FolderType.SCREENSHOTS.name)
        )
        folderTypeAdapter.submitList(folderTypeOptions)

        // Sort By options
        val sortByOptions = listOf(
            FilterOption("Size", SortBy.SIZE.name),
            FilterOption("Name", SortBy.NAME.name),
            FilterOption("Date", SortBy.DATE.name)
        )
        sortByAdapter.submitList(sortByOptions)

        // Show Only options
        val showOnlyOptions = listOf(
            FilterOption("All", ShowOnly.ALL.name),
            FilterOption(">20 MB", ShowOnly.LARGE_FILES.name),
            FilterOption("1 month or older", ShowOnly.OLD_FILES.name)
        )
        showOnlyAdapter.submitList(showOnlyOptions)
    }

    private fun loadCurrentFilters() {
        arguments?.let { args ->
            val fileType = args.getString("fileType", FileType.ALL_FILES.name)
            val filterBy = args.getString("filterBy", FilterBy.ALL.name)
            val folderType = args.getString("folderType", FolderType.ALL_FOLDER.name)
            val sortBy = args.getString("sortBy", SortBy.SIZE.name)
            val showOnly = args.getString("showOnly", ShowOnly.ALL.name)

            // Set current selections
            fileTypeAdapter.setSelectedItem(fileType)
            filterByAdapter.setSelectedItem(filterBy)
            folderTypeAdapter.setSelectedItem(folderType)
            sortByAdapter.setSelectedItem(sortBy)
            showOnlyAdapter.setSelectedItem(showOnly)
        }
    }

    private fun updateFileTypeSelection(selectedItem: String) {
        fileTypeAdapter.setSelectedItem(selectedItem)
    }

    private fun updateFilterBySelection(selectedItem: String) {
        filterByAdapter.setSelectedItem(selectedItem)
    }

    private fun updateFolderTypeSelection(selectedItem: String) {
        folderTypeAdapter.setSelectedItem(selectedItem)
    }

    private fun updateSortBySelection(selectedItem: String) {
        sortByAdapter.setSelectedItem(selectedItem)
    }

    private fun updateShowOnlySelection(selectedItem: String) {
        showOnlyAdapter.setSelectedItem(selectedItem)
    }

    private fun setupClickListeners() {
        binding.btnApply.setOnClickListener {
            applyFilters()
        }

        binding.btnReset.setOnClickListener {
            resetFilters()
        }
    }

    private fun applyFilters() {
        val fileType = FileType.valueOf(fileTypeAdapter.getSelectedItem())
        val filterBy = FilterBy.valueOf(filterByAdapter.getSelectedItem())
        val folderType = FolderType.valueOf(folderTypeAdapter.getSelectedItem())
        val sortBy = SortBy.valueOf(sortByAdapter.getSelectedItem())
        val showOnly = ShowOnly.valueOf(showOnlyAdapter.getSelectedItem())

        onFilterApplied?.invoke(fileType, filterBy, folderType, sortBy, showOnly)
        dismiss()
    }

    private fun resetFilters() {
        fileTypeAdapter.setSelectedItem(FileType.ALL_FILES.name)
        filterByAdapter.setSelectedItem(FilterBy.ALL.name)
        folderTypeAdapter.setSelectedItem(FolderType.ALL_FOLDER.name)
        sortByAdapter.setSelectedItem(SortBy.SIZE.name)
        showOnlyAdapter.setSelectedItem(ShowOnly.ALL.name)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    data class FilterOption(
        val displayName: String,
        val value: String
    )
}
