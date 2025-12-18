package com.example.phonecleaner.domain.usecase

import com.example.phonecleaner.data.model.DuplicateImageGroup
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.data.repository.ScannerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Use case for getting duplicate images with caching
 * Reduces redundant scans and improves performance
 */
class GetDuplicatesUseCase @Inject constructor(
    private val repository: ScannerRepository
) {
    private var cache: List<DuplicateImageGroup>? = null
    private var lastFetch: Long = 0L
    private val cacheDuration = 5 * 60 * 1000L // 5 minutes
    
    suspend operator fun invoke(
        folderType: FolderType = FolderType.ALL_FOLDER,
        sortBy: SortBy = SortBy.SIZE,
        showOnly: ShowOnly = ShowOnly.ALL
    ): Result<List<DuplicateImageGroup>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        
        // Return cached data if still valid
        cache?.let {
            if (now - lastFetch < cacheDuration) {
                return@withContext Result.success(it)
            }
        }
        
        try {
            val duplicates = repository.getDuplicateImages(folderType, sortBy, showOnly)
            cache = duplicates
            lastFetch = now
            Result.success(duplicates)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun invalidateCache() {
        cache = null
        lastFetch = 0L
    }
}

