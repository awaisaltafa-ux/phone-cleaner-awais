package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.phonecleaner.data.model.AppListingItem
import com.example.phonecleaner.databinding.ItemAppListingBinding

class AppListingAdapter(
    private var items: List<AppListingItem>,
    private val onItemClick: (AppListingItem) -> Unit,
    private val onSelectionChange: (AppListingItem, Boolean) -> Unit
) : RecyclerView.Adapter<AppListingAdapter.AppListingViewHolder>() {

    private var recyclerView: RecyclerView? = null

    class AppListingViewHolder(
        private val binding: ItemAppListingBinding,
        private val onItemClick: (AppListingItem) -> Unit,
        private val onSelectionChange: (AppListingItem, Boolean) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AppListingItem) {
            binding.apply {
                tvAppName.text = item.appName
                tvAppMetric.text = item.metric
                
                // Remove listener temporarily to avoid triggering during binding
                cbAppSelection.setOnCheckedChangeListener(null)
                cbAppSelection.isChecked = item.isSelected

                // Load app icon
                try {
                    val context = binding.root.context
                    val packageManager = context.packageManager
                    val appInfo = packageManager.getApplicationInfo(item.packageName, 0)
                    val appIcon = packageManager.getApplicationIcon(appInfo)

                    Glide.with(context)
                        .load(appIcon)
                        .into(ivAppIcon)
                } catch (e: Exception) {
                    // Keep default background if icon can't be loaded
                }

                // Set click listeners
                root.setOnClickListener {
                    onItemClick(item)
                }

                // Set listener after binding to avoid conflicts
                cbAppSelection.setOnCheckedChangeListener { _, isChecked ->
                    onSelectionChange(item, isChecked)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppListingViewHolder {
        val binding = ItemAppListingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AppListingViewHolder(binding, onItemClick, onSelectionChange)
    }

    override fun onBindViewHolder(holder: AppListingViewHolder, position: Int) {
        val item = items[position]
        holder.bind(item)
    }

    override fun getItemCount(): Int = items.size

    override fun getItemId(position: Int): Long {
        return items[position].packageName.hashCode().toLong()
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    fun updateItems(newItems: List<AppListingItem>) {
        items = newItems
        // Use post to avoid calling notifyDataSetChanged during layout pass
        recyclerView?.post {
            notifyDataSetChanged()
        }
    }

    fun updateItemSelection(packageName: String, isSelected: Boolean) {
        val index = items.indexOfFirst { it.packageName == packageName }
        if (index != -1) {
            val updatedItem = items[index].copy(isSelected = isSelected)
            val updatedItems = items.toMutableList()
            updatedItems[index] = updatedItem
            items = updatedItems
            // Use post to avoid calling notifyItemChanged during layout pass
            recyclerView?.post {
                notifyItemChanged(index)
            }
        }
    }

    fun selectAll(selectAll: Boolean) {
        val updatedItems = items.map { it.copy(isSelected = selectAll) }
        items = updatedItems
        // Use post to avoid calling notifyDataSetChanged during layout pass
        recyclerView?.post {
            notifyDataSetChanged()
        }
    }

    fun selectAllFromViewModel(selectAll: Boolean) {
        val updatedItems = items.map { it.copy(isSelected = selectAll) }
        items = updatedItems
        // Use post to avoid calling notifyDataSetChanged during layout pass
        recyclerView?.post {
            notifyDataSetChanged()
        }
    }

    fun getSelectedItems(): List<AppListingItem> = items.filter { it.isSelected }

    fun getSelectedCount(): Int = items.count { it.isSelected }
}
