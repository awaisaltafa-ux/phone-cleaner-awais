package com.example.phonecleaner.ui.adapters

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.data.model.FileManagerCategoryItem
import com.example.phonecleaner.databinding.ItemFileManagerCategoryBinding

class FileManagerCategoryAdapter(
    private val onItemClick: (FileManagerCategoryItem) -> Unit
) : ListAdapter<FileManagerCategoryItem, FileManagerCategoryAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemFileManagerCategoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CategoryViewHolder(
        private val binding: ItemFileManagerCategoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val thumbnailAdapter = CategoryThumbnailAdapter()

        init {
            binding.rvThumbnails.apply {
                layoutManager = GridLayoutManager(context, 5) // 5 columns
                adapter = thumbnailAdapter
            }
        }

        fun bind(item: FileManagerCategoryItem) {
            binding.apply {
                tvTitle.text = item.title
                tvSubtitle.text = item.subtitle

                // Update thumbnail grid with actual thumbnail paths
                Log.d("filePatheNew", "bind: ${item.title} ${item.thumbnailPaths.size}")
                thumbnailAdapter.updateThumbnails(thumbnailPaths = item.thumbnailPaths, fileType = item.fileType)

                // Set click listener
                root.setOnClickListener {
                    onItemClick(item)
                }
            }
        }
    }

    class CategoryDiffCallback : DiffUtil.ItemCallback<FileManagerCategoryItem>() {
        override fun areItemsTheSame(
            oldItem: FileManagerCategoryItem,
            newItem: FileManagerCategoryItem
        ): Boolean {
            return oldItem.fileType == newItem.fileType
        }

        override fun areContentsTheSame(
            oldItem: FileManagerCategoryItem,
            newItem: FileManagerCategoryItem
        ): Boolean {
            return oldItem == newItem
        }
    }
}
