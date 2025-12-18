package com.example.phonecleaner.data.repository

import android.content.Context
import android.net.Uri
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.utils.CompressionLevel
import com.example.phonecleaner.utils.ImageCompressionUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotoCompressionRepository @Inject constructor(
    private val context: Context,
    private val imageRepository: ImageRepository
) {
    
    /**
     * Get all images for selection
     */
    suspend fun getAllImagesForCompression(): List<ImageMetaData> = withContext(Dispatchers.IO) {
        imageRepository.getAllImages()
    }
    
    /**
     * Compress a single image
     */
    suspend fun compressImage(
        originalUri: Uri,
        compressionLevel: CompressionLevel
    ): Result<Uri> = withContext(Dispatchers.IO) {
        ImageCompressionUtil.compressImage(context, originalUri, compressionLevel)
    }
    
    /**
     * Compress multiple images
     */
    suspend fun compressImages(
        images: List<ImageMetaData>,
        compressionLevel: CompressionLevel
    ): List<Pair<ImageMetaData, Result<Uri>>> = withContext(Dispatchers.IO) {
        images.map { image ->
            val uri = Uri.parse(image.uri)
            val result = ImageCompressionUtil.compressImage(context, uri, compressionLevel)
            image to result
        }
    }
    
    /**
     * Preview compression for an image
     */
    suspend fun previewCompression(
        imageUri: Uri,
        compressionLevel: CompressionLevel
    ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        ImageCompressionUtil.previewCompression(context, imageUri, compressionLevel)
    }
    
    /**
     * Get file size
     */
    fun getFileSize(uri: Uri): Long {
        return ImageCompressionUtil.getFileSize(context, uri)
    }
    
    /**
     * Estimate compressed size
     */
    suspend fun estimateCompressedSize(
        uri: Uri,
        compressionLevel: CompressionLevel
    ): Long = withContext(Dispatchers.IO) {
        ImageCompressionUtil.estimateCompressedSize(context, uri, compressionLevel)
    }
}

