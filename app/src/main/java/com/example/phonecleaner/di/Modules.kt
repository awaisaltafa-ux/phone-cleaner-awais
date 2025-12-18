package com.example.phonecleaner.di

import android.content.Context
import com.example.phonecleaner.data.repository.AppManagerRepository
import com.example.phonecleaner.data.repository.AppManagerRepositoryImpl
import com.example.phonecleaner.data.repository.FileManagerRepository
import com.example.phonecleaner.data.repository.ImageRepository
import com.example.phonecleaner.data.repository.PhotoCompressionRepository
import com.example.phonecleaner.data.repository.QuickScanRepository
import com.example.phonecleaner.data.repository.ScannerRepository
import com.example.phonecleaner.data.repository.ScannerRepositoryImpl
import com.example.phonecleaner.helpers.SharePrefHelper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton


@Module
@InstallIn(SingletonComponent::class)
object Modules {

    @Provides
    @Singleton
    fun provideApplicationContext(@ApplicationContext context: Context): Context {
        return context
    }

    @Provides
    @Singleton
    fun provideSharePrefHelper(@ApplicationContext context: Context): SharePrefHelper {
        return SharePrefHelper(context = context)
    }

    @Provides
    @Singleton
    fun provideAppManagerRepository(
        @ApplicationContext context: Context
    ): AppManagerRepository {
        return AppManagerRepositoryImpl(context)
    }

    @Provides
    @Singleton
    fun provideFileManagerRepository(
        @ApplicationContext context: Context,
        scannerRepository: ScannerRepository
    ): FileManagerRepository {
        return FileManagerRepository(context, scannerRepository)
    }

    @Provides
    @Singleton
    fun provideImageRepository(
        @ApplicationContext context: Context,
        scannerRepository: ScannerRepository
    ): ImageRepository {
        return ImageRepository(context, scannerRepository)
    }

    @Provides
    @Singleton
    fun provideScannerRepository(
        scannerRepositoryImpl: ScannerRepositoryImpl
    ): ScannerRepository {
        return scannerRepositoryImpl
    }

    @Provides
    @Singleton
    fun providePhotoCompressionRepository(
        @ApplicationContext context: Context,
        imageRepository: ImageRepository
    ): PhotoCompressionRepository {
        return PhotoCompressionRepository(context, imageRepository)
    }

    @Provides
    @Singleton
    fun provideQuickScanRepository(
        @ApplicationContext context: Context,
        scannerRepository: ScannerRepository,
        fileManagerRepository: FileManagerRepository
    ): QuickScanRepository {
        return QuickScanRepository(context, scannerRepository, fileManagerRepository)
    }

}