package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.ImageGroup
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.domain.usecase.FindSimilarImagesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ImageViewModel @Inject constructor(
    private val findSimilarImagesUseCase: FindSimilarImagesUseCase
) : ViewModel() {
    
    private val _imageGroups = MutableLiveData<List<ImageGroup>>()
    val imageGroups: LiveData<List<ImageGroup>> = _imageGroups
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _totalImageCount = MutableLiveData<Int>()
    val totalImageCount: LiveData<Int> = _totalImageCount
    
    private val _totalStorageUsed = MutableLiveData<Long>()
    val totalStorageUsed: LiveData<Long> = _totalStorageUsed
    
    private val _selectedImagesCount = MutableLiveData<Int>()
    val selectedImagesCount: LiveData<Int> = _selectedImagesCount
    
    private val _selectedImagesSize = MutableLiveData<Long>()
    val selectedImagesSize: LiveData<Long> = _selectedImagesSize
    
    private val _isAllSelected = MutableLiveData<Boolean>()
    val isAllSelected: LiveData<Boolean> = _isAllSelected
    
    private val _deleteSuccess = MutableLiveData<Boolean>()
    val deleteSuccess: LiveData<Boolean> = _deleteSuccess
    
    init {
        loadImages()
    }
    
    fun loadImages() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                println("ImageViewModel: Starting to load images...")
                
                // Load stats and similar images in parallel for better UX
                kotlinx.coroutines.coroutineScope {
                    val countDeferred = async { findSimilarImagesUseCase.getTotalImageCount() }
                    val storageDeferred = async { findSimilarImagesUseCase.getTotalStorageUsed() }
                    val groupsDeferred = async { findSimilarImagesUseCase() }
                    
                    // Update stats first (faster operations)
                    countDeferred.await().fold(
                        onSuccess = { count ->
                            _totalImageCount.value = count
                        },
                        onFailure = { exception ->
                            _error.value = "Failed to load image count: ${exception.message}"
                        }
                    )
                    
                    storageDeferred.await().fold(
                        onSuccess = { storage ->
                            _totalStorageUsed.value = storage
                        },
                        onFailure = { exception ->
                            _error.value = "Failed to load storage: ${exception.message}"
                        }
                    )
                    
                    // Update groups when ready (this is the slow operation)
                    groupsDeferred.await().fold(
                        onSuccess = { groups ->
                            println("ImageViewModel: Successfully loaded ${groups.size} groups")
                            _imageGroups.value = groups
                            if (groups.isNotEmpty()) {
                                updateSelectionStats()
                            } else {
                                println("ImageViewModel: No similar image groups found")
                            }
                        },
                        onFailure = { exception ->
                            println("ImageViewModel: Error loading images: ${exception.message}")
                            _error.value = "Failed to load images: ${exception.message}"
                        }
                    )
                }
                
                _isLoading.value = false
                println("ImageViewModel: Finished loading images")
            } catch (e: Exception) {
                println("ImageViewModel: Unexpected error: ${e.message}")
                e.printStackTrace()
                _error.value = "Unexpected error: ${e.message}"
                _isLoading.value = false
            }
        }
    }
    
    fun toggleImageSelection(groupIndex: Int, imageIndex: Int) {
        val currentGroups = _imageGroups.value ?: return
        val updatedGroups = currentGroups.toMutableList()
        val group = updatedGroups[groupIndex]
        val updatedImages = group.images.toMutableList()
        
        updatedImages[imageIndex] = updatedImages[imageIndex].copy(
            isSelected = !updatedImages[imageIndex].isSelected
        )
        
        updatedGroups[groupIndex] = group.copy(images = updatedImages)
        _imageGroups.value = updatedGroups
        updateSelectionStats()
    }
    
    fun toggleGroupSelection(groupIndex: Int) {
        val currentGroups = _imageGroups.value ?: return
        val updatedGroups = currentGroups.toMutableList()
        val group = updatedGroups[groupIndex]
        
        val shouldSelectAll = !group.isAllSelected
        val updatedImages = if (shouldSelectAll && group.images.isNotEmpty()) {
            // Select all except first in this group
            group.images.mapIndexed { index, img ->
                img.copy(isSelected = index != 0)
            }
        } else {
            group.images.map { it.copy(isSelected = false) }
        }
        
        updatedGroups[groupIndex] = group.copy(images = updatedImages)
        _imageGroups.value = updatedGroups
        updateSelectionStats()
    }
    
    fun toggleSelectAll() {
        val currentGroups = _imageGroups.value ?: return
        val shouldSelectAll = !isAllSelected.value ?: false
        
        val updatedGroups = currentGroups.map { group ->
            if (shouldSelectAll && group.images.isNotEmpty()) {
                // Select all except first item of each group
                group.copy(images = group.images.mapIndexed { index, img ->
                    img.copy(isSelected = index != 0)
                })
            } else {
                group.copy(images = group.images.map { it.copy(isSelected = false) })
            }
        }
        
        _imageGroups.value = updatedGroups
        updateSelectionStats()
    }
    
    fun deleteSelectedImages() {
        val currentGroups = _imageGroups.value ?: return
        val selectedImageIds = currentGroups.flatMap { group ->
            group.images.filter { it.isSelected }.map { it.id }
        }
        
        if (selectedImageIds.isEmpty()) return
        
        viewModelScope.launch {
            findSimilarImagesUseCase.deleteSelectedImages(selectedImageIds).fold(
                onSuccess = { success ->
                    _deleteSuccess.value = success
                    if (success) {
                        // Invalidate cache since images were deleted
                        findSimilarImagesUseCase.invalidateCache()
                        
                        // Remove deleted images from the list
                        val updatedGroups = currentGroups.mapNotNull { group ->
                            val remainingImages = group.images.filter { !it.isSelected }
                            if (remainingImages.size > 1) {
                                group.copy(images = remainingImages)
                            } else {
                                null // Remove groups with only one image
                            }
                        }
                        _imageGroups.value = updatedGroups
                        updateSelectionStats()
                    }
                },
                onFailure = { exception ->
                    _error.value = exception.message
                }
            )
        }
    }
    
    fun refresh() {
        findSimilarImagesUseCase.invalidateCache()
        loadImages()
    }
    
    private fun updateSelectionStats() {
        val currentGroups = _imageGroups.value ?: return
        
        val totalSelected = currentGroups.sumOf { it.selectedCount }
        val totalSelectedSize = currentGroups.sumOf { it.selectedSize }
        val totalImages = currentGroups.sumOf { it.images.size }
        val groupsCount = currentGroups.size
        
        _selectedImagesCount.value = totalSelected
        _selectedImagesSize.value = totalSelectedSize
        // All selected means all selectable (excluding first of each group) are selected
        _isAllSelected.value = totalImages > 0 && totalSelected == (totalImages - groupsCount)
    }
    
    fun clearError() {
        _error.value = null
    }
    
    fun clearDeleteSuccess() {
        _deleteSuccess.value = false
    }
}


