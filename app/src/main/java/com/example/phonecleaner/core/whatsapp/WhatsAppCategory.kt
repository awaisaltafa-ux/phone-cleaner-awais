package com.example.phonecleaner.core.whatsapp

import android.os.Parcelable
import kotlinx.parcelize.Parcelize


data class WhatsAppCategory(
    val title: String,
    var fileCount: Int,
    var totalSize: Long,
    val items: MutableList<WhatsAppItem>, // Change to MutableList
    var isExpanded: Boolean = false
)


@Parcelize
data class WhatsAppItem(
    val fileName: String,
    val filePath: String,
    val size: Long,
    val dateModified: Long,
    var isSelected: Boolean = false,
    val fileType: FileType
) : Parcelable

@Parcelize
enum class FileType : Parcelable { VIDEO, IMAGE, AUDIO, DOCUMENT, OTHER }
