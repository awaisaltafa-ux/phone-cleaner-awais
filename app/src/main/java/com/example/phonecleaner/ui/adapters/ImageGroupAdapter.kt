package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.data.model.ImageGroup
import com.example.phonecleaner.databinding.ItemImageGroupBinding

class ImageGroupAdapter(
    private val onImageClick: (Int, Int) -> Unit,
    private val onGroupHeaderClick: (Int) -> Unit,
    private val onImageSelectionChange: (Int, Int, Boolean) -> Unit
) : RecyclerView.Adapter<ImageGroupAdapter.ImageGroupViewHolder>() {
    
    private var imageGroups = listOf<ImageGroup>()
    
    fun updateGroups(groups: List<ImageGroup>) {
        imageGroups = groups
        notifyDataSetChanged()
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageGroupViewHolder {
        val binding = ItemImageGroupBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ImageGroupViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: ImageGroupViewHolder, position: Int) {
        holder.bind(imageGroups[position], position)
    }
    
    override fun getItemCount(): Int = imageGroups.size
    
    inner class ImageGroupViewHolder(
        private val binding: ItemImageGroupBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        private var currentGroupImages: List<com.example.phonecleaner.data.model.ImageMetaData> = emptyList()
        
        private val imageItemAdapter = ImageItemAdapter(
            onImageClick = { image ->
                // The click is already handled by the adapter to open in external app
                // If needed, we can also call the original callback
                val imageIndex = currentGroupImages.indexOfFirst { it.path == image.path }
                if (imageIndex != -1) {
                    onImageClick(bindingAdapterPosition, imageIndex)
                }
            },
            onSelectionChange = { image, isSelected ->
                // Handle checkbox selection change
                val imageIndex = currentGroupImages.indexOfFirst { it.path == image.path }
                if (imageIndex != -1) {
                    onImageSelectionChange(bindingAdapterPosition, imageIndex, isSelected)
                }
            }
        )
        
        init {
            binding.recyclerViewImages.apply {
                adapter = imageItemAdapter
                layoutManager = androidx.recyclerview.widget.GridLayoutManager(context, 2)
            }
        }
        
        fun bind(group: ImageGroup, groupIndex: Int) {
            binding.tvGroupTitle.text = "Set ${group.setId}:"
            
            // Set click listener for group header
            binding.tvGroupTitle.setOnClickListener {
                onGroupHeaderClick(groupIndex)
            }
            
            // Store current group images for index lookup
            currentGroupImages = group.images
            
            // Update the nested RecyclerView with images
            // updateImages already syncs selection state from the data model
            imageItemAdapter.updateImages(group.images)
        }
    }
}


