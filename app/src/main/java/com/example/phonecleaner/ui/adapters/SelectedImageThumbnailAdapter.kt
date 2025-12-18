package com.example.phonecleaner.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.phonecleaner.data.model.ImageMetaData
import com.example.phonecleaner.databinding.ItemSelectedImageThumbnailBinding

class SelectedImageThumbnailAdapter(
    private val onThumbnailClick: (Int) -> Unit
) : RecyclerView.Adapter<SelectedImageThumbnailAdapter.ViewHolder>() {

    private var images = listOf<ImageMetaData>()
    private var selectedIndex = 0

    fun updateImages(newImages: List<ImageMetaData>) {
        images = newImages
        notifyDataSetChanged()
    }

    fun setSelectedIndex(index: Int) {
        val previousIndex = selectedIndex
        selectedIndex = index
        notifyItemChanged(previousIndex)
        notifyItemChanged(index)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSelectedImageThumbnailBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(images[position], position == selectedIndex)
    }

    override fun getItemCount(): Int = images.size

    inner class ViewHolder(
        private val binding: ItemSelectedImageThumbnailBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(image: ImageMetaData, isSelected: Boolean) {
            val uri = if (image.uri.isNotEmpty()) {
                Uri.parse(image.uri)
            } else {
                android.net.Uri.fromFile(java.io.File(image.path))
            }

            Glide.with(binding.root.context)
                .load(uri)
                .into(binding.ivThumbnail)

//            binding.ivThumbnail.load(uri) {
//                crossfade(true)
//                size(100)
//            }

            binding.selectedStroke.isVisible = isSelected

            binding.root.setOnClickListener {
                // Open image in external app for preview
//                com.example.phonecleaner.utils.openFileInExternalApp(
//                    binding.root.context,
//                    image.path
//                )
                // Also call the original callback
                onThumbnailClick(adapterPosition)
            }
        }
    }
}

