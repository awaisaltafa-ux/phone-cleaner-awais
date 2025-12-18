package com.example.phonecleaner.core.notification

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R

class AppListAdapter(
    private val appList: List<AppInfo>,
    private val listener: OnAppClickListener
) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {

    interface OnAppClickListener {
        fun onAppClick(appInfo: AppInfo)
    }

    class AppViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val appIcon: ImageView = itemView.findViewById(R.id.imgAppIcon)
        val appName: TextView = itemView.findViewById(R.id.tvAppName)
        val packageName: TextView = itemView.findViewById(R.id.tvPackageName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val appInfo = appList[position]
        
        holder.appIcon.setImageDrawable(appInfo.appIcon)
        holder.appName.text = appInfo.appName
        holder.packageName.text = appInfo.packageName
        
        holder.itemView.setOnClickListener {
            listener.onAppClick(appInfo)
        }
    }

    override fun getItemCount(): Int = appList.size
}