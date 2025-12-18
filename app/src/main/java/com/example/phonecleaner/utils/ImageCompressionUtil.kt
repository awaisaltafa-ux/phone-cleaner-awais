package com.example.phonecleaner.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import java.util.Locale
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

enum class CompressionLevel(val qualityPercent: Int) {
    LOW(80),
    MEDIUM(65),
    HIGH(50)
}

object ImageCompressionUtil {

    /**
     * Compress an image file and save it
     * @param context Application context
     * @param originalUri Original image URI
     * @param compressionLevel Compression level (LOW, MEDIUM, HIGH)
     * @return Uri of the compressed image file, or null if compression failed
     */
    suspend fun compressImage(
        context: Context,
        originalUri: Uri,
        compressionLevel: CompressionLevel
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            // Read original image
            val inputStream: InputStream? = context.contentResolver.openInputStream(originalUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) {
                return@withContext Result.failure(Exception("Failed to decode image"))
            }

            // Calculate quality percentage for JPEG compression
            // Low: 80%, Medium: 65%, High: 50% refers to quality, not dimensions
            val quality = compressionLevel.qualityPercent

            // Resize slightly to reduce file size more effectively
            val scaleFactor = when (compressionLevel) {
                CompressionLevel.LOW -> 0.95f  // 95% of original size
                CompressionLevel.MEDIUM -> 0.85f  // 85% of original size
                CompressionLevel.HIGH -> 0.7f  // 70% of original size
            }

            val newWidth = (originalBitmap.width * scaleFactor).toInt()
            val newHeight = (originalBitmap.height * scaleFactor).toInt()

            // Create resized bitmap
            val compressedBitmap = originalBitmap.scale(newWidth, newHeight)

            // Save image using MediaStore for Android 10+ or File API for older versions
            val savedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Use MediaStore for Android 10+ (API 29+)
                saveImageToMediaStore(context, compressedBitmap, quality)
            } else {
                // Use File API for older Android versions
                saveImageToFile(context, compressedBitmap, quality)
            }

            // Recycle bitmaps
            compressedBitmap.recycle()
            originalBitmap.recycle()

            if (savedUri != null) {
                Result.success(savedUri)
            } else {
                Result.failure(Exception("Failed to save compressed image"))
            }
        } catch (e: Exception) {
            Result.failure(e)

        }
    }

    /**
     * Get file size in bytes
     */
    fun getFileSize(context: Context, uri: Uri): Long {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val size = inputStream?.available()?.toLong() ?: 0L
            inputStream?.close()
            size
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Get file size from path
     */
    fun getFileSize(path: String): Long {
        return try {
            File(path).length()
        } catch (e: Exception) {
            0L
        }
    }


    /**
     * Preview compression without saving - returns compressed bitmap
     */
    suspend fun previewCompression(
        context: Context,
        originalUri: Uri,
        compressionLevel: CompressionLevel
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(originalUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) return@withContext null

            // Scale factor for preview
            val scaleFactor = when (compressionLevel) {
                CompressionLevel.LOW -> 0.95f  // 95% of original size
                CompressionLevel.MEDIUM -> 0.85f  // 85% of original size
                CompressionLevel.HIGH -> 0.7f  // 70% of original size
            }

            val newWidth = (originalBitmap.width * scaleFactor).toInt()
            val newHeight = (originalBitmap.height * scaleFactor).toInt()

            val compressedBitmap = originalBitmap.scale(newWidth, newHeight)

            originalBitmap.recycle()
            compressedBitmap
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Calculate estimated compressed size without actually compressing
     */
    suspend fun estimateCompressedSize(
        context: Context,
        originalUri: Uri,
        compressionLevel: CompressionLevel
    ): Long = withContext(Dispatchers.IO) {
        try {
            val originalSize = getFileSize(context, originalUri)
            // Rough estimation: compression reduces size by (100 - qualityPercent)%
            val qualityPercent = compressionLevel.qualityPercent
            val estimatedSize = (originalSize * qualityPercent / 100).toLong()
            estimatedSize
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Save image to MediaStore (Android 10+)
     */
    private fun saveImageToMediaStore(
        context: Context,
        bitmap: Bitmap,
        quality: Int
    ): Uri? {
        return try {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "compressed_${System.currentTimeMillis()}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CompressedImages")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: return null

            // Write the bitmap to the URI
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            }

            // Mark as not pending so it appears in gallery
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, contentValues, null, null)

            uri
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Save image to File (Android 9 and below)
     */
    private fun saveImageToFile(
        context: Context,
        bitmap: Bitmap,
        quality: Int
    ): Uri? {
        return try {
            val outputDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "CompressedImages"
            )
            
            // Try to create directory, check if it exists or was created
            if (!outputDir.exists() && !outputDir.mkdirs()) {
                // Fallback to app's external files directory
                val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                    ?: context.getExternalFilesDir(null)
                if (fallbackDir == null) {
                    return null
                }
                val finalDir = File(fallbackDir, "CompressedImages")
                if (!finalDir.exists() && !finalDir.mkdirs()) {
                    return null
                }
                val outputFile = File(finalDir, "compressed_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outputFile).use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                }
                Uri.fromFile(outputFile)
            } else {
                val outputFile = File(outputDir, "compressed_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outputFile).use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                }
                // Scan the file so it appears in gallery
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DATA, outputFile.absolutePath)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                }
                context.contentResolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: Uri.fromFile(outputFile)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

