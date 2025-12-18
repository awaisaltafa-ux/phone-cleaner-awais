package com.example.phonecleaner.utils

import android.content.Context
import android.content.SharedPreferences

object LanguageManager {
    fun getLanguageDisplayName(languageCode: String): String {
        return when (languageCode) {
            "en" -> "English"
            "es" -> "Español"
            "pt" -> "Portuguese"
            "af" -> "Afrikaans"
            "de" -> "Deutsch"
            "pt-PT" -> "Português"
            "es-ES" -> "Español"
            "zh" -> "中文 / 汉语"
            "ja" -> "日本語"
            "it" -> "Italiano"
            "ar" -> "العربية"
            "hi" -> "हिन्दी"
            "ms" -> "हिन्दी"
            "tr" -> "Türkçe"
            "fr" -> "Français"
            else -> "English"
        }
    }
}
