package com.example.phonecleaner.data.model

import android.os.Parcelable
//import kotlinx.parcelize.Parcelize

//@Parcelize
data class FileManagerChartDataModel(
    val videoFilesSize: Long,
    val imageFilesSize: Long,
    val audioFilesSize: Long,
    val combinedTotalSize: Long
) /*: Parcelable*/

//@Parcelize
data class FileManagerSummaryModel(
    val totalFiles: Int,
    val totalSize: Long,
    val videoFilesCount: Int,
    val imageFilesCount: Int,
    val audioFilesCount: Int,
    val documentFilesCount: Int
) /*: Parcelable*/

// Combined data model for optimized loading - fetches chart and summary in one request
data class FileManagerCombinedData(
    val chartData: FileManagerChartDataModel,
    val summaryData: FileManagerSummaryModel
)

//@Parcelize
data class FileManagerCategoryItem(
    val fileType: FileType,
    val title: String,
    val subtitle: String,
    val iconRes: Int,
    val colorRes: Int,
    val thumbnailPaths: List<String> = emptyList()
) /*: Parcelable*/

//@Parcelize
data class FileManagerTotalSelectedModel(
    val totalSelectedFiles: Int,
    val totalSelectedSize: Long
) /*: Parcelable*/

//@Parcelize
data class SimilarDuplicateImagesModel(
    val imagePath: String,
    val imageName: String,
    val imageSize: Long,
    val imageDate: Long,
    val isDuplicate: Boolean,
    val isSimilar: Boolean,
    val similarityScore: Float
) /*: Parcelable*/

//@Parcelize
data class ImagesByFolderModel(
    val folderPath: String,
    val folderName: String,
    val imageCount: Int,
    val totalSize: Long
) /*: Parcelable*/

//@Parcelize
data class TempFilesPathModel(
    val filePath: String,
    val fileName: String,
    val fileSize: Long,
    val fileDate: Long,
    val fileType: String
) /*: Parcelable*/

//@Parcelize
data class DuplicateImageModel(
    val filePath: String,
    val fileName: String,
    val fileSize: Long,
    val dateAdded: Long,
    val lastModified: Long,
    val extension: String,
    val folderType: FolderType,
    val isSelected: Boolean = false,
    val md5Hash: String
) /*: Parcelable*/

//@Parcelize
data class DuplicateImageGroup(
    val groupId: String,
    val images: List<DuplicateImageModel>,
    val totalSize: Long,
    val groupSize: Int
) /*: Parcelable*/