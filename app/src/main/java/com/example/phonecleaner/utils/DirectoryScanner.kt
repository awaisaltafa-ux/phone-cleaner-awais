package com.example.phonecleaner.utils

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * Efficient directory scanner using walkTopDown for better performance
 * Supports filtering, skipping directories, and handling protected Android folders
 */
object DirectoryScanner {
    
    /**
     * Scan directory and process files
     * @param root Root directory to scan
     * @param showHidden Whether to include hidden files
     * @param skipDir Function to determine if a directory should be skipped
     * @param onLockedDir Callback for protected/locked directories
     * @param onFile Callback for each file found
     */
    suspend fun scan(
        root: File,
        showHidden: Boolean = false,
        skipDir: (File) -> Boolean = { false },
        onLockedDir: ((File) -> Unit)? = null,
        onFile: suspend (File) -> Unit
    ) {
        if (!root.exists()) return
        
        val iterator = root.walkTopDown()
            .onEnter { dir ->
                // Skip if hidden (unless showHidden is true)
                if ((!showHidden && dir.isHidden) || skipDir(dir)) {
                    if (dir.isProtectedAndroidDir()) {
                        onLockedDir?.invoke(dir)
                    }
                    return@onEnter false
                }
                
                // Skip protected Android directories
                if (dir.isProtectedAndroidDir()) {
                    onLockedDir?.invoke(dir)
                    return@onEnter false
                }
                
                true
            }
            .iterator()

        while (iterator.hasNext()) {
            val file = iterator.next()
            if (file.isFile && (showHidden || !file.isHidden)) {
                onFile(file)
            }
        }
    }
    
    /**
     * Scan directory and return files as a Flow
     * More suitable for reactive programming and coroutines
     */
    fun scanAsFlow(
        root: File,
        showHidden: Boolean = false,
        skipDir: (File) -> Boolean = { false },
        onLockedDir: ((File) -> Unit)? = null
    ): Flow<File> = flow {
        scan(root, showHidden, skipDir, onLockedDir) { file ->
            emit(file)
        }
    }
}

