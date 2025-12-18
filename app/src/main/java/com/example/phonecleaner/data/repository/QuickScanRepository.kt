package com.example.phonecleaner.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.MediaStore
import com.example.phonecleaner.data.model.QuickScanChildModel
import com.example.phonecleaner.data.model.QuickScanDataSizeModel
import com.example.phonecleaner.data.model.QuickScanParentCategory
import com.example.phonecleaner.data.model.QuickScanParentModel
import com.example.phonecleaner.data.model.QuickScanParentWithChild
import com.example.phonecleaner.data.model.QuickScanSelectedModel
import com.example.phonecleaner.utils.DirectoryScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickScanRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scannerRepository: ScannerRepository,
    private val fileManagerRepository: FileManagerRepository
) {

    @Suppress("DEPRECATION")
    private val rootStorage: File = Environment.getExternalStorageDirectory()
    
    private val packageManager: PackageManager = context.packageManager
    
    private var cachedData: List<QuickScanParentWithChild>? = null
    private var lastCacheTime = 0L
    private val CACHE_DURATION = 5 * 60 * 1000L // 5 minutes

    /**
     * Perform quick scan and return all categories with their children
     */
    suspend fun performQuickScan(): List<QuickScanParentWithChild> = withContext(Dispatchers.IO) {
        // Return cached data if valid
        if (cachedData != null && isCacheValid()) {
            return@withContext cachedData!!
        }

        coroutineScope {
            // Scan all categories in parallel for better performance
            val hiddenCachesDeferred = async { scanHiddenCaches() }
            val visibleCachesDeferred = async { scanVisibleCaches() }
            val tempFilesDeferred = async { scanTempFiles() }
            val emptyFoldersDeferred = async { scanEmptyFolders() }
            val thumbnailsDeferred = async { scanThumbnails() }
            val keyCacheDeferred = async { scanKeyCache() }
            val installedApksDeferred = async { scanInstalledAPKs() }
            val trashDeferred = async { scanTrash() }
            val downloadsDeferred = async { scanDownloadsOptimized() }
            val largeOldFilesDeferred = async { scanLargeOldFilesOptimized() }

            // Wait for all scans to complete
            val results = awaitAll(
                hiddenCachesDeferred,
                visibleCachesDeferred,
                tempFilesDeferred,
                emptyFoldersDeferred,
                thumbnailsDeferred,
                keyCacheDeferred,
                installedApksDeferred,
                trashDeferred,
                downloadsDeferred,
                largeOldFilesDeferred
            )

            val allCategories = results.filterNotNull()
            lastCacheTime = System.currentTimeMillis()
            cachedData = allCategories
            allCategories
        }
    }

    /**
     * Get summary data sizes
     */
    suspend fun getDataSizes(): QuickScanDataSizeModel = withContext(Dispatchers.IO) {
        val categories = performQuickScan()
        
        var unnecessaryData = 0L
        var hiddenCaches = 0L
        var filesToReview = 0L

        categories.forEach { category ->
            when (category.parent.parentCategory) {
                QuickScanParentCategory.HIDDEN_CACHES -> hiddenCaches += category.parent.totalFileSize
                QuickScanParentCategory.VISIBLE_CACHES,
                QuickScanParentCategory.TEMP_FILES,
                QuickScanParentCategory.EMPTY_FOLDERS,
                QuickScanParentCategory.THUMBNAILS,
                QuickScanParentCategory.KEY_CACHE,
                QuickScanParentCategory.INSTALLED_APKS -> {
                    unnecessaryData += category.parent.totalFileSize
                }
                QuickScanParentCategory.KEY_TRASH,
                QuickScanParentCategory.DOWNLOADS,
                QuickScanParentCategory.LARGE_OLD_FILES -> {
                    filesToReview += category.parent.totalFileSize
                }
            }
        }

        QuickScanDataSizeModel(
            unnecessaryData = unnecessaryData,
            hiddenCaches = hiddenCaches,
            filesToReview = filesToReview
        )
    }

    /**
     * Get selected items summary
     */
    suspend fun getSelectedSummary(categories: List<QuickScanParentWithChild>): QuickScanSelectedModel {
        var count = 0
        var totalSize = 0L

        categories.forEach { category ->
            category.children.forEach { child ->
                if (child.isSelected) {
                    count++
                    totalSize += child.fileSize
                }
            }
        }

        return QuickScanSelectedModel(count = count, totalSize = totalSize)
    }

    /**
     * Scan hidden caches (in .android, .cache directories)
     */
    private suspend fun scanHiddenCaches(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            // Scan for hidden cache directories
            DirectoryScanner.scan(
                root = rootStorage,
                showHidden = true,
                skipDir = { dir ->
                    !dir.isHidden || !dir.name.contains("cache", ignoreCase = true) ||
                    dir.absolutePath.contains("Android/data", ignoreCase = true)
                }
            ) { file ->
                if (file.isFile && file.canRead()) {
                    val size = file.length()
                    totalSize += size
                    children.add(
                        QuickScanChildModel(
                            filePath = file.absolutePath,
                            parentCategory = QuickScanParentCategory.HIDDEN_CACHES,
                            fileName = file.name,
                            fileExtension = file.extension,
                            fileSize = size,
                            isFileDirectory = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 0L,
            categoryID = 0L,
            parentCategory = QuickScanParentCategory.HIDDEN_CACHES,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan visible caches
     */
    private suspend fun scanVisibleCaches(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            // Scan Android/data and Android/obb for cache files
            val androidData = File(rootStorage, "Android/data")
            val androidObb = File(rootStorage, "Android/obb")

            listOf(androidData, androidObb).forEach { dir ->
                if (dir.exists() && dir.isDirectory) {
                    dir.listFiles()?.forEach { appDir ->
                        if (appDir.isDirectory) {
                            scanDirectoryForCaches(appDir, children) { size ->
                                totalSize += size
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 1L,
            categoryID = 1L,
            parentCategory = QuickScanParentCategory.VISIBLE_CACHES,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan temp files
     */
    private suspend fun scanTempFiles(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            DirectoryScanner.scan(
                root = rootStorage,
                showHidden = false,
                skipDir = { dir ->
                    dir.absolutePath.contains("Android", ignoreCase = true)
                }
            ) { file ->
                val name = file.name.lowercase(Locale.ROOT)
                if (name.contains("temp") || name.contains("tmp") || 
                    file.extension.lowercase(Locale.ROOT) == "tmp") {
                    val size = file.length()
                    totalSize += size
                    children.add(
                        QuickScanChildModel(
                            filePath = file.absolutePath,
                            parentCategory = QuickScanParentCategory.TEMP_FILES,
                            fileName = file.name,
                            fileExtension = file.extension,
                            fileSize = size,
                            isFileDirectory = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 2L,
            categoryID = 2L,
            parentCategory = QuickScanParentCategory.TEMP_FILES,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan empty folders
     */
    private suspend fun scanEmptyFolders(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            scannerRepository.getEmptyFolders(showHidden = false).collect { folder ->
                if (folder.exists() && folder.isDirectory) {
                    // Empty folders have 0 size, but we count them as items
                    children.add(
                        QuickScanChildModel(
                            filePath = folder.absolutePath,
                            parentCategory = QuickScanParentCategory.EMPTY_FOLDERS,
                            fileName = folder.name,
                            fileExtension = "",
                            fileSize = 0L,
                            isFileDirectory = true
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 3L,
            categoryID = 3L,
            parentCategory = QuickScanParentCategory.EMPTY_FOLDERS,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan thumbnail directories (.thumbnails) - Show folders, not individual files
     */
    private suspend fun scanThumbnails(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            // Find all .thumbnails directories
            val thumbnailFolders = mutableListOf<File>()
            
            // Common thumbnail directories
            val commonThumbnailPaths = listOf(
                File(rootStorage, "Pictures/.thumbnails"),
                File(rootStorage, "Movies/.thumbnails"),
                File(rootStorage, "DCIM/.thumbnails")
            )

            commonThumbnailPaths.forEach { thumbDir ->
                if (thumbDir.exists() && thumbDir.isDirectory) {
                    thumbnailFolders.add(thumbDir)
                }
            }

            // Recursively find all .thumbnails directories by scanning directories
            findThumbnailDirectories(rootStorage, thumbnailFolders)

            // Calculate size for each thumbnail folder and add as child
            thumbnailFolders.forEach { thumbFolder ->
                var folderSize = 0L
                try {
                    DirectoryScanner.scan(
                        root = thumbFolder,
                        showHidden = true
                    ) { file ->
                        if (file.isFile) {
                            folderSize += file.length()
                        }
                    }
                } catch (e: Exception) {
                    // Skip if can't read folder
                }
                
                // Create display name with parent folder: "Pictures/.thumbnails"
                val displayName = if (thumbFolder.parentFile != null) {
                    "${thumbFolder.parentFile.name}/${thumbFolder.name}"
                } else {
                    thumbFolder.name
                }
                
                totalSize += folderSize
                children.add(
                    QuickScanChildModel(
                        filePath = thumbFolder.absolutePath,
                        parentCategory = QuickScanParentCategory.THUMBNAILS,
                        fileName = displayName,
                        fileExtension = "",
                        fileSize = folderSize,
                        isFileDirectory = true
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 4L,
            categoryID = 4L,
            parentCategory = QuickScanParentCategory.THUMBNAILS,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan key cache (app cache directories)
     */
    private suspend fun scanKeyCache(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            val androidData = File(rootStorage, "Android/data")
            if (androidData.exists() && androidData.isDirectory) {
                androidData.listFiles()?.forEach { appDir ->
                    val cacheDir = File(appDir, "cache")
                    if (cacheDir.exists() && cacheDir.isDirectory) {
                        scanDirectoryForCaches(cacheDir, children) { size ->
                            totalSize += size
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 5L,
            categoryID = 5L,
            parentCategory = QuickScanParentCategory.KEY_CACHE,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan APK files in storage (Downloads, etc.) - not from installed apps
     */
    private suspend fun scanInstalledAPKs(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            // Restrict scanning to common user-facing locations for APKs
            val dirs = listOfNotNull(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                File(rootStorage, "Bluetooth"),
                File(rootStorage, "Documents"),
                File(rootStorage, "APK"),
                File(rootStorage, "Apk")
            )

            dirs.filter { it.exists() && it.isDirectory }.forEach { location ->
                DirectoryScanner.scan(
                    root = location,
                    showHidden = false,
                    skipDir = { false }
                ) { file ->
                    if (file.isFile && file.extension.lowercase(Locale.ROOT) == "apk") {
                        if (!children.any { it.filePath == file.absolutePath }) {
                            val size = file.length()
                            totalSize += size
                            children.add(
                                QuickScanChildModel(
                                    filePath = file.absolutePath,
                                    parentCategory = QuickScanParentCategory.INSTALLED_APKS,
                                    fileName = file.name,
                                    fileExtension = "apk",
                                    fileSize = size,
                                    isFileDirectory = false,
                                    isAppData = false,
                                    appName = file.nameWithoutExtension,
                                    appPackage = "",
                                    appTotalSize = size
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 6L,
            categoryID = 6L,
            parentCategory = QuickScanParentCategory.INSTALLED_APKS,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan trash directory
     */
    private suspend fun scanTrash(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            // Look for common trash locations
            val trashPaths = listOf(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)?.let { File(it, "Trash") },
                File(rootStorage, ".trash"),
                File(rootStorage, "Trash")
            ).filterNotNull()

            trashPaths.forEach { trashDir ->
                if (trashDir.exists() && trashDir.isDirectory) {
                    DirectoryScanner.scan(
                        root = trashDir,
                        showHidden = true
                    ) { file ->
                        if (file.isFile) {
                            val size = file.length()
                            totalSize += size
                            children.add(
                                QuickScanChildModel(
                                    filePath = file.absolutePath,
                                    parentCategory = QuickScanParentCategory.KEY_TRASH,
                                    fileName = file.name,
                                    fileExtension = file.extension,
                                    fileSize = size,
                                    isFileDirectory = false
                                )
                            )
                        }
                    }
                }
            }

            // Also scan for files with .trashed prefix
            DirectoryScanner.scan(
                root = rootStorage,
                showHidden = true,
                skipDir = { dir ->
                    dir.absolutePath.contains("Android", ignoreCase = true)
                }
            ) { file ->
                if (file.name.startsWith(".trashed-", ignoreCase = true)) {
                    val size = file.length()
                    totalSize += size
                    children.add(
                        QuickScanChildModel(
                            filePath = file.absolutePath,
                            parentCategory = QuickScanParentCategory.KEY_TRASH,
                            fileName = file.name,
                            fileExtension = file.extension,
                            fileSize = size,
                            isFileDirectory = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 7L,
            categoryID = 7L,
            parentCategory = QuickScanParentCategory.KEY_TRASH,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /**
     * Scan downloads folder
     */
    private suspend fun scanDownloads(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        val children = mutableListOf<QuickScanChildModel>()
        var totalSize = 0L

        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            
            if (downloadsDir.exists() && downloadsDir.isDirectory) {
                DirectoryScanner.scan(
                    root = downloadsDir,
                    showHidden = false
                ) { file ->
                    if (file.isFile) {
                        val size = file.length()
                        totalSize += size
                        children.add(
                            QuickScanChildModel(
                                filePath = file.absolutePath,
                                parentCategory = QuickScanParentCategory.DOWNLOADS,
                                fileName = file.name,
                                fileExtension = file.extension,
                                fileSize = size,
                                isFileDirectory = false
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (children.isEmpty()) return@withContext null

        val parent = QuickScanParentModel(
            id = 8L,
            categoryID = 8L,
            parentCategory = QuickScanParentCategory.DOWNLOADS,
            totalFileSize = totalSize,
            totalFileCount = children.size.toLong(),
            isAllSelected = false,
            isExpanded = false,
            isPartiallySelected = false
        )

        QuickScanParentWithChild(parent = parent, children = children)
    }

    /** Optimized: use FileManagerRepository cached listings for Downloads */
    private suspend fun scanDownloadsOptimized(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        return@withContext try {
            val listing = fileManagerRepository.getFileListingData(
                fileType = com.example.phonecleaner.data.model.FileType.ALL_FILES,
                filterBy = com.example.phonecleaner.data.model.FilterBy.ALL,
                folderType = com.example.phonecleaner.data.model.FolderType.DOWNLOADS,
                sortBy = com.example.phonecleaner.data.model.SortBy.DATE,
                showOnly = com.example.phonecleaner.data.model.ShowOnly.ALL
            )
            if (listing.isEmpty()) return@withContext null

            var totalSize = 0L
            val children = listing.map { fm ->
                totalSize += fm.fileSize
                QuickScanChildModel(
                    filePath = fm.filePath,
                    parentCategory = QuickScanParentCategory.DOWNLOADS,
                    fileName = fm.fileName,
                    fileExtension = fm.extension,
                    fileSize = fm.fileSize,
                    isFileDirectory = false
                )
            }

            QuickScanParentWithChild(
                parent = QuickScanParentModel(
                    id = 8L,
                    categoryID = 8L,
                    parentCategory = QuickScanParentCategory.DOWNLOADS,
                    totalFileSize = totalSize,
                    totalFileCount = children.size.toLong(),
                    isAllSelected = false,
                    isExpanded = false,
                    isPartiallySelected = false
                ),
                children = children
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Scan large old files (files > 50MB and older than 3 months)
     */
    /** Optimized: use FileManagerRepository cached listings for Large (then filter by age) */
    private suspend fun scanLargeOldFilesOptimized(): QuickScanParentWithChild? = withContext(Dispatchers.IO) {
        return@withContext try {
            val listing = fileManagerRepository.getFileListingData(
                fileType = com.example.phonecleaner.data.model.FileType.ALL_FILES,
                filterBy = com.example.phonecleaner.data.model.FilterBy.ALL,
                folderType = com.example.phonecleaner.data.model.FolderType.ALL_FOLDER,
                sortBy = com.example.phonecleaner.data.model.SortBy.SIZE,
                showOnly = com.example.phonecleaner.data.model.ShowOnly.LARGE_FILES
            )
            val threeMonthsAgo = System.currentTimeMillis() - (90L * 24 * 60 * 60 * 1000)
            val filtered = listing.filter { it.lastModified < threeMonthsAgo }
            if (filtered.isEmpty()) return@withContext null

            var totalSize = 0L
            val children = filtered.map { fm ->
                totalSize += fm.fileSize
                QuickScanChildModel(
                    filePath = fm.filePath,
                    parentCategory = QuickScanParentCategory.LARGE_OLD_FILES,
                    fileName = fm.fileName,
                    fileExtension = fm.extension,
                    fileSize = fm.fileSize,
                    isFileDirectory = false
                )
            }

            QuickScanParentWithChild(
                parent = QuickScanParentModel(
                    id = 9L,
                    categoryID = 9L,
                    parentCategory = QuickScanParentCategory.LARGE_OLD_FILES,
                    totalFileSize = totalSize,
                    totalFileCount = children.size.toLong(),
                    isAllSelected = false,
                    isExpanded = false,
                    isPartiallySelected = false
                ),
                children = children
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Helper to find thumbnail directories recursively
     */
    private fun findThumbnailDirectories(root: File, thumbnailFolders: MutableList<File>) {
        try {
            if (!root.exists() || !root.isDirectory) return
            
            root.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    // Skip Android directories but allow thumbnail directories inside
                    if (file.absolutePath.contains("Android", ignoreCase = true) && 
                        !file.name.contains("thumbnails", ignoreCase = true)) {
                        return@forEach
                    }
                    
                    // Check if this is a thumbnail directory
                    if (file.name.contains("thumbnails", ignoreCase = true) || 
                        file.absolutePath.contains(".thumbnails", ignoreCase = true)) {
                        if (!thumbnailFolders.contains(file)) {
                            thumbnailFolders.add(file)
                        }
                    }
                    
                    // Recursively search in subdirectories
                    findThumbnailDirectories(file, thumbnailFolders)
                }
            }
        } catch (e: Exception) {
            // Skip directories we can't read
        }
    }

    /**
     * Helper to scan directory for cache files
     */
    private suspend fun scanDirectoryForCaches(
        directory: File,
        children: MutableList<QuickScanChildModel>,
        onSizeFound: (Long) -> Unit
    ) {
        try {
            if (!directory.exists() || !directory.isDirectory) return

            directory.listFiles()?.forEach { file ->
                if (file.isFile && file.canRead()) {
                    val size = file.length()
                    onSizeFound(size)
                    children.add(
                        QuickScanChildModel(
                            filePath = file.absolutePath,
                            parentCategory = QuickScanParentCategory.VISIBLE_CACHES,
                            fileName = file.name,
                            fileExtension = file.extension,
                            fileSize = size,
                            isFileDirectory = false
                        )
                    )
                } else if (file.isDirectory) {
                    scanDirectoryForCaches(file, children, onSizeFound)
                }
            }
        } catch (e: Exception) {
            // Skip directories we can't read
        }
    }

    /**
     * Delete selected files (and folders)
     */
    suspend fun deleteSelectedFiles(categories: List<QuickScanParentWithChild>): Boolean = withContext(Dispatchers.IO) {
        try {
            val filesToDelete = mutableListOf<File>()
            
            categories.forEach { category ->
                category.children.forEach { child ->
                    if (child.isSelected) {
                        filesToDelete.add(File(child.filePath))
                    }
                }
            }

            if (filesToDelete.isEmpty()) return@withContext false

            var deletedCount = 0
            filesToDelete.forEach { file ->
                try {
                    if (file.exists()) {
                        if (file.isDirectory) {
                            // Delete folder recursively
                            if (deleteDirectory(file)) {
                                deletedCount++
                            }
                        } else {
                            // Delete file
                            if (file.delete()) {
                                deletedCount++
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Skip files/folders we can't delete
                }
            }

            // Clear cache after deletion
            clearCache()
            deletedCount > 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Helper to delete directory recursively
     */
    private fun deleteDirectory(directory: File): Boolean {
        if (directory.isDirectory) {
            directory.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    deleteDirectory(file)
                } else {
                    file.delete()
                }
            }
        }
        return directory.delete()
    }

    /**
     * Clear cache
     */
    fun clearCache() {
        cachedData = null
        lastCacheTime = 0L
    }

    /**
     * Check if cache is valid
     */
    private fun isCacheValid(): Boolean {
        return System.currentTimeMillis() - lastCacheTime < CACHE_DURATION
    }
}

