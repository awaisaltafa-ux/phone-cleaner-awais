package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.data.model.AppManagerGraphData
import com.example.phonecleaner.data.model.AppManagerSummaryModel
import com.example.phonecleaner.data.repository.AppManagerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppManagerViewModel @Inject constructor(
    private val repository: AppManagerRepository
) : ViewModel() {

    private val _appManagerSummary = MutableLiveData<AppManagerSummaryModel>()
    val appManagerSummary: LiveData<AppManagerSummaryModel> = _appManagerSummary

    private val _appManagerGraphData = MutableLiveData<AppManagerGraphData>()
    val appManagerGraphData: LiveData<AppManagerGraphData> = _appManagerGraphData

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private val _isWeeklyView = MutableLiveData<Boolean>()
    val isWeeklyView: LiveData<Boolean> = _isWeeklyView 

    private var isDataLoaded = false

    private var cachedSummary: AppManagerSummaryModel? = null
    private var cachedGraphData: AppManagerGraphData? = null

    init {
        _isWeeklyView.value = true // Default to weekly view
    }

    fun loadAppManagerData(forceRefresh: Boolean = false) {
        // Serve from cache immediately when available, then revalidate in background
        if (!forceRefresh && cachedSummary != null && cachedGraphData != null) {
            _appManagerSummary.value = cachedSummary
            _appManagerGraphData.value = cachedGraphData
            isDataLoaded = true
            _isLoading.value = false
            viewModelScope.launch { fetchAndUpdate() }
            return
        }

        viewModelScope.launch { fetchAndUpdate(showLoading = true) }
    }

    private suspend fun fetchAndUpdate(showLoading: Boolean = false) {
        try {
            if (showLoading) _isLoading.postValue(true)
            val (summary, graph) = coroutineScope {
                val summaryDeferred = async { repository.getAppManagerSummary() }
                val graphDeferred = async { repository.getAppManagerGraphData() }
                Pair(summaryDeferred.await(), graphDeferred.await())
            }
            cachedSummary = summary
            cachedGraphData = graph
            _appManagerSummary.postValue(summary)
            _appManagerGraphData.postValue(graph)
            isDataLoaded = true
        } catch (e: Exception) {
            _error.postValue(e.message ?: "Unknown error occurred")
        } finally {
            if (showLoading) _isLoading.postValue(false)
        }
    }

    fun refreshData() {
        loadAppManagerData(forceRefresh = true)
    }
    
    fun clearData() {
        isDataLoaded = false
        _appManagerSummary.value = null
        _appManagerGraphData.value = null
        cachedSummary = null
        cachedGraphData = null
    }

    fun toggleTimePeriod() {
        _isWeeklyView.value = !(_isWeeklyView.value ?: true)
    }

    fun setTimePeriod(isWeekly: Boolean) {
        _isWeeklyView.value = isWeekly
    }

    // Method to test system apps count (for debugging)
    fun getSystemAppsCount(): Int {
        return (repository as com.example.phonecleaner.data.repository.AppManagerRepositoryImpl).refreshSystemAppsCount()
    }

    /**
     * Removes an uninstalled package from cached summary lists and revalidates in background.
     */
    fun onExternalAppUninstalled(packageName: String) {
        cachedSummary = cachedSummary?.let { s ->
            s.copy(
                first4StorageDrainerApps = s.first4StorageDrainerApps.filter { it != packageName },
                first4DataDrainerApps = s.first4DataDrainerApps.filter { it != packageName },
                first4WeeklyTimesOpenedApps = s.first4WeeklyTimesOpenedApps.filter { it != packageName },
                first4DailyTimesOpenedApps = s.first4DailyTimesOpenedApps.filter { it != packageName },
                first4WeeklyScreenTimeApps = s.first4WeeklyScreenTimeApps.filter { it != packageName },
                first4DailyScreenTimeApps = s.first4DailyScreenTimeApps.filter { it != packageName },
                first4WeeklyUnUsedApps = s.first4WeeklyUnUsedApps.filter { it != packageName }
            )
        }

        cachedSummary?.let { _appManagerSummary.value = it }

        // Background refresh to correct totals and data
        viewModelScope.launch { fetchAndUpdate() }
    }
}
