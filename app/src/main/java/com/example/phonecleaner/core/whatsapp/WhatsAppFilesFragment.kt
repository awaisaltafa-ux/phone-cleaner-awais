package com.example.phonecleaner.core.whatsapp

import android.R
import android.R.attr.gravity
import android.app.AlertDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.MediaController
import android.widget.RelativeLayout
import android.widget.Toast
import android.widget.VideoView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.phonecleaner.databinding.FragmentWhatsappFilesBinding
import com.example.phonecleaner.utils.openFileInExternalApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class WhatsAppFilesFragment : Fragment() {

    private var _binding: FragmentWhatsappFilesBinding? = null
    private val binding get() = _binding!!

    private val args: WhatsAppFilesFragmentArgs by navArgs()
    private lateinit var fileAdapter: WhatsAppFileAdapter
    private lateinit var filesList: List<WhatsAppItem>

    // Add a flag to track if deletion is in progress
    private var isDeleting = false
    private var isNavigatingBack = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWhatsappFilesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val categoryTitle = args.categoryTitle
        filesList = args.filesList.toList()

        binding.tvTitle.text = categoryTitle

        setupUI()
        setupRecyclerView(filesList)
        updateSelectionInfo()

        if (filesList.isEmpty()) {
            binding.tvEmpty?.visibility = View.VISIBLE
            binding.recyclerFiles.visibility = View.GONE
        }
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener {
            isNavigatingBack = true
            findNavController().popBackStack()
        }

        binding.btnCleanSelected.setOnClickListener {
            if (!isDeleting && !isNavigatingBack) {
                confirmDelete()
            }
        }
    }

    private fun setupRecyclerView(files: List<WhatsAppItem>) {
        fileAdapter = WhatsAppFileAdapter(
            files = files,
            onFileSelected = { position, item, isChecked ->
                item.isSelected = isChecked
                updateSelectionInfo()
                // Optional: notify item change for immediate visual feedback
                fileAdapter.notifyItemChanged(position)
            },
            onPreviewClicked = { item ->
                when (item.fileType) {
                    FileType.IMAGE -> showImagePreview(item)
                    FileType.VIDEO -> showVideoPreview(item)
                    else -> { /* Do nothing for other types */ }
                }
            }
        )

        binding.recyclerFiles.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = fileAdapter
        }
    }

    private fun updateSelectionInfo() {
        val selected = filesList.filter { it.isSelected }
        val count = selected.size
        val size = selected.sumOf { it.size }

        if (count > 0) {
            binding.tvSelectionInfo.text = "$count selected • ${formatFileSize(size)}"
            binding.btnCleanSelected.isEnabled = true && !isDeleting
            binding.btnCleanSelected.alpha = 1f
        } else {
            binding.tvSelectionInfo.text = "${args.categoryTitle} • ${filesList.size} files"
            binding.btnCleanSelected.isEnabled = false
            binding.btnCleanSelected.alpha = 0.5f
        }
    }

    private fun confirmDelete() {
        val selected = filesList.filter { it.isSelected }
        if (selected.isEmpty() || isDeleting || isNavigatingBack) return

        AlertDialog.Builder(requireContext())
            .setTitle("Delete Files")
            .setMessage("Delete ${selected.size} selected files permanently?")
            .setPositiveButton("Delete") { dialog, _ ->
                dialog.dismiss()
                deleteSelectedFiles(selected)
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                isDeleting = false
            }
            .setOnCancelListener {
                isDeleting = false
            }
            .show()

        // Set deleting flag when dialog is shown
        isDeleting = true
    }

    private fun deleteSelectedFiles(toDelete: List<WhatsAppItem>) {
        // Set deletion flag to prevent multiple triggers
        isDeleting = true
        binding.btnCleanSelected.isEnabled = false
        binding.btnCleanSelected.alpha = 0.5f

        lifecycleScope.launch(Dispatchers.IO) {
            var deleted = 0
            val successfullyDeleted = mutableListOf<WhatsAppItem>()

            toDelete.forEach { item ->
                try {
                    val file = File(item.filePath)
                    if (file.exists() && file.delete()) {
                        deleted++
                        successfullyDeleted.add(item)
                        // Also delete from thumbnails cache if exists
                        deleteThumbnailCache(item.filePath)
                    }
                } catch (e: Exception) {
                    Log.e("WhatsAppFiles", "Delete failed for ${item.filePath}", e)
                }
            }

            withContext(Dispatchers.Main) {
                // Reset deletion flag
                isDeleting = false

                if (successfullyDeleted.isNotEmpty()) {
                    // Update the list by removing successfully deleted items
                    val updatedList = filesList.filterNot { item ->
                        successfullyDeleted.any { it.filePath == item.filePath }
                    }

                    // Update both fragment and adapter with the new list
                    filesList = updatedList
                    fileAdapter.updateFiles(updatedList)

                    // Show success message
                    Toast.makeText(
                        requireContext(),
                        "Deleted $deleted file${if (deleted != 1) "s" else ""}",
                        Toast.LENGTH_LONG
                    ).show()

                    // Notify previous fragment to refresh
                    findNavController().previousBackStackEntry?.savedStateHandle?.set(
                        "whatsapp_files_deleted", true
                    )

                    // If all files are deleted, go back
                    if (filesList.isEmpty()) {
                        findNavController().popBackStack()
                    } else {
                        updateSelectionInfo()
                    }
                } else {
                    // No files were deleted, re-enable button
                    updateSelectionInfo()
                    Toast.makeText(
                        requireContext(),
                        "No files were deleted",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun deleteThumbnailCache(filePath: String) {
        // Clear Glide cache for the deleted file
        try {
            lifecycleScope.launch(Dispatchers.IO) {
                Glide.get(requireContext()).clearDiskCache()
            }
        } catch (e: Exception) {
            Log.e("WhatsAppFiles", "Failed to clear thumbnail cache", e)
        }
    }

    private fun showImagePreview(item: WhatsAppItem) {
        val dialog = Dialog(requireContext(), R.style.Theme_Black_NoTitleBar)
        val imageView = ImageView(requireContext())
        imageView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        imageView.scaleType = ImageView.ScaleType.FIT_CENTER
        imageView.setBackgroundColor(Color.BLACK)
        Glide.with(this).load(File(item.filePath)).into(imageView)

        // Close on click
        imageView.setOnClickListener { dialog.dismiss() }

        dialog.setContentView(imageView)
        dialog.show()
    }
    private fun showVideoPreview(item: WhatsAppItem) {
        openFileInExternalApp(requireContext(), item.filePath)
    }


    override fun onPause() {
        super.onPause()
        // Reset flags when fragment is paused
        isDeleting = false
        isNavigatingBack = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun getSelectedCount() = filesList.count { it.isSelected }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1_073_741_824 -> String.format("%.2f GB", size / 1_073_741_824.0)
            size >= 1_048_576 -> String.format("%.2f MB", size / 1_048_576.0)
            size >= 1024 -> String.format("%.2f KB", size / 1024.0)
            else -> "$size B"
        }
    }
}