package com.example.phonecleaner.core.sleepmode

data class AppInfo(
    val packageName: String,
    val name: String,
    val lastUsed: String, // "Never used", "Aug 28 at 11:02 PM", etc.
    val size: Long, // in bytes
    val isSystemApp: Boolean = false,
    var isSelected: Boolean = false
)