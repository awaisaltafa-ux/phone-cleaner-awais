package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FilterBy
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.data.repository.FileManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FileManagerListingViewModel @Inject constructor(
    private val fileManagerRepository: FileManagerRepository
) : ViewModel() {

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _fileItems = MutableLiveData<List<FileManagerModel>>()
    val fileItems: LiveData<List<FileManagerModel>> = _fileItems

    private val _selectedFilesCount = MutableLiveData<Int>()
    val selectedFilesCount: LiveData<Int> = _selectedFilesCount

    private val _totalSelectedSize = MutableLiveData<Long>()
    val totalSelectedSize: LiveData<Long> = _totalSelectedSize

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    // Filter states
    private val _currentFileType = MutableLiveData<FileType>()
    val currentFileType: LiveData<FileType> = _currentFileType

    private val _currentFilterBy = MutableLiveData<FilterBy>()
    val currentFilterBy: LiveData<FilterBy> = _currentFilterBy

    private val _currentFolderType = MutableLiveData<FolderType>()
    val currentFolderType: LiveData<FolderType> = _currentFolderType

    private val _currentSortBy = MutableLiveData<SortBy>()
    val currentSortBy: LiveData<SortBy> = _currentSortBy

    private val _currentShowOnly = MutableLiveData<ShowOnly>()
    val currentShowOnly: LiveData<ShowOnly> = _currentShowOnly

    private val selectedFiles = mutableSetOf<String>()

    init {
        // Initialize with default values
        _currentFileType.value = FileType.ALL_FILES
        _currentFilterBy.value = FilterBy.ALL
        _currentFolderType.value = FolderType.ALL_FOLDER
        _currentSortBy.value = SortBy.SIZE
        _currentShowOnly.value = ShowOnly.ALL
        _selectedFilesCount.value = 0
        _totalSelectedSize.value = 0L
    }

    fun loadFileListingData(
        fileType: FileType,
        filterBy: FilterBy = FilterBy.ALL,
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                // Update current filter states
                _currentFileType.value = fileType
                _currentFilterBy.value = filterBy
                _currentFolderType.value = folderType
                _currentSortBy.value = sortBy
                _currentShowOnly.value = showOnly
                
                // Load file data from real storage
                val files = fileManagerRepository.getFileListingData(
                    fileType, filterBy, folderType, sortBy, showOnly
                )
                _fileItems.value = files
                
            } catch (e: Exception) {
                _error.value = e.message ?: "Unknown error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateItemSelection(filePath: String, isSelected: Boolean) {
        if (isSelected) {
            selectedFiles.add(filePath)
        } else {
            selectedFiles.remove(filePath)
        }
        
        _selectedFilesCount.value = selectedFiles.size
        
        // Calculate total selected size
        val totalSize = _fileItems.value?.filter { selectedFiles.contains(it.filePath) }
            ?.sumOf { it.fileSize } ?: 0L
        _totalSelectedSize.value = totalSize
    }

    fun selectAll(isSelected: Boolean) {
        _fileItems.value?.forEach { file ->
            if (isSelected) {
                selectedFiles.add(file.filePath)
            } else {
                selectedFiles.remove(file.filePath)
            }
        }
        
        _selectedFilesCount.value = if (isSelected) _fileItems.value?.size ?: 0 else 0
        
        val totalSize = if (isSelected) {
            _fileItems.value?.sumOf { it.fileSize } ?: 0L
        } else {
            0L
        }
        _totalSelectedSize.value = totalSize
    }

    fun deleteSelectedFiles() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                val targets = _fileItems.value?.filter { selectedFiles.contains(it.filePath) } ?: emptyList()
                val results = fileManagerRepository.deleteFilesByPaths(targets.map { it.filePath })

                // Filter out successfully deleted files
                val deletedPaths = results.filter { it.success }.map { it.file.absolutePath }.toSet()
                val currentFiles = _fileItems.value?.toMutableList() ?: mutableListOf()
                currentFiles.removeAll { deletedPaths.contains(it.filePath) }
                _fileItems.value = currentFiles

                // Report failures if any
                val failed = results.filter { !it.success }
                if (failed.isNotEmpty()) {
                    _error.value = "Failed to delete ${failed.size} item(s)"
                }

                selectedFiles.clear()
                _selectedFilesCount.value = 0
                _totalSelectedSize.value = 0L
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to delete files"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getSelectedFiles(): List<FileManagerModel> {
        return _fileItems.value?.filter { selectedFiles.contains(it.filePath) } ?: emptyList()
    }
}
