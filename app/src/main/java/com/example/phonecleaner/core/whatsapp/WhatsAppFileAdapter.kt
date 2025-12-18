package com.example.phonecleaner.core.whatsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.ItemWhatsappFileBinding
import java.io.File

/*

class WhatsAppFileAdapter(
    private var files: List<WhatsAppItem>,
    private val onFileSelected: (Int, WhatsAppItem, Boolean) -> Unit
) : RecyclerView.Adapter<WhatsAppFileAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemWhatsappFileBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var currentItem: WhatsAppItem? = null

        init {
            // Click on whole item for toggle select
            binding.root.setOnClickListener {
                currentItem?.let { item ->
                    val newState = !binding.checkSelect.isChecked
                    item.isSelected = newState
                    binding.checkSelect.isChecked = newState
                    onFileSelected(adapterPosition, item, newState)
                }
            }

            // Checkbox listener
            binding.checkSelect.setOnClickListener {
                currentItem?.let { item ->
                    val state = binding.checkSelect.isChecked
                    item.isSelected = state
                    onFileSelected(adapterPosition, item, state)
                }
            }
        }

        fun bind(item: WhatsAppItem) {
            currentItem = item

            binding.apply {
                tvFileName.text = item.fileName
                tvFileSize.text = formatFileSize(item.size)

                // Prevent recycled states issue
                checkSelect.setOnCheckedChangeListener(null)
                checkSelect.isChecked = item.isSelected
                checkSelect.setOnCheckedChangeListener { _, isChecked ->
                    if (item.isSelected != isChecked) {
                        item.isSelected = isChecked
                        onFileSelected(adapterPosition, item, isChecked)
                    }
                }

                loadThumbnail(imgThumb, item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemWhatsappFileBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(files[position])
    }

    override fun getItemCount(): Int = files.size

    fun updateFiles(newFiles: List<WhatsAppItem>) {
        files = newFiles
        notifyDataSetChanged()
    }

    fun getFiles(): List<WhatsAppItem> = files

    private fun loadThumbnail(imageView: ImageView, item: WhatsAppItem) {
        when (item.fileType) {
            FileType.IMAGE, FileType.VIDEO ->
                Glide.with(imageView.context)
                    .load(File(item.filePath))
                    .placeholder(R.drawable.ic_tools_empty_folder_cleaner)
                    .error(R.drawable.ic_folder_thumbnail)
                    .into(imageView)

            else -> imageView.setImageResource(R.drawable.ic_tools_empty_folder_cleaner)
        }
    }

    private fun formatFileSize(size: Long): String =
        when {
            size >= 1_073_741_824 -> "%.2f GB".format(size / 1_073_741_824.0)
            size >= 1_048_576 -> "%.2f MB".format(size / 1_048_576.0)
            size >= 1024 -> "%.2f KB".format(size / 1024.0)
            else -> "$size B"
        }
}
*/
class WhatsAppFileAdapter(
    private var files: List<WhatsAppItem>,
    private val onFileSelected: (Int, WhatsAppItem, Boolean) -> Unit,
    private val onPreviewClicked: (WhatsAppItem) -> Unit
) : RecyclerView.Adapter<WhatsAppFileAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemWhatsappFileBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var currentItem: WhatsAppItem? = null

        init {
            // Click on whole item for toggle select
            binding.root.setOnClickListener {
                currentItem?.let { item ->
                    val newState = !binding.checkSelect.isChecked
                    item.isSelected = newState
                    binding.checkSelect.isChecked = newState
                    onFileSelected(adapterPosition, item, newState)
                }
            }

            // Checkbox listener
            binding.checkSelect.setOnClickListener {
                currentItem?.let { item ->
                    val state = binding.checkSelect.isChecked
                    item.isSelected = state
                    onFileSelected(adapterPosition, item, state)
                }
            }

            // Add click listener for preview on thumbnail
            binding.imgThumb.setOnClickListener {
                currentItem?.let { item ->
                    onPreviewClicked(item)
                }
            }
        }

        fun bind(item: WhatsAppItem) {
            currentItem = item

            binding.apply {
                tvFileName.text = item.fileName
                tvFileSize.text = formatFileSize(item.size)

                // Prevent recycled states issue
                checkSelect.setOnCheckedChangeListener(null)
                checkSelect.isChecked = item.isSelected
                checkSelect.setOnCheckedChangeListener { _, isChecked ->
                    if (item.isSelected != isChecked) {
                        item.isSelected = isChecked
                        onFileSelected(adapterPosition, item, isChecked)
                    }
                }

                loadThumbnail(imgThumb, item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemWhatsappFileBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(files[position])
    }

    override fun getItemCount(): Int = files.size

    fun updateFiles(newFiles: List<WhatsAppItem>) {
        files = newFiles
        notifyDataSetChanged()
    }

    fun getFiles(): List<WhatsAppItem> = files

    private fun loadThumbnail(imageView: ImageView, item: WhatsAppItem) {
        when (item.fileType) {
            FileType.IMAGE, FileType.VIDEO ->
                Glide.with(imageView.context)
                    .load(File(item.filePath))
                    .placeholder(R.drawable.ic_tools_empty_folder_cleaner)
                    .error(R.drawable.ic_folder_thumbnail)
                    .into(imageView)

            else -> imageView.setImageResource(R.drawable.ic_tools_empty_folder_cleaner)
        }
    }

    private fun formatFileSize(size: Long): String =
        when {
            size >= 1_073_741_824 -> "%.2f GB".format(size / 1_073_741_824.0)
            size >= 1_048_576 -> "%.2f MB".format(size / 1_048_576.0)
            size >= 1024 -> "%.2f KB".format(size / 1024.0)
            else -> "$size B"
        }
}