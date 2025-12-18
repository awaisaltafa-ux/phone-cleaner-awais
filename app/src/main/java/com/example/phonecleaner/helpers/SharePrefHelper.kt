package com.example.phonecleaner.helpers

import android.content.Context
import androidx.core.content.edit

class SharePrefHelper(context: Context) {

    private val sharedPreferences =
        context.getSharedPreferences("PhoneCleanerPref", Context.MODE_PRIVATE)


    var isLanguageScreenShowed
        get() = sharedPreferences.getBoolean("IS_LANGUAGE_SHOWED", false)
        set(value) = sharedPreferences.edit { putBoolean("IS_LANGUAGE_SHOWED", value) }

    var isIntroScreenShowed
        get() = sharedPreferences.getBoolean("IS_INTRO_SHOWED", false)
        set(value) = sharedPreferences.edit { putBoolean("IS_INTRO_SHOWED", value) }

    var selectedLanguageCode
        get() = sharedPreferences?.getString("LANGUAGE_CODE", "en")
        set(value) = sharedPreferences.edit { putString("LANGUAGE_CODE", value) }

    var afterLanguageSelectionDestination: String
        get() = sharedPreferences.getString("after_lang_dest", "") ?: ""
        set(value) = sharedPreferences.edit().putString("after_lang_dest", value).apply()

    var isPremium
        get() = sharedPreferences?.getString("IS_PREMIUM", "en")
        set(value) = sharedPreferences.edit { putString("IS_PREMIUM", value) }


    fun getStringPref(key: String): String {
        return sharedPreferences?.getString(key, "") ?: ""
    }

    fun putStringPref(key: String, value: String) {
        sharedPreferences.edit { putString(key, value) }
    }

    fun clear() {
        sharedPreferences.all.clear()
    }

}