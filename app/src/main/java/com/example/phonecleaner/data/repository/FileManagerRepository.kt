package com.example.phonecleaner.data.repository

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.phonecleaner.data.model.DuplicateImageGroup
import com.example.phonecleaner.data.model.FileManagerChartDataModel
import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.data.model.FileManagerSummaryModel
import com.example.phonecleaner.data.model.FileManagerCombinedData
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FilterBy
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import com.example.phonecleaner.utils.FileDeletionHelper
import com.example.phonecleaner.utils.FileDeletionResult

@Singleton
class FileManagerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scannerRepository: ScannerRepository
) {
    
    // Cache for frequently accessed data
    private var cachedChartData: FileManagerChartDataModel? = null
    private var cachedSummaryData: FileManagerSummaryModel? = null
    private var cachedCombinedData: FileManagerCombinedData? = null
    private var cachedThumbnails = mutableMapOf<FileType, List<String>>()
    private data class ListingKey(
        val fileType: FileType,
        val filterBy: FilterBy,
        val folderType: FolderType,
        val sortBy: SortBy,
        val showOnly: ShowOnly
    )
    private val cachedListings: MutableMap<ListingKey, List<FileManagerModel>> = mutableMapOf()
    private data class DuplicateKey(
        val folderType: FolderType,
        val sortBy: SortBy,
        val showOnly: ShowOnly
    )
    private val cachedDuplicateGroups: MutableMap<DuplicateKey, List<DuplicateImageGroup>> = mutableMapOf()
    private var cachedEmptyFoldersList: List<File>? = null
    private var lastHeavyCacheTime: Long = 0L
    
    // Cache expiration time (5 minutes)
    private var lastCacheTime = 0L
    private val CACHE_DURATION = 5 * 60 * 1000L

    /**
     * Optimized method to fetch both chart and summary data in a single parallel request
     * This reduces loading time by fetching all data concurrently instead of sequentially
     */
    suspend fun getFileManagerData(): FileManagerCombinedData = withContext(Dispatchers.IO) {
        // Return cached data if still valid
        if (cachedCombinedData != null && isCacheValid()) {
            return@withContext cachedCombinedData!!
        }
        
        // Fetch all sizes and counts in parallel for maximum performance
        val videoSizeDeferred = async { scannerRepository.getTotalSizeByType(FileType.VIDEO) }
        val imageSizeDeferred = async { scannerRepository.getTotalSizeByType(FileType.IMAGE) }
        val audioSizeDeferred = async { scannerRepository.getTotalSizeByType(FileType.AUDIO) }
        
        val videoCountDeferred = async { scannerRepository.getFileCountByType(FileType.VIDEO) }
        val imageCountDeferred = async { scannerRepository.getFileCountByType(FileType.IMAGE) }
        val audioCountDeferred = async { scannerRepository.getFileCountByType(FileType.AUDIO) }
//        val documentCountDeferred = async { getDocumentFileCount() }
        
        // Wait for all parallel operations to complete
        val videoFilesSize = videoSizeDeferred.await()
        val imageFilesSize = imageSizeDeferred.await()
        val audioFilesSize = audioSizeDeferred.await()
        val combinedTotalSize = videoFilesSize + imageFilesSize + audioFilesSize
        
        val videoCount = videoCountDeferred.await()
        val imageCount = imageCountDeferred.await()
        val audioCount = audioCountDeferred.await()
//        val documentCount = documentCountDeferred.await()
        val totalFiles = videoCount + imageCount + audioCount /*+ documentCount*/
        
        // Create chart data
        val chartData = FileManagerChartDataModel(
            videoFilesSize = videoFilesSize,
            imageFilesSize = imageFilesSize,
            audioFilesSize = audioFilesSize,
            combinedTotalSize = combinedTotalSize
        )
        
        // Create summary data
        val summaryData = FileManagerSummaryModel(
            totalFiles = totalFiles,
            totalSize = combinedTotalSize,
            videoFilesCount = videoCount,
            imageFilesCount = imageCount,
            audioFilesCount = audioCount,
            documentFilesCount = 0
        )
        
        // Create combined data
        val combinedData = FileManagerCombinedData(
            chartData = chartData,
            summaryData = summaryData
        )
        
        // Cache all results
        cachedChartData = chartData
        cachedSummaryData = summaryData
        cachedCombinedData = combinedData
        lastCacheTime = System.currentTimeMillis()
        
        combinedData
    }

    suspend fun getFileManagerChartData(): FileManagerChartDataModel = withContext(Dispatchers.IO) {
        // Return cached data if still valid
        if (cachedChartData != null && isCacheValid()) {
            return@withContext cachedChartData!!
        }
        
        // If combined data is available, use it
        if (cachedCombinedData != null && isCacheValid()) {
            return@withContext cachedCombinedData!!.chartData
        }
        
        // Otherwise, fetch combined data (more efficient)
        val combinedData = getFileManagerData()
        combinedData.chartData
    }

    suspend fun getFileManagerSummaryData(): FileManagerSummaryModel = withContext(Dispatchers.IO) {
        // Return cached data if still valid
        if (cachedSummaryData != null && isCacheValid()) {
            return@withContext cachedSummaryData!!
        }
        
        // If combined data is available, use it
        if (cachedCombinedData != null && isCacheValid()) {
            return@withContext cachedCombinedData!!.summaryData
        }
        
        // Otherwise, fetch combined data (more efficient)
        val combinedData = getFileManagerData()
        combinedData.summaryData
    }



    suspend fun getFileListingData(
        fileType: FileType,
        filterBy: FilterBy,
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val key = ListingKey(fileType, filterBy, folderType, sortBy, showOnly)
        cachedListings[key]?.let { cached ->
            if (isCacheValid()) {
                // Filter out any files that may have been deleted since caching
                val filtered = cached.filter { kotlin.runCatching { File(it.filePath).exists() }.getOrDefault(false) }
                if (filtered.size != cached.size) cachedListings[key] = filtered
                return@withContext filtered
            }
        }

        val files = mutableListOf<FileManagerModel>()

        when (fileType) {
            FileType.VIDEO -> files.addAll(scannerRepository.getFilteredFiles(FileType.VIDEO, folderType, sortBy, showOnly))
            FileType.IMAGE -> files.addAll(scannerRepository.getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly))
            FileType.AUDIO -> files.addAll(scannerRepository.getFilteredFiles(FileType.AUDIO, folderType, sortBy, showOnly))
            FileType.DOCUMENT -> files.addAll(scannerRepository.getFilteredFiles(FileType.DOCUMENT, folderType, sortBy, showOnly))
            FileType.ALL_FILES -> {
                files.addAll(scannerRepository.getFilteredFiles(FileType.VIDEO, folderType, sortBy, showOnly))
                files.addAll(scannerRepository.getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly))
                files.addAll(scannerRepository.getFilteredFiles(FileType.AUDIO, folderType, sortBy, showOnly))
                files.addAll(scannerRepository.getFilteredFiles(FileType.DOCUMENT, folderType, sortBy, showOnly))
            }

            FileType.DUPLICATE_IMAGES -> {
                // Use ScannerRepository for duplicate detection
                val duplicateGroups = scannerRepository.getDuplicateImages(folderType, sortBy, showOnly)
                val allDuplicateFiles = duplicateGroups.flatMap { group ->
                    group.images.map { duplicateImage ->
                        FileManagerModel(
                            filePath = duplicateImage.filePath,
                            fileName = duplicateImage.fileName,
                            fileParentName = "Duplicate Group",
                            fileType = FileType.IMAGE,
                            fileSize = duplicateImage.fileSize,
                            dateAdded = duplicateImage.dateAdded,
                            lastModified = duplicateImage.lastModified,
                            extension = duplicateImage.extension,
                            folderType = duplicateImage.folderType,
                        )
                    }
                }
                files.addAll(allDuplicateFiles)
            }

            FileType.SIMILAR_IMAGES -> files.addAll(scannerRepository.getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly))
            FileType.BLUR_IMAGES -> files.addAll(scannerRepository.getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly))
            FileType.OLD_FILES -> files.addAll(scannerRepository.getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly))
        }

        // Cache and return
        cachedListings[key] = files
        files
    }

    private suspend fun scanFilesByType(uri: android.net.Uri): Long = withContext(Dispatchers.IO) {
        var totalSize = 0L
        try {
            val projection = arrayOf(MediaStore.MediaColumns.SIZE)
            val cursor = context.contentResolver.query(uri, projection, null, null, null)
            cursor?.use {
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                while (it.moveToNext()) {
                    totalSize += it.getLong(sizeColumn)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        totalSize
    }

    private suspend fun getFileCountByType(uri: android.net.Uri): Int =
        withContext(Dispatchers.IO) {
            var count = 0
            try {
                val projection = arrayOf(MediaStore.MediaColumns._ID)
                val cursor = context.contentResolver.query(uri, projection, null, null, null)
                cursor?.use {
                    count = it.count
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            count
        }

    private suspend fun getDocumentFileCount(): Int = withContext(Dispatchers.IO) {
        var count = 0
        try {
            val externalStorage = Environment.getExternalStorageDirectory()
            count += countFilesInDirectory(
                externalStorage,
                listOf("pdf", "doc", "docx", "txt", "rtf")
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
        count
    }

    private suspend fun scanVideoFiles(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileManagerModel>()
        try {
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME
            )

            val selection = buildSelection(folderType, showOnly)
            val sortOrder = buildSortOrder(sortBy)

            val cursor = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateAddedColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dateModifiedColumn =
                    it.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val bucketColumn =
                    it.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (it.moveToNext()) {
                    val filePath = it.getString(dataColumn)
                    val fileName = it.getString(nameColumn)
                    val fileSize = it.getLong(sizeColumn)
                    val dateAdded = it.getLong(dateAddedColumn) * 1000 // Convert to milliseconds
                    val dateModified = it.getLong(dateModifiedColumn) * 1000
                    val bucketName = it.getString(bucketColumn) ?: "Unknown"

                    val file = File(filePath)
                    if (file.exists()) {
                        files.add(
                            FileManagerModel(
                                filePath = filePath,
                                fileName = fileName,
                                fileParentName = bucketName,
                                fileType = FileType.VIDEO,
                                fileSize = fileSize,
                                dateAdded = dateAdded,
                                lastModified = dateModified,
                                extension = file.extension,
                                folderType = getFolderTypeFromPath(filePath),
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        files
    }

    private suspend fun scanImageFiles(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly,
        filterBy: FilterBy
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileManagerModel>()
        try {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            )

            val selection = buildSelection(folderType, showOnly)
            val sortOrder = buildSortOrder(sortBy)

            val cursor = context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateAddedColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val dateModifiedColumn =
                    it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val bucketColumn =
                    it.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

                while (it.moveToNext()) {
                    val filePath = it.getString(dataColumn)
                    val fileName = it.getString(nameColumn)
                    val fileSize = it.getLong(sizeColumn)
                    val dateAdded = it.getLong(dateAddedColumn) * 1000
                    val dateModified = it.getLong(dateModifiedColumn) * 1000
                    val bucketName = it.getString(bucketColumn) ?: "Unknown"

                    val file = File(filePath)
                    if (file.exists()) {
                        files.add(
                            FileManagerModel(
                                filePath = filePath,
                                fileName = fileName,
                                fileParentName = bucketName,
                                fileType = FileType.IMAGE,
                                fileSize = fileSize,
                                dateAdded = dateAdded,
                                lastModified = dateModified,
                                extension = file.extension,
                                folderType = getFolderTypeFromPath(filePath),
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        files
    }

    private suspend fun scanAudioFiles(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileManagerModel>()
        try {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.ALBUM
            )

            val selection = buildSelection(folderType, showOnly)
            val sortOrder = buildSortOrder(sortBy)

            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateAddedColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedColumn =
                    it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val albumColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)

                while (it.moveToNext()) {
                    val filePath = it.getString(dataColumn)
                    val fileName = it.getString(nameColumn)
                    val fileSize = it.getLong(sizeColumn)
                    val dateAdded = it.getLong(dateAddedColumn) * 1000
                    val dateModified = it.getLong(dateModifiedColumn) * 1000
                    val albumName = it.getString(albumColumn) ?: "Unknown"

                    val file = File(filePath)
                    if (file.exists()) {
                        files.add(
                            FileManagerModel(
                                filePath = filePath,
                                fileName = fileName,
                                fileParentName = albumName,
                                fileType = FileType.AUDIO,
                                fileSize = fileSize,
                                dateAdded = dateAdded,
                                lastModified = dateModified,
                                extension = file.extension,
                                folderType = getFolderTypeFromPath(filePath),
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        files
    }

    private suspend fun scanDocumentFiles(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileManagerModel>()
        try {
            val externalStorage = Environment.getExternalStorageDirectory()
            val documentExtensions =
                listOf("pdf", "doc", "docx", "txt", "rtf", "xls", "xlsx", "ppt", "pptx")

            scanDirectoryForDocuments(
                externalStorage,
                files,
                documentExtensions,
                folderType,
                showOnly
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
        files
    }

    private fun scanDirectoryForDocuments(
        directory: File,
        files: MutableList<FileManagerModel>,
        extensions: List<String>,
        folderType: FolderType,
        showOnly: ShowOnly
    ) {
        try {
            directory.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    scanDirectoryForDocuments(file, files, extensions, folderType, showOnly)
                } else {
                    val extension = file.extension.lowercase()
                    if (extensions.contains(extension)) {
                        if (shouldIncludeFile(file, folderType, showOnly)) {
                            files.add(
                                FileManagerModel(
                                    filePath = file.absolutePath,
                                    fileName = file.name,
                                    fileParentName = file.parentFile?.name ?: "Unknown",
                                    fileType = FileType.DOCUMENT,
                                    fileSize = file.length(),
                                    dateAdded = file.lastModified(),
                                    lastModified = file.lastModified(),
                                    extension = extension,
                                    folderType = getFolderTypeFromPath(file.absolutePath),
                                )
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Scans for duplicate images by computing MD5 hashes and grouping identical files
     * Delegates to ScannerRepository for optimized scanning
     */
    suspend fun scanDuplicateImages(
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ): List<DuplicateImageGroup> = withContext(Dispatchers.IO) {
        val key = DuplicateKey(folderType, sortBy, showOnly)
        cachedDuplicateGroups[key]?.let { cached ->
            if (isCacheValid()) {
                // Filter out images that no longer exist
                val filteredGroups = cached.map { group ->
                    val filteredImages = group.images.filter { kotlin.runCatching { File(it.filePath).exists() }.getOrDefault(false) }
                    group.copy(images = filteredImages, totalSize = filteredImages.sumOf { it.fileSize }, groupSize = filteredImages.size)
                }.filter { it.groupSize > 1 }
                if (filteredGroups.size != cached.size) cachedDuplicateGroups[key] = filteredGroups
                return@withContext filteredGroups
            }
        }

        Log.d("FileManagerRepository", "Starting duplicate image scan...")
        return@withContext try {
            val duplicateGroups = scannerRepository.getDuplicateImages(folderType, sortBy, showOnly)
            Log.d("FileManagerRepository", "Found ${duplicateGroups.size} duplicate groups")
            cachedDuplicateGroups[key] = duplicateGroups
            lastHeavyCacheTime = System.currentTimeMillis()
            duplicateGroups
        } catch (e: Exception) {
            Log.e("FileManagerRepository", "Error scanning duplicate images", e)
            emptyList()
        }
    }

    suspend fun getEmptyFoldersCached(showHidden: Boolean = false): List<File> = withContext(Dispatchers.IO) {
        if (cachedEmptyFoldersList != null && System.currentTimeMillis() - lastHeavyCacheTime < CACHE_DURATION) {
            return@withContext cachedEmptyFoldersList!!
        }
        val list = scannerRepository.getEmptyFoldersCachedList(showHidden)
        cachedEmptyFoldersList = list
        lastHeavyCacheTime = System.currentTimeMillis()
        list
    }

    suspend fun preloadHeavyCaches() = withContext(Dispatchers.IO) {
        try {
            val dup = async { scanDuplicateImages() }
            val empties = async { getEmptyFoldersCached(false) }
            dup.await(); empties.await()
        } catch (_: Exception) { }
    }
    
    /**
     * Computes MD5 hash of a file for duplicate detection
     * Uses FileInputStream for efficient reading of large files
     */
    private suspend fun computeMD5Hash(filePath: String): String? = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            if (!file.exists() || !file.canRead()) {
                return@withContext null
            }
            
            val digest = MessageDigest.getInstance("MD5")
            val buffer = ByteArray(8192) // 8KB buffer for efficient reading
            
            FileInputStream(file).use { inputStream ->
                var bytesRead: Int
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }
            
            // Convert digest to hex string
            val hashBytes = digest.digest()
            val hexString = StringBuilder()
            for (byte in hashBytes) {
                val hex = Integer.toHexString(0xff and byte.toInt())
                if (hex.length == 1) {
                    hexString.append('0')
                }
                hexString.append(hex)
            }
            
            hexString.toString()
            
        } catch (e: Exception) {
            Log.w("FileManagerRepository", "Failed to compute MD5 for: $filePath", e)
            null
        }
    }

    private suspend fun scanSimilarImages(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        // This would require image similarity detection - simplified for now
        scanImageFiles(folderType, sortBy, showOnly, FilterBy.ALL)
    }

    private suspend fun scanBlurImages(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        // This would require blur detection - simplified for now
        scanImageFiles(folderType, sortBy, showOnly, FilterBy.ALL)
    }

    private fun buildSelection(folderType: FolderType, showOnly: ShowOnly): String? {
        val conditions = mutableListOf<String>()

        when (folderType) {
            FolderType.CAMERA -> conditions.add("${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} LIKE '%Camera%'")
            FolderType.DOWNLOADS -> conditions.add("${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} LIKE '%Download%'")
            FolderType.SCREENSHOTS -> conditions.add("${MediaStore.MediaColumns.BUCKET_DISPLAY_NAME} LIKE '%Screenshot%'")
            else -> {}
        }

        when (showOnly) {
            ShowOnly.LARGE_FILES -> conditions.add("${MediaStore.MediaColumns.SIZE} > 20971520") // > 20MB
            ShowOnly.OLD_FILES -> {
                val oneMonthAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
                conditions.add("${MediaStore.MediaColumns.DATE_ADDED} < ${oneMonthAgo / 1000}")
            }

            else -> {}
        }

        return if (conditions.isNotEmpty()) conditions.joinToString(" AND ") else null
    }

    private fun buildSortOrder(sortBy: SortBy): String {
        return when (sortBy) {
            SortBy.SIZE -> "${MediaStore.MediaColumns.SIZE} DESC"
            SortBy.NAME -> "${MediaStore.MediaColumns.DISPLAY_NAME} ASC"
            SortBy.DATE -> "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        }
    }

    private fun shouldIncludeFile(file: File, folderType: FolderType, showOnly: ShowOnly): Boolean {
        when (folderType) {
            FolderType.CAMERA -> if (!file.absolutePath.contains(
                    "Camera",
                    ignoreCase = true
                )
            ) return false

            FolderType.DOWNLOADS -> if (!file.absolutePath.contains(
                    "Download",
                    ignoreCase = true
                )
            ) return false

            FolderType.SCREENSHOTS -> if (!file.absolutePath.contains(
                    "Screenshot",
                    ignoreCase = true
                )
            ) return false

            else -> {}
        }

        when (showOnly) {
            ShowOnly.LARGE_FILES -> if (file.length() <= 20 * 1024 * 1024) return false // <= 20MB
            ShowOnly.OLD_FILES -> {
                val oneMonthAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
                if (file.lastModified() >= oneMonthAgo) return false
            }

            else -> {}
        }

        return true
    }

    private fun getFolderTypeFromPath(filePath: String): FolderType {
        return when {
            filePath.contains("Camera", ignoreCase = true) -> FolderType.CAMERA
            filePath.contains("Download", ignoreCase = true) -> FolderType.DOWNLOADS
            filePath.contains("Screenshot", ignoreCase = true) -> FolderType.SCREENSHOTS
            else -> FolderType.OTHER
        }
    }

    private fun scanDirectoryForThumbnails(
        directory: File,
        paths: MutableList<String>,
        extensions: List<String>,
        limit: Int
    ) {
        if (paths.size >= limit) return

        try {
            directory.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    scanDirectoryForThumbnails(file, paths, extensions, limit)
                } else {
                    val extension = file.extension.lowercase()
                    if (extensions.contains(extension) && paths.size < limit) {
                        paths.add(file.absolutePath)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getThumbnailPaths(fileType: FileType, limit: Int): List<String> =
        withContext(Dispatchers.IO) {
            // Return cached data if available, filtering out deleted entries
            cachedThumbnails[fileType]?.let { cached ->
                val filtered = cached.filter { kotlin.runCatching { File(it).exists() }.getOrDefault(false) }
                if (filtered.size != cached.size) cachedThumbnails[fileType] = filtered
                return@withContext filtered
            }
            
            val thumbnailPaths = mutableListOf<String>()

            try {
                when (fileType) {
                    FileType.VIDEO -> {
                        val projection = arrayOf(MediaStore.Video.Media.DATA)
                        val cursor = context.contentResolver.query(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            projection,
                            null,
                            null,
                            "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
                        )
                        cursor?.use {
                            val dataColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                            var count = 0
                            while (it.moveToNext() && count < limit) {
                                val filePath = it.getString(dataColumn)
                                if (filePath != null) {
                                    thumbnailPaths.add(filePath)
                                    count++
                                }
                            }
                        }
                    }

                    FileType.IMAGE -> {
                        val projection = arrayOf(MediaStore.Images.Media.DATA)
                        val cursor = context.contentResolver.query(
                            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            projection,
                            null,
                            null,
                            "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
                        )
                        cursor?.use {
                            val dataColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                            var count = 0
                            while (it.moveToNext() && count < limit) {
                                val filePath = it.getString(dataColumn)
                                if (filePath != null) {
                                    thumbnailPaths.add(filePath)
                                    count++
                                }
                            }
                        }
                    }

                    FileType.AUDIO -> {
                        val projection = arrayOf(MediaStore.Audio.Media.DATA)
                        val cursor = context.contentResolver.query(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            projection,
                            null,
                            null,
                            "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
                        )
                        cursor?.use {
                            val dataColumn = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                            var count = 0
                            while (it.moveToNext() && count < limit) {
                                val filePath = it.getString(dataColumn)
                                if (filePath != null) {
                                    thumbnailPaths.add(filePath)
                                    count++
                                }
                            }
                        }
                    }

                    FileType.DOCUMENT -> {
                        val externalStorage = Environment.getExternalStorageDirectory()
                        scanDirectoryForThumbnails(
                            externalStorage,
                            thumbnailPaths,
                            listOf("pdf", "doc", "docx", "txt", "rtf"),
                            limit
                        )
                    }

                    else -> {
                        // For other types, return empty list
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // Cache the result
            cachedThumbnails[fileType] = thumbnailPaths
            
            thumbnailPaths
        }

    private fun isCacheValid(): Boolean {
        return System.currentTimeMillis() - lastCacheTime < CACHE_DURATION
    }
    
    fun clearCache() {
        cachedChartData = null
        cachedSummaryData = null
        cachedCombinedData = null
        cachedThumbnails.clear()
        cachedListings.clear()
        cachedDuplicateGroups.clear()
        cachedEmptyFoldersList = null
        lastCacheTime = 0L
        lastHeavyCacheTime = 0L
        scannerRepository.clearCache()
    }

    private fun countFilesInDirectory(directory: File, extensions: List<String>): Int {
        var count = 0
        try {
            directory.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    count += countFilesInDirectory(file, extensions)
                } else {
                    val extension = file.extension.lowercase()
                    if (extensions.contains(extension)) {
                        count++
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return count
    }

    /**
     * Delete files by absolute paths using FileDeletionHelper and ContentResolver
     */
    suspend fun deleteFilesByPaths(paths: Collection<String>): List<FileDeletionResult> = withContext(Dispatchers.IO) {
        val files = paths.map { File(it) }
        val result = FileDeletionHelper.deleteFiles(files, context.contentResolver)

        // Targeted cache invalidation so deleted entries don't reappear
        try {
            // Remove from listing caches
            val toRemove = paths.toSet()
            val updatedListings = mutableMapOf<ListingKey, List<FileManagerModel>>()
            cachedListings.forEach { (k, v) ->
                val filtered = v.filter { it.filePath !in toRemove }
                updatedListings[k] = filtered
            }
            cachedListings.clear()
            cachedListings.putAll(updatedListings)

            // Remove from thumbnails cache
            val updatedThumbs = mutableMapOf<FileType, List<String>>()
            cachedThumbnails.forEach { (k, v) ->
                val filtered = v.filter { it !in toRemove }
                updatedThumbs[k] = filtered
            }
            cachedThumbnails.clear()
            cachedThumbnails.putAll(updatedThumbs)

            // Remove from duplicate groups cache
            val updatedDup = mutableMapOf<DuplicateKey, List<DuplicateImageGroup>>()
            cachedDuplicateGroups.forEach { (k, v) ->
                val groups = v.map { g ->
                    val imgs = g.images.filter { it.filePath !in toRemove }
                    g.copy(images = imgs, totalSize = imgs.sumOf { it.fileSize }, groupSize = imgs.size)
                }.filter { it.groupSize > 1 }
                updatedDup[k] = groups
            }
            cachedDuplicateGroups.clear()
            cachedDuplicateGroups.putAll(updatedDup)

            // Invalidate summaries/charts so they recompute on next access
            cachedCombinedData = null
            cachedChartData = null
            cachedSummaryData = null
            lastCacheTime = 0L
            lastHeavyCacheTime = 0L
        } catch (_: Exception) { }

        result
    }
}
