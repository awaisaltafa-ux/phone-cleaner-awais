package com.example.phonecleaner.core.unusedfiles

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R

class UnusedFileAdapter(
    private val files: MutableList<UnusedFile>
) : RecyclerView.Adapter<UnusedFileAdapter.FileViewHolder>() {

    class FileViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val fileName: TextView = view.findViewById(R.id.tvFileName)
        val fileSize: TextView = view.findViewById(R.id.tvFileSize)
        val checkBox: CheckBox = view.findViewById(R.id.cbSelect)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FileViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_unused_file, parent, false)
        return FileViewHolder(view)
    }

    override fun onBindViewHolder(holder: FileViewHolder, position: Int) {
        val item = files[position]

        holder.fileName.text = item.file.name
        holder.fileSize.text = item.getSizeString()
        
        // remove listener before setting state to avoid bugs during scrolling
        holder.checkBox.setOnCheckedChangeListener(null) 
        holder.checkBox.isChecked = item.isSelected

        // update data model when user clicks
        holder.checkBox.setOnCheckedChangeListener { _, isChecked ->
            item.isSelected = isChecked
        }
    }

    override fun getItemCount() = files.size
    
    // Helper to remove items from the list after deletion
    fun removeFiles(deletedFiles: List<UnusedFile>) {
        files.removeAll(deletedFiles)
        notifyDataSetChanged()
    }
    
    // Helper to get what is currently selected
    fun getSelectedItems(): List<UnusedFile> {
        return files.filter { it.isSelected }
    }
}