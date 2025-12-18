package com.example.phonecleaner.ui.adapters
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.databinding.ItemSpaceSettingBinding

data class SpaceSetting(
    val key: String,
    val name: String,
    val iconResId: Int,
    val isPro: Boolean = false
)
class SpaceSettingsAdapter(
    private val settings: List<SpaceSetting>,
    private val onSettingClick: (SpaceSetting) -> Unit
) : RecyclerView.Adapter<SpaceSettingsAdapter.SpaceSettingViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SpaceSettingViewHolder {
        val binding = ItemSpaceSettingBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SpaceSettingViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SpaceSettingViewHolder, position: Int) {
        holder.bind(settings[position])
    }

    override fun getItemCount(): Int = settings.size

    inner class SpaceSettingViewHolder(
        private val binding: ItemSpaceSettingBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(setting: SpaceSetting) {
            binding.apply {
                tvSettingName.text = setting.name
                ivSettingIcon.setImageResource(setting.iconResId)
                
                root.setOnClickListener {
                    onSettingClick(setting)
                }
            }
        }
    }
}