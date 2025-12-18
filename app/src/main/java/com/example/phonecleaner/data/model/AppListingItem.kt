package com.example.phonecleaner.data.model

data class AppListingItem(
    val packageName: String,
    val appName: String,
    val appIcon: String? = null,
    val metric: String, // e.g., "Opened 234 times", "8 hours and 34 minutes", "Never used"
    val storageSize: Long = 0L,
    val isSelected: Boolean = false
)

enum class AppListingType {
    TIMES_OPENED,
    SCREEN_TIME,
    UNUSED_APPS,
    STORAGE_HEAVY,
    DATA_HEAVY
}
