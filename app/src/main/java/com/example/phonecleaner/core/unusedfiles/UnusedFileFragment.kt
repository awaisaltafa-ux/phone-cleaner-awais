package com.example.phonecleaner.core.unusedfiles

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.FragmentUnusedFilesBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class UnusedFileFragment : Fragment(R.layout.fragment_unused_files) {

    private var _binding: FragmentUnusedFilesBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: UnusedFileAdapter
    private val fileList = mutableListOf<UnusedFile>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentUnusedFilesBinding.bind(view)

        setupRecyclerView()
        setupClickListeners()
    }

    override fun onResume() {
        super.onResume()
        // Check permissions every time the fragment becomes active
        checkPermissionAndLoad()
    }

    private fun setupRecyclerView() {
        adapter = UnusedFileAdapter(fileList)
        binding.rvFiles.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFiles.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.btnDelete.setOnClickListener {
            deleteSelectedFiles()
        }
        binding.imBack.setOnClickListener { findNavController().popBackStack() }

    }

    private fun checkPermissionAndLoad() {
        if (hasStoragePermission()) {
            // Only load if list is empty to avoid reloading on every resume
            if (fileList.isEmpty()) {
                loadUnusedFiles()
            }
        } else {
            requestStoragePermission()
        }
    }

    private fun loadUnusedFiles() {
        // Show ProgressBar and hide RecyclerView
        showLoadingState()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val root = Environment.getExternalStorageDirectory()
                val rawFiles = scanDirectory(root, monthsOld = 6)
                val uiList = rawFiles.map { UnusedFile(it) }

                withContext(Dispatchers.Main) {
                    // Hide ProgressBar and show RecyclerView
                    hideLoadingState()

                    fileList.clear()
                    fileList.addAll(uiList)
                    adapter.notifyDataSetChanged()

                    if (uiList.isEmpty()) {
                        showEmptyState()
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.no_unused_files_found),
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        showContentState()
                        Toast.makeText(
                            requireContext(),
                            "Found ${uiList.size} unused files",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    hideLoadingState()
                    showErrorState()
                    Toast.makeText(
                        requireContext(),
                        "Error scanning files: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun deleteSelectedFiles() {
        val filesToDelete = adapter.getSelectedItems()

        if (filesToDelete.isEmpty()) {
            Toast.makeText(requireContext(), "No files selected", Toast.LENGTH_SHORT).show()
            return
        }

        // Show deletion progress
        showDeletionProgress()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val deletedFiles = mutableListOf<UnusedFile>()

            filesToDelete.forEach { unusedFile ->
                try {
                    // Try to delete the file
                    if (unusedFile.file.delete()) {
                        deletedFiles.add(unusedFile)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            withContext(Dispatchers.Main) {
                // Hide deletion progress
                hideDeletionProgress()

                adapter.removeFiles(deletedFiles)

                if (deletedFiles.isNotEmpty()) {
                    Toast.makeText(
                        requireContext(),
                        "Deleted ${deletedFiles.size} files",
                        Toast.LENGTH_SHORT
                    ).show()

                    // If all files are deleted, show empty state
                    if (fileList.isEmpty()) {
                        showEmptyState()
                    }
                } else {
                    Toast.makeText(requireContext(), "No files were deleted", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // --- UI State Management ---
    private fun showLoadingState() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvFiles.visibility = View.GONE
        binding.tvLoadingData?.visibility = View.VISIBLE
        binding.btnDelete.visibility = View.GONE
    }

    private fun hideLoadingState() {
        binding.progressBar.visibility = View.GONE
    }

    private fun showContentState() {
        binding.progressBar.visibility = View.GONE
        binding.tvLoadingData.visibility = View.GONE
        binding.rvFiles.visibility = View.VISIBLE
        binding.btnDelete.visibility = View.VISIBLE
    }

    private fun showEmptyState() {
        binding.progressBar.visibility = View.GONE
        binding.rvFiles.visibility = View.GONE
        binding.btnDelete.visibility = View.GONE
        // Update empty state message if needed
        binding.tvMessage?.text =R.string.no_unused_file.toString()
    }

    private fun showErrorState() {
        binding.progressBar.visibility = View.GONE
        binding.rvFiles.visibility = View.GONE
        binding.btnDelete.visibility = View.GONE

        // Update empty state message for error
        binding.tvMessage?.text = R.string.error_data.toString()
    }

    private fun showDeletionProgress() {
        binding.btnDelete.isEnabled = false
        binding.btnDelete.text = R.string.cleaning_data.toString()
    }

    private fun hideDeletionProgress() {
        binding.btnDelete.isEnabled = true
        binding.btnDelete.text = R.string.clean_selected.toString()
    }

    // --- Helper: Recursive Scan ---
    private fun scanDirectory(dir: File, monthsOld: Int): List<File> {
        val foundFiles = mutableListOf<File>()
        val thresholdTime =
            System.currentTimeMillis() - TimeUnit.DAYS.toMillis((monthsOld * 30).toLong())

        // Safety check: Ensure dir exists and we are not scanning system folders that might crash app
        if (dir.exists() && dir.isDirectory) {
            val files = dir.listFiles()
            files?.forEach { file ->
                // Skip hidden files (starts with .) and Android/data (restricted)
                if (!file.name.startsWith(".") && !file.path.contains("Android/data")) {
                    if (file.isDirectory) {
                        foundFiles.addAll(scanDirectory(file, monthsOld))
                    } else {
                        // If file is older than threshold
                        if (file.lastModified() < thresholdTime) {
                            foundFiles.add(file)
                        }
                    }
                }
            }
        }
        return foundFiles
    }

    // --- Permission Logic for Android 11+ ---
    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            // For Android < 11, check READ_EXTERNAL_STORAGE permission
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.addCategory("android.intent.category.DEFAULT")
                intent.data = Uri.parse(String.format("package:%s", requireContext().packageName))
                startActivity(intent)
            } catch (e: Exception) {
                val intent = Intent()
                intent.action = Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                startActivity(intent)
            }
        } else {
            // Request READ_EXTERNAL_STORAGE permission for Android < 11
            requestPermissions(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),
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
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadUnusedFiles()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Storage permission is required to scan for unused files",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val STORAGE_PERMISSION_REQUEST_CODE = 1001
    }
}