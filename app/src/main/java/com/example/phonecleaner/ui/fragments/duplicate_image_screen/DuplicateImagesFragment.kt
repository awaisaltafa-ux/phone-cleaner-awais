package com.example.phonecleaner.ui.fragments.duplicate_image_screen

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentDuplicateImagesBinding
import com.example.phonecleaner.ui.adapters.DuplicateImageGroupAdapter
import com.example.phonecleaner.ui.viewmodel.DuplicateImagesViewModel
import com.example.phonecleaner.utils.PermissionUtils
import dagger.hilt.android.AndroidEntryPoint

/**
 * Fragment for displaying and managing duplicate images
 * Shows groups of duplicate images with smart selection logic
 */
@AndroidEntryPoint
class DuplicateImagesFragment :
    BaseFragment<FragmentDuplicateImagesBinding>(FragmentDuplicateImagesBinding::inflate) {

    private val viewModel: DuplicateImagesViewModel by viewModels()
    private lateinit var duplicateGroupAdapter: DuplicateImageGroupAdapter

    // Permission launcher for external storage
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            loadDuplicateImages()
        } else {
            showPermissionDeniedMessage()
        }
    }

    // Launcher for MANAGE_EXTERNAL_STORAGE permission (Android 11+)
    private val manageStorageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (PermissionUtils.hasFileAccessPermissions(requireContext())) {
            loadDuplicateImages()
        } else {
            showPermissionDeniedMessage()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupObservers()
        checkPermissionsAndLoadData()
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                viewModel.selectAll()
            } else {
                viewModel.deselectAll()
            }
            // reflect selection in adapter
            duplicateGroupAdapter.updateSelectionState(
                viewModel.getSelectedImagePaths(),
                viewModel.getKeptImagesPerGroup()
            )
            updateSelectAllCheckbox()
        }

        binding.btnDelete.setOnClickListener {
            showDeleteConfirmation()
        }
    }

    private fun setupRecyclerView() {
        duplicateGroupAdapter = DuplicateImageGroupAdapter(
            onImageClick = { image, groupId ->
                // Handle image click - could show full image or details
                Toast.makeText(context, "Clicked: ${image.fileName}", Toast.LENGTH_SHORT).show()
            },
            onImageSelectionChange = { image, groupId ->
                viewModel.toggleImageSelection(image.filePath, groupId)
                duplicateGroupAdapter.updateSelectionState(
                    viewModel.getSelectedImagePaths(),
                    viewModel.getKeptImagesPerGroup()
                )
                updateSelectAllCheckbox()
            }
        )

        binding.rvDuplicateGroups.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = duplicateGroupAdapter
        }
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.layoutProgress.progressLayout.isVisible = isLoading
        }

        viewModel.duplicateGroups.observe(viewLifecycleOwner) { groups ->
            duplicateGroupAdapter.submitList(groups)
            // keep adapter selection in sync after list updates
            duplicateGroupAdapter.updateSelectionState(
                viewModel.getSelectedImagePaths(),
                viewModel.getKeptImagesPerGroup()
            )
            updateEmptyState(groups.isEmpty())
            updateTotalInfo()
        }

        viewModel.selectedImagesCount.observe(viewLifecycleOwner) { count ->
            // keep adapter in sync with current selection snapshot
            duplicateGroupAdapter.updateSelectionState(
                viewModel.getSelectedImagePaths(),
                viewModel.getKeptImagesPerGroup()
            )
            updateSelectionUI(count)
        }

        viewModel.totalSelectedSize.observe(viewLifecycleOwner) { totalSize ->
            val count = viewModel.selectedImagesCount.value ?: 0
            val formattedSize =
                Formatter.formatFileSize(requireContext(), totalSize)
            binding.tvSelectedCount.text = "$count selected ($formattedSize)"
        }

        viewModel.totalImagesCount.observe(viewLifecycleOwner) { totalCount ->
            updateTotalInfo()
        }

        viewModel.totalSize.observe(viewLifecycleOwner) { totalSize ->
            updateTotalInfo()
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun checkPermissionsAndLoadData() {
        if (PermissionUtils.hasFileAccessPermissions(requireContext())) {
            loadDuplicateImages()
        } else {
            requestPermissions()
        }
    }

    private fun requestPermissions() {
        if (PermissionUtils.needsManageExternalStoragePermission()) {
            // Android 11+ - Request MANAGE_EXTERNAL_STORAGE permission
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${requireContext().packageName}")
            }
            manageStorageLauncher.launch(intent)
        } else {
            // Android 10 and below - Request traditional storage permissions
            val permissions = PermissionUtils.getRequiredPermissions()
            permissionLauncher.launch(permissions)
        }
    }

    private fun showPermissionDeniedMessage() {
        Toast.makeText(
            context,
            "Storage permission is required to scan for duplicate images",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun loadDuplicateImages() {
        // Load duplicate images with default parameters
        // In a real app, these could be passed as arguments
        viewModel.loadDuplicateImages()
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.layoutNoDataFound.mainCons.isVisible = isEmpty
        binding.rvDuplicateGroups.isVisible = !isEmpty
    }

    private fun updateSelectionUI(selectedCount: Int) {
        val hasSelection = selectedCount > 0
        binding.clCountAndActions.isVisible = hasSelection

        if (hasSelection) {
            val totalSize = viewModel.totalSelectedSize.value ?: 0L
            val formattedSize =
                Formatter.formatFileSize(requireContext(), totalSize)
            binding.tvSelectedCount.text = "$selectedCount selected ($formattedSize)"
        }
    }

    private fun updateTotalInfo() {
        val totalCount = viewModel.totalImagesCount.value ?: 0
        val totalSize = viewModel.totalSize.value ?: 0L
        val formattedSize =
            Formatter.formatFileSize(requireContext(), totalSize)
        binding.tvSummaryInfo.text = "$totalCount TOTAL ($formattedSize)"
    }

    private fun updateSelectAllCheckbox() {
        val selectedCount = viewModel.selectedImagesCount.value ?: 0
        // When using Select All, we intentionally do not select the first item of each group
        val totalGroups = viewModel.getDuplicateGroupsCount()
        val totalSelectableImages = (viewModel.totalImagesCount.value ?: 0) - totalGroups

        binding.cbSelectAll.apply {
            // Detach listener first to avoid recursive triggers
            setOnCheckedChangeListener(null)
            isChecked = selectedCount == totalSelectableImages && totalSelectableImages > 0
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    viewModel.selectAll()
                } else {
                    viewModel.deselectAll()
                }
                // keep adapter in sync after bulk change
                duplicateGroupAdapter.updateSelectionState(
                    viewModel.getSelectedImagePaths(),
                    viewModel.getKeptImagesPerGroup()
                )
            }
        }
    }

    private fun showDeleteConfirmation() {
        val selectedImages = viewModel.getSelectedImages()
        if (selectedImages.isNotEmpty()) {
            AlertDialog.Builder(requireContext())
                .setTitle("Delete Duplicate Images")
                .setMessage("Are you sure you want to delete ${selectedImages.size} selected duplicate images? This action cannot be undone.")
                .setPositiveButton("Delete") { _, _ ->
                    viewModel.deleteSelectedImages()
                    Toast.makeText(context, "Images deleted successfully", Toast.LENGTH_SHORT)
                        .show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
}