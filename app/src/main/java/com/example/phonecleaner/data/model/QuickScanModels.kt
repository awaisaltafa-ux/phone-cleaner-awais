package com.example.phonecleaner.data.model

/**
 * Enum for QuickScan parent categories
 * Maps to the switch cases in decompiled code (case 0-9)
 */
enum class QuickScanParentCategory {
    HIDDEN_CACHES,      // case 0
    VISIBLE_CACHES,     // case 1
    TEMP_FILES,         // case 2
    EMPTY_FOLDERS,      // case 3
    THUMBNAILS,         // case 4
    KEY_CACHE,          // case 5
    INSTALLED_APKS,     // case 6
    KEY_TRASH,          // case 7
    DOWNLOADS,          // case 8
    LARGE_OLD_FILES     // case 9
}

/**
 * Base abstract class for QuickScan relation models
 */
sealed class QuickScanRelationModel

/**
 * QuickScan Category Model
 */
data class QuickScanCategoryModel(
    val id: Long = 0L,
    val categoryType: QuickScanParentCategory
) : QuickScanRelationModel()

/**
 * QuickScan Parent Model - represents a category header
 */
data class QuickScanParentModel(
    val id: Long = 0L,
    val categoryID: Long = 0L,
    val parentCategory: QuickScanParentCategory,
    val totalFileSize: Long = 0L,
    val totalFileCount: Long = 0L,
    var isAllSelected: Boolean = false,
    var isExpanded: Boolean = false,
    var isPartiallySelected: Boolean = false
) : QuickScanRelationModel()

/**
 * QuickScan Child Model - represents individual files within a category
 */
data class QuickScanChildModel(
    val filePath: String,
    val parentCategory: QuickScanParentCategory,
    val fileName: String = "",
    val fileExtension: String = "",
    val fileSize: Long = 0L,
    val isFileDirectory: Boolean = false,
    val isAppData: Boolean = false,
    val appName: String = "",
    val appPackage: String = "",
    val appTotalSize: Long = 0L,
    val appCacheSize: Long = 0L,
    val appDataSize: Long = 0L,
    var isSelected: Boolean = false
) : QuickScanRelationModel()

/**
 * QuickScan Child Parent Join Model - for database relationships
 */
data class QuickScanChildParentJoinModel(
    val parentID: Long,
    val childID: String
)

/**
 * QuickScan Data Size Model - summary statistics
 */
data class QuickScanDataSizeModel(
    val unnecessaryData: Long = 0L,
    val hiddenCaches: Long = 0L,
    val filesToReview: Long = 0L
)

/**
 * QuickScan Parent with Children - wrapper for UI display
 */
data class QuickScanParentWithChild(
    val parent: QuickScanParentModel,
    val children: List<QuickScanChildModel>
) : QuickScanRelationModel()

/**
 * QuickScan Selected Model - summary of selected items
 */
data class QuickScanSelectedModel(
    val count: Int = 0,
    val totalSize: Long = 0L
)
