package com.example.phonecleaner.domain.usecase

import com.example.phonecleaner.data.repository.ScannerRepository
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject

/**
 * Use case for getting all files from storage
 * Provides a clean interface for ViewModels
 */
class GetAllFilesUseCase @Inject constructor(
    private val repository: ScannerRepository
) {
    operator fun invoke(showHidden: Boolean = false): Flow<File> {
        return repository.getAllFiles(showHidden)
    }
}

