package com.example.phonecleaner.utils

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Extension functions for File operations
 */

/**
 * Compute partial hash for duplicate detection (first 64KB)
 * This is much faster than full file hash and sufficient for initial duplicate screening
 */
fun File.partialHash(): String? {
    if (!exists() || !isFile || !canRead()) return null

    return try {
        val digest = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(8192) // 8KB buffer
        val maxBytes = 64 * 1024L // First 64KB only

        FileInputStream(this).use { inputStream ->
            var totalBytesRead = 0L
            var bytesRead: Int

            while (true) {
                bytesRead = inputStream.read(buffer)
                if (bytesRead == -1 || totalBytesRead >= maxBytes) break

                digest.update(buffer, 0, bytesRead)
                totalBytesRead += bytesRead
            }
        }

        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }
}
/**
 * Format file size to human readable string
 */
fun Long.formatFileSize(): String {
    return when {
        this < 1024 -> "$this B"

        this < 1024L * 1024L -> {
            val kb = this / 1024.0
            if (kb < 100) String.format(Locale.US, "%.2f KB", kb)
            else String.format(Locale.US, "%.0f KB", kb)
        }

        this < 1024L * 1024L * 1024L -> {
            val mb = this / (1024.0 * 1024.0)
            if (mb < 100) String.format(Locale.US, "%.2f MB", mb)
            else String.format(Locale.US, "%.0f MB", mb)
        }

        else -> {
            val gb = this / (1024.0 * 1024.0 * 1024.0)
            if (gb < 100) String.format(Locale.US, "%.2f GB", gb)
            else String.format(Locale.US, "%.0f GB", gb)
        }
    }
}



/**
 * Check if directory is a protected Android directory
 */
fun File.isProtectedAndroidDir(): Boolean {
    val path = absolutePath.lowercase()
    val protectedPaths = listOf(
        "/android/secure",
        "/android/obb",
        "/android/data",
        "/system",
        "/proc",
        "/sys",
        "/dev",
        "/acct"
    )
    return protectedPaths.any { path.contains(it) }
}

/**
 * Check if file/directory should be skipped during scanning
 */
fun File.shouldSkip(showHidden: Boolean): Boolean {
    if (!exists()) return true
    if (!showHidden && isHidden) return true
    if (isProtectedAndroidDir()) return true
    return false
}

