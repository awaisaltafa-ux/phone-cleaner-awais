package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.QuickScanDataSizeModel
import com.example.phonecleaner.data.model.QuickScanParentWithChild
import com.example.phonecleaner.data.model.QuickScanSelectedModel
import com.example.phonecleaner.data.repository.QuickScanRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QuickScanViewModel @Inject constructor(
    private val quickScanRepository: QuickScanRepository
) : ViewModel() {

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _categories = MutableLiveData<List<QuickScanParentWithChild>>()
    val categories: LiveData<List<QuickScanParentWithChild>> = _categories

    private val _dataSizes = MutableLiveData<QuickScanDataSizeModel>()
    val dataSizes: LiveData<QuickScanDataSizeModel> = _dataSizes

    private val _selectedSummary = MutableLiveData<QuickScanSelectedModel>()
    val selectedSummary: LiveData<QuickScanSelectedModel> = _selectedSummary

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private var currentCategories: List<QuickScanParentWithChild> = emptyList()

    /**
     * Perform quick scan
     */
    fun performQuickScan(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            try {
                if (currentCategories.isEmpty() || forceRefresh) {
                    _isLoading.value = true
                }

                val scanResults = quickScanRepository.performQuickScan()
                currentCategories = scanResults
                _categories.value = scanResults

                // Update data sizes
                val sizes = quickScanRepository.getDataSizes()
                _dataSizes.value = sizes

                // Update selected summary
                updateSelectedSummary()

            } catch (e: Exception) {
                _error.value = e.message ?: "Unknown error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Toggle selection of a parent category (select/deselect all children)
     */
    fun toggleParentSelection(parentId: Long) {
        val categories = currentCategories.toMutableList()
        val index = categories.indexOfFirst { it.parent.id == parentId }
        
        if (index != -1) {
            val category = categories[index]
            val isCurrentlySelected = category.parent.isAllSelected
            
            // Toggle all children
            val updatedChildren = category.children.map { child ->
                child.copy(isSelected = !isCurrentlySelected)
            }
            
            // Update parent state
            val updatedParent = category.parent.copy(
                isAllSelected = !isCurrentlySelected,
                isPartiallySelected = false
            )
            
            categories[index] = QuickScanParentWithChild(
                parent = updatedParent,
                children = updatedChildren
            )
            
            currentCategories = categories
            _categories.value = categories
            updateSelectedSummary()
        }
    }

    /**
     * Toggle selection of a child item
     */
    fun toggleChildSelection(parentId: Long, childFilePath: String) {
        val categories = currentCategories.toMutableList()
        val categoryIndex = categories.indexOfFirst { it.parent.id == parentId }
        
        if (categoryIndex != -1) {
            val category = categories[categoryIndex]
            val childIndex = category.children.indexOfFirst { it.filePath == childFilePath }
            
            if (childIndex != -1) {
                val child = category.children[childIndex]
                val newSelectionState = !child.isSelected
                
                // Update child with new selection state
                val updatedChildren = category.children.toMutableList()
                updatedChildren[childIndex] = child.copy(isSelected = newSelectionState)
                
                // Update parent selection state
                val selectedCount = updatedChildren.count { it.isSelected }
                val totalCount = updatedChildren.size
                val isAllSelected = selectedCount == totalCount
                val isPartiallySelected = selectedCount > 0 && selectedCount < totalCount
                
                val updatedParent = category.parent.copy(
                    isAllSelected = isAllSelected,
                    isPartiallySelected = isPartiallySelected
                )
                
                categories[categoryIndex] = QuickScanParentWithChild(
                    parent = updatedParent,
                    children = updatedChildren
                )
                
                currentCategories = categories
                _categories.value = categories
                updateSelectedSummary()
            }
        }
    }

    /**
     * Toggle expand/collapse of a parent category
     */
    fun toggleParentExpansion(parentId: Long) {
        val categories = currentCategories.toMutableList()
        val index = categories.indexOfFirst { it.parent.id == parentId }
        
        if (index != -1) {
            val category = categories[index]
            val newExpandedState = !category.parent.isExpanded
            
            val updatedParent = category.parent.copy(isExpanded = newExpandedState)
            
            categories[index] = QuickScanParentWithChild(
                parent = updatedParent,
                children = category.children
            )
            
            currentCategories = categories
            _categories.value = categories
        }
    }

    /**
     * Delete selected files
     */
    fun deleteSelectedFiles() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                
                val success = quickScanRepository.deleteSelectedFiles(currentCategories)
                
                if (success) {
                    // Refresh scan after deletion
                    performQuickScan(forceRefresh = true)
                } else {
                    _error.value = "Failed to delete some files"
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to delete files"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Update selected summary
     */
    private fun updateSelectedSummary() {
        viewModelScope.launch {
            try {
                val summary = quickScanRepository.getSelectedSummary(currentCategories)
                _selectedSummary.value = summary
            } catch (e: Exception) {
                // Silent failure for summary update
            }
        }
    }

    /**
     * Refresh data
     */
    fun refreshData() {
        quickScanRepository.clearCache()
        performQuickScan(forceRefresh = true)
    }

    /**
     * Clear all selections
     */
    fun clearAllSelections() {
        val categories = currentCategories.map { category ->
            val updatedChildren = category.children.map { child ->
                child.copy(isSelected = false)
            }
            
            val updatedParent = category.parent.copy(
                isAllSelected = false,
                isPartiallySelected = false
            )
            
            QuickScanParentWithChild(
                parent = updatedParent,
                children = updatedChildren
            )
        }
        
        currentCategories = categories
        _categories.value = categories
        updateSelectedSummary()
    }
}

