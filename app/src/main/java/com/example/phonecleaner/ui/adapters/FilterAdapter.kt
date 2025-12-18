package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.ItemFilterOptionBinding
import com.example.phonecleaner.ui.dialogs.FileManagerFilterBottomSheet

class FilterAdapter(
    private val onItemClick: (String) -> Unit
) : ListAdapter<FileManagerFilterBottomSheet.FilterOption, FilterAdapter.FilterViewHolder>(FilterDiffCallback()) {

    private var selectedItem: String = ""

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FilterViewHolder {
        val binding = ItemFilterOptionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FilterViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FilterViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun setSelectedItem(value: String) {
        val oldSelected = selectedItem
        selectedItem = value
        
        // Notify changes for both old and new selected items
        currentList.forEachIndexed { index, item ->
            if (item.value == oldSelected || item.value == selectedItem) {
                notifyItemChanged(index)
            }
        }
    }

    fun getSelectedItem(): String = selectedItem

    inner class FilterViewHolder(
        private val binding: ItemFilterOptionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: FileManagerFilterBottomSheet.FilterOption) {
            binding.apply {
                tvFilterOption.text = item.displayName
                
                // Set selection state
                val isSelected = item.value == selectedItem
                cbFilterOption.isChecked = isSelected
                
                // Update background color based on selection
                val backgroundColor = if (isSelected) {
                    ContextCompat.getColor(root.context, R.color.blue)
                } else {
                    ContextCompat.getColor(root.context, R.color.light_gray)
                }
                root.setBackgroundColor(backgroundColor)
                
                // Set click listener
                root.setOnClickListener {
                    onItemClick(item.value)
                }
                
                cbFilterOption.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        onItemClick(item.value)
                    }
                }
            }
        }
    }

    class FilterDiffCallback : DiffUtil.ItemCallback<FileManagerFilterBottomSheet.FilterOption>() {
        override fun areItemsTheSame(
            oldItem: FileManagerFilterBottomSheet.FilterOption,
            newItem: FileManagerFilterBottomSheet.FilterOption
        ): Boolean {
            return oldItem.value == newItem.value
        }

        override fun areContentsTheSame(
            oldItem: FileManagerFilterBottomSheet.FilterOption,
            newItem: FileManagerFilterBottomSheet.FilterOption
        ): Boolean {
            return oldItem == newItem
        }
    }
}
