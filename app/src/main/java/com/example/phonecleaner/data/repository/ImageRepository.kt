package com.example.phonecleaner.data.repository

import android.content.Context
import android.provider.MediaStore
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.data.model.ImageGroup
import com.example.phonecleaner.utils.ImageHashUtil
import com.example.phonecleaner.data.repository.ScannerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageRepository @Inject constructor(
    private val context: Context,
    private val scannerRepository: ScannerRepository
) {
    
    /**
     * Fetch all images from MediaStore
     */
    suspend fun getAllImages(): List<ImageMetaData> = withContext(Dispatchers.IO) {
        val images = mutableListOf<ImageMetaData>()
        
        try {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.Images.Media.DATA
            )
            
            val selection = "${MediaStore.Images.Media.SIZE} > 0"
            val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC"
            
            val cursor = context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )
            
            cursor?.use {
                if (cursor.moveToFirst()) {
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                    val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                    val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                    val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                    val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                    
                    do {
                        try {
                            val id = cursor.getLong(idColumn)
                            val name = cursor.getString(nameColumn)
                            val dateTaken = cursor.getLong(dateColumn)
                            val size = cursor.getLong(sizeColumn)
                            val width = cursor.getInt(widthColumn)
                            val height = cursor.getInt(heightColumn)
                            val path = cursor.getString(dataColumn)
                            
                            val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI.buildUpon()
                                .appendPath(id.toString())
                                .build()
                                .toString()
                            
                            println("ImageRepository: Image URI: $uri, Path: $path, Name: $name")
                            
                            images.add(
                                ImageMetaData(
                                    id = id,
                                    name = name,
                                    dateTaken = dateTaken,
                                    size = size,
                                    width = width,
                                    height = height,
                                    path = path,
                                    uri = uri
                                )
                            )
                        } catch (e: Exception) {
                            println("ImageRepository: Error reading cursor data: ${e.message}")
                        }
                    } while (cursor.moveToNext())
                } else {
                    println("ImageRepository: Cursor is empty")
                }
            } ?: println("ImageRepository: Query returned null cursor")
            
            println("ImageRepository: Successfully fetched ${images.size} images")
        } catch (e: Exception) {
            println("ImageRepository: Error in getAllImages: ${e.message}")
            e.printStackTrace()
        }
        
        return@withContext images
    }
    
    /**
     * Find similar images and group them
     * OPTIMIZED: Limits processing to first 1000 images for faster results
     */
    suspend fun findSimilarImages(): List<ImageGroup> = withContext(Dispatchers.IO) {
        try {
            println("ImageRepository: Starting to find similar images...")
            val allImages = getAllImages()
            println("ImageRepository: Retrieved ${allImages.size} images from MediaStore")
            
            if (allImages.isEmpty()) {
                println("ImageRepository: No images found in device")
                return@withContext emptyList()
            }
            
            // OPTIMIZATION: Limit to most recent 1000 images for faster processing
            // Users can refresh to process more if needed
            val imagesToProcess = if (allImages.size > 1000) {
                println("ImageRepository: Limiting to first 1000 images for faster processing")
                allImages.take(1000)
            } else {
                allImages
            }
            
            val similarGroups = ImageHashUtil.groupSimilarImages(context, imagesToProcess)
            println("ImageRepository: Found ${similarGroups.size} similar groups")
            
            val imageGroups = mutableListOf<ImageGroup>()
            var setId = 1
            
            for (group in similarGroups) {
                val totalSize = group.sumOf { it.size }
                imageGroups.add(
                    ImageGroup(
                        setId = setId++,
                        images = group,
                        totalSize = totalSize
                    )
                )
            }
            
            println("ImageRepository: Returning ${imageGroups.size} image groups")
            return@withContext imageGroups
        } catch (e: Exception) {
            println("ImageRepository: Error in findSimilarImages: ${e.message}")
            e.printStackTrace()
            throw e
        }
    }
    
    /**
     * Delete selected images
     */
    suspend fun deleteImages(imageIds: List<Long>): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val whereClause = "${MediaStore.Images.Media._ID} IN (${imageIds.joinToString(",")})"
            
            val deletedRows = context.contentResolver.delete(uri, whereClause, null)
            return@withContext deletedRows > 0
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }
    
    /**
     * Get total storage used by all images
     * Uses ScannerRepository for faster query via MediaStore
     */
    suspend fun getTotalStorageUsed(): Long = withContext(Dispatchers.IO) {
        // Use ScannerRepository for faster query
        scannerRepository.getTotalSizeByType(com.example.phonecleaner.data.model.FileType.IMAGE)
    }
    
    /**
     * Get total count of images
     * Uses ScannerRepository for faster query via MediaStore
     */
    suspend fun getTotalImageCount(): Int = withContext(Dispatchers.IO) {
        // Use ScannerRepository for faster query
        scannerRepository.getFileCountByType(com.example.phonecleaner.data.model.FileType.IMAGE)
    }
}


