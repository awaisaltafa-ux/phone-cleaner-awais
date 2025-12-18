package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.QuickScanChildModel
import com.example.phonecleaner.data.model.QuickScanParentCategory
import com.example.phonecleaner.data.model.QuickScanParentWithChild
import com.example.phonecleaner.databinding.ItemQuickScanChildBinding
import com.example.phonecleaner.databinding.ItemQuickScanParentBinding
import android.text.format.Formatter
import com.example.phonecleaner.utils.formatFileSize

/**
 * Adapter for QuickScan parent categories with nested children
 */
class QuickScanAdapter(
    private val onParentClick: (Long) -> Unit,
    private val onParentSelectionClick: (Long) -> Unit,
    private val onChildSelectionClick: (Long, String) -> Unit
) : ListAdapter<QuickScanParentWithChild, QuickScanAdapter.QuickScanViewHolder>(QuickScanDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuickScanViewHolder {
        val binding = ItemQuickScanParentBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return QuickScanViewHolder(binding)
    }

    override fun onBindViewHolder(holder: QuickScanViewHolder, position: Int) {
        val category = getItem(position)
        holder.bind(category)
    }

    inner class QuickScanViewHolder(
        private val binding: ItemQuickScanParentBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private lateinit var childAdapter: QuickScanChildAdapter

        fun bind(category: QuickScanParentWithChild) {
            val parent = category.parent
            val context = binding.root.context

            // Set category name based on parentCategory enum
            binding.tvCategoryName.text = getCategoryName(context, parent.parentCategory)

            // Set details: "selectedSize/totalSize - selectedCount/totalCount items"
            val selectedSize = category.children.filter { it.isSelected }.sumOf { it.fileSize }
            val selectedCount = category.children.count { it.isSelected }
            val selectedSizeFormatted = Formatter.formatFileSize(context, selectedSize)
            val totalSizeFormatted = Formatter.formatFileSize(context, parent.totalFileSize)
            
            binding.tvCategoryDetails.text = context.getString(
                R.string.string_quick_scan_patent_details,
                selectedSizeFormatted,
                totalSizeFormatted,
                selectedCount,
                parent.totalFileCount
            )

            // Set checkbox state
            updateCheckboxState(parent)

            // Set expand/collapse icon - rotate based on expanded state
            binding.ivExpandCollapse.rotation = if (parent.isExpanded) 270f else 90f

            // Setup children RecyclerView
            setupChildrenRecyclerView(category)

            // Show/hide children based on expansion state
            binding.rvChildren.isVisible = parent.isExpanded

            // Click listeners
            binding.root.setOnClickListener {
                onParentClick(parent.id)
            }

            binding.cbParent.setOnCheckedChangeListener { _, isChecked ->
                // Only trigger if state actually changed
                if (isChecked != parent.isAllSelected) {
                    onParentSelectionClick(parent.id)
                }
            }
        }

        private fun updateCheckboxState(parent: com.example.phonecleaner.data.model.QuickScanParentModel) {
            binding.cbParent.apply {
                setOnCheckedChangeListener(null)
                isChecked = parent.isAllSelected
                // For partial selection, we show as unchecked but could add visual indicator
                // The checkbox_square_selector handles checked/unchecked states
            }
        }

        private fun setupChildrenRecyclerView(category: QuickScanParentWithChild) {
            val parentId = category.parent.id
            
            // Always create a new adapter to ensure correct parentId binding
            // This prevents issues with ViewHolder recycling and parentId mismatches
            childAdapter = QuickScanChildAdapter(
                parentId = parentId,
                onChildSelectionClick = { currentParentId, childFilePath ->
                    // Always use the current parentId from the adapter
                    onChildSelectionClick(currentParentId, childFilePath)
                }
            )

            binding.rvChildren.apply {
                layoutManager = LinearLayoutManager(context)
                adapter = childAdapter
                isNestedScrollingEnabled = false
            }
            
            childAdapter.submitList(category.children)
        }

        private fun getCategoryName(context: android.content.Context, category: QuickScanParentCategory): String {
            return when (category) {
                QuickScanParentCategory.HIDDEN_CACHES -> context.getString(R.string.string_hidden_caches)
                QuickScanParentCategory.VISIBLE_CACHES -> context.getString(R.string.string_visible_caches)
                QuickScanParentCategory.TEMP_FILES -> context.getString(R.string.temp_files)
                QuickScanParentCategory.EMPTY_FOLDERS -> context.getString(R.string.empty_folders)
                QuickScanParentCategory.THUMBNAILS -> context.getString(R.string.thumbnails)
                QuickScanParentCategory.KEY_CACHE -> context.getString(R.string.Key_cache)
                QuickScanParentCategory.INSTALLED_APKS -> context.getString(R.string.installed_apks)
                QuickScanParentCategory.KEY_TRASH -> context.getString(R.string.Key_trash)
                QuickScanParentCategory.DOWNLOADS -> context.getString(R.string.downloads)
                QuickScanParentCategory.LARGE_OLD_FILES -> context.getString(R.string.large_old_files)
            }
        }
    }

    class QuickScanDiffCallback : DiffUtil.ItemCallback<QuickScanParentWithChild>() {
        override fun areItemsTheSame(
            oldItem: QuickScanParentWithChild,
            newItem: QuickScanParentWithChild
        ): Boolean {
            return oldItem.parent.id == newItem.parent.id
        }

        override fun areContentsTheSame(
            oldItem: QuickScanParentWithChild,
            newItem: QuickScanParentWithChild
        ): Boolean {
            return oldItem.parent == newItem.parent &&
                    oldItem.children == newItem.children
        }
    }
}

/**
 * Adapter for individual child items within a category
 */
class QuickScanChildAdapter(
    private var parentId: Long,
    private val onChildSelectionClick: (Long, String) -> Unit
) : ListAdapter<QuickScanChildModel, QuickScanChildAdapter.QuickScanChildViewHolder>(
    QuickScanChildDiffCallback()
) {

    fun updateParentId(newParentId: Long) {
        parentId = newParentId
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): QuickScanChildViewHolder {
        val binding = ItemQuickScanChildBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return QuickScanChildViewHolder(binding)
    }

    override fun onBindViewHolder(holder: QuickScanChildViewHolder, position: Int) {
        val child = getItem(position)
        holder.bind(child)
    }

    inner class QuickScanChildViewHolder(
        private val binding: ItemQuickScanChildBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(child: QuickScanChildModel) {
            // Capture current parentId and childFilePath for use in listeners
            val currentParentId = this@QuickScanChildAdapter.parentId
            val currentChildFilePath = child.filePath

            // Set file name
            binding.tvFileName.text = child.fileName

            // Set file size
            binding.tvFileSize.text = child.fileSize.formatFileSize()

            // Set checkbox state - remove listener first to avoid triggering during binding
            binding.cbChild.apply {
                // Remove listener first to prevent triggering during binding
                setOnCheckedChangeListener(null)
                
                // Set the current state from the model
                isChecked = child.isSelected
                
                // Handle checkbox state changes - always call callback when user interacts
                // The listener is removed during binding, so any trigger here is user-initiated
                setOnCheckedChangeListener { _, _ ->
                    // Always call callback - ViewModel will handle state toggle
                    onChildSelectionClick(currentParentId, currentChildFilePath)
                }
            }
            
            // Handle item click (anywhere on the row)
            binding.root.setOnClickListener {
                // Toggle checkbox - this will trigger the checked change listener
                binding.cbChild.isChecked = !binding.cbChild.isChecked
            }

            // Load thumbnail for images/videos
            loadThumbnail(child)
        }

        private fun loadThumbnail(child: QuickScanChildModel) {
            val isImage = child.fileExtension.lowercase() in listOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
            val isVideo = child.fileExtension.lowercase() in listOf("mp4", "3gp", "mkv", "avi", "mov")

            if (isImage || isVideo) {
                binding.ivFileIcon.isVisible = true
                binding.ivFileIconDefault.isVisible = false
                
                Glide.with(binding.root.context)
                    .load(child.filePath)
                    .centerCrop()
                    .into(binding.ivFileIcon)
            } else {
                binding.ivFileIcon.isVisible = false
                binding.ivFileIconDefault.isVisible = true
                // Set default icon based on file type
                when {
                    child.isAppData -> {
                        // Use APK icon - use file icon if android icon doesn't exist
                        binding.ivFileIconDefault.setImageResource(R.drawable.ic_thumbnail_document)
                    }
                    child.isFileDirectory -> {
                        binding.ivFileIconDefault.setImageResource(R.drawable.ic_folder_thumbnail)
                    }
                    else -> {
                        binding.ivFileIconDefault.setImageResource(R.drawable.ic_thumbnail_document)
                    }
                }
            }
        }
    }

    class QuickScanChildDiffCallback : DiffUtil.ItemCallback<QuickScanChildModel>() {
        override fun areItemsTheSame(
            oldItem: QuickScanChildModel,
            newItem: QuickScanChildModel
        ): Boolean {
            return oldItem.filePath == newItem.filePath
        }

        override fun areContentsTheSame(
            oldItem: QuickScanChildModel,
            newItem: QuickScanChildModel
        ): Boolean {
            return oldItem == newItem
        }
    }
}

