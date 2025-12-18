package com.example.phonecleaner.data.model

data class AppManagerSummaryModel(
    val totalStorageUsedByApps: Long,
    val totalInstalledApps: Int,
    val totalSystemApps: Int,
    val storageDrainedByFirstFourApps: Long,
    val dataDrainedByFirstFourApps: Long,
    val first4StorageDrainerApps: List<String>,
    val first4DataDrainerApps: List<String>,
    val first4WeeklyTimesOpenedApps: List<String>,
    val first4DailyTimesOpenedApps: List<String>,
    val first4WeeklyScreenTimeApps: List<String>,
    val first4DailyScreenTimeApps: List<String>,
    val first4WeeklyUnUsedApps: List<String>
)

data class AppInfo(
    val packageName: String,
    val appName: String,
    val icon: String? = null,
    val size: String? = null,
    val dataUsage: String? = null,
    val timesOpened: Int? = null,
    val screenTime: String? = null
)
