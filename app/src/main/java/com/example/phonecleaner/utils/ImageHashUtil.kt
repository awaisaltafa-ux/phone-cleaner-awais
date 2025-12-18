package com.example.phonecleaner.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.abs

object ImageHashUtil {
    
    /**
     * Generate a perceptual hash for an image
     * OPTIMIZED: Uses smaller sample size and inJustDecodeBounds for faster loading
     */
    suspend fun generatePerceptualHash(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            // OPTIMIZATION: Load bitmap with lower quality sample for hashing
            val options = BitmapFactory.Options().apply {
                inSampleSize = 8 // Downsample by 8x for faster processing
                inJustDecodeBounds = false
            }
            
            val bitmap = try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
                val bmp = BitmapFactory.decodeStream(inputStream, null, options)
                inputStream.close()
                bmp
            } catch (e: Exception) {
                return@withContext null
            } ?: return@withContext null
            
            // Resize to 8x8 for hash calculation
            val resizedBitmap = Bitmap.createScaledBitmap(bitmap, 8, 8, false)
            
            // Convert to grayscale
            val grayscale = IntArray(64)
            for (i in 0 until 8) {
                for (j in 0 until 8) {
                    val pixel = resizedBitmap.getPixel(i, j)
                    val r = (pixel shr 16) and 0xFF
                    val g = (pixel shr 8) and 0xFF
                    val b = pixel and 0xFF
                    grayscale[i * 8 + j] = (r * 0.299 + g * 0.587 + b * 0.114).toInt()
                }
            }
            
            // Calculate average
            val average = grayscale.average()
            
            // Generate hash
            val hash = StringBuilder()
            for (value in grayscale) {
                hash.append(if (value > average) "1" else "0")
            }
            
            resizedBitmap.recycle()
            bitmap.recycle()
            
            return@withContext hash.toString()
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }
    
    /**
     * Generate MD5 hash for exact duplicate detection
     */
    suspend fun generateMD5Hash(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val bytes = inputStream.readBytes()
            inputStream.close()
            
            val md = MessageDigest.getInstance("MD5")
            val digest = md.digest(bytes)
            
            return@withContext digest.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }
    
    /**
     * Calculate Hamming distance between two hashes
     * Lower distance means more similar images
     */
    fun calculateHammingDistance(hash1: String, hash2: String): Int {
        if (hash1.length != hash2.length) return Int.MAX_VALUE
        
        var distance = 0
        for (i in hash1.indices) {
            if (hash1[i] != hash2[i]) distance++
        }
        return distance
    }
    
    /**
     * Check if two images are similar based on their hashes
     */
    fun areImagesSimilar(hash1: String?, hash2: String?, threshold: Int = 5): Boolean {
        if (hash1 == null || hash2 == null) return false
        return calculateHammingDistance(hash1, hash2) <= threshold
    }
    
    /**
     * Check if two images are exact duplicates based on MD5 hash
     */
    fun areImagesExactDuplicates(hash1: String?, hash2: String?): Boolean {
        return hash1 != null && hash2 != null && hash1 == hash2
    }
    
    /**
     * Load bitmap from URI with proper error handling
     */
    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    /**
     * Group images by similarity - OPTIMIZED VERSION
     * Uses batching, parallel processing, and size filtering for better performance
     */
    suspend fun groupSimilarImages(
        context: Context,
        images: List<com.example.phonecleaner.data.model.ImageMetaData>
    ): List<List<com.example.phonecleaner.data.model.ImageMetaData>> = withContext(Dispatchers.IO) {
        if (images.isEmpty()) return@withContext emptyList()
        
        val groups = mutableListOf<List<com.example.phonecleaner.data.model.ImageMetaData>>()
        val processed = mutableSetOf<Long>()
        
        // OPTIMIZATION 1: Pre-filter by size similarity - only compare images with similar dimensions
        // This reduces comparison space dramatically
        val sizeGroups = images.groupBy { 
            // Group by approximate size buckets (within 20% difference)
            val bucket = Pair(
                (it.width / 100) * 100,  // Round to nearest 100
                (it.height / 100) * 100
            )
            bucket
        }
        
        println("ImageHashUtil: Grouped ${images.size} images into ${sizeGroups.size} size buckets")
        
        // OPTIMIZATION 2: Process in batches and generate hashes in parallel
        val hashCache = mutableMapOf<Long, String?>()
        val batchSize = 20 // Process 20 images at a time
        
        println("ImageHashUtil: Generating hashes for ${images.size} images in batches...")
        
        coroutineScope {
            images.chunked(batchSize).forEachIndexed { batchIndex, batch ->
                val batchJobs = batch.map { image ->
                    async {
                        try {
                            hashCache[image.id] = generatePerceptualHash(context, Uri.parse(image.uri))
                        } catch (e: Exception) {
                            hashCache[image.id] = null
                        }
                    }
                }
                batchJobs.awaitAll()
                
                if ((batchIndex + 1) % 5 == 0) {
                    println("ImageHashUtil: Processed ${(batchIndex + 1) * batchSize}/${images.size} images")
                }
            }
        }
        
        println("ImageHashUtil: Finished generating all hashes")
        
        // OPTIMIZATION 3: Only compare images within the same size bucket
        // This dramatically reduces the number of comparisons
        sizeGroups.values.forEach { sizeGroup ->
            if (sizeGroup.size < 2) return@forEach // Skip single images
            
            for (image in sizeGroup) {
                if (processed.contains(image.id)) continue
                
                val similarImages = mutableListOf(image)
                processed.add(image.id)
                
                val currentHash = hashCache[image.id] ?: continue
                
                // Only compare with other images in the same size group
                for (otherImage in sizeGroup) {
                    if (processed.contains(otherImage.id) || otherImage.id == image.id) continue
                    
                    val otherHash = hashCache[otherImage.id] ?: continue
                    
                    if (areImagesSimilar(currentHash, otherHash, threshold = 5)) {
                        similarImages.add(otherImage)
                        processed.add(otherImage.id)
                    }
                }
                
                // Only add groups with more than one image
                if (similarImages.size > 1) {
                    groups.add(similarImages)
                }
            }
        }
        
        println("ImageHashUtil: Found ${groups.size} groups of similar images")
        return@withContext groups
    }
}


