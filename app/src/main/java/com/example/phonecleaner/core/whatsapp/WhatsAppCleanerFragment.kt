package com.example.phonecleaner.core.whatsapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.FragmentWhatsappCleanerBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class WhatsAppCleanerFragment : Fragment() {

    private var _binding: FragmentWhatsappCleanerBinding? = null
    private val binding get() = _binding!!
    private lateinit var categoryAdapter: WhatsAppCategoryAdapter
    private val categories = mutableListOf<WhatsAppCategory>()
    private var isLoading = false
    private lateinit var glowingProgressBar: GlowingSegmentedProgressBar

    private val coroutineScope get() = viewLifecycleOwner.lifecycleScope

    companion object {
        private const val STORAGE_PERMISSION_REQUEST_CODE = 1001
        fun newInstance(): WhatsAppCleanerFragment {
            return WhatsAppCleanerFragment()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWhatsappCleanerBinding.inflate(inflater, container, false)
        binding.tvVideosSize.text
        binding.tvImagesSize.text
        binding.tvAudiosSize.text
        binding.tvDocSize.text
        glowingProgressBar = binding.glowingProgressBar

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.imBack.setOnClickListener {
            findNavController().popBackStack()
        }
        setupRecyclerView()
        checkPermissionsAndLoadData()
    }

    private fun setupRecyclerView() {
        categoryAdapter = WhatsAppCategoryAdapter(
            categories = categories,
            onCategoryClicked = { position ->
                val category = categories[position]
                val action = WhatsAppCleanerFragmentDirections
                    .actionWhatsappCleanerFragmentToWhatsAppFilesFragment(
                        categoryTitle = category.title,
                        filesList = category.items.toTypedArray()
                    )
                findNavController().navigate(action)
            }
        )

        binding.recyclerViewCategories.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = categoryAdapter
        }
    }

    private fun checkPermissionsAndLoadData() {
        if (hasStoragePermission()) {
            loadWhatsAppData()
        } else {
            requestStoragePermission()
        }
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.addCategory("android.intent.category.DEFAULT")
                intent.data = Uri.parse(String.format("package:%s", requireContext().packageName))
                startActivityForResult(intent, STORAGE_PERMISSION_REQUEST_CODE)
            } catch (e: Exception) {
                val intent = Intent()
                intent.action = Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                startActivityForResult(intent, STORAGE_PERMISSION_REQUEST_CODE)
            }
        } else {
            requestPermissions(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ),
                STORAGE_PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                loadWhatsAppData()
            } else {
                showPermissionDenied()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (Environment.isExternalStorageManager()) {
                    loadWhatsAppData()
                } else {
                    showPermissionDenied()
                }
            }
        }
    }

    private fun showPermissionDenied() {
        if (isAdded) {
            Toast.makeText(
                requireContext(),
                "Storage permission is required to scan WhatsApp files",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun loadWhatsAppData() {
        if (isLoading) return

        isLoading = true
        showLoading(true)

        coroutineScope.launch {
            try {
                updateStorageInfo()

                val scannedCategories = withContext(Dispatchers.IO) {
                    scanWhatsAppFiles()
                }

                if (!isAdded) return@launch

                withContext(Dispatchers.Main) {
                    categories.clear()
                    if (scannedCategories.isNotEmpty()) {
                        categories.addAll(scannedCategories)
                        categoryAdapter.updateCategories(categories)
                        updateStorageInfo()
                        Toast.makeText(
                            requireContext(),
                            "Scan completed! Found ${scannedCategories.sumOf { it.fileCount }} files",
                            Toast.LENGTH_SHORT
                        )
                            .show()
                    } else {
                        showNoFilesFound()
                    }
                    showLoading(false)
                    isLoading = false
                }
            } catch (e: Exception) {
                if (!isAdded) return@launch

                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        requireContext(),
                        "Error scanning files: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    showLoading(false)
                    isLoading = false
                }
            }
        }
    }

    private fun showNoFilesFound() {
        if (!isAdded) return

        binding.tvNoFiles.visibility = View.VISIBLE
        binding.recyclerViewCategories.visibility = View.GONE
        binding.tvNoFiles.text = getString(R.string.no_whatsapp)
    }

    private fun scanWhatsAppFiles(): List<WhatsAppCategory> {
        val categories = mutableListOf<WhatsAppCategory>()

        Log.d("WhatsAppCleaner", "========================================")
        Log.d("WhatsAppCleaner", "STARTING WHATSAPP FILE SCAN")
        Log.d("WhatsAppCleaner", "========================================")

        // STEP 1: Find all WhatsApp directories
        val whatsappDirs = getWhatsAppDirectories()

        if (whatsappDirs.isEmpty()) {
            Log.e("WhatsAppCleaner", "❌ No WhatsApp directories found!")
            Log.d(
                "WhatsAppCleaner",
                "Try manually checking if /storage/emulated/0/WhatsApp exists on your device"
            )
            return categories
        }

        Log.d("WhatsAppCleaner", "✓ Found ${whatsappDirs.size} WhatsApp directories")

        // STEP 2: Scan for files
        val videoFiles =
            scanFiles(whatsappDirs, setOf("mp4", "avi", "mkv", "mov", "3gp"), FileType.VIDEO)
        val imageFiles = scanFiles(
            whatsappDirs,
            setOf("jpg", "jpeg", "png", "gif", "bmp", "webp"),
            FileType.IMAGE
        )
        val audioFiles =
            scanFiles(whatsappDirs, setOf("mp3", "aac", "wav", "ogg", "m4a", "amr"), FileType.AUDIO)
        val documentFiles = scanFiles(
            whatsappDirs,
            setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "zip", "rar"),
            FileType.DOCUMENT
        )

        Log.d("WhatsAppCleaner", "========================================")
        Log.d("WhatsAppCleaner", "SCAN RESULTS:")
        Log.d("WhatsAppCleaner", "  Videos: ${videoFiles.size}")
        Log.d("WhatsAppCleaner", "  Images: ${imageFiles.size}")
        Log.d("WhatsAppCleaner", "  Audios: ${audioFiles.size}")
        Log.d("WhatsAppCleaner", "  Documents: ${documentFiles.size}")
        Log.d("WhatsAppCleaner", "========================================")

        if (videoFiles.isNotEmpty()) {
            categories.add(
                WhatsAppCategory(
                    title = getString(R.string.whats_videos),
                    fileCount = videoFiles.size,
                    totalSize = videoFiles.sumOf { it.size },
                    items = videoFiles
                )
            )
        }

        if (imageFiles.isNotEmpty()) {
            categories.add(
                WhatsAppCategory(
                    title = getString(R.string.whats_image),
                    fileCount = imageFiles.size,
                    totalSize = imageFiles.sumOf { it.size },
                    items = imageFiles
                )
            )
        }

        if (audioFiles.isNotEmpty()) {
            categories.add(
                WhatsAppCategory(
                    title = getString(R.string.whats_audios),
                    fileCount = audioFiles.size,
                    totalSize = audioFiles.sumOf { it.size },
                    items = audioFiles
                )
            )
        }

        if (documentFiles.isNotEmpty()) {
            categories.add(
                WhatsAppCategory(
                    title = getString(R.string.whats_doc),
                    fileCount = documentFiles.size,
                    totalSize = documentFiles.sumOf { it.size },
                    items = documentFiles
                )
            )
        }

        return categories
    }

    private fun getWhatsAppDirectories(): List<File> {
        val directories = mutableListOf<File>()

        try {
            // Get basic info
            val externalStorage = Environment.getExternalStorageDirectory()
            val sdkVersion = Build.VERSION.SDK_INT
            val hasAllFilesAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                true
            }

            Log.d("WhatsAppCleaner", "Device Info:")
            Log.d("WhatsAppCleaner", "  Android SDK: $sdkVersion")
            Log.d("WhatsAppCleaner", "  Has All Files Access: $hasAllFilesAccess")
            Log.d("WhatsAppCleaner", "  External Storage: ${externalStorage.absolutePath}")
            Log.d("WhatsAppCleaner", "  Storage Exists: ${externalStorage.exists()}")
            Log.d("WhatsAppCleaner", "  Storage Readable: ${externalStorage.canRead()}")

            // Check if WhatsApp is installed
            val whatsappInstalled = try {
                requireContext().packageManager.getPackageInfo("com.whatsapp", 0)
                true
            } catch (e: Exception) {
                false
            }
            Log.d("WhatsAppCleaner", "  WhatsApp Installed: $whatsappInstalled")

            // SEARCH FOR WHATSAPP FOLDERS EVERYWHERE
            Log.d("WhatsAppCleaner", "\n🔍 SEARCHING FOR WHATSAPP FOLDERS...")

            val foundWhatsAppFolders = mutableListOf<File>()

            // Search in multiple storage locations
            val storageLocations = listOf(
                File("/storage/emulated/0"),
                externalStorage,
                File("/sdcard"),
                File(requireContext().getExternalFilesDir(null)?.parent ?: ""),
                File("/storage/emulated/0/Android/media/com.whatsapp"),
                File("/storage/emulated/0/Android/data/com.whatsapp"),
            )

            storageLocations.forEach { location ->
                if (location.exists() && location.canRead()) {
                    Log.d("WhatsAppCleaner", "\nSearching in: ${location.absolutePath}")

                    // Look for WhatsApp folder
                    location.listFiles()?.forEach { folder ->
                        if (folder.isDirectory && folder.name.contains(
                                "WhatsApp",
                                ignoreCase = true
                            )
                        ) {
                            Log.d(
                                "WhatsAppCleaner",
                                "  ✓ Found WhatsApp folder: ${folder.absolutePath}"
                            )
                            foundWhatsAppFolders.add(folder)

                            // List its contents
                            folder.listFiles()?.forEach { subFolder ->
                                Log.d("WhatsAppCleaner", "    - ${subFolder.name}")

                                // Check for Media folder directly
                                if (subFolder.name == "Media" && subFolder.isDirectory) {
                                    Log.d("WhatsAppCleaner", "      ✓✓ Found Media folder!")
                                    subFolder.listFiles()?.forEach { mediaFolder ->
                                        val count = mediaFolder.listFiles()?.size ?: 0
                                        Log.d(
                                            "WhatsAppCleaner",
                                            "        - ${mediaFolder.name} [$count files]"
                                        )
                                    }
                                }

                                // Check for accounts folder (Android 11+ with multiple WhatsApp accounts)
                                if (subFolder.name == "accounts" && subFolder.isDirectory) {
                                    Log.d("WhatsAppCleaner", "      ✓✓ Found accounts folder!")
                                    subFolder.listFiles()?.forEach { accountFolder ->
                                        Log.d(
                                            "WhatsAppCleaner",
                                            "        Account: ${accountFolder.name}"
                                        )

                                        // Each account has its own Media folder
                                        val accountMediaFolder = File(accountFolder, "Media")
                                        if (accountMediaFolder.exists() && accountMediaFolder.isDirectory) {
                                            Log.d(
                                                "WhatsAppCleaner",
                                                "          ✓✓✓ Found Media in account!"
                                            )
                                            accountMediaFolder.listFiles()?.forEach { mediaFolder ->
                                                val count = mediaFolder.listFiles()?.size ?: 0
                                                Log.d(
                                                    "WhatsAppCleaner",
                                                    "            - ${mediaFolder.name} [$count files]"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Now build the actual directories list from found WhatsApp folders
            Log.d("WhatsAppCleaner", "\n📂 Building media directories list...")

            foundWhatsAppFolders.forEach { whatsappFolder ->
                Log.d(
                    "WhatsAppCleaner",
                    "Processing WhatsApp folder: ${whatsappFolder.absolutePath}"
                )

                // Check for accounts folder (Android 11+ with multiple accounts)
                val accountsFolder = File(whatsappFolder, "accounts")
                if (accountsFolder.exists() && accountsFolder.isDirectory) {
                    Log.d("WhatsAppCleaner", "  Found accounts folder, checking each account...")

                    accountsFolder.listFiles()?.forEach { accountFolder ->
                        if (accountFolder.isDirectory) {
                            Log.d("WhatsAppCleaner", "  Processing account: ${accountFolder.name}")
                            val accountMediaFolder = File(accountFolder, "Media")

                            if (accountMediaFolder.exists() && accountMediaFolder.isDirectory) {
                                Log.d("WhatsAppCleaner", "    Found Media folder in account")
                                addMediaFolders(accountMediaFolder, directories)
                            }
                        }
                    }
                }

                // Also check for direct Media folder (standard location)
                val mediaFolder = File(whatsappFolder, "Media")
                if (mediaFolder.exists() && mediaFolder.isDirectory) {
                    Log.d("WhatsAppCleaner", "  Found direct Media folder")
                    addMediaFolders(mediaFolder, directories)
                }
            }

            Log.d("WhatsAppCleaner", "\n✅ Total usable directories: ${directories.size}")
            if (directories.isEmpty()) {
                Log.e("WhatsAppCleaner", "❌ NO DIRECTORIES FOUND!")
                Log.e("WhatsAppCleaner", "Possible reasons:")
                Log.e("WhatsAppCleaner", "1. WhatsApp not installed")
                Log.e("WhatsAppCleaner", "2. No media files downloaded yet")
                Log.e("WhatsAppCleaner", "3. Storage permission not granted properly")
                Log.e("WhatsAppCleaner", "4. Files stored in app-private directory")
            }

        } catch (e: Exception) {
            Log.e("WhatsAppCleaner", "Error getting WhatsApp directories", e)
        }

        return directories
    }

    private fun addMediaFolders(mediaFolder: File, directories: MutableList<File>) {
        Log.d("WhatsAppCleaner", "    Checking media in: ${mediaFolder.absolutePath}")

        // Add all media subfolders that exist
        val mediaSubfolders = listOf(
            "WhatsApp Images", "Images",
            "WhatsApp Video", "Video",
            "WhatsApp Audio", "Audio",
            "WhatsApp Documents", "Documents",
            "WhatsApp Voice Notes", "Voice Notes",
            "WhatsApp Animated Gifs", "Animated Gifs",
            "WhatsApp Stickers", "Stickers"
        )

        mediaSubfolders.forEach { folderName ->
            val mediaSubfolder = File(mediaFolder, folderName)
            if (mediaSubfolder.exists() && mediaSubfolder.isDirectory) {
                val fileCount = mediaSubfolder.listFiles()?.size ?: 0
                if (fileCount > 0) {
                    directories.add(mediaSubfolder)
                    Log.d(
                        "WhatsAppCleaner",
                        "      ✓✓✓ Added: ${mediaSubfolder.name} [$fileCount items]"
                    )

                    // Also add Sent subfolder if exists
                    val sentFolder = File(mediaSubfolder, "Sent")
                    if (sentFolder.exists() && sentFolder.isDirectory) {
                        val sentCount = sentFolder.listFiles()?.size ?: 0
                        if (sentCount > 0) {
                            directories.add(sentFolder)
                            Log.d(
                                "WhatsAppCleaner",
                                "      ✓✓✓ Added: ${sentFolder.name} [$sentCount items]"
                            )
                        }
                    }

                    // Also add Private subfolder if exists
                    val privateFolder = File(mediaSubfolder, "Private")
                    if (privateFolder.exists() && privateFolder.isDirectory) {
                        val privateCount = privateFolder.listFiles()?.size ?: 0
                        if (privateCount > 0) {
                            directories.add(privateFolder)
                            Log.d(
                                "WhatsAppCleaner",
                                "      ✓✓✓ Added: ${privateFolder.name} [$privateCount items]"
                            )
                        }
                    }
                }
            }
        }
    }

    private fun scanFiles(
        directories: List<File>,
        extensions: Set<String>,
        fileType: FileType
    ): MutableList<WhatsAppItem> {
        val files = mutableListOf<WhatsAppItem>()

        for (directory in directories) {
            if (directory.exists() && directory.isDirectory) {
                val filesFound = scanDirectoryRecursive(directory, extensions, fileType, 0)
                files.addAll(filesFound)
                Log.d(
                    "WhatsAppCleaner",
                    "  ${directory.name}: ${filesFound.size} ${fileType.name.lowercase()} files"
                )
            }
        }

        return files.sortedByDescending { it.dateModified }.toMutableList()
    }

    private fun scanDirectoryRecursive(
        directory: File,
        extensions: Set<String>,
        fileType: FileType,
        depth: Int
    ): MutableList<WhatsAppItem> {
        val files = mutableListOf<WhatsAppItem>()

        // Prevent too deep recursion
        if (depth > 3) return files

        try {
            val fileList = directory.listFiles() ?: return files

            for (file in fileList) {
                try {
                    if (file.isFile) {
                        val extension = file.extension.lowercase(Locale.getDefault())
                        if (extensions.contains(extension)) {
                            files.add(
                                WhatsAppItem(
                                    fileName = file.name,
                                    filePath = file.absolutePath,
                                    size = file.length(),
                                    dateModified = file.lastModified(),
                                    fileType = fileType
                                )
                            )
                        }
                    } else if (file.isDirectory && !file.name.startsWith(".")) {
                        // Recursively scan subdirectories
                        files.addAll(scanDirectoryRecursive(file, extensions, fileType, depth + 1))
                    }
                } catch (e: SecurityException) {
                    Log.w("WhatsAppCleaner", "No permission: ${file.absolutePath}")
                } catch (e: Exception) {
                    Log.w("WhatsAppCleaner", "Error: ${file.absolutePath}", e)
                }
            }
        } catch (e: Exception) {
            Log.e("WhatsAppCleaner", "Error scanning: ${directory.absolutePath}", e)
        }

        return files
    }

    private fun deleteSelectedFiles(files: List<WhatsAppItem>) {
        coroutineScope.launch {
            var deletedCount = 0
            var totalFreedSpace = 0L
            val filesToRemove = mutableListOf<WhatsAppItem>()

            files.forEach { file ->
                try {
                    val fileToDelete = File(file.filePath)
                    if (fileToDelete.exists()) {
                        val fileSize = fileToDelete.length()
                        if (fileToDelete.delete()) {
                            deletedCount++
                            totalFreedSpace += fileSize
                            filesToRemove.add(file)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("WhatsAppCleaner", "Error deleting file: ${file.fileName}", e)
                }
            }

            if (!isAdded) return@launch

            withContext(Dispatchers.Main) {
                if (filesToRemove.isNotEmpty()) {
                    categories.forEach { category ->
                        val iterator = category.items.iterator()
                        while (iterator.hasNext()) {
                            val item = iterator.next()
                            if (filesToRemove.any { it.filePath == item.filePath }) {
                                iterator.remove()
                            }
                        }
                    }

                    val categoriesToRemove = mutableListOf<WhatsAppCategory>()
                    categories.forEach { category ->
                        if (category.items.isEmpty()) {
                            categoriesToRemove.add(category)
                        } else {
                            category.fileCount = category.items.size
                            category.totalSize = category.items.sumOf { it.size }
                        }
                    }
                    categories.removeAll(categoriesToRemove)

                    categoryAdapter.updateCategories(categories)
                    updateStorageInfo()
                    updateSelectionInfo()
                }

                val message = if (deletedCount > 0) {
                    "$deletedCount files deleted, freed ${formatFileSize(totalFreedSpace)}"
                } else {
                    "No files were deleted"
                }

                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showLoading(show: Boolean) {
        if (!isAdded) return

        if (show) {
            binding.progressBar.visibility = View.VISIBLE
            binding.recyclerViewCategories.visibility = View.GONE
        } else {
            binding.progressBar.visibility = View.GONE
            binding.recyclerViewCategories.visibility = View.VISIBLE
        }
    }

    private fun updateSelectionInfo() {
        if (!isAdded) return

        val selectedFiles = categories.flatMap { it.items }.filter { it.isSelected }
        val selectedCount = selectedFiles.size
        val selectedSize = selectedFiles.sumOf { it.size }
    }

    @SuppressLint("StringFormatInvalid")
    private fun updateStorageInfo() {
        if (!isAdded) return

        val totalUsed = categories.sumOf { it.totalSize }
        binding.tvTotalUsed.text = "${formatFileSize(totalUsed)} Total Used"

        var videosSize = 0L
        var imagesSize = 0L
        var audiosSize = 0L
        var docsSize = 0L

        val segments = mutableListOf<GlowingSegmentedProgressBar.Segment>()

        fun addIfNotEmpty(title: String, size: Long, colorRes: Int, iconRes: Int = 0) {
            if (size > 0) {
                segments.add(
                    GlowingSegmentedProgressBar.Segment(
                        label = title,
                        sizeGB = size / (1024.0 * 1024.0 * 1024.0),
                        color = ContextCompat.getColor(requireContext(), colorRes),
                        iconResId = iconRes
                    )
                )
            }
        }

        categories.forEach { cat ->
            when (cat.title) {
                getString(R.string.whats_videos) -> {
                    videosSize += cat.totalSize
                    addIfNotEmpty("Videos", cat.totalSize, R.color.blue, R.drawable.ic_video)
                }

                getString(R.string.whats_image) -> {
                    imagesSize += cat.totalSize
                    addIfNotEmpty("Images", cat.totalSize, R.color.red, R.drawable.ic_image)
                }

                getString(R.string.whats_audios) -> {
                    audiosSize += cat.totalSize
                    addIfNotEmpty(
                        "Audios",
                        cat.totalSize,
                        R.color.pink,
                        R.drawable.ic_thumbnail_audio
                    )
                }

                getString(R.string.whats_doc) -> {
                    docsSize += cat.totalSize
                    addIfNotEmpty(
                        "Docs",
                        cat.totalSize,
                        R.color.orange,
                        R.drawable.ic_thumbnail_document
                    )
                }
            }
        }
        binding.tvVideosSize.text = getString(R.string.videos, formatFileSize(videosSize))
        binding.tvImagesSize.text = getString(R.string.images, formatFileSize(imagesSize))
        binding.tvAudiosSize.text = getString(R.string.audio, formatFileSize(audiosSize))
        binding.tvDocSize.text = getString(R.string.documents, formatFileSize(docsSize))
//        binding.tvVideosSize.text = "Videos: ${formatFileSize(videosSize)}"
//        binding.tvImagesSize.text = "Images: ${formatFileSize(imagesSize)}"
//        binding.tvAudiosSize.text = "Audios: ${formatFileSize(audiosSize)}"
//        binding.tvDocSize.text = "Documents: ${formatFileSize(docsSize)}"

        glowingProgressBar.setSegments(segments)
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1024 * 1024 * 1024 -> String.format(
                "%.2f GB",
                size / (1024.0 * 1024.0 * 1024.0)
            )

            size >= 1024 * 1024 -> String.format("%.2f MB", size / (1024.0 * 1024.0))
            else -> String.format("%.2f KB", size / 1024.0)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
