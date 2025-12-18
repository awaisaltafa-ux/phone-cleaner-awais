package com.example.phonecleaner.data.model

data class Language(
    val countryName: String,
    val nativeLanguageName: String,
    val languageCode: String,
    val flagDrawable: Int,
    val isSelected: Boolean = false
)

