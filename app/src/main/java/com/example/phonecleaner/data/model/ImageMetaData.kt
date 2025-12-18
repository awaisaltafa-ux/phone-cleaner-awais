package com.example.phonecleaner.data.model

import android.os.Parcelable
import java.io.Serializable
import java.util.Locale

//import kotlinx.parcelize.Parcelize

//@Parcelize
data class ImageMetaData(
    val id: Long,
    val name: String,
    val dateTaken: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val path: String,
    val uri: String,
    val hash: String? = null,
    var isSelected: Boolean = false
) : Serializable /* : Parcelable */{

    fun getFormattedSize(): String {
        return when {
            size < 1024 -> "$size B"

            size < 1024L * 1024L -> {
                val kb = size / 1024.0
                if (kb < 100) String.format(Locale.US, "%.2f KB", kb)
                else String.format(Locale.US, "%.0f KB", kb)
            }

            size < 1024L * 1024L * 1024L -> {
                val mb = size / (1024.0 * 1024.0)
                if (mb < 100) String.format(Locale.US, "%.2f MB", mb)
                else String.format(Locale.US, "%.0f MB", mb)
            }

            else -> {
                val gb = size / (1024.0 * 1024.0 * 1024.0)
                if (gb < 100) String.format(Locale.US, "%.2f GB", gb)
                else String.format(Locale.US, "%.0f GB", gb)
            }
        }
    }
    
    fun getFormattedDate(): String {
        val date = java.util.Date(dateTaken)
        val formatter = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
        return formatter.format(date)
    }
}

