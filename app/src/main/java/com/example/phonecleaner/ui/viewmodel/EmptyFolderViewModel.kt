package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.repository.ScannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class EmptyFolderViewModel @Inject constructor(
    private val repository: ScannerRepository
) : ViewModel() {

    private val _isEmptyLoading = MutableLiveData<Boolean>()
    val isEmptyLoading: LiveData<Boolean> = _isEmptyLoading

    private val _emptyFolders = MutableLiveData<List<File>>()
    val emptyFolders: LiveData<List<File>> = _emptyFolders

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private val _selectedFolders = MutableLiveData<Set<String>>()
    val selectedFolders: LiveData<Set<String>> = _selectedFolders

    private val selectedFoldersSet = mutableSetOf<String>()

    init {
        _selectedFolders.value = emptySet()
        loadEmptyFolders()
    }

    fun loadEmptyFolders() {
        viewModelScope.launch {
            try {
                // Serve cached list immediately if available
                val cached = repository.getEmptyFoldersCachedList(showHidden = false)
                _emptyFolders.value = cached.sortedBy { it.absolutePath }
                _isEmptyLoading.value = cached.isEmpty()

                // Re-scan in background to keep fresh
                if (cached.isNotEmpty()) {
                    repository.preloadEmptyFoldersCache(showHidden = false)
                } else {
                    val folders = mutableListOf<File>()
                    repository.getEmptyFolders(showHidden = false).collect { folder ->
                        folders.add(folder)
                    }
                    val sortedFolders = folders.sortedBy { it.absolutePath }
                    _emptyFolders.value = sortedFolders
                }
            } catch (e: Exception) {
                android.util.Log.e("EmptyFolderViewModel", "Error loading folders", e)
                _error.value = e.message ?: "Failed to load empty folders"
            } finally {
                _isEmptyLoading.value = false
            }
        }
    }

    fun toggleFolderSelection(folderPath: String) {
        if (selectedFoldersSet.contains(folderPath)) {
            selectedFoldersSet.remove(folderPath)
        } else {
            selectedFoldersSet.add(folderPath)
        }
        _selectedFolders.value = selectedFoldersSet.toSet()
    }

    fun selectAll() {
        _emptyFolders.value?.forEach { folder ->
            selectedFoldersSet.add(folder.absolutePath)
        }
        _selectedFolders.value = selectedFoldersSet.toSet()
    }

    fun deselectAll() {
        selectedFoldersSet.clear()
        _selectedFolders.value = emptySet()
    }

    fun deleteSelectedFolders() {
        viewModelScope.launch {
            try {
                val foldersToDelete = _emptyFolders.value?.filter { folder ->
                    selectedFoldersSet.contains(folder.absolutePath)
                } ?: emptyList()

                foldersToDelete.forEach { folder ->
                    try {
                        folder.delete()
                    } catch (e: Exception) {
                        // Skip folders that can't be deleted
                    }
                }

                // Reload folders after deletion
                selectedFoldersSet.clear()
                _selectedFolders.value = emptySet()
                loadEmptyFolders()
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to delete folders"
            }
        }
    }

    fun getSelectedFolders(): List<File> {
        return _emptyFolders.value?.filter { folder ->
            selectedFoldersSet.contains(folder.absolutePath)
        } ?: emptyList()
    }

    fun isFolderSelected(folderPath: String): Boolean {
        return selectedFoldersSet.contains(folderPath)
    }

    fun getSelectedCount(): Int = selectedFoldersSet.size
    
    fun removeFolders(folderPaths: List<String>) {
        val currentFolders = _emptyFolders.value ?: emptyList()
        val updatedFolders = currentFolders.filter { folder ->
            !folderPaths.contains(folder.absolutePath)
        }
        _emptyFolders.value = updatedFolders
        
        // Remove from selected set as well
        folderPaths.forEach { path ->
            selectedFoldersSet.remove(path)
        }
        _selectedFolders.value = selectedFoldersSet.toSet()
    }
}

