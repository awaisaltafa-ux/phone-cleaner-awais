package com.example.phonecleaner.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Utility class for handling external storage permissions
 * Handles both legacy permissions and Android 11+ scoped storage
 */
object PermissionUtils {

    /**
     * Checks if the app has all necessary permissions for file access
     */
    fun hasFileAccessPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ - check for MANAGE_EXTERNAL_STORAGE
            android.os.Environment.isExternalStorageManager()
        } else {
            // Android 10 and below - check for READ_EXTERNAL_STORAGE
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Gets the list of permissions needed for file access
     */
    fun getRequiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ - MANAGE_EXTERNAL_STORAGE is handled via Settings
            arrayOf()
        } else {
            // Android 10 and below
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }
    }

    /**
     * Checks if we need to request MANAGE_EXTERNAL_STORAGE permission
     */
    fun needsManageExternalStoragePermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && 
               !android.os.Environment.isExternalStorageManager()
    }

    /**
     * Gets the permission request code based on Android version
     */
    fun getPermissionRequestCode(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            PERMISSION_REQUEST_MANAGE_EXTERNAL_STORAGE
        } else {
            PERMISSION_REQUEST_EXTERNAL_STORAGE
        }
    }

    const val PERMISSION_REQUEST_EXTERNAL_STORAGE = 1001
    const val PERMISSION_REQUEST_MANAGE_EXTERNAL_STORAGE = 1002
}