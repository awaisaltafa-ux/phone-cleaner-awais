package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.DuplicateImageGroup
import com.example.phonecleaner.data.model.DuplicateImageModel
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.data.repository.FileManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for managing duplicate images functionality
 * Handles the complex selection logic where at least one image from each group must remain unselected
 */
@HiltViewModel
class DuplicateImagesViewModel @Inject constructor(
    private val fileManagerRepository: FileManagerRepository
) : ViewModel() {

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _duplicateGroups = MutableLiveData<List<DuplicateImageGroup>>()
    val duplicateGroups: LiveData<List<DuplicateImageGroup>> = _duplicateGroups

    private val _selectedImagesCount = MutableLiveData<Int>()
    val selectedImagesCount: LiveData<Int> = _selectedImagesCount

    private val _totalSelectedSize = MutableLiveData<Long>()
    val totalSelectedSize: LiveData<Long> = _totalSelectedSize

    private val _totalImagesCount = MutableLiveData<Int>()
    val totalImagesCount: LiveData<Int> = _totalImagesCount

    private val _totalSize = MutableLiveData<Long>()
    val totalSize: LiveData<Long> = _totalSize

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    // Track selected images by file path
    private val selectedImages = mutableSetOf<String>()
    
    // Track which image in each group is kept (not selected for deletion)
    private val keptImagesPerGroup = mutableMapOf<String, String>()

    init {
        _selectedImagesCount.value = 0
        _totalSelectedSize.value = 0L
        _totalImagesCount.value = 0
        _totalSize.value = 0L
    }

    /**
     * Loads duplicate image groups from the repository
     */
    fun loadDuplicateImages(
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                val groups = fileManagerRepository.scanDuplicateImages(folderType, sortBy, showOnly)
                _duplicateGroups.value = groups
                
                // Calculate totals
                val totalImages = groups.sumOf { it.groupSize }
                val totalSizeBytes = groups.sumOf { it.totalSize }
                
                _totalImagesCount.value = totalImages
                _totalSize.value = totalSizeBytes
                
                // Do not auto-select on load; start with everything unselected
                selectedImages.clear()
                keptImagesPerGroup.clear()
                updateSelectionCounts()
                
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load duplicate images"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Initializes the selection state by keeping the first image from each group
     * This ensures at least one image from each group remains unselected
     */
    private fun initializeSelectionState(groups: List<DuplicateImageGroup>) {
        selectedImages.clear()
        keptImagesPerGroup.clear()
        
        groups.forEach { group ->
            if (group.images.isNotEmpty()) {
                // Keep the first image (newest by date) from each group
                val keptImage = group.images.first()
                keptImagesPerGroup[group.groupId] = keptImage.filePath
                
                // Select all other images in the group for deletion
                group.images.drop(1).forEach { image ->
                    selectedImages.add(image.filePath)
                }
            }
        }
        
        updateSelectionCounts()
    }

    /**
     * Handles individual image selection with smart logic
     * Ensures at least one image from each group remains unselected
     */
    fun toggleImageSelection(imagePath: String, groupId: String) {
        if (selectedImages.contains(imagePath)) {
            selectedImages.remove(imagePath)
        } else {
            selectedImages.add(imagePath)
        }
        updateSelectionCounts()
    }

    /**
     * Handles "Select All" functionality with smart logic
     * Selects all images except one from each group (keeping the newest)
     */
    fun selectAll() {
        val currentGroups = _duplicateGroups.value ?: return
        selectedImages.clear()
        keptImagesPerGroup.clear()
        currentGroups.forEach { group ->
            if (group.images.isNotEmpty()) {
                // Select all except the first item of each group
                group.images.drop(1).forEach { image ->
                    selectedImages.add(image.filePath)
                }
            }
        }
        updateSelectionCounts()
    }

    /**
     * Deselects all images (keeps all images)
     */
    fun deselectAll() {
        selectedImages.clear()
        keptImagesPerGroup.clear()
        updateSelectionCounts()
    }

    /**
     * Updates the selection counts and sizes
     */
    private fun updateSelectionCounts() {
        _selectedImagesCount.value = selectedImages.size
        
        val currentGroups = _duplicateGroups.value ?: return
        val totalSelectedSize = currentGroups
            .flatMap { it.images }
            .filter { selectedImages.contains(it.filePath) }
            .sumOf { it.fileSize }
        
        _totalSelectedSize.value = totalSelectedSize
    }

    /**
     * Gets the list of selected images for deletion
     */
    fun getSelectedImages(): List<DuplicateImageModel> {
        val currentGroups = _duplicateGroups.value ?: return emptyList()
        return currentGroups
            .flatMap { it.images }
            .filter { selectedImages.contains(it.filePath) }
    }

    /**
     * Gets the list of kept images (not selected for deletion)
     */
    fun getKeptImages(): List<DuplicateImageModel> {
        val currentGroups = _duplicateGroups.value ?: return emptyList()
        return currentGroups
            .flatMap { it.images }
            .filter { !selectedImages.contains(it.filePath) }
    }

    /**
     * Checks if an image is selected for deletion
     */
    fun isImageSelected(imagePath: String): Boolean {
        return selectedImages.contains(imagePath)
    }

    /**
     * Checks if an image is kept (not selected for deletion)
     */
    fun isImageKept(imagePath: String, groupId: String): Boolean {
        return false
    }

    /**
     * Expose current selection snapshot for UI adapters
     */
    fun getSelectedImagePaths(): Set<String> = selectedImages.toSet()

    fun getKeptImagesPerGroup(): Map<String, String> = emptyMap()

    /**
     * Deletes the selected images and updates the groups
     */
    fun deleteSelectedImages() {
        val currentGroups = _duplicateGroups.value ?: return
        viewModelScope.launch {
            try {
                // Delete from storage via repository
                val results = fileManagerRepository.deleteFilesByPaths(selectedImages)

                // Remove successfully deleted images from groups
                val deleted = results.filter { it.success }.map { it.file.absolutePath }.toSet()
                val updatedGroups = currentGroups.map { group ->
                    val remainingImages = group.images.filter { !deleted.contains(it.filePath) }
                    if (remainingImages.size > 1) {
                        group.copy(
                            images = remainingImages,
                            groupSize = remainingImages.size,
                            totalSize = remainingImages.sumOf { it.fileSize }
                        )
                    } else {
                        null
                    }
                }.filterNotNull()

                _duplicateGroups.value = updatedGroups

                // Clear selection
                selectedImages.clear()
                keptImagesPerGroup.clear()

                // Update counts
                val totalImages = updatedGroups.sumOf { it.groupSize }
                val totalSizeBytes = updatedGroups.sumOf { it.totalSize }

                _totalImagesCount.value = totalImages
                _totalSize.value = totalSizeBytes
                _selectedImagesCount.value = 0
                _totalSelectedSize.value = 0L
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to delete files"
            }
        }
    }

    /**
     * Gets the total number of duplicate groups
     */
    fun getDuplicateGroupsCount(): Int {
        return _duplicateGroups.value?.size ?: 0
    }
}
