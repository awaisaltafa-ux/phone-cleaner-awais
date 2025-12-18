package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.databinding.ItemToolsBinding


data class Tool(
    val key: String,
    val name: String,
    val iconResId: Int,
    val isPro: Boolean = false
)
class ToolsAdapter(
    private val tools: List<Tool>,
    private val onToolClick: (Tool) -> Unit
) : RecyclerView.Adapter<ToolsAdapter.ToolViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ToolViewHolder {
        val binding = ItemToolsBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ToolViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ToolViewHolder, position: Int) {
        holder.bind(tools[position])
    }

    override fun getItemCount(): Int = tools.size

    inner class ToolViewHolder(
        private val binding: ItemToolsBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(tool: Tool) {
            binding.apply {
                tvToolName.text = tool.name
                ivToolIcon.setImageResource(tool.iconResId)
                
                root.setOnClickListener {
                    onToolClick(tool)
                }
            }
        }
    }
}