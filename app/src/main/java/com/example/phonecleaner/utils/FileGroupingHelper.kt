package com.example.phonecleaner.utils

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Helper class for grouping files by various criteria
 */
object FileGroupingHelper {
    
    /**
     * Group files by date (yyyy-MM-dd format)
     */
    fun groupFilesByDate(files: List<File>): Map<String, List<File>> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return files.groupBy { file ->
            dateFormat.format(Date(file.lastModified()))
        }
    }
    
    /**
     * Group files by file type/extension
     */
    fun groupFilesByExtension(files: List<File>): Map<String, List<File>> {
        return files.groupBy { file ->
            file.extension.lowercase(Locale.ROOT).takeIf { it.isNotEmpty() } ?: "no_extension"
        }
    }
    
    /**
     * Group files by size ranges
     */
    fun groupFilesBySize(files: List<File>): Map<String, List<File>> {
        return files.groupBy { file ->
            when {
                file.length() < 1024 -> "small" // < 1KB
                file.length() < 1024 * 1024 -> "medium" // < 1MB
                file.length() < 1024 * 1024 * 1024 -> "large" // < 1GB
                else -> "very_large" // >= 1GB
            }
        }
    }
    
    /**
     * Group files by folder type (Camera, Downloads, Screenshots, etc.)
     */
    fun groupFilesByFolderType(files: List<File>): Map<String, List<File>> {
        return files.groupBy { file ->
            val path = file.absolutePath.lowercase(Locale.ROOT)
            when {
                path.contains("camera") -> "camera"
                path.contains("download") -> "downloads"
                path.contains("screenshot") -> "screenshots"
                path.contains("dcim") -> "dcim"
                path.contains("pictures") -> "pictures"
                else -> "other"
            }
        }
    }
}

