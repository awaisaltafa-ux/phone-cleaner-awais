package com.example.phonecleaner.ui.adapters

import android.net.Uri
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.bumptech.glide.request.RequestOptions
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.databinding.ItemImageBinding
import com.example.phonecleaner.utils.formatFileSize

class ImageItemAdapter(
    private val onImageClick: (ImageMetaData) -> Unit,
    private val onSelectionChange: (ImageMetaData, Boolean) -> Unit
) : RecyclerView.Adapter<ImageItemAdapter.ImageItemViewHolder>() {

    private var images = listOf<ImageMetaData>()
    private val selectedImages = mutableSetOf<String>()
    private var recyclerView: RecyclerView? = null

    fun updateImages(newImages: List<ImageMetaData>) {
        images = newImages
        // Sync internal selection set with data model
        selectedImages.clear()
        newImages.forEach { image ->
            if (image.isSelected) {
                selectedImages.add(image.path)
            }
        }
        // Use post to avoid calling during layout pass
        recyclerView?.post { notifyDataSetChanged() }
    }
    
    fun updateItemSelection(imagePath: String, isSelected: Boolean) {
        val wasSelected = selectedImages.contains(imagePath)
        if (isSelected && !wasSelected) {
            selectedImages.add(imagePath)
        } else if (!isSelected && wasSelected) {
            selectedImages.remove(imagePath)
        } else {
            return
        }
        
        val position = images.indexOfFirst { it.path == imagePath }
        if (position != -1) {
            // Use post to avoid calling during layout pass
            recyclerView?.post { notifyItemChanged(position) }
        }
    }
    
    fun selectAll(isSelected: Boolean) {
        if (isSelected) {
            images.forEach { selectedImages.add(it.path) }
        } else {
            selectedImages.clear()
        }
        // Use post to avoid calling during layout pass
        recyclerView?.post { notifyDataSetChanged() }
    }
    
    fun getSelectedCount(): Int = selectedImages.size
    
    fun getSelectedImages(): List<ImageMetaData> {
        return images.filter { selectedImages.contains(it.path) }
    }
    
    fun getImages(): List<ImageMetaData> = images
    
    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }
    
    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageItemViewHolder {
        val binding = ItemImageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ImageItemViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ImageItemViewHolder, position: Int) {
        holder.bind(images[position], position)
    }

    override fun getItemCount(): Int = images.size

    inner class ImageItemViewHolder(
        private val binding: ItemImageBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(image: ImageMetaData, position: Int) {
            // Load image using Coil
            try {
                // Try to load from URI first, fallback to path
                val loadTarget = if (image.uri.isNotEmpty()) {
                    Uri.parse(image.uri)
                } else {
                    android.net.Uri.fromFile(java.io.File(image.path))
                }

                Log.d("ImageItemAdapter", "Loading image: $loadTarget")

                // Load image thumbnail using Glide
                Glide.with(binding.root.context)
                    .load(loadTarget)
                    .apply(
                        RequestOptions()
                            .transform(RoundedCorners(16))
                            .centerCrop()
                    )
                    .into(binding.ivImageThumbnail)
                /*
                 binding.ivImageThumbnail.load(loadTarget) {
                     crossfade(true)
                     placeholder(android.R.drawable.ic_menu_gallery)
                     error(android.R.drawable.ic_menu_report_image)
                     size(80)
                 }*/
            } catch (e: Exception) {
                Log.e("ImageItemAdapter", "Error loading image: ${e.message}")
                // Fallback to error image
                binding.ivImageThumbnail.setImageResource(android.R.drawable.ic_menu_report_image)
            }

            // Set image size only (name and dimensions removed from layout)
            binding.tvImageSize.text = image.getFormattedSize()

            // Update selection state - use data model as source of truth
            val isSelected = image.isSelected
            
            // Set click listeners
            binding.root.setOnClickListener {
                // Open image in external app for preview
                com.example.phonecleaner.utils.openFileInExternalApp(
                    binding.root.context,
                    image.path
                )
            }
            
            // Remove listener before setting state to avoid triggering during binding
            binding.cbSelect.setOnCheckedChangeListener(null)
            binding.cbSelect.isChecked = isSelected
            
            binding.cbSelect.setOnCheckedChangeListener { _, isChecked ->
                // Only trigger callback if state actually changed and not during binding
                if (isChecked != isSelected) {
                    onSelectionChange(image, isChecked)
                }
            }
        }
    }
}


