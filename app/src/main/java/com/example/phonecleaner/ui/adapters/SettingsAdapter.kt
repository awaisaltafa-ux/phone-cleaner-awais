package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.databinding.ItemSettingBinding

data class SettingItem(
    val name: String,
    val iconResId: Int,
    val hasSwitch: Boolean = false,
    val hasArrow: Boolean = true,
    var isEnabled: Boolean = false
)
class SettingsAdapter(
    private val settings: List<SettingItem>,
    private val onSettingClick: (SettingItem) -> Unit,
    private val onSwitchChanged: (SettingItem, Boolean) -> Unit
) : RecyclerView.Adapter<SettingsAdapter.SettingViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SettingViewHolder {
        val binding = ItemSettingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SettingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SettingViewHolder, position: Int) {
        holder.bind(settings[position])
    }

    override fun getItemCount(): Int = settings.size

    inner class SettingViewHolder(
        private val binding: ItemSettingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(setting: SettingItem) {
            binding.apply {
                tvSettingName.text = setting.name
                ivSettingIcon.setImageResource(setting.iconResId)

                // Show/hide switch or arrow based on setting type
                if (setting.hasSwitch) {
                    switchSetting.visibility = View.VISIBLE
                    ivArrow.visibility = View.GONE
                    switchSetting.isChecked = setting.isEnabled

                    // Remove previous listeners to avoid duplicates
                    switchSetting.setOnCheckedChangeListener(null)

                    switchSetting.setOnCheckedChangeListener { _, isChecked ->
                        setting.isEnabled = isChecked
                        onSwitchChanged(setting, isChecked)
                    }
                } else {
                    switchSetting.visibility = View.GONE
                    ivArrow.visibility = if (setting.hasArrow) View.VISIBLE else View.GONE
                }

                // Handle click for non-switch items
                root.setOnClickListener {
                    if (!setting.hasSwitch) {
                        onSettingClick(setting)
                    }
                }
            }
        }
    }
}