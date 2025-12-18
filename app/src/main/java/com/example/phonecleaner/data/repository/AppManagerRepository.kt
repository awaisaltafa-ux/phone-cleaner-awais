package com.example.phonecleaner.data.repository

import com.example.phonecleaner.data.model.AppListingItem
import com.example.phonecleaner.data.model.AppListingType
import com.example.phonecleaner.data.model.AppManagerGraphData
import com.example.phonecleaner.data.model.AppManagerSummaryModel

interface AppManagerRepository {
    suspend fun getAppManagerSummary(): AppManagerSummaryModel
    suspend fun getAppManagerGraphData(): AppManagerGraphData
    suspend fun getStorageHeavyApps(): List<String>
    suspend fun getDataHeavyApps(): List<String>
    suspend fun getTimesOpenedApps(): List<String>
    suspend fun getScreenTimeApps(): List<String>
    suspend fun getUnusedApps(): List<String>

    // New methods for app listing
    suspend fun getAppListingItems(
        type: AppListingType,
        timeInterval: String = "weekly"
    ): List<AppListingItem>

    suspend fun getAppListingSummary(
        type: AppListingType,
        timeInterval: String = "weekly"
    ): Pair<Int, Long> // count and total storage
}
