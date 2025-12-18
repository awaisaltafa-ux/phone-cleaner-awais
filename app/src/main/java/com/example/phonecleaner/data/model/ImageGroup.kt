package com.example.phonecleaner.data.model

import java.util.Locale

//import kotlinx.parcelize.Parcelize

//@Parcelize
data class ImageGroup(
    val setId: Int,
    val images: List<ImageMetaData>,
    val totalSize: Long
)/* : Parcelable */ {

    val selectedImages: List<ImageMetaData>
        get() = images.filter { it.isSelected }

    val selectedCount: Int
        get() = selectedImages.size

    val selectedSize: Long
        get() = selectedImages.sumOf { it.size }

    val isAllSelected: Boolean
        get() = images.isNotEmpty() && images.all { it.isSelected }

    val hasSelection: Boolean
        get() = images.any { it.isSelected }

    fun getFormattedTotalSize(): String {
        return when {
            totalSize < 1024 -> "$totalSize B"

            totalSize < 1024L * 1024L -> {
                val kb = totalSize / 1024.0
                if (kb < 100) String.format(Locale.US, "%.2f KB", kb)
                else String.format(Locale.US, "%.0f KB", kb)
            }

            totalSize < 1024L * 1024L * 1024L -> {
                val mb = totalSize / (1024.0 * 1024.0)
                if (mb < 100) String.format(Locale.US, "%.2f MB", mb)
                else String.format(Locale.US, "%.0f MB", mb)
            }

            else -> {
                val gb = totalSize / (1024.0 * 1024.0 * 1024.0)
                if (gb < 100) String.format(Locale.US, "%.2f GB", gb)
                else String.format(Locale.US, "%.0f GB", gb)
            }
        }
    }

    fun getFormattedSelectedSize(): String {
        return when {
            selectedSize < 1024 -> "$selectedSize B"
            selectedSize < 1024 * 1024 -> "${selectedSize / 1024} KB"
            selectedSize < 1024 * 1024 * 1024 -> "${selectedSize / (1024 * 1024)} MB"
            else -> "${selectedSize / (1024 * 1024 * 1024)} GB"
        }
    }
}


