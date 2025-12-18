package com.example.phonecleaner.data.repository

import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.data.model.DuplicateImageGroup
import com.example.phonecleaner.data.model.DuplicateImageModel
import com.example.phonecleaner.utils.DirectoryScanner
import com.example.phonecleaner.utils.partialHash
import com.example.phonecleaner.utils.shouldSkip
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Universal repository for file scanning operations
 * Provides efficient file scanning with caching and optimized performance
 */
interface ScannerRepository {
    /**
     * Get all files from storage as a Flow
     */
    fun getAllFiles(showHidden: Boolean = false): Flow<File>
    
    /**
     * Get files filtered by type
     */
    suspend fun getFilesByType(fileType: FileType): List<File>
    
    /**
     * Get files with filters
     */
    suspend fun getFilteredFiles(
        fileType: FileType,
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL,
        showHidden: Boolean = false
    ): List<FileManagerModel>
    
    /**
     * Get duplicate images
     */
    suspend fun getDuplicateImages(
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ): List<DuplicateImageGroup>
    
    /**
     * Get file count by type using MediaStore (faster)
     */
    suspend fun getFileCountByType(fileType: FileType): Int
    
    /**
     * Get total size by type using MediaStore (faster)
     */
    suspend fun getTotalSizeByType(fileType: FileType): Long
    
    /**
     * Get largest files
     */
    suspend fun getLargestFiles(limit: Int? = null, minSizeMB: Long = 10): List<File>
    
    /**
     * Get empty folders
     */
    fun getEmptyFolders(showHidden: Boolean = false): Flow<File>
    /** Returns cached list of empty folders if available, else computes and caches. */
    suspend fun getEmptyFoldersCachedList(showHidden: Boolean = false): List<File>
    /** Preloads empty folders cache in background. */
    suspend fun preloadEmptyFoldersCache(showHidden: Boolean = false)
    
    /**
     * Clear cache
     */
    fun clearCache()
}

@Singleton
class ScannerRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ScannerRepository {
    
    // Cache for frequently accessed data
    private var cachedFilesByType: MutableMap<FileType, List<File>> = mutableMapOf()
    private var cachedFileCounts: MutableMap<FileType, Int> = mutableMapOf()
    private var cachedSizes: MutableMap<FileType, Long> = mutableMapOf()
    private var lastCacheTime: Long = 0L
    private val CACHE_DURATION = 5 * 60 * 1000L // 5 minutes
    
    private val trashDir: File? = 
        context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)?.let {
            File(it, "Trash")
        }
    
    @Suppress("DEPRECATION")
    private val rootStorage: File = Environment.getExternalStorageDirectory()

    private var cachedEmptyFolders: List<File>? = null
    private var emptyFoldersCacheTime: Long = 0L
    
    override fun getAllFiles(showHidden: Boolean): Flow<File> = flow {
        DirectoryScanner.scan(
            root = rootStorage,
            showHidden = showHidden,
            skipDir = { dir ->
                trashDir?.let { dir.absolutePath.startsWith(it.absolutePath) } ?: false ||
                dir.absolutePath.startsWith(File(rootStorage, "Android").absolutePath)
            },
            onLockedDir = null
        ) { file ->
            emit(file)
        }
    }
    
    override suspend fun getFilesByType(fileType: FileType): List<File> = withContext(Dispatchers.IO) {
        // Return cached if available and valid
        cachedFilesByType[fileType]?.let {
            if (isCacheValid()) return@withContext it
        }
        
        val extensions = when (fileType) {
            FileType.IMAGE -> listOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")
            FileType.VIDEO -> listOf("mp4", "3gp", "mkv", "avi", "mov", "wmv", "flv", "webm")
            FileType.AUDIO -> listOf("mp3", "wav", "aac", "ogg", "flac", "m4a", "wma")
            FileType.DOCUMENT -> listOf("pdf", "doc", "docx", "txt", "rtf", "xls", "xlsx", "ppt", "pptx")
            else -> emptyList()
        }
        
        if (extensions.isEmpty()) return@withContext emptyList()
        
        val files = mutableListOf<File>()
        val extSet = extensions.map { it.lowercase(Locale.ROOT) }.toSet()
        
        DirectoryScanner.scan(
            root = rootStorage,
            showHidden = false,
            skipDir = { dir ->
                trashDir?.let { dir.absolutePath.startsWith(it.absolutePath) } ?: false ||
                dir.absolutePath.startsWith(File(rootStorage, "Android").absolutePath)
            }
        ) { file ->
            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext in extSet) {
                files.add(file)
            }
        }
        
        cachedFilesByType[fileType] = files
        files
    }
    
    override suspend fun getFilteredFiles(
        fileType: FileType,
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly,
        showHidden: Boolean
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        // Use MediaStore for faster queries when possible
        when (fileType) {
            FileType.IMAGE -> scanImageFilesViaMediaStore(folderType, sortBy, showOnly)
            FileType.VIDEO -> scanVideoFilesViaMediaStore(folderType, sortBy, showOnly)
            FileType.AUDIO -> scanAudioFilesViaMediaStore(folderType, sortBy, showOnly)
            FileType.DOCUMENT -> scanDocumentFiles(folderType, sortBy, showOnly)
            else -> emptyList()
        }
    }
    
    override suspend fun getDuplicateImages(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<DuplicateImageGroup> = withContext(Dispatchers.IO) {
        val images = getFilteredFiles(FileType.IMAGE, folderType, sortBy, showOnly)
        
        if (images.isEmpty()) return@withContext emptyList()
        
        // Group by size first for faster processing
        val groupsBySize = mutableMapOf<Long, MutableList<FileManagerModel>>()
        images.forEach { image ->
            groupsBySize.getOrPut(image.fileSize) { mutableListOf() }.add(image)
        }
        
        // Only process groups with multiple files
        val candidates = groupsBySize.values.filter { it.size > 1 }
        if (candidates.isEmpty()) return@withContext emptyList()
        
        // Process in batches for memory efficiency
        val batchSize = 50
        val hashToImages = mutableMapOf<String, MutableList<DuplicateImageModel>>()
        
        candidates.forEach { group ->
            group.chunked(batchSize).forEach { batch ->
                coroutineScope {
                    val batchJobs = batch.map { imageFile ->
                        async {
                            try {
                                val file = File(imageFile.filePath)
                                if (!file.exists()) return@async null
                                
                                // Use partial hash for faster processing
                                val hash = file.partialHash()
                                if (hash != null) {
                                    DuplicateImageModel(
                                        filePath = imageFile.filePath,
                                        fileName = imageFile.fileName,
                                        fileSize = imageFile.fileSize,
                                        dateAdded = imageFile.dateAdded,
                                        lastModified = imageFile.lastModified,
                                        extension = imageFile.extension,
                                        folderType = imageFile.folderType,
                                        isSelected = false,
                                        md5Hash = hash
                                    )
                                } else null
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }
                    
                    batchJobs.forEach { job ->
                        job.await()?.let { duplicateImage ->
                            hashToImages.getOrPut(duplicateImage.md5Hash) { mutableListOf() }
                                .add(duplicateImage)
                        }
                    }
                }
            }
        }
        
        // Create groups for duplicates (only groups with more than 1 image)
        hashToImages
            .filter { it.value.size > 1 }
            .map { (hash, images) ->
                val sortedImages = images.sortedByDescending { it.dateAdded }
                DuplicateImageGroup(
                    groupId = hash,
                    images = sortedImages,
                    totalSize = sortedImages.sumOf { it.fileSize },
                    groupSize = sortedImages.size
                )
            }
            .sortedByDescending { it.totalSize }
    }
    
    override suspend fun getFileCountByType(fileType: FileType): Int = withContext(Dispatchers.IO) {
        // Return cached if available
        cachedFileCounts[fileType]?.let {
            if (isCacheValid()) return@withContext it
        }
        
        val uri = when (fileType) {
            FileType.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> return@withContext 0
        }
        
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val cursor = context.contentResolver.query(uri, projection, null, null, null)
        val count = cursor?.use { it.count } ?: 0
        cursor?.close()
        
        cachedFileCounts[fileType] = count
        count
    }
    
    override suspend fun getTotalSizeByType(fileType: FileType): Long = withContext(Dispatchers.IO) {
        // Return cached if available
        cachedSizes[fileType]?.let {
            if (isCacheValid()) return@withContext it
        }
        
        val uri = when (fileType) {
            FileType.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileType.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileType.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> return@withContext 0L
        }
        
        var totalSize = 0L
        val projection = arrayOf(MediaStore.MediaColumns.SIZE)
        val cursor = context.contentResolver.query(uri, projection, null, null, null)
        cursor?.use {
            val sizeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            while (it.moveToNext()) {
                totalSize += it.getLong(sizeColumn)
            }
        }
        
        cachedSizes[fileType] = totalSize
        totalSize
    }
    
    override suspend fun getLargestFiles(limit: Int?, minSizeMB: Long): List<File> = withContext(Dispatchers.IO) {
        val minSize = minSizeMB * 1024 * 1024 // Convert MB to bytes
        val sizeGroups = mutableMapOf<Long, MutableList<File>>()
        
        DirectoryScanner.scan(
            root = rootStorage,
            showHidden = false,
            skipDir = { dir ->
                trashDir?.let { dir.absolutePath.startsWith(it.absolutePath) } ?: false ||
                dir.absolutePath.startsWith(File(rootStorage, "Android").absolutePath)
            }
        ) { file ->
            if (file.length() >= minSize) {
                sizeGroups.getOrPut(file.length()) { mutableListOf() }.add(file)
            }
        }
        
        val largestFiles = sizeGroups.values.flatten()
            .sortedWith(compareByDescending<File> { it.length() })
        
        limit?.let { largestFiles.take(it) } ?: largestFiles
    }
    
    override fun getEmptyFolders(showHidden: Boolean): Flow<File> = flow {
        val stack: ArrayDeque<File> = ArrayDeque()
        stack.addFirst(rootStorage)
        
        while (stack.isNotEmpty()) {
            val dir = stack.removeFirst()
            
            if (dir.shouldSkip(showHidden) || 
                trashDir?.let { dir.absolutePath.startsWith(it.absolutePath) } == true ||
                dir.absolutePath.startsWith(File(rootStorage, "Android").absolutePath)) {
                continue
            }
            
            if (dir.isDirectory) {
                try {
                    val children = dir.listFiles()?.filterNot { it.shouldSkip(showHidden) }
                    if (children == null || children.isEmpty()) {
                        emit(dir)
                    } else {
                        children.filter { it.isDirectory }.forEach { stack.addLast(it) }
                    }
                } catch (e: Exception) {
                    // Skip directories we can't read
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun getEmptyFoldersCachedList(showHidden: Boolean): List<File> = withContext(Dispatchers.IO) {
        if (cachedEmptyFolders != null && System.currentTimeMillis() - emptyFoldersCacheTime < CACHE_DURATION) {
            return@withContext cachedEmptyFolders!!
        }
        val list = mutableListOf<File>()
        getEmptyFolders(showHidden).collect { folder -> list.add(folder) }
        cachedEmptyFolders = list
        emptyFoldersCacheTime = System.currentTimeMillis()
        list
    }

    override suspend fun preloadEmptyFoldersCache(showHidden: Boolean) {
        try {
            getEmptyFoldersCachedList(showHidden)
        } catch (_: Exception) { }
    }
    
    override fun clearCache() {
        cachedFilesByType.clear()
        cachedFileCounts.clear()
        cachedSizes.clear()
        lastCacheTime = 0L
        cachedEmptyFolders = null
        emptyFoldersCacheTime = 0L
    }
    
    private fun isCacheValid(): Boolean {
        return System.currentTimeMillis() - lastCacheTime < CACHE_DURATION
    }
    
    // Helper methods for MediaStore queries
    private suspend fun scanImageFilesViaMediaStore(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        scanMediaFiles(
            uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            fileType = FileType.IMAGE,
            folderType = folderType,
            sortBy = sortBy,
            showOnly = showOnly,
            bucketColumn = MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
    }
    
    private suspend fun scanVideoFilesViaMediaStore(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        scanMediaFiles(
            uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            fileType = FileType.VIDEO,
            folderType = folderType,
            sortBy = sortBy,
            showOnly = showOnly,
            bucketColumn = MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )
    }
    
    private suspend fun scanAudioFilesViaMediaStore(
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        scanMediaFiles(
            uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            fileType = FileType.AUDIO,
            folderType = folderType,
            sortBy = sortBy,
            showOnly = showOnly,
            bucketColumn = MediaStore.Audio.Media.ALBUM
        )
    }
    
    private suspend fun scanMediaFiles(
        uri: android.net.Uri,
        fileType: FileType,
        folderType: FolderType,
        sortBy: SortBy,
        showOnly: ShowOnly,
        bucketColumn: String
    ): List<FileManagerModel> = withContext(Dispatchers.IO) {
        val files = mutableListOf<FileManagerModel>()
        
        try {
            val projection = when (fileType) {
                FileType.IMAGE -> arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DATA,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.SIZE,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.DATE_MODIFIED,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME
                )
                FileType.VIDEO -> arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DATA,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_ADDED,
                    MediaStore.Video.Media.DATE_MODIFIED,
                    MediaStore.Video.Media.BUCKET_DISPLAY_NAME
                )
                FileType.AUDIO -> arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.SIZE,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DATE_MODIFIED,
                    MediaStore.Audio.Media.ALBUM
                )
                else -> return@withContext emptyList()
            }
            
            val selection = buildSelection(folderType, showOnly)
            val sortOrder = buildSortOrder(sortBy)
            
            val cursor = context.contentResolver.query(uri, projection, selection, null, sortOrder)
            
            cursor?.use {
                val dataColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val nameColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateAddedColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val dateModifiedColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val bucketIdx = it.getColumnIndexOrThrow(bucketColumn)
                
                while (it.moveToNext()) {
                    val filePath = it.getString(dataColumn) ?: continue
                    val file = File(filePath)
                    if (!file.exists()) continue
                    
                    val fileName = it.getString(nameColumn) ?: file.name
                    val fileSize = it.getLong(sizeColumn)
                    val dateAdded = it.getLong(dateAddedColumn) * 1000
                    val dateModified = it.getLong(dateModifiedColumn) * 1000
                    val bucketName = it.getString(bucketIdx) ?: "Unknown"
                    
                    files.add(
                        FileManagerModel(
                            filePath = filePath,
                            fileName = fileName,
                            fileParentName = bucketName,
                            fileType = fileType,
                            fileSize = fileSize,
                            dateAdded = dateAdded,
                            lastModified = dateModified,
                            extension = file.extension,
                            folderType = getFolderTypeFromPath(filePath),
                        )
                    )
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
        val extensions = listOf("pdf", "doc", "docx", "txt", "rtf", "xls", "xlsx", "ppt", "pptx")
        
        DirectoryScanner.scan(
            root = rootStorage,
            showHidden = false,
            skipDir = { dir ->
                trashDir?.let { dir.absolutePath.startsWith(it.absolutePath) } ?: false
            }
        ) { file ->
            val ext = file.extension.lowercase(Locale.ROOT)
            if (ext in extensions && shouldIncludeFile(file, folderType, showOnly)) {
                files.add(
                    FileManagerModel(
                        filePath = file.absolutePath,
                        fileName = file.name,
                        fileParentName = file.parentFile?.name ?: "Unknown",
                        fileType = FileType.DOCUMENT,
                        fileSize = file.length(),
                        dateAdded = file.lastModified(),
                        lastModified = file.lastModified(),
                        extension = ext,
                        folderType = getFolderTypeFromPath(file.absolutePath),
                    )
                )
            }
        }
        
        // Apply sorting
        when (sortBy) {
            SortBy.SIZE -> files.sortByDescending { it.fileSize }
            SortBy.NAME -> files.sortBy { it.fileName }
            SortBy.DATE -> files.sortByDescending { it.lastModified }
        }
        
        files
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
            FolderType.CAMERA -> if (!file.absolutePath.contains("Camera", ignoreCase = true)) return false
            FolderType.DOWNLOADS -> if (!file.absolutePath.contains("Download", ignoreCase = true)) return false
            FolderType.SCREENSHOTS -> if (!file.absolutePath.contains("Screenshot", ignoreCase = true)) return false
            else -> {}
        }
        
        when (showOnly) {
            ShowOnly.LARGE_FILES -> if (file.length() <= 20 * 1024 * 1024) return false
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
}

