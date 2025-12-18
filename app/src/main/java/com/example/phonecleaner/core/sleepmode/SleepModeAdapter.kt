package com.example.phonecleaner.core.sleepmode

import android.view.LayoutInflater
import android.view.View
import com.example.phonecleaner.R
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.RecyclerView


class SleepModeAdapter(
    private var appList: List<AppInfo>,
    private val onAppSelected: (AppInfo, Boolean) -> Unit,
    private val onSelectAll: (Boolean) -> Unit,
    private val onSelectionChanged: (Int, Long) -> Unit // New callback for selection changes
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_APP = 1
    }

    private var allSelected = false

    override fun getItemViewType(position: Int): Int {
        return when (position) {
            0 -> TYPE_HEADER
            else -> TYPE_APP
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderViewHolder(
                inflater.inflate(R.layout.item_sleep_mode_header, parent, false)
            )
            else -> AppViewHolder(
                inflater.inflate(R.layout.item_app_sleep_mode, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HeaderViewHolder -> holder.bind(allSelected)
            is AppViewHolder -> {
                val app = appList[position - 1]
                holder.bind(app)
            }
        }
    }

    override fun getItemCount(): Int = appList.size + 1 // header + apps

    fun updateAppList(newList: List<AppInfo>) {
        appList = newList
        notifyDataSetChanged()
        updateSelectionInfo()
    }

    fun selectAll(select: Boolean) {
        allSelected = select
        appList.forEach { it.isSelected = select }
        notifyDataSetChanged()
        updateSelectionInfo()
    }

    private fun updateSelectionInfo() {
        val selectedCount = getSelectedCount()
        val selectedSize = getSelectedSize()
        onSelectionChanged(selectedCount, selectedSize)
    }

    private fun getSelectedCount(): Int = appList.count { it.isSelected }
    private fun getSelectedSize(): Long = appList.filter { it.isSelected }.sumOf { it.size }

    inner class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvTotal: TextView = itemView.findViewById(R.id.tvTotal)
        private val cbSelectAll: CheckBox = itemView.findViewById(R.id.cbSelectAll)

        fun bind(allSelected: Boolean) {
            val totalSize = appList.sumOf { it.size }
            tvTotal.text = "${appList.size} TOTAL (${formatFileSize(totalSize)})"

            // Remove previous listener to avoid infinite loops
            cbSelectAll.setOnCheckedChangeListener(null)
            cbSelectAll.isChecked = allSelected

            cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
                onSelectAll(isChecked)
            }
        }
    }

    inner class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAppIcon: ImageView = itemView.findViewById(R.id.ivAppIcon)
        private val tvAppName: TextView = itemView.findViewById(R.id.tvAppName)
        private val tvLastUsed: TextView = itemView.findViewById(R.id.tvLastUsed)
        private val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)

        fun bind(app: AppInfo) {
            tvAppName.text = app.name
            tvLastUsed.text = app.lastUsed

            // Remove previous listener to avoid infinite loops
            cbSelect.setOnCheckedChangeListener(null)
            cbSelect.isChecked = app.isSelected

            // Load app icon
            try {
                val packageInfo = itemView.context.packageManager.getPackageInfo(app.packageName, 0)
                val appIcon = packageInfo.applicationInfo!!.loadIcon(itemView.context.packageManager)
                ivAppIcon.setImageDrawable(appIcon)
            } catch (e: Exception) {
                ivAppIcon.setImageResource(R.drawable.ic_tools_app_manager)
            }

            itemView.setOnClickListener {
                val newSelectedState = !app.isSelected
                app.isSelected = newSelectedState
                cbSelect.isChecked = newSelectedState
                // Use post to defer the update
                itemView.post {
                    onAppSelected(app, newSelectedState)
                    updateSelectionInfo()
                }
            }

            cbSelect.setOnCheckedChangeListener { _, isChecked ->
                app.isSelected = isChecked
                // Use post to defer the update
                itemView.post {
                    onAppSelected(app, isChecked)
                    updateSelectionInfo()
                }
            }
        }
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1024 * 1024 * 1024 -> String.format("%.2f GB", size / (1024.0 * 1024.0 * 1024.0))
            size >= 1024 * 1024 -> String.format("%.2f MB", size / (1024.0 * 1024.0))
            size >= 1024 -> String.format("%.2f KB", size / 1024.0)
            else -> "$size B"
        }
    }
}