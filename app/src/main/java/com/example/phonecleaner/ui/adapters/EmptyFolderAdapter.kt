package com.example.phonecleaner.ui.adapters

import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.databinding.ItemEmptyFolderBinding
import java.io.File

class EmptyFolderAdapter(
    private val onItemClick: (File) -> Unit,
    private val onSelectionChange: (File, Boolean) -> Unit
) : ListAdapter<File, EmptyFolderAdapter.EmptyFolderViewHolder>(EmptyFolderDiffCallback()) {

    private val selectedFolders = mutableSetOf<String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EmptyFolderViewHolder {
        val binding = ItemEmptyFolderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return EmptyFolderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EmptyFolderViewHolder, position: Int) {
        val item = getItem(position)
        Log.d("EmptyFolderAdapter", "Binding item at position $position: ${item.name}")
        holder.bind(item)
    }
    
    override fun getItemCount(): Int {
        val count = super.getItemCount()
        Log.d("EmptyFolderAdapter", "getItemCount: $count")
        return count
    }

    fun updateItemSelection(folderPath: String, isSelected: Boolean) {
        val wasSelected = selectedFolders.contains(folderPath)
        if (isSelected && !wasSelected) {
            selectedFolders.add(folderPath)
        } else if (!isSelected && wasSelected) {
            selectedFolders.remove(folderPath)
        } else {
            return
        }

        val position = currentList.indexOfFirst { it.absolutePath == folderPath }
        if (position != -1) {
            notifyItemChanged(position)
        }
    }

    fun selectAll(isSelected: Boolean) {
        if (isSelected) {
            currentList.forEach { folder ->
                selectedFolders.add(folder.absolutePath)
            }
        } else {
            selectedFolders.clear()
        }
        notifyDataSetChanged()
    }

    fun getSelectedCount(): Int = selectedFolders.size

    fun getSelectedFolders(): List<File> {
        return currentList.filter { selectedFolders.contains(it.absolutePath) }
    }

    inner class EmptyFolderViewHolder(
        private val binding: ItemEmptyFolderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var isBinding = false

        fun bind(folder: File) {
            binding.apply {
                isBinding = true

                tvFolderName.text = folder.name
                tvFolderPath.text = folder.absolutePath

                val isSelected = selectedFolders.contains(folder.absolutePath)
                cbSelect.isChecked = isSelected

                root.setOnClickListener {
                    onItemClick(folder)
                }

                cbSelect.setOnCheckedChangeListener { _, isChecked ->
                    if (!isBinding) {
                        onSelectionChange(folder, isChecked)
                    }
                }

                isBinding = false
            }
        }
    }

    class EmptyFolderDiffCallback : DiffUtil.ItemCallback<File>() {
        override fun areItemsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.absolutePath == newItem.absolutePath
        }

        override fun areContentsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.absolutePath == newItem.absolutePath
        }
    }
}

