package com.example.phonecleaner.data.model

import android.os.Parcelable
//import kotlinx.parcelize.Parcelize

//@Parcelize
data class FileManagerModel(
    val filePath: String,
    val fileName: String,
    val fileParentName: String,
    val fileType: FileType,
    val fileSize: Long,
    val dateAdded: Long,
    val lastModified: Long,
    val extension: String,
    val folderType: FolderType
)/* : Parcelable*/

enum class FileType {
    VIDEO,
    IMAGE,
    AUDIO,
    DOCUMENT,
    ALL_FILES,
    DUPLICATE_IMAGES,
    SIMILAR_IMAGES,
    BLUR_IMAGES,
    OLD_FILES   // 1 month or older
}

enum class FolderType {
    ALL_FOLDER,
    CAMERA,
    DOWNLOADS,
    SCREENSHOTS,
    OTHER
}

enum class FilterBy {
    ALL,
    DUPLICATE,
    SIMILAR,
    BLUR,
    OLD_FILES
}

enum class SortBy {
    SIZE,
    NAME,
    DATE
}

enum class ShowOnly {
    ALL,
    LARGE_FILES,  // >20MB
    OLD_FILES     // 1 month or older
}