package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.AppListingItem
import com.example.phonecleaner.data.model.AppListingType
import com.example.phonecleaner.data.repository.AppManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppListingViewModel @Inject constructor(
    private val repository: AppManagerRepository
) : ViewModel() {

    private val _appListingItems = MutableLiveData<List<AppListingItem>>()
    val appListingItems: LiveData<List<AppListingItem>> = _appListingItems

    private val _summaryInfo = MutableLiveData<Pair<Int, Long>>()
    val summaryInfo: LiveData<Pair<Int, Long>> = _summaryInfo

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private var currentType: AppListingType? = null
    private var currentTimeInterval: String = "weekly"

    private data class CachedResult(
        val items: List<AppListingItem>,
        val summary: Pair<Int, Long>,
        val cachedAtEpochMs: Long
    )

    private val inMemoryCache: MutableMap<String, CachedResult> = mutableMapOf()

    private fun cacheKey(type: AppListingType, timeInterval: String): String =
        type.name + "|" + timeInterval

    fun loadAppListingData(type: AppListingType, timeInterval: String = "weekly") {
        currentType = type
        currentTimeInterval = timeInterval

        val key = cacheKey(type, timeInterval)
        val cached = inMemoryCache[key]

        if (cached != null) {
            // Serve from cache immediately (session cache)
            _appListingItems.value = cached.items
            _summaryInfo.value = cached.summary
            _isLoading.value = false

            // Revalidate in background
            viewModelScope.launch { fetchAndUpdate(type, timeInterval, key) }
        } else {
            // No cache yet: show loading and fetch
            viewModelScope.launch { fetchAndUpdate(type, timeInterval, key, showLoading = true) }
        }
    }

    private suspend fun fetchAndUpdate(
        type: AppListingType,
        timeInterval: String,
        key: String,
        showLoading: Boolean = false
    ) {
        try {
            if (showLoading) _isLoading.postValue(true)

            // Load list and summary in parallel within a coroutineScope
            val (items, summary) = coroutineScope {
                val itemsDeferred = async { repository.getAppListingItems(type, timeInterval) }
                val summaryDeferred = async { repository.getAppListingSummary(type, timeInterval) }
                Pair(itemsDeferred.await(), summaryDeferred.await())
            }

            val sortedItems = sortItemsByMetric(items, type)

            _appListingItems.postValue(sortedItems)
            _summaryInfo.postValue(summary)
            inMemoryCache[key] = CachedResult(sortedItems, summary, System.currentTimeMillis())
        } catch (e: Exception) {
            val msg = e.message?.lowercase()
            if (msg?.contains("array") == true) {
                // Gracefully handle array-type failures without user-facing error
                _appListingItems.postValue(emptyList())
                _summaryInfo.postValue(Pair(0, 0L))
            } else {
                _error.postValue(e.message ?: "Unknown error occurred")
            }
        } finally {
            if (showLoading) _isLoading.postValue(false)
        }
    }

    fun refreshData() {
        currentType?.let { type ->
            val key = cacheKey(type, currentTimeInterval)
            // If we have cache, serve it and refresh in background
            inMemoryCache[key]?.let { cached ->
                _appListingItems.value = cached.items
                _summaryInfo.value = cached.summary
                _isLoading.value = false
                viewModelScope.launch { fetchAndUpdate(type, currentTimeInterval, key) }
            } ?: run {
                // Otherwise, perform a normal load
                loadAppListingData(type, currentTimeInterval)
            }
        }
    }

    private fun sortItemsByMetric(items: List<AppListingItem>, type: AppListingType): List<AppListingItem> {
        return when (type) {
            AppListingType.STORAGE_HEAVY -> {
                // Sort by storage size (largest first)
                items.sortedByDescending { it.storageSize }
            }

            AppListingType.DATA_HEAVY -> {
                // Sort by storage size (largest first) - assuming data usage correlates with storage
                items.sortedByDescending { it.storageSize }
            }

            AppListingType.TIMES_OPENED -> {
                // Sort by times opened (extract number from metric string)
                items.sortedByDescending { item ->
                    extractNumberFromMetric(item.metric)
                }
            }

            AppListingType.SCREEN_TIME -> {
                // Sort by screen time (extract minutes from metric string)
                items.sortedByDescending { item ->
                    extractMinutesFromScreenTime(item.metric)
                }
            }

            AppListingType.UNUSED_APPS -> {
                // For unused apps, sort by storage size (largest first) to show biggest unused apps
                items.sortedByDescending { it.storageSize }
            }
        }
    }

    private fun extractNumberFromMetric(metric: String): Int {
        return try {
            // Extract number from strings like "Opened 234 times", "Never used", etc.
            val regex = Regex("\\d+")
            val match = regex.find(metric)
            match?.value?.toInt() ?: 0
        } catch (e: Exception) {
            0
        }
    }

    private fun extractMinutesFromScreenTime(metric: String): Int {
        return try {
            // Extract minutes from strings like "8 hours and 34 minutes", "2 hours", "45 minutes", etc.
            val hoursRegex = Regex("(\\d+)\\s*hours?")
            val minutesRegex = Regex("(\\d+)\\s*minutes?")

            val hours = hoursRegex.find(metric)?.groupValues?.get(1)?.toInt() ?: 0
            val minutes = minutesRegex.find(metric)?.groupValues?.get(1)?.toInt() ?: 0

            hours * 60 + minutes
        } catch (e: Exception) {
            0
        }
    }

    fun selectAll(selectAll: Boolean) {
        val currentItems = _appListingItems.value ?: return
        val updatedItems = currentItems.map { it.copy(isSelected = selectAll) }
        _appListingItems.value = updatedItems
    }

    fun updateItemSelection(packageName: String, isSelected: Boolean) {
        val currentItems = _appListingItems.value ?: return
        val updatedItems = currentItems.map { item ->
            if (item.packageName == packageName) {
                item.copy(isSelected = isSelected)
            } else {
                item
            }
        }
        _appListingItems.value = updatedItems
    }

    fun getSelectedItems(): List<AppListingItem> {
        return _appListingItems.value?.filter { it.isSelected } ?: emptyList()
    }

    fun getSelectedCount(): Int {
        return _appListingItems.value?.count { it.isSelected } ?: 0
    }

    fun removeApp(packageName: String) {
        val currentItems = _appListingItems.value ?: return
        val updatedItems = currentItems.filter { it.packageName != packageName }
        _appListingItems.value = updatedItems

        // Recalculate summary from updated items
        val totalStorage = updatedItems.sumOf { it.storageSize }
        _summaryInfo.value = Pair(updatedItems.size, totalStorage)
    }

    /**
     * Call this when an app is uninstalled from elsewhere in the app.
     * Removes it immediately from the current list and triggers a background refresh.
     */
    fun onExternalAppUninstalled(packageName: String) {
        // Update current screen immediately
        removeApp(packageName)

        // Purge from all cached results to keep session cache consistent
        val updatedCache = mutableMapOf<String, CachedResult>()
        inMemoryCache.forEach { (k, v) ->
            val filtered = v.items.filter { it.packageName != packageName }
            val totalStorage = filtered.sumOf { it.storageSize }
            updatedCache[k] = v.copy(items = filtered, summary = Pair(filtered.size, totalStorage))
        }
        inMemoryCache.clear()
        inMemoryCache.putAll(updatedCache)

        // Refresh data in background for current selection
        currentType?.let { type ->
            viewModelScope.launch {
                fetchAndUpdate(type, currentTimeInterval, cacheKey(type, currentTimeInterval))
            }
        }
    }
}
