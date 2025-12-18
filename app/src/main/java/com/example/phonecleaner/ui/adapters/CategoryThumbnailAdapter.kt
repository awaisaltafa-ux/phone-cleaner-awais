package com.example.phonecleaner.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.request.RequestOptions
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.FileType
import com.example.phonecleaner.databinding.ItemCategoryThumbnailBinding
import java.io.File

class CategoryThumbnailAdapter(
    private val onThumbnailClick: (String) -> Unit = { },
) : RecyclerView.Adapter<CategoryThumbnailAdapter.ThumbnailViewHolder>() {

    private var thumbnails = listOf<String>()
    private var type = FileType.DOCUMENT

    fun updateThumbnails(thumbnailPaths: List<String>, fileType : FileType) {
        type = fileType
        thumbnails = thumbnailPaths.take(10) // Show max 10 thumbnails
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ThumbnailViewHolder {
        val binding = ItemCategoryThumbnailBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ThumbnailViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ThumbnailViewHolder, position: Int) {
        holder.bind(thumbnails[position], type)
    }

    override fun getItemCount(): Int = thumbnails.size

    inner class ThumbnailViewHolder(
        private val binding: ItemCategoryThumbnailBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(filePath: String, fileType: FileType) {
            when (fileType) {
                FileType.IMAGE -> {
                    Glide.with(binding.sivThumbnail)
                        .load(File(filePath))
                        .thumbnail(0.25f)
                        .transform(CenterCrop())
                        .placeholder(R.drawable.ic_image)
                        .error(R.drawable.ic_image)
                        .into(binding.sivThumbnail)
                }
                FileType.VIDEO -> {
                    val req = RequestOptions().frame(300_000L) // ~0.3s frame
                    Glide.with(binding.sivThumbnail)
                        .asBitmap()
                        .load(Uri.fromFile(File(filePath)))
                        .apply(req)
                        .transform(CenterCrop())
                        .placeholder(R.drawable.ic_video)
                        .error(R.drawable.ic_video)
                        .into(binding.sivThumbnail)
                }
                FileType.AUDIO -> {
                    Glide.with(binding.sivThumbnail)
                        .load(Uri.fromFile(File(filePath)))
                        .placeholder(R.drawable.ic_thumbnail_audio)
                        .error(R.drawable.ic_thumbnail_audio)
                        .into(binding.sivThumbnail)
                }
                FileType.DOCUMENT -> {
                    binding.sivThumbnail.setImageResource(R.drawable.ic_thumbnail_document)
                }
                else -> {
                    binding.sivThumbnail.setImageResource(R.drawable.ic_file)
                }
            }
            
            binding.root.setOnClickListener {
                // Open file in external app for preview
                com.example.phonecleaner.utils.openFileInExternalApp(
                    binding.sivThumbnail.context,
                    filePath
                )
                // Also call the callback if provided
                onThumbnailClick(filePath)
            }
        }
    }
}

