package com.example.phonecleaner.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.FileManagerCategoryItem
import com.example.phonecleaner.data.model.FileManagerChartDataModel
import com.example.phonecleaner.data.model.FileManagerSummaryModel
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.data.repository.FileManagerRepository
import com.example.phonecleaner.data.model.FilterBy
import com.example.phonecleaner.data.model.FolderType
import com.example.phonecleaner.data.model.ShowOnly
import com.example.phonecleaner.data.model.SortBy
import com.example.phonecleaner.utils.formatFileSize
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FileManagerViewModel @Inject constructor(
    private val fileManagerRepository: FileManagerRepository
) : ViewModel() {

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _chartData = MutableLiveData<FileManagerChartDataModel>()
    val chartData: LiveData<FileManagerChartDataModel> = _chartData

    private val _summaryData = MutableLiveData<FileManagerSummaryModel>()
    val summaryData: LiveData<FileManagerSummaryModel> = _summaryData

    private val _categoryItems = MutableLiveData<List<FileManagerCategoryItem>>()
    val categoryItems: LiveData<List<FileManagerCategoryItem>> = _categoryItems

    private val _error = MutableLiveData<String>()
    val error: LiveData<String> = _error

    private var isDataLoaded = false

    fun loadFileManagerData(forceRefresh: Boolean = false) {
        // If data is already loaded and not forcing refresh, don't reload
        if (isDataLoaded && !forceRefresh && _chartData.value != null && _summaryData.value != null) {
            return
        }

        viewModelScope.launch {
            try {
                // Only show loading if data is not already available
                if (!isDataLoaded || _chartData.value == null || _summaryData.value == null) {
                    _isLoading.value = true
                }

                // Load both chart and summary data in a single optimized request
                val combinedData = fileManagerRepository.getFileManagerData()
                _chartData.value = combinedData.chartData
                _summaryData.value = combinedData.summaryData

                // Load category items
                loadCategoryItems(combinedData.summaryData, combinedData.chartData)

                isDataLoaded = true

            } catch (e: Exception) {
                _error.value = e.message ?: "Unknown error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refreshData() {
        // Clear cache and reload data
        fileManagerRepository.clearCache()
        loadFileManagerData(forceRefresh = true)
    }

    /**
     * Preload common listings and thumbnails once permissions are granted
     * to speed up first navigation to file manager modules.
     */
    fun preloadAfterPermission() {
        // Ensure combined data is loaded
        loadFileManagerData()

        viewModelScope.launch {
            try {
                // Warm thumbnails caches
                val videoThumbs = async { fileManagerRepository.getThumbnailPaths(FileType.VIDEO, 12) }
                val imageThumbs = async { fileManagerRepository.getThumbnailPaths(FileType.IMAGE, 12) }
                val audioThumbs = async { fileManagerRepository.getThumbnailPaths(FileType.AUDIO, 12) }
                // Trigger common listings to populate repository cache
                val videos = async {
                    fileManagerRepository.getFileListingData(
                        FileType.VIDEO, FilterBy.ALL, FolderType.ALL_FOLDER, SortBy.DATE, ShowOnly.ALL
                    )
                }
                val images = async {
                    fileManagerRepository.getFileListingData(
                        FileType.IMAGE, FilterBy.ALL, FolderType.ALL_FOLDER, SortBy.DATE, ShowOnly.ALL
                    )
                }
                val screenshots = async {
                    fileManagerRepository.getFileListingData(
                        FileType.IMAGE, FilterBy.ALL, FolderType.SCREENSHOTS, SortBy.DATE, ShowOnly.ALL
                    )
                }
                val audio = async {
                    fileManagerRepository.getFileListingData(
                        FileType.AUDIO, FilterBy.ALL, FolderType.ALL_FOLDER, SortBy.DATE, ShowOnly.ALL
                    )
                }
                val largeFiles = async {
                    fileManagerRepository.getFileListingData(
                        FileType.ALL_FILES, FilterBy.ALL, FolderType.ALL_FOLDER, SortBy.SIZE, ShowOnly.LARGE_FILES
                    )
                }
                val heavy = async { fileManagerRepository.preloadHeavyCaches() }

                // Await without using results (cache warmed)
                videoThumbs.await(); imageThumbs.await(); audioThumbs.await()
                videos.await(); images.await(); screenshots.await(); audio.await(); largeFiles.await(); heavy.await()
            } catch (_: Exception) {
                // best-effort prefetch
            }
        }
    }

    fun clearData() {
        isDataLoaded = false
        // Only clear category items since chartData and summaryData are non-nullable
        // The data will be reloaded when loadFileManagerData() is called
        _categoryItems.value = emptyList()
    }

    private fun loadCategoryItems(summaryData: FileManagerSummaryModel, chartData: FileManagerChartDataModel) {
        viewModelScope.launch {
            try {
                // Load all thumbnails in parallel for better performance
                val videoThumbnailsDeferred = async {
                    fileManagerRepository.getThumbnailPaths(FileType.VIDEO, 10)
                }
                val imageThumbnailsDeferred = async {
                    fileManagerRepository.getThumbnailPaths(FileType.IMAGE, 10)
                }
                val audioThumbnailsDeferred = async {
                    fileManagerRepository.getThumbnailPaths(FileType.AUDIO, 10)
                }
                val documentThumbnailsDeferred = async {
                    fileManagerRepository.getThumbnailPaths(FileType.DOCUMENT, 10)
                }

                // Wait for all thumbnails to load
                val videoThumbnails = videoThumbnailsDeferred.await()
                val imageThumbnails = imageThumbnailsDeferred.await()
                val audioThumbnails = audioThumbnailsDeferred.await()
//                val documentThumbnails = documentThumbnailsDeferred.await()

                val categories = listOf(
                    FileManagerCategoryItem(
                        fileType = FileType.VIDEO,
                        title = "Videos",
                        subtitle = "${summaryData.videoFilesCount} files | ${chartData.videoFilesSize.formatFileSize()}",
                        iconRes = R.drawable.ic_video,
                        colorRes = R.color.black,
                        thumbnailPaths = videoThumbnails
                    ),
                    FileManagerCategoryItem(
                        fileType = FileType.IMAGE,
                        title = "Images",
                        subtitle = "${summaryData.imageFilesCount} files | ${chartData.imageFilesSize.formatFileSize()}",
                        iconRes = R.drawable.ic_image,
                        colorRes = R.color.black,
                        thumbnailPaths = imageThumbnails
                    ),
                    FileManagerCategoryItem(
                        fileType = FileType.AUDIO,
                        title = "Audio",
                        subtitle = "${summaryData.audioFilesCount} files | ${chartData.audioFilesSize.formatFileSize()}",
                        iconRes = R.drawable.ic_thumbnail_audio,
                        colorRes = R.color.black,
                        thumbnailPaths = audioThumbnails
                    ),
                    /*FileManagerCategoryItem(
                        fileType = FileType.DOCUMENT,
                        title = "Documents",
                        subtitle = "${summaryData.documentFilesCount} files",
                        iconRes = R.drawable.ic_thumbnail_document,
                        colorRes = R.color.black,
                        thumbnailPaths = documentThumbnails
                    ),*/
                    /*FileManagerCategoryItem(
                        fileType = FileType.ALL_FILES,
                        title = "All Files",
                        subtitle = "${summaryData.totalFiles} files",
                        iconRes = R.drawable.ic_all_files,
                        colorRes = R.color.black,
                        thumbnailPaths = emptyList()
                    ),
                    FileManagerCategoryItem(
                        fileType = FileType.DUPLICATE_IMAGES,
                        title = "Duplicate Images",
                        subtitle = "Find duplicates",
                        iconRes = R.drawable.ic_duplicate,
                        colorRes = R.color.black,
                        thumbnailPaths = emptyList()
                    ),
                    FileManagerCategoryItem(
                        fileType = FileType.SIMILAR_IMAGES,
                        title = "Similar Images",
                        subtitle = "Find similar",
                        iconRes = R.drawable.ic_similar,
                        colorRes = R.color.black,
                        thumbnailPaths = emptyList()
                    ),
                    FileManagerCategoryItem(
                        fileType = FileType.BLUR_IMAGES,
                        title = "Blur Images",
                        subtitle = "Find blurry",
                        iconRes = R.drawable.ic_blur,
                        colorRes = R.color.black,
                        thumbnailPaths = emptyList()
                    )*/
                )
                _categoryItems.value = categories
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load category thumbnails"
            }
        }
    }
}
