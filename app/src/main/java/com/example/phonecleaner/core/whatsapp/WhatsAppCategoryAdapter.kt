package com.example.phonecleaner.core.whatsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.ItemWhatsappCategorySimpleBinding

/*
class WhatsAppCategoryAdapter(
    private var categories: List<WhatsAppCategory>,
    private val onCategoryClicked: (Int) -> Unit
) : RecyclerView.Adapter<WhatsAppCategoryAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTitle: TextView = view.findViewById(R.id.tvCategoryTitle)
        val tvInfo: TextView = view.findViewById(R.id.tvCategoryInfo)
        val ivIcon: ImageView = view.findViewById(R.id.ivCategoryIcon) // optional
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_whatsapp_category_simple, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val cat = categories[position]
        holder.tvTitle.text = cat.title
        holder.tvInfo.text = "${cat.fileCount} files • ${formatFileSize(cat.totalSize)}"

        holder.itemView.setOnClickListener {
            onCategoryClicked(position)
        }
    }

    override fun getItemCount() = categories.size

    fun updateCategories(newList: List<WhatsAppCategory>) {
        categories = newList
        notifyDataSetChanged()
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1024 * 1024 * 1024 -> String.format(
                "%.2f GB",
                size / (1024.0 * 1024.0 * 1024.0)
            )

            size >= 1024 * 1024 -> String.format("%.2f MB", size / (1024.0 * 1024.0))
            else -> String.format("%.2f KB", size / 1024.0)
        }
    }
}
*/

class WhatsAppCategoryAdapter(
    private var categories: List<WhatsAppCategory>,
    private val onCategoryClicked: (Int) -> Unit
) : RecyclerView.Adapter<WhatsAppCategoryAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemWhatsappCategorySimpleBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemWhatsappCategorySimpleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val cat = categories[position]
        holder.binding.apply {
            tvCategoryTitle.text = cat.title
            tvCategoryInfo.text = "${cat.fileCount} files • ${formatFileSize(cat.totalSize)}"
            // ivCategoryIcon.setImageResource(...) // if needed
        }

        holder.itemView.setOnClickListener { onCategoryClicked(position) }
    }

    override fun getItemCount() = categories.size

    fun updateCategories(newList: List<WhatsAppCategory>) {
        categories = newList
        notifyDataSetChanged()
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1024 * 1024 * 1024 -> String.format("%.2f GB", size / (1024.0 * 1024.0 * 1024.0))
            size >= 1024 * 1024       -> String.format("%.2f MB", size / (1024.0 * 1024.0))
            else                      -> String.format("%.2f KB", size / 1024.0)
        }
    }
}
