package com.example.phonecleaner.core.unusedfiles

import java.io.File

data class UnusedFile(
    val file: File,
    var isSelected: Boolean = false
) {
    // Helper to display size nicely (e.g., "12.5 MB")
    fun getSizeString(): String {
        val sizeInKb = file.length() / 1024
        return "${sizeInKb} KB"
    }
}