package com.example.phonecleaner.billing

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Helper class for managing premium preferences
 */
class BillingPreferences(context: Context) {
    private val prefs: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    companion object {
        private const val PREFS_NAME = "billing_preferences"
    }
    
    fun getBooleanPreferences(key: String): Boolean {
        return prefs.getBoolean(key, false)
    }
    
    fun setBooleanPreferences(key: String, value: Boolean) {
        prefs.edit { putBoolean(key, value) }
    }
    
    fun isPremiumUser(): Boolean {
        return getBooleanPreferences("USER_PREMIUM")
    }
    
    fun setPremiumUser(isPremium: Boolean) {
        setBooleanPreferences("USER_PREMIUM", isPremium)
    }
}

