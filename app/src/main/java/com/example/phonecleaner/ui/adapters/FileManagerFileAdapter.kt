package com.example.phonecleaner.ui.adapters

import android.text.format.Formatter.formatFileSize
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.FileManagerModel
import com.example.phonecleaner.databinding.ItemFileManagerFileBinding
import com.example.phonecleaner.databinding.ItemFileManagerFileGridBinding
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.request.RequestOptions
import android.net.Uri
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.utils.formatFileSize
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FileManagerFileAdapter(
    private val onItemClick: (FileManagerModel) -> Unit,
    private val onSelectionChange: (FileManagerModel, Boolean) -> Unit
) : ListAdapter<FileManagerModel, RecyclerView.ViewHolder>(FileDiffCallback()) {

    private val selectedFiles = mutableSetOf<String>()
    private var isGrid = true
    private var recyclerView: RecyclerView? = null

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        this.recyclerView = null
    }

    override fun getItemViewType(position: Int): Int = if (isGrid) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == 1) {
            val binding = ItemFileManagerFileGridBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            GridViewHolder(binding)
        } else {
            val binding = ItemFileManagerFileBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            ListViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is GridViewHolder -> holder.bind(getItem(position))
            is ListViewHolder -> holder.bind(getItem(position))
        }
    }

    fun updateItemSelection(filePath: String, isSelected: Boolean) {
        val wasSelected = selectedFiles.contains(filePath)
        if (isSelected && !wasSelected) {
            selectedFiles.add(filePath)
        } else if (!isSelected && wasSelected) {
            selectedFiles.remove(filePath)
        } else {
            // No change needed, avoid unnecessary notification
            return
        }
        
        // Find the position of the changed item and notify only that position
        val position = currentList.indexOfFirst { it.filePath == filePath }
        if (position != -1) {
            recyclerView?.post { notifyItemChanged(position) }
        }
    }

    fun selectAllFromViewModel(isSelected: Boolean) {
        if (isSelected) {
            currentList.forEach { file ->
                selectedFiles.add(file.filePath)
            }
        } else {
            selectedFiles.clear()
        }
        // Use post to avoid calling notifyDataSetChanged during layout/scroll
        recyclerView?.post { notifyDataSetChanged() }
    }

    fun getSelectedCount(): Int = selectedFiles.size

    fun getSelectedFiles(): List<FileManagerModel> {
        return currentList.filter { selectedFiles.contains(it.filePath) }
    }

    inner class ListViewHolder(
        private val binding: ItemFileManagerFileBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var isBinding = false

        fun bind(file: FileManagerModel) {
            binding.apply {
                isBinding = true
                
                tvFileName.text = file.fileName
                tvFileSize.text = file.fileSize.formatFileSize()
                tvFileDate.text = formatDate(file.lastModified)
                tvFileLocation.text = file.fileParentName

                // Set file type icon
                val iconRes = when (file.fileType) {
                    FileType.VIDEO -> R.drawable.ic_video
                    FileType.IMAGE -> R.drawable.ic_image
                    FileType.AUDIO -> R.drawable.ic_thumbnail_audio
                    FileType.DOCUMENT -> R.drawable.ic_thumbnail_document
                    else -> R.drawable.ic_file
                }
                ivFileIcon.setImageResource(iconRes)

                // Set selection state
                val isSelected = selectedFiles.contains(file.filePath)
                cbSelect.isChecked = isSelected

                // Set click listeners
                root.setOnClickListener {
                    onItemClick(file)
                }

                cbSelect.setOnCheckedChangeListener { _, isChecked ->
                    // Only trigger callback if not during binding
                    if (!isBinding) {
                        onSelectionChange(file, isChecked)
                    }
                }
                
                isBinding = false
            }
        }
        private fun formatDate(timestamp: Long): String {
            val date = Date(timestamp)
            val format = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            return format.format(date)
        }
    }

    inner class GridViewHolder(
        private val binding: ItemFileManagerFileGridBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var isBinding = false

        fun bind(file: FileManagerModel) {
            binding.apply {
                isBinding = true
                
                // Load actual thumbnail if image/video; fallback to generic icon
                when (file.fileType) {
                    FileType.IMAGE -> {
                        Glide.with(ivThumb)
                            .load(File(file.filePath))
                            .thumbnail(0.25f)
                            .transform(CenterCrop())
                            .placeholder(R.drawable.ic_image)
                            .error(R.drawable.ic_image)
                            .into(ivThumb)
                    }
                    FileType.VIDEO -> {
                        val req = RequestOptions().frame(300_000L) // ~0.3s frame
                        Glide.with(ivThumb)
                            .asBitmap()
                            .load(Uri.fromFile(File(file.filePath)))
                            .apply(req)
                            .transform(CenterCrop())
                            .placeholder(R.drawable.ic_video)
                            .error(R.drawable.ic_video)
                            .into(ivThumb)
                    }
                    FileType.AUDIO -> {
                        Glide.with(ivThumb)
                            .load(Uri.fromFile(File(file.filePath)))
                            .placeholder(R.drawable.ic_thumbnail_audio)
                            .error(R.drawable.ic_thumbnail_audio)
                            .into(ivThumb)
                    }
                    FileType.DOCUMENT -> {
                        Glide.with(ivThumb)
                            .load(Uri.fromFile(File(file.filePath)))
                            .placeholder(R.drawable.ic_thumbnail_document)
                            .error(R.drawable.ic_thumbnail_document)
                            .into(ivThumb)
                    }
                    else -> {
                        ivThumb.setImageResource(R.drawable.ic_thumbnail_document)
                    }
                }

                val isSelected = selectedFiles.contains(file.filePath)
                cbSelect.isChecked = isSelected
                tvSize.text = formatFileSize(tvSize.context, file.fileSize)

                ivThumb.setOnClickListener { onItemClick(file) }
                cbSelect.setOnCheckedChangeListener { _, isChecked ->
                    // Only trigger callback if not during binding
                    if (!isBinding) {
                        onSelectionChange(file, isChecked)
                    }
                }
                
                isBinding = false
            }
        }
    }

    class FileDiffCallback : DiffUtil.ItemCallback<FileManagerModel>() {
        override fun areItemsTheSame(
            oldItem: FileManagerModel,
            newItem: FileManagerModel
        ): Boolean {
            return oldItem.filePath == newItem.filePath
        }

        override fun areContentsTheSame(
            oldItem: FileManagerModel,
            newItem: FileManagerModel
        ): Boolean {
            return oldItem == newItem
        }
    }
}
