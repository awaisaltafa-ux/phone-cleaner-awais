package com.example.phonecleaner.domain.usecase

import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.data.repository.ScannerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Use case for getting filtered files
 * Provides caching and optimized file retrieval
 */
class GetFilteredFilesUseCase @Inject constructor(
    private val repository: ScannerRepository
) {
    private val cache = mutableMapOf<String, List<FileManagerModel>>()
    private var lastCacheTime = 0L
    private val cacheDuration = 5 * 60 * 1000L // 5 minutes
    
    suspend operator fun invoke(
        fileType: FileType,
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL,
        showHidden: Boolean = false
    ): Result<List<FileManagerModel>> = withContext(Dispatchers.IO) {
        val cacheKey = "${fileType}_${folderType}_${sortBy}_${showOnly}_$showHidden"
        val now = System.currentTimeMillis()
        
        // Return cached data if still valid
        cache[cacheKey]?.let {
            if (now - lastCacheTime < cacheDuration) {
                return@withContext Result.success(it)
            }
        }
        
        try {
            val files = repository.getFilteredFiles(fileType, folderType, sortBy, showOnly, showHidden)
            cache[cacheKey] = files
            lastCacheTime = now
            Result.success(files)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun clearCache() {
        cache.clear()
        lastCacheTime = 0L
    }
}

