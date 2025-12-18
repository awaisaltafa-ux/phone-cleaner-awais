package com.example.phonecleaner.domain.usecase

import com.example.phonecleaner.data.model.ImageGroup
import com.example.phonecleaner.data.repository.ImageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FindSimilarImagesUseCase @Inject constructor(
    private val imageRepository: ImageRepository
) {
    // Cache for image groups to avoid recomputing
    private var cachedImageGroups: List<ImageGroup>? = null
    private var lastFetchTime: Long = 0L
    private val cacheDuration = 10 * 60 * 1000L // 10 minutes cache
    
    suspend operator fun invoke(): Result<List<ImageGroup>> = withContext(Dispatchers.IO) {
        try {
            // Return cached result if available and still valid
            val now = System.currentTimeMillis()
            cachedImageGroups?.let {
                if (now - lastFetchTime < cacheDuration) {
                    return@withContext Result.success(it)
                }
            }
            
            val imageGroups = imageRepository.findSimilarImages()
            cachedImageGroups = imageGroups
            lastFetchTime = now
            Result.success(imageGroups)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun invalidateCache() {
        cachedImageGroups = null
        lastFetchTime = 0L
    }
    
    suspend fun getTotalImageCount(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val count = imageRepository.getTotalImageCount()
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getTotalStorageUsed(): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val storage = imageRepository.getTotalStorageUsed()
            Result.success(storage)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun deleteSelectedImages(imageIds: List<Long>): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val success = imageRepository.deleteImages(imageIds)
            Result.success(success)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}


