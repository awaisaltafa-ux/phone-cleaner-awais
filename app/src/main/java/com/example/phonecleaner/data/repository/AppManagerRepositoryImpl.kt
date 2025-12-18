package com.example.phonecleaner.data.repository

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.storage.StorageManager
import android.util.Log
import com.example.phonecleaner.data.model.AppListingItem
import com.example.phonecleaner.data.model.AppListingType
import com.example.phonecleaner.data.model.AppManagerGraphData
import com.example.phonecleaner.data.model.AppManagerSummaryModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppManagerRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : AppManagerRepository {

    private val packageManager: PackageManager = context.packageManager
    private val storageStatsManager: StorageStatsManager? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
        } else null

    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private val networkStatsManager: NetworkStatsManager? =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager

    // Cache for app data to avoid repeated calculations
    private var cachedInstalledApps: List<ApplicationInfo>? = null
    private var cachedSystemApps: List<ApplicationInfo>? = null
    private var cacheTimestamp: Long = 0
    private val CACHE_DURATION = 30000L // 30 seconds cache

    override suspend fun getAppManagerSummary(): AppManagerSummaryModel =
        withContext(Dispatchers.IO) {
            // Get fresh app data
            val installedApps = getInstalledApps()
            val systemApps = getSystemApps()

            // Log system apps for debugging
            logVisibleSystemApps()

            // Calculate storage metrics using ALL apps (system + installed)
            val allApps = installedApps + systemApps
            val totalStorageUsedByApps = calculateStorageUsed(allApps)
            val storageDrainedByFirstFourApps = calculateStorageDrainedByFirstFour(allApps)
            val dataDrainedByFirstFourApps = calculateDataDrainedByFirstFour(allApps)

            // Get app lists for different categories
            val first4StorageDrainerApps = getFirst4StorageDrainerApps()
            val first4DataDrainerApps = getFirst4DataDrainerApps()
            val first4WeeklyTimesOpenedApps = getFirst4WeeklyTimesOpenedApps()
            val first4DailyTimesOpenedApps = getFirst4DailyTimesOpenedApps()
            val first4WeeklyScreenTimeApps = getFirst4WeeklyScreenTimeApps()
            val first4DailyScreenTimeApps = getFirst4DailyScreenTimeApps()
            val first4WeeklyUnUsedApps = getFirst4WeeklyUnUsedApps()

            AppManagerSummaryModel(
                totalStorageUsedByApps = totalStorageUsedByApps,
                totalInstalledApps = installedApps.size,
                totalSystemApps = systemApps.size,
                storageDrainedByFirstFourApps = storageDrainedByFirstFourApps,
                dataDrainedByFirstFourApps = dataDrainedByFirstFourApps,
                first4StorageDrainerApps = first4StorageDrainerApps,
                first4DataDrainerApps = first4DataDrainerApps,
                first4WeeklyTimesOpenedApps = first4WeeklyTimesOpenedApps,
                first4DailyTimesOpenedApps = first4DailyTimesOpenedApps,
                first4WeeklyScreenTimeApps = first4WeeklyScreenTimeApps,
                first4DailyScreenTimeApps = first4DailyScreenTimeApps,
                first4WeeklyUnUsedApps = first4WeeklyUnUsedApps
            )
        }

    private fun logVisibleSystemApps() {
        val apps = getSystemApps()

        for (appInfo in apps) {
            val appName = packageManager.getApplicationLabel(appInfo).toString()
            val packageName = appInfo.packageName
            Log.d("SystemApp", "App: $appName  |  Package: $packageName")
        }

        Log.d("SystemApp", "Total visible system apps: ${apps.size}")
    }

    override suspend fun getAppManagerGraphData(): AppManagerGraphData =
        withContext(Dispatchers.IO) {
            val weeklyGraphMap = generateWeeklyGraphMap()
            val dailyGraphMap = generateDailyGraphMap()

            AppManagerGraphData(
                weeklyGraphMap = weeklyGraphMap,
                dailyGraphMap = dailyGraphMap
            )
        }

    override suspend fun getStorageHeavyApps(): List<String> = withContext(Dispatchers.IO) {
        getFirst4StorageDrainerApps()
    }

    override suspend fun getDataHeavyApps(): List<String> = withContext(Dispatchers.IO) {
        getFirst4DataDrainerApps()
    }

    override suspend fun getTimesOpenedApps(): List<String> = withContext(Dispatchers.IO) {
        getFirst4WeeklyTimesOpenedApps()
    }

    override suspend fun getScreenTimeApps(): List<String> = withContext(Dispatchers.IO) {
        getFirst4WeeklyScreenTimeApps()
    }

    override suspend fun getUnusedApps(): List<String> = withContext(Dispatchers.IO) {
        getFirst4WeeklyUnUsedApps()
    }

    private fun getInstalledApps(): List<ApplicationInfo> {
        // Check cache first
        val currentTime = System.currentTimeMillis()
        if (cachedInstalledApps != null && (currentTime - cacheTimestamp) < CACHE_DURATION) {
            return cachedInstalledApps!!
        }

        return try {
            val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { !isSystemApp(it) }

            // Cache the result
            cachedInstalledApps = apps
            cacheTimestamp = currentTime

            apps
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting installed apps", e)
            emptyList()
        }
    }

    private fun getSystemApps(): List<ApplicationInfo> {
        // Check cache first
        val currentTime = System.currentTimeMillis()
        if (cachedSystemApps != null && (currentTime - cacheTimestamp) < CACHE_DURATION) {
            return cachedSystemApps!!
        }

        return try {
            val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { isVisibleSystemApp(it) }

            // Cache the result
            cachedSystemApps = apps
            cacheTimestamp = currentTime

            apps
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting system apps", e)
            emptyList()
        }
    }

    private fun isVisibleSystemApp(appInfo: ApplicationInfo): Boolean {
        val pm = packageManager

        // Must be a system or updated system app
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        if (!isSystem) return false

        // Must have a launcher activity (visible to the user)
        val hasLauncherIntent = pm.getLaunchIntentForPackage(appInfo.packageName) != null
        if (!hasLauncherIntent) return false

        // Exclude common system apps that shouldn't be shown
        val appLabel = pm.getApplicationLabel(appInfo).toString().lowercase()
        val packageName = appInfo.packageName

        // Exclude Settings, Setup, and other system utilities
        if (appLabel.contains("settings") ||
            appLabel.contains("setup")
        ) {
            return false
        }

        // Exclude accessibility apps
        if (appLabel.contains("accessibility") ||
            appLabel.contains("transcribe") ||
            appLabel.contains("sound amplifier") ||
            appLabel.contains("switch access") ||
            packageName.contains("accessibility")
        ) {
            return false
        }

        // Exclude system utilities and debugging tools
        if (appLabel.contains("system angle") ||
            appLabel.contains("system tracing") ||
            appLabel.contains("traceur") ||
            appLabel.contains("angle") ||
            packageName.contains("traceur") ||
            packageName.contains("angle")
        ) {
            return false
        }

        // Exclude enterprise/work apps
        if (appLabel.contains("device policy") ||
            appLabel.contains("work") ||
            appLabel.contains("enterprise") ||
            packageName.contains("work") ||
            packageName.contains("enterprise")
        ) {
            return false
        }

        // Exclude health/wellness apps
        if (appLabel.contains("health") ||
            appLabel.contains("wellness") ||
            packageName.contains("health")
        ) {
            return false
        }

        // Exclude hardware-specific apps
        if (appLabel.contains("pixel buds") ||
            appLabel.contains("android switch") ||
            appLabel.contains("restore") ||
            packageName.contains("wearables") ||
            packageName.contains("restore")
        ) {
            return false
        }

        return true
    }


    private fun isSystemApp(appInfo: ApplicationInfo): Boolean {
        // Returns true for all pre-installed system apps (including updated ones like Google, YouTube)
        // FLAG_SYSTEM: Original system apps
        // FLAG_UPDATED_SYSTEM_APP: System apps that have been updated (still considered system apps)
        return (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }

    private fun getAppNetworkDataUsage(packageName: String): Long {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && networkStatsManager != null) {
                val endTime = System.currentTimeMillis()
                val startTime = endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days

                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                val uid = appInfo.uid

                // Query network stats for the app
                val networkStats = networkStatsManager.queryDetailsForUid(
                    NetworkCapabilities.TRANSPORT_WIFI or NetworkCapabilities.TRANSPORT_CELLULAR,
                    null, // subscriberId - null for all networks
                    startTime,
                    endTime,
                    uid
                )

                var totalBytes = 0L
                val bucket = NetworkStats.Bucket()

                while (networkStats.hasNextBucket()) {
                    networkStats.getNextBucket(bucket)
                    totalBytes += bucket.rxBytes + bucket.txBytes
                }

                networkStats.close()
                totalBytes
            } else {
                // Fallback for older Android versions - use TrafficStats
                val uid = packageManager.getApplicationInfo(packageName, 0).uid
                TrafficStats.getUidRxBytes(uid) + TrafficStats.getUidTxBytes(uid)
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting network data usage for $packageName", e)
            0L
        }
    }

    private fun getAppLastUsedDate(packageName: String): String {
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (30 * 24 * 60 * 60 * 1000L) // Last 30 days

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }
            val usageStats = usageStatsMap[packageName]

            if (usageStats == null || usageStats.lastTimeUsed == 0L) {
                "Never used"
            } else {
                val dateFormat = SimpleDateFormat("MMM dd 'at' hh:mm a", Locale.ENGLISH)
                dateFormat.format(usageStats.lastTimeUsed)
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting last used date for $packageName", e)
            "Never used"
        }
    }

    private fun getAppLastUsedTimestamp(packageName: String): Long {
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (30 * 24 * 60 * 60 * 1000L) // Last 30 days

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }
            val usageStats = usageStatsMap[packageName]

            usageStats?.lastTimeUsed ?: 0L
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting last used timestamp for $packageName", e)
            0L
        }
    }

    private fun getAppStorageSize(packageName: String): Long {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && storageStatsManager != null) {
                val storageManager =
                    context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
                val uuid = storageManager.getUuidForPath(context.filesDir)
                val uid = packageManager.getApplicationInfo(packageName, 0).uid

                val stats = storageStatsManager.queryStatsForUid(uuid, uid)
                // Total storage = app size + data size + cache size
                stats.appBytes + stats.dataBytes + stats.cacheBytes
            } else {
                // Fallback for older Android versions
                val packageInfo = packageManager.getPackageInfo(packageName, 0)
                val appInfo = packageInfo.applicationInfo

                var totalSize = 0L
                appInfo?.sourceDir?.let {
                    totalSize += java.io.File(it).length()
                }
                appInfo?.dataDir?.let {
                    totalSize += getFolderSize(java.io.File(it))
                }
                totalSize
            }
        } catch (e: Exception) {
            0L
        }
    }

    private fun getFolderSize(directory: java.io.File): Long {
        var size = 0L
        try {
            if (directory.exists()) {
                directory.listFiles()?.forEach { file ->
                    size += if (file.isDirectory) {
                        getFolderSize(file)
                    } else {
                        file.length()
                    }
                }
            }
        } catch (e: Exception) {
            // Permission denied or other errors
        }
        return size
    }

    private fun calculateStorageUsed(apps: List<ApplicationInfo>): Long {
        return apps.sumOf { app ->
            getAppStorageSize(app.packageName)
        }
    }

    private fun calculateStorageDrainedByFirstFour(apps: List<ApplicationInfo>): Long {
        val sortedApps = apps.sortedByDescending { getAppStorageSize(it.packageName) }
        return sortedApps.take(4).sumOf { app ->
            getAppStorageSize(app.packageName)
        }
    }

    private fun calculateDataDrainedByFirstFour(apps: List<ApplicationInfo>): Long {
        // Real data usage calculation using actual network data
        return try {
            // Get the top 4 data drainers and sum their actual network usage
            val top4DataDrainers = getFirst4DataDrainerApps()

            top4DataDrainers.sumOf { packageName ->
                getAppNetworkDataUsage(packageName)
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error calculating data usage", e)
            0L
        }
    }

    private fun getFirst4StorageDrainerApps(): List<String> {
        val installedApps = getInstalledApps()
        val systemApps = getSystemApps()
        val allApps = installedApps + systemApps

        return allApps.map { it to getAppStorageSize(it.packageName) }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.first.packageName }
            .also {
                Log.d("StorageDrainers", "Top 4 storage drainers: $it")
            }
    }

    private fun getFirst4DataDrainerApps(): List<String> {
        // Real implementation using actual network data usage
        return try {
            val installedApps = getInstalledApps()
            val systemApps = getSystemApps()
            val allApps = installedApps + systemApps

            // Get network data usage for all apps and sort by data consumption
            val appsWithDataUsage = allApps.map { appInfo ->
                val packageName = appInfo.packageName
                val dataUsage = getAppNetworkDataUsage(packageName)
                packageName to dataUsage
            }.filter { it.second > 0 } // Only include apps with actual data usage
                .sortedByDescending { it.second }
                .take(4)
                .map { it.first }

            appsWithDataUsage.also {
                Log.d("DataDrainers", "Top 4 data drainers (by actual network usage): $it")
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting data drainer apps", e)
            emptyList()
        }
    }

    private fun getFirst4WeeklyTimesOpenedApps(): List<String> {
        // Real implementation using UsageStatsManager
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }

            // Sort apps by launch count (times opened)
            val sortedApps = usageStatsMap.values
                .filter { usageStats: UsageStats -> usageStats.appLaunchCount() > 0 }
                .sortedByDescending { usageStats: UsageStats -> usageStats.appLaunchCount() }
                .take(4)
                .map { usageStats: UsageStats -> usageStats.packageName }

            sortedApps.also {
                Log.d("TimesOpened", "Top 4 times opened apps: $it")
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting times opened apps", e)
            emptyList()
        }
    }

    private fun getFirst4DailyTimesOpenedApps(): List<String> {
        // Real implementation using UsageStatsManager for last 24 hours
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (24 * 60 * 60 * 1000L) // Last 24 hours

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }

            // Sort apps by launch count (times opened)
            val sortedApps = usageStatsMap.values
                .filter { usageStats: UsageStats -> usageStats.appLaunchCount() > 0 }
                .sortedByDescending { usageStats: UsageStats -> usageStats.appLaunchCount() }
                .take(4)
                .map { usageStats: UsageStats -> usageStats.packageName }

            sortedApps
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting daily times opened apps", e)
            emptyList()
        }
    }

    private fun getFirst4WeeklyScreenTimeApps(): List<String> {
        // Real implementation using UsageStatsManager
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }

            // Sort apps by total time in foreground (screen time)
            val sortedApps = usageStatsMap.values
                .filter { usageStats: UsageStats -> usageStats.totalTimeInForeground > 0 }
                .sortedByDescending { usageStats: UsageStats -> usageStats.totalTimeInForeground }
                .take(4)
                .map { usageStats: UsageStats -> usageStats.packageName }

            sortedApps.also {
                Log.d("ScreenTime", "Top 4 screen time apps: $it")
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting screen time apps", e)
            emptyList()
        }
    }

    private fun getFirst4DailyScreenTimeApps(): List<String> {
        // Real implementation using UsageStatsManager for last 24 hours
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (24 * 60 * 60 * 1000L) // Last 24 hours

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }

            // Sort apps by total time in foreground (screen time)
            val sortedApps = usageStatsMap.values
                .filter { usageStats: UsageStats -> usageStats.totalTimeInForeground > 0 }
                .sortedByDescending { usageStats: UsageStats -> usageStats.totalTimeInForeground }
                .take(4)
                .map { usageStats: UsageStats -> usageStats.packageName }

            sortedApps
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting daily screen time apps", e)
            emptyList()
        }
    }

    fun getAppLaunchCount(context: Context, packageName: String): Long {
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        // Define time range — here, we query for the past 7 days
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 7 * 24 * 60 * 60 * 1000L // 7 days ago

        // Query usage stats
        val usageStatsList: List<UsageStats> =
            usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            )

        if (usageStatsList.isNullOrEmpty()) {
            return -1 // no permission or no data
        }

        // Find the matching app
        val appUsageStats = usageStatsList.find { it.packageName == packageName }

        return appUsageStats?.appLaunchCount() ?: 0
    }
    // Extension function for backwards compatibility
    /*    fun UsageStats.appLaunchCount(): Long {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                this.launchCount.toLong() // Direct property from Android 10+
            } else {
                try {
                    // Reflection fallback for older versions
                    val field = UsageStats::class.java.getDeclaredField("mLaunchCount")
                    field.isAccessible = true
                    field.getInt(this).toLong()
                } catch (e: Exception) {
                    0
                }
            }
        }*/

    private fun UsageStats.appLaunchCount(): Long {
        return try {
            val field = UsageStats::class.java.getDeclaredField("mLaunchCount")
            field.isAccessible = true
            (field.get(this) as? Int)?.toLong() ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    private fun getFirst4WeeklyUnUsedApps(): List<String> {
        // Real implementation using UsageStatsManager to find unused apps
        return try {
            val endTime = System.currentTimeMillis()
            val startTime = endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days

            val usageStatsList = usageStatsManager?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            ) ?: emptyList()

            val usageStatsMap = usageStatsList.associateBy { it.packageName }

            val installedApps = getInstalledApps()
            val systemApps = getSystemApps()
            val allApps = installedApps + systemApps

            // Find apps that have never been used (not in usage stats or with 0 usage)
            val unusedApps = allApps.filter { appInfo ->
                val packageName = appInfo.packageName
                val usageStats = usageStatsMap[packageName]
                usageStats == null || (usageStats.totalTimeInForeground == 0L && usageStats.appLaunchCount()
                    .toInt() == 0)
            }.take(4).map { it.packageName }

            unusedApps.also {
                Log.d("UnusedApps", "Top 4 unused apps: $it")
            }
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error getting unused apps", e)
            emptyList()
        }
    }

    private fun generateWeeklyGraphMap(): HashMap<Int, Long> {
        val map = HashMap<Int, Long>()
        // Generate real weekly data using UsageStatsManager
        return try {
            val endTime = System.currentTimeMillis()
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = endTime

            // Go back 7 days
            for (i in 6 downTo 0) {
                calendar.timeInMillis = endTime - (i * 24 * 60 * 60 * 1000L)
                val dayStart = calendar.apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val dayEnd = dayStart + (24 * 60 * 60 * 1000L)

                val usageStatsList = usageStatsManager?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    dayStart,
                    dayEnd
                ) ?: emptyList()

                val usageStatsMap = usageStatsList.associateBy { it.packageName }

                val totalUsage = usageStatsMap.values.sumOf { it.totalTimeInForeground }
                map[6 - i] = totalUsage
            }
            map
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error generating weekly graph data", e)
            // Fallback to mock data
            for (i in 0..6) {
                map[i] = (100..500).random().toLong() * 1024 * 1024
            }
            map
        }
    }

    private fun generateDailyGraphMap(): HashMap<Int, Long> {
        val map = HashMap<Int, Long>()
        // Generate real daily data using UsageStatsManager
        return try {
            val endTime = System.currentTimeMillis()
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = endTime

            // Go back 24 hours
            for (i in 23 downTo 0) {
                val hourStart = endTime - (i * 60 * 60 * 1000L)
                val hourEnd = hourStart + (60 * 60 * 1000L)

                val usageStatsList = usageStatsManager?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    hourStart,
                    hourEnd
                ) ?: emptyList()

                val usageStatsMap = usageStatsList.associateBy { it.packageName }

                val totalUsage = usageStatsMap.values.sumOf { it.totalTimeInForeground }
                map[23 - i] = totalUsage
            }
            map
        } catch (e: Exception) {
            Log.e("AppManagerRepository", "Error generating daily graph data", e)
            // Fallback to mock data
            for (i in 0..23) {
                map[i] = (50..200).random().toLong() * 1024 * 1024
            }
            map
        }
    }

    // Method to clear cache when app data changes
    fun clearCache() {
        cachedInstalledApps = null
        cachedSystemApps = null
        cacheTimestamp = 0
        Log.d("AppManagerRepository", "Cache cleared")
    }

    // Method to force refresh system apps count (for testing)
    fun refreshSystemAppsCount(): Int {
        clearCache()
        return getSystemApps().size
    }

    // New methods for app listing
    override suspend fun getAppListingItems(
        type: AppListingType,
        timeInterval: String
    ): List<AppListingItem> = withContext(Dispatchers.IO) {
        val installedApps = getInstalledApps()
        val systemApps = getSystemApps()
        val allApps = installedApps + systemApps

        when (type) {
            AppListingType.TIMES_OPENED -> {
                // Real implementation using UsageStatsManager
                val isWeekly = timeInterval == "weekly"
                val endTime = System.currentTimeMillis()
                val startTime = if (isWeekly) {
                    endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days
                } else {
                    endTime - (24 * 60 * 60 * 1000L) // Last 24 hours
                }

                val usageStatsList = usageStatsManager?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startTime,
                    endTime
                ) ?: emptyList()

                val usageStatsMap = usageStatsList.associateBy { it.packageName }

                // Filter to only include installed and system apps
                val installedAndSystemPackageNames = allApps.map { it.packageName }.toSet()

                usageStatsMap.values
                    .filter { usageStats: UsageStats ->
                        usageStats.packageName in installedAndSystemPackageNames
                    }
                    .sortedByDescending { usageStats: UsageStats -> usageStats.appLaunchCount() }
                    .map { usageStats: UsageStats ->
                        val appInfo = allApps.find { it.packageName == usageStats.packageName }
                        val appName = if (appInfo != null) {
                            packageManager.getApplicationLabel(appInfo).toString()
                        } else {
                            "Unknown App"
                        }
                        AppListingItem(
                            packageName = usageStats.packageName,
                            appName = appName,
                            metric = "Opened ${usageStats.appLaunchCount()} times",
                            storageSize = getAppStorageSize(usageStats.packageName)
                        )
                    }
            }

            AppListingType.SCREEN_TIME -> {
                // Real implementation using UsageStatsManager
                val isWeekly = timeInterval == "weekly"
                val endTime = System.currentTimeMillis()
                val startTime = if (isWeekly) {
                    endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days
                } else {
                    endTime - (24 * 60 * 60 * 1000L) // Last 24 hours
                }

                val usageStatsList = usageStatsManager?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startTime,
                    endTime
                ) ?: emptyList()

                val usageStatsMap = usageStatsList.associateBy { it.packageName }

                // Filter to only include installed and system apps
                val installedAndSystemPackageNames = allApps.map { it.packageName }.toSet()

                usageStatsMap.values
                    .filter { usageStats: UsageStats ->
                        usageStats.packageName in installedAndSystemPackageNames &&
                                usageStats.totalTimeInForeground > 0
                    }
                    .sortedByDescending { usageStats: UsageStats -> usageStats.totalTimeInForeground }
                    .map { usageStats: UsageStats ->
                        val appInfo = allApps.find { it.packageName == usageStats.packageName }
                        val appName = if (appInfo != null) {
                            packageManager.getApplicationLabel(appInfo).toString()
                        } else {
                            "Unknown App"
                        }

                        val totalMinutes =
                            usageStats.totalTimeInForeground / (1000 * 60) // Convert to minutes
                        val hours = totalMinutes / 60
                        val minutes = totalMinutes % 60

                        val screenTimeText = if (hours > 0) {
                            "$hours hours and $minutes minutes"
                        } else {
                            "$minutes minutes"
                        }

                        AppListingItem(
                            packageName = usageStats.packageName,
                            appName = appName,
                            metric = screenTimeText,
                            storageSize = getAppStorageSize(usageStats.packageName)
                        )
                    }
            }

            AppListingType.UNUSED_APPS -> {
                // Real implementation to find truly unused apps from all installed and system apps
                val endTime = System.currentTimeMillis()
                val startTime = endTime - (7 * 24 * 60 * 60 * 1000L) // Last 7 days

                val usageStatsList = usageStatsManager?.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startTime,
                    endTime
                ) ?: emptyList()

                val usageStatsMap = usageStatsList.associateBy { it.packageName }

                // Get all apps (installed + system)
                val installedApps = getInstalledApps()
                val systemApps = getSystemApps()
                val allApps = installedApps + systemApps

                // Find apps that have never been used (not in usage stats or with 0 usage)
                val unusedApps = allApps.filter { appInfo ->
                    val packageName = appInfo.packageName
                    val usageStats = usageStatsMap[packageName]

                    // App is unused if:
                    // 1. Not found in usage stats at all, OR
                    // 2. Found but has 0 screen time AND 0 launch count
                    usageStats == null || (
                            usageStats.totalTimeInForeground == 0L &&
                                    usageStats.appLaunchCount() == 0L
                            )
                }

                // Map to AppListingItem with real storage data and last used date
                unusedApps.map { appInfo ->
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val storageSize = getAppStorageSize(appInfo.packageName)
                    val lastUsedDate = getAppLastUsedDate(appInfo.packageName)
                    val lastUsedTimestamp = getAppLastUsedTimestamp(appInfo.packageName)

                    AppListingItem(
                        packageName = appInfo.packageName,
                        appName = appName,
                        metric = lastUsedDate,
                        storageSize = storageSize
                    ) to lastUsedTimestamp
                }.sortedBy { it.second } // Sort by timestamp (oldest first)
                    .map { it.first } // Extract just the AppListingItem
            }

            AppListingType.STORAGE_HEAVY -> {
                allApps.map { appInfo ->
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val storageSize = getAppStorageSize(appInfo.packageName)
                    AppListingItem(
                        packageName = appInfo.packageName,
                        appName = appName,
                        metric = android.text.format.Formatter.formatFileSize(context, storageSize),
                        storageSize = storageSize
                    )
                }.sortedByDescending { it.storageSize }
            }

            AppListingType.DATA_HEAVY -> {


                allApps.map { appInfo ->
                    val packageName = appInfo.packageName
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val dataUsage = getAppNetworkDataUsage(packageName)

                    AppListingItem(
                        packageName = packageName,
                        appName = appName,
                        metric = android.text.format.Formatter.formatFileSize(context, dataUsage),
                        storageSize = getAppStorageSize(packageName)
                    )
                }.filter { it.metric != "0 B" } // Only show apps with actual data usage
                    .sortedByDescending { getAppNetworkDataUsage(it.packageName) }
            }
        }
    }

    override suspend fun getAppListingSummary(
        type: AppListingType,
        timeInterval: String
    ): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val items = getAppListingItems(type, timeInterval)
        val totalStorage = items.sumOf { it.storageSize }
        Pair(items.size, totalStorage)
    }
}