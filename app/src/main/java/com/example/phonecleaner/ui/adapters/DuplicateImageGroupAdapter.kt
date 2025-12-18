package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.phonecleaner.data.model.DuplicateImageGroup
import com.example.phonecleaner.data.model.DuplicateImageModel
import com.example.phonecleaner.databinding.ItemDuplicateImageBinding
import com.example.phonecleaner.databinding.ItemDuplicateImageGroupBinding
import java.text.SimpleDateFormat
import java.util.*

/**
 * RecyclerView adapter for displaying duplicate image groups
 * Each group shows thumbnails of duplicate images with selection states
 */
class DuplicateImageGroupAdapter(
    private val onImageClick: (DuplicateImageModel, String) -> Unit,
    private val onImageSelectionChange: (DuplicateImageModel, String) -> Unit
) : ListAdapter<DuplicateImageGroup, DuplicateImageGroupAdapter.DuplicateGroupViewHolder>(DuplicateGroupDiffCallback()) {

    // Track which images are selected for deletion
    private val selectedImages = mutableSetOf<String>()
    
    // Track which image in each group is kept (not selected)
    private val keptImagesPerGroup = mutableMapOf<String, String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DuplicateGroupViewHolder {
        val binding = ItemDuplicateImageGroupBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DuplicateGroupViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DuplicateGroupViewHolder, position: Int) {
        val group = getItem(position)
        holder.bind(group)
    }

    /**
     * Updates the selection state for images
     */
    fun updateSelectionState(selectedPaths: Set<String>, keptImages: Map<String, String>) {
        selectedImages.clear()
        selectedImages.addAll(selectedPaths)
        
        keptImagesPerGroup.clear()
        keptImagesPerGroup.putAll(keptImages)
        
        notifyDataSetChanged()
    }

    /**
     * Gets the count of selected images
     */
    fun getSelectedCount(): Int = selectedImages.size

    inner class DuplicateGroupViewHolder(
        private val binding: ItemDuplicateImageGroupBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(group: DuplicateImageGroup) {
            // Set group information
            binding.tvGroupTitle.text = "Set ${adapterPosition + 1}:"
//            binding.tvGroupCount.text = "${group.groupSize} images"
            
            // Format total size
            val formattedSize = android.text.format.Formatter.formatFileSize(
                binding.root.context,
                group.totalSize
            )
//            binding.tvGroupSize.text = formattedSize

            // Setup RecyclerView for images in this group
            setupImagesRecyclerView(group)
        }

        private fun setupImagesRecyclerView(group: DuplicateImageGroup) {
            val imageAdapter = DuplicateImageAdapter(
                onImageClick = { image -> onImageClick(image, group.groupId) },
                onImageSelectionChange = { image, isSelected -> 
                    // The outer adapter's callback signature is (DuplicateImageModel, String)
                    // but we're handling the boolean here, so we just call the callback
                    // The viewModel will handle the selection state
                    onImageSelectionChange(image, group.groupId)
                }
            )
            
            binding.rvImages.apply {
                adapter = imageAdapter
                layoutManager = androidx.recyclerview.widget.GridLayoutManager(context, 2)
            }
            
            // Update adapter with selection state
            imageAdapter.updateSelectionState(selectedImages, keptImagesPerGroup[group.groupId])
            imageAdapter.submitList(group.images)
        }
    }

    /**
     * DiffUtil callback for efficient list updates
     */
    class DuplicateGroupDiffCallback : DiffUtil.ItemCallback<DuplicateImageGroup>() {
        override fun areItemsTheSame(oldItem: DuplicateImageGroup, newItem: DuplicateImageGroup): Boolean {
            return oldItem.groupId == newItem.groupId
        }

        override fun areContentsTheSame(oldItem: DuplicateImageGroup, newItem: DuplicateImageGroup): Boolean {
            return oldItem == newItem
        }
    }
}

/**
 * Adapter for individual images within a duplicate group
 */
class DuplicateImageAdapter(
    private val onImageClick: (DuplicateImageModel) -> Unit,
    private val onImageSelectionChange: (DuplicateImageModel, Boolean) -> Unit
) : ListAdapter<DuplicateImageModel, DuplicateImageAdapter.DuplicateImageViewHolder>(DuplicateImageDiffCallback()) {

    private val selectedImages = mutableSetOf<String>()
    private var keptImagePath: String? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DuplicateImageViewHolder {
        val binding = ItemDuplicateImageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DuplicateImageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DuplicateImageViewHolder, position: Int) {
        val image = getItem(position)
        holder.bind(image)
    }

    fun updateSelectionState(selectedPaths: Set<String>, keptPath: String?) {
        selectedImages.clear()
        selectedImages.addAll(selectedPaths)
        keptImagePath = keptPath
        notifyDataSetChanged()
    }

    inner class DuplicateImageViewHolder(
        private val binding: ItemDuplicateImageBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(image: DuplicateImageModel) {
            // Load image thumbnail using Glide
            Glide.with(binding.root.context)
                .load(image.filePath)
                .apply(
                    RequestOptions()
                        .transform(RoundedCorners(16))
                        .centerCrop()
                )
                .into(binding.ivImageThumbnail)

            // Set file size
            val formattedSize = android.text.format.Formatter.formatFileSize(
                binding.root.context,
                image.fileSize
            )
            binding.tvImageSize.text = formattedSize

            // Set selection state
            val isSelected = selectedImages.contains(image.filePath)
            val isKept = keptImagePath == image.filePath
            
//            updateSelectionUI(isSelected, isKept)

            // Set click listeners
            binding.root.setOnClickListener {
                // Open image in external app for preview
                com.example.phonecleaner.utils.openFileInExternalApp(
                    binding.root.context,
                    image.filePath
                )
            }

            // Remove listener before setting checkbox state to avoid triggering during binding
            binding.cbSelect.setOnCheckedChangeListener(null)
            binding.cbSelect.isChecked = isSelected
            binding.cbSelect.isEnabled = !isKept
            
            binding.cbSelect.setOnCheckedChangeListener { _, isChecked ->
                if (!isKept) {
                    // Only trigger callback if image can be selected
                    onImageSelectionChange(image, isChecked)
                }
            }
        }

    }

    class DuplicateImageDiffCallback : DiffUtil.ItemCallback<DuplicateImageModel>() {
        override fun areItemsTheSame(oldItem: DuplicateImageModel, newItem: DuplicateImageModel): Boolean {
            return oldItem.filePath == newItem.filePath
        }

        override fun areContentsTheSame(oldItem: DuplicateImageModel, newItem: DuplicateImageModel): Boolean {
            return oldItem == newItem
        }
    }
}
