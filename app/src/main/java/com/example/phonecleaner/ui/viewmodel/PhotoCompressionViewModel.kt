package com.example.phonecleaner.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.data.repository.PhotoCompressionRepository
import com.example.phonecleaner.utils.CompressionLevel
import com.example.phonecleaner.utils.ImageCompressionUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CompressionPreview(
    val originalUri: Uri,
    val compressedBitmap: android.graphics.Bitmap?,
    val originalSize: Long,
    val estimatedCompressedSize: Long
)

@HiltViewModel
class PhotoCompressionViewModel @Inject constructor(
    private val repository: PhotoCompressionRepository
) : ViewModel() {
    
    // Photo Selection State
    private val _images = MutableStateFlow<List<ImageMetaData>>(emptyList())
    val images: StateFlow<List<ImageMetaData>> = _images.asStateFlow()
    
    private val _selectedImages = MutableStateFlow<List<ImageMetaData>>(emptyList())
    val selectedImages: StateFlow<List<ImageMetaData>> = _selectedImages.asStateFlow()
    
    private val _totalSelectedSize = MutableStateFlow(0L)
    val totalSelectedSize: StateFlow<Long> = _totalSelectedSize.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    // Compression Screen State
    private val _currentImageIndex = MutableStateFlow(0)
    val currentImageIndex: StateFlow<Int> = _currentImageIndex.asStateFlow()
    
    private val _compressionLevel = MutableStateFlow(CompressionLevel.MEDIUM)
    val compressionLevel: StateFlow<CompressionLevel> = _compressionLevel.asStateFlow()
    
    private val _preview = MutableStateFlow<CompressionPreview?>(null)
    val preview: StateFlow<CompressionPreview?> = _preview.asStateFlow()
    
    private val _isCompressing = MutableStateFlow(false)
    val isCompressing: StateFlow<Boolean> = _isCompressing.asStateFlow()
    
    private val _compressionProgress = MutableStateFlow(0)
    val compressionProgress: StateFlow<Int> = _compressionProgress.asStateFlow()
    
    private val _compressionComplete = MutableStateFlow(false)
    val compressionComplete: StateFlow<Boolean> = _compressionComplete.asStateFlow()
    
    init {
        loadImages()
    }
    
    fun loadImages() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val allImages = repository.getAllImagesForCompression()
                _images.value = allImages.map { it.copy(isSelected = false) }
            } catch (e: Exception) {
                _error.value = "Failed to load images: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun toggleImageSelection(image: ImageMetaData) {
        val updatedImages = _images.value.toMutableList()
        val index = updatedImages.indexOfFirst { it.id == image.id }
        if (index != -1) {
            updatedImages[index] = updatedImages[index].copy(isSelected = !updatedImages[index].isSelected)
            _images.value = updatedImages
            
            updateSelectedImages()
        }
    }
    
    fun selectAll(select: Boolean) {
        val updatedImages = _images.value.map { it.copy(isSelected = select) }
        _images.value = updatedImages
        updateSelectedImages()
    }
    
    private fun updateSelectedImages() {
        val selected = _images.value.filter { it.isSelected }
        _selectedImages.value = selected
        _totalSelectedSize.value = selected.sumOf { it.size }
    }
    
    fun setSelectedImagesForCompression(images: List<ImageMetaData>) {
        _selectedImages.value = images
        _currentImageIndex.value = 0
        loadPreviewForCurrentImage()
    }
    
    fun setCompressionLevel(level: CompressionLevel) {
        _compressionLevel.value = level
        loadPreviewForCurrentImage()
    }
    
    fun setCurrentImageIndex(index: Int) {
        if (index in 0 until _selectedImages.value.size) {
            _currentImageIndex.value = index
            loadPreviewForCurrentImage()
        }
    }
    
    fun loadPreviewForCurrentImage() {
        val selected = _selectedImages.value
        if (selected.isEmpty()) return
        
        val currentIndex = _currentImageIndex.value
        if (currentIndex >= selected.size) return
        
        val currentImage = selected[currentIndex]
        viewModelScope.launch {
            try {
                val uri = Uri.parse(currentImage.uri)
                val compressedBitmap = repository.previewCompression(
                    uri,
                    _compressionLevel.value
                )
                val originalSize = repository.getFileSize(uri)
                val estimatedSize = repository.estimateCompressedSize(uri, _compressionLevel.value)
                
                _preview.value = CompressionPreview(
                    originalUri = uri,
                    compressedBitmap = compressedBitmap,
                    originalSize = originalSize,
                    estimatedCompressedSize = estimatedSize
                )
            } catch (e: Exception) {
                _error.value = "Failed to load preview: ${e.message}"
            }
        }
    }
    
    fun compressSelectedImages() {
        val selected = _selectedImages.value
        if (selected.isEmpty()) return
        
        viewModelScope.launch {
            _isCompressing.value = true
            _compressionProgress.value = 0
            _compressionComplete.value = false
            _error.value = null
            
            try {
                var successCount = 0
                val total = selected.size
                
                for ((index, image) in selected.withIndex()) {
                    try {
                        val uri = Uri.parse(image.uri)
                        val result = repository.compressImage(uri, _compressionLevel.value)
                        if (result.isSuccess) {
                            successCount++
                        }
                    } catch (e: Exception) {
                        _error.value = "Failed to compress ${image.name}: ${e.message}"
                    }
                    
                    _compressionProgress.value = ((index + 1) * 100) / total
                }
                
                _compressionComplete.value = true
            } catch (e: Exception) {
                _error.value = "Compression failed: ${e.message}"
            } finally {
                _isCompressing.value = false
            }
        }
    }
    
    fun resetCompressionState() {
        _compressionComplete.value = false
        _compressionProgress.value = 0
    }
}

