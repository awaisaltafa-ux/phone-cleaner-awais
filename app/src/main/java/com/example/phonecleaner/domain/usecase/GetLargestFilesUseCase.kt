package com.example.phonecleaner.domain.usecase

import com.example.phonecleaner.data.repository.ScannerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Use case for getting largest files with caching
 * Similar to the sample project pattern
 */
class GetLargestFilesUseCase @Inject constructor(
    private val repository: ScannerRepository
) {
    private var cache: List<File>? = null
    private var lastFetch: Long = 0L
    private val cacheDuration = 5 * 60 * 1000L // 5 minutes
    
    suspend operator fun invoke(limit: Int? = null, minSizeMB: Long = 10): Result<List<File>> = 
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            
            // Return cached data if still valid
            cache?.let {
                if (now - lastFetch < cacheDuration) {
                    val data = limit?.let { cachedLimit -> it.take(cachedLimit) } ?: it
                    return@withContext Result.success(data)
                }
            }
            
            try {
                val files = repository.getLargestFiles(limit = null, minSizeMB = minSizeMB)
                cache = files
                lastFetch = now
                val data = limit?.let { files.take(it) } ?: files
                Result.success(data)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    
    fun invalidateCache() {
        cache = null
        lastFetch = 0L
    }
}

