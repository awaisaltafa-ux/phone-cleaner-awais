package com.example.phonecleaner.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.data.model.Language
import com.example.phonecleaner.databinding.ItemLanguageBinding

class LanguageAdapter(
    private val onLanguageSelected: (Language) -> Unit
) : RecyclerView.Adapter<LanguageAdapter.LanguageViewHolder>() {

    private var languages = mutableListOf<Language>()
    private var selectedPosition = 0

    fun updateLanguages(newLanguages: List<Language>) {
        languages.clear()
        languages.addAll(newLanguages)
        selectedPosition = languages.indexOfFirst { it.isSelected }
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LanguageViewHolder {
        val binding = ItemLanguageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LanguageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LanguageViewHolder, position: Int) {
        holder.bind(languages[position], position == selectedPosition)
    }

    override fun getItemCount(): Int = languages.size

    inner class LanguageViewHolder(private val binding: ItemLanguageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(language: Language, isSelected: Boolean) {
            binding.apply {
                ivFlag.setImageResource(language.flagDrawable)
                tvCountryName.text = language.countryName
                tvNativeLanguage.text = language.nativeLanguageName

                // Update selection state
                if (isSelected) {
                    root.setBackgroundResource(R.drawable.bg_language_selected)
                    root.strokeColor = ContextCompat.getColor(root.context, R.color.primary_blue)
                    root.strokeWidth = 4
                } else {
                    root.setBackgroundResource(R.drawable.bg_language_unselected)
                    root.strokeWidth = 0
                }

                root.setOnClickListener {
                    val previousPosition = selectedPosition
                    selectedPosition = adapterPosition

                    // Update previous selection
                    notifyItemChanged(previousPosition)
                    // Update new selection
                    notifyItemChanged(selectedPosition)

                    onLanguageSelected(language)
                }
            }
        }
    }
}
