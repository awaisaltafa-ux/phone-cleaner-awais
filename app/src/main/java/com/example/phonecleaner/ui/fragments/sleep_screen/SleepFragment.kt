package com.example.phonecleaner.ui.fragments.sleep_screen

import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.View
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import com.example.phonecleaner.ui.viewmodel.FileManagerViewModel
import com.ads.module.ads.ERainAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentHomeBinding
import com.example.phonecleaner.ui.viewmodel.QuickScanViewModel
import com.example.phonecleaner.utils.formatFileSize
import com.example.phonecleaner.utils.navigateFragment
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

/*
@AndroidEntryPoint
class SleepFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private val viewModel: QuickScanViewModel by activityViewModels()
    private val fileManagerViewModel: FileManagerViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupPieChart()
        setupObservers()
        setUpClickListeners()

        // Update free storage space
        updateFreeStorageSpace()

        // Load quick scan data if not already loaded
        if (viewModel.categories.value.isNullOrEmpty()) {
            viewModel.performQuickScan()
        } else {
            // Update UI with existing data
            updateUIWithData()
        }

        // Ensure file manager data is loaded (uses repository cache if already prefetched)
        fileManagerViewModel.loadFileManagerData()

        // Immediately show shimmers until data arrives
        if (viewModel.dataSizes.value == null) {
            binding.shimmerQuickStats.visibility = View.VISIBLE
            binding.shimmerQuickStats.startShimmer()
            binding.shimmerQuickClean.visibility = View.VISIBLE
            binding.shimmerQuickClean.startShimmer()
        }

        ERainAd.getInstance()
            .loadBanner(requireActivity(), BuildConfig.ad_banner, object : AdCallback() {
                override fun onAdFailedToLoad(i: LoadAdError?) {
                    binding.bannerContainer.removeAllViews()
                    super.onAdFailedToLoad(i)
                }

                override fun onAdFailedToShow(adError: AdError?) {
                    binding.bannerContainer.removeAllViews()
                    super.onAdFailedToShow(adError)
                }
            })
    }

    private fun setupPieChart() {
        binding.peiChart.apply {
            description.isEnabled = false
            setUsePercentValues(false)
            setDrawEntryLabels(false)
            isDrawHoleEnabled = true
            holeRadius = 75f
            transparentCircleRadius = 0f
            setEntryLabelColor(Color.BLACK)
            setEntryLabelTextSize(12f)
            rotationAngle = 0f
            isRotationEnabled = false
            isHighlightPerTapEnabled = false
            legend.isEnabled = false
            setNoDataText("")
            setDrawCenterText(true)
            centerTextRadiusPercent = 100f
        }
    }

    private fun setupObservers() {
        viewModel.dataSizes.observe(viewLifecycleOwner) { dataSizes ->
            updateUIWithDataSizes(dataSizes)
            // Hide shimmer once data is available
            binding.shimmerQuickStats.visibility = View.GONE
            binding.shimmerQuickStats.stopShimmer()
            binding.shimmerQuickClean.visibility = View.GONE
            binding.shimmerQuickClean.stopShimmer()
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading && (viewModel.dataSizes.value == null)) {
                binding.shimmerQuickStats.visibility = View.VISIBLE
                binding.shimmerQuickStats.startShimmer()
                binding.shimmerQuickClean.visibility = View.VISIBLE
                binding.shimmerQuickClean.startShimmer()
            } else {
                binding.shimmerQuickStats.visibility = View.GONE
                binding.shimmerQuickStats.stopShimmer()
                binding.shimmerQuickClean.visibility = View.GONE
                binding.shimmerQuickClean.stopShimmer()
            }
        }
    }

    private fun updateUIWithData() {
        viewModel.dataSizes.value?.let { dataSizes ->
            updateUIWithDataSizes(dataSizes)
        }
    }

    private fun updateUIWithDataSizes(dataSizes: com.example.phonecleaner.data.model.QuickScanDataSizeModel) {
        val unnecessaryData = dataSizes.unnecessaryData
        val hiddenCaches = dataSizes.hiddenCaches
        val filesToReview = dataSizes.filesToReview
        val totalSize = unnecessaryData + hiddenCaches + filesToReview

        // Free storage space is updated separately in updateFreeStorageSpace()
        // Don't update it here as it shows actual device free space, not scan total

        // Update individual values
        binding.tvUnnecessaryDataValue.text = unnecessaryData.formatFileSize()
        binding.tvHiddenCachesValue.text = hiddenCaches.formatFileSize()
        binding.tvFileToReviewValue.text = filesToReview.formatFileSize()

        // Update pie chart
        updatePieChart(unnecessaryData, hiddenCaches, filesToReview, totalSize)
    }

    */
/**
     * Get and display the actual free storage space on the device
     * Uses external storage directory (same as file managers) instead of internal data directory
     *//*

    private fun updateFreeStorageSpace() {
        val freeSpace = getFreeExternalMemoryImproved()
        binding.tvFreeSpaceInStorage.text = freeSpace.formatFileSize()
    }
    
    */
/**
     * Improved method to get free external memory that matches file managers
     * File managers typically show the root filesystem free space, not just external storage
     *//*

    private fun getFreeExternalMemoryImproved(): Long {
        val results = mutableListOf<Pair<File, Long>>()
        
        // Try multiple paths to get free space
        val pathsToTry = listOf(
            // Root filesystem - file managers often show this (largest value)
            File("/") to "root",
            // External storage directory (user-accessible storage)
            Environment.getExternalStorageDirectory() to "external",
            // Storage emulated path
            File("/storage/emulated/0") to "emulated"
        )
        
        // Collect all valid results
        pathsToTry.forEach { (path, name) ->
            try {
                if (path.exists()) {
                    val stats = StatFs(path.absolutePath)
                    val freeBytes = stats.availableBytes
                    // Only consider reasonable values (at least 1GB)
                    if (freeBytes >= 1024L * 1024 * 1024) {
                        results.add(path to freeBytes)
                    }
                }
            } catch (e: Exception) {
                // Skip this path
                e.printStackTrace()
            }
        }
        
        // Return the largest value (which typically matches file managers)
        // File managers usually show the root filesystem which has more free space
        return results.maxByOrNull { it.second }?.second 
            ?: try {
                // Fallback: try the standard external storage method
                getFreeExternalMemory()
            } catch (e: Exception) {
                e.printStackTrace()
                0L
            }
    }
 
    fun getFreeInternalMemory(): Long {
        return getFreeMemory(Environment.getDataDirectory())
    }

    // Get external (SDCARD) free space
    fun getFreeExternalMemory(): Long {
        return getFreeMemory(Environment.getExternalStorageDirectory())
    }

    // Get Android OS (system partition) free space
    fun getFreeSystemMemory(): Long {
        return getFreeMemory(Environment.getRootDirectory())
    }

    // Get free space for provided path
    // Note that this will throw IllegalArgumentException for invalid paths
    fun getFreeMemory(path: File): Long {
        return try {
            val stats = StatFs(path.absolutePath)
            // Use availableBytes (API 18+) for more accurate calculation
            // This matches what file managers typically show
            stats.availableBytes
        } catch (e: Exception) {
            // Fallback to block-based calculation for older Android versions
            try {
                val stats = StatFs(path.absolutePath)
                stats.availableBlocksLong * stats.blockSizeLong
            } catch (ex: Exception) {
                0L
            }
        }
    }

    */
/**
     * Get the free storage space available on the device
     * @return Free storage space in bytes
     *//*


    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format("%.2f GB", gb)
    }

    private fun updatePieChart(unnecessaryData: Long, hiddenCaches: Long, filesToReview: Long, totalSize: Long) {
        // Update center text
        val centerText = "Free Space\n${totalSize.formatFileSize()}"
        binding.peiChart.centerText = centerText

        // Configure center text styling
        binding.peiChart.setCenterTextSize(12f)
        binding.peiChart.setCenterTextColor(Color.parseColor("#000000"))
        val entries = mutableListOf<PieEntry>()
        val colors = mutableListOf<Int>()

        // Unnecessary Data - Blue (#1B8DE3)
        if (unnecessaryData > 0) {
            entries.add(PieEntry(unnecessaryData.toFloat(), ""))
            colors.add(Color.parseColor("#1B8DE3"))
        }

        // Hidden Caches - Red/Coral (#EE695E)
        if (hiddenCaches > 0) {
            entries.add(PieEntry(hiddenCaches.toFloat(), ""))
            colors.add(Color.parseColor("#EE695E"))
        }

        // Files to Review - Yellow/Orange (#FBBC04)
        if (filesToReview > 0) {
            entries.add(PieEntry(filesToReview.toFloat(), ""))
            colors.add(Color.parseColor("#FBBC04"))
        }

        if (entries.isEmpty()) {
            binding.peiChart.clear()
            binding.peiChart.invalidate()
            return
        }

        val dataSet = PieDataSet(entries, "").apply {
            setColors(colors)
            setDrawValues(false)
            sliceSpace = 0f
            selectionShift = 0f
        }

        val pieData = PieData(dataSet)

        binding.peiChart.apply {
            data = pieData
            invalidate()
        }
    }

    override fun setUpClickListeners() {
        binding.btnDeepClean.setOnClickListener {
            Toast.makeText(context, "Deep Clean clicked", Toast.LENGTH_SHORT).show()
        }

        binding.btnSleepMode.setOnClickListener {
            Toast.makeText(context, "Sleep Mode clicked", Toast.LENGTH_SHORT).show()
        }

        binding.btnQuickClean.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.quickCleanFragment)
        }

        binding.clCleanGuide.setOnClickListener {
            Toast.makeText(context, "Clean Guide clicked", Toast.LENGTH_SHORT).show()
        }

        binding.clFileManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.fileManagerFragment)
        }

        binding.clAppManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.appManagerFragment)
        }

        binding.clWhatsAppManager.setOnClickListener {
            Toast.makeText(context, "WhatsApp Cleaner clicked", Toast.LENGTH_SHORT).show()
        }
    }
}*/
