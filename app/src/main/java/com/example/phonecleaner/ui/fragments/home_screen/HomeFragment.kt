package com.example.phonecleaner.ui.fragments.home_screen

import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.View
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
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

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private val viewModel: QuickScanViewModel by activityViewModels()
    private val fileManagerViewModel: FileManagerViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupPieChart()
        setupObservers()
        setUpClickListeners() // This must be implemented

        // Show initial loading state for pie chart
        showPieChartLoading()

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

        // AD INTEGRATION - Keep this exactly as in original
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

            // NEW: Initially hide pie chart until data loads
            visibility = View.GONE
        }

        // NEW: Setup progress bar (make sure you have this in your layout)
        binding.pieChartLoading?.apply {
            visibility = View.VISIBLE
//            isIndeterminate = true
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

            // NEW: Hide pie chart progress and show chart
            hidePieChartLoading()
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading && (viewModel.dataSizes.value == null)) {
                binding.shimmerQuickStats.visibility = View.VISIBLE
                binding.shimmerQuickStats.startShimmer()
                binding.shimmerQuickClean.visibility = View.VISIBLE
                binding.shimmerQuickClean.startShimmer()

                // NEW: Show pie chart loading when data is being loaded
                showPieChartLoading()
            } else if (!isLoading) {
                binding.shimmerQuickStats.visibility = View.GONE
                binding.shimmerQuickStats.stopShimmer()
                binding.shimmerQuickClean.visibility = View.GONE
                binding.shimmerQuickClean.stopShimmer()

                // NEW: Data loading finished, but check if we have data
                if (viewModel.dataSizes.value != null) {
                    hidePieChartLoading()
                }
            }
        }

        // NEW: Observe errors to handle loading states properly
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                // Hide loading states on error
                hidePieChartLoading()
                binding.shimmerQuickStats.visibility = View.GONE
                binding.shimmerQuickStats.stopShimmer()
                binding.shimmerQuickClean.visibility = View.GONE
                binding.shimmerQuickClean.stopShimmer()

                // Show error state for pie chart
                showPieChartError()
            }
        }
    }

    // NEW: Pie chart loading state methods
    private fun showPieChartLoading() {
        binding.peiChart.visibility = View.INVISIBLE
        binding.pieChartLoading?.visibility = View.VISIBLE
//        binding.pieChartLoading?.isIndeterminate = true
    }

    private fun hidePieChartLoading() {
        binding.peiChart.visibility = View.VISIBLE
        binding.pieChartLoading?.visibility = View.GONE
    }

    private fun showPieChartError() {
        binding.peiChart.visibility = View.VISIBLE
        binding.pieChartLoading?.visibility = View.GONE
        // You can set error text or a default state for the pie chart
        binding.peiChart.centerText = "Data Unavailable\nTap to retry"
        binding.peiChart.setCenterTextColor(Color.parseColor("#FF0000"))
        binding.peiChart.invalidate()
    }

    private fun updateUIWithData() {
        viewModel.dataSizes.value?.let { dataSizes ->
            updateUIWithDataSizes(dataSizes)
            hidePieChartLoading()
        } ?: run {
            // No data available, show loading
            showPieChartLoading()
        }
    }

    private fun updateUIWithDataSizes(dataSizes: com.example.phonecleaner.data.model.QuickScanDataSizeModel) {
        val unnecessaryData = dataSizes.unnecessaryData
        val hiddenCaches = dataSizes.hiddenCaches
        val filesToReview = dataSizes.filesToReview
        val totalSize = unnecessaryData + hiddenCaches + filesToReview

        // Update individual values
        binding.tvUnnecessaryDataValue.text = unnecessaryData.formatFileSize()
        binding.tvHiddenCachesValue.text = hiddenCaches.formatFileSize()
        binding.tvFileToReviewValue.text = filesToReview.formatFileSize()

        // Update pie chart
        updatePieChart(unnecessaryData, hiddenCaches, filesToReview, totalSize)

        // NEW: Ensure pie chart is visible after data is set
        binding.peiChart.visibility = View.VISIBLE
    }

    // ALL ORIGINAL FUNCTIONALITY PRESERVED BELOW

    override fun setUpClickListeners() {
        // Example click listeners - adjust based on your actual layout IDs
        binding.btnDeepClean.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.deepCleanFragment)
        }

        binding.btnSleepMode.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.sleepFragment)
        }

        binding.btnQuickClean.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.quickCleanFragment)
        }

        binding.clCleanGuide.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.cleanguideFragment)
        }

        binding.clFileManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.fileManagerFragment)
        }

        binding.clAppManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.appManagerFragment)
        }

        binding.clWhatsAppManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.whatsappCleanerFragment)
        }
        // Add retry functionality for pie chart if it's in error state
        binding.peiChart.setOnClickListener {
            if (binding.peiChart.centerText?.contains("Data Unavailable") == true) {
                showPieChartLoading()
                viewModel.performQuickScan()
            }
        }


    }

    private fun updateFreeStorageSpace() {
        val freeSpace = getFreeExternalMemoryImproved()
        binding.tvFreeSpaceInStorage.text = freeSpace.formatFileSize()
    }

    private fun getFreeExternalMemoryImproved(): Long {
        val results = mutableListOf<Pair<File, Long>>()

        val pathsToTry = listOf(
            File("/") to "root",
            Environment.getExternalStorageDirectory() to "external",
            File("/storage/emulated/0") to "emulated"
        )

        pathsToTry.forEach { (path, name) ->
            try {
                if (path.exists()) {
                    val stats = StatFs(path.absolutePath)
                    val freeBytes = stats.availableBytes
                    if (freeBytes >= 1024L * 1024 * 1024) {
                        results.add(path to freeBytes)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return results.maxByOrNull { it.second }?.second
            ?: try {
                getFreeExternalMemory()
            } catch (e: Exception) {
                e.printStackTrace()
                0L
            }
    }

    fun getFreeInternalMemory(): Long {
        return getFreeMemory(Environment.getDataDirectory())
    }

    fun getFreeExternalMemory(): Long {
        return getFreeMemory(Environment.getExternalStorageDirectory())
    }

    fun getFreeSystemMemory(): Long {
        return getFreeMemory(Environment.getRootDirectory())
    }

    fun getFreeMemory(path: File): Long {
        return try {
            val stats = StatFs(path.absolutePath)
            stats.availableBytes
        } catch (e: Exception) {
            try {
                val stats = StatFs(path.absolutePath)
                stats.availableBlocksLong * stats.blockSizeLong
            } catch (ex: Exception) {
                0L
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format("%.2f GB", gb)
    }

    private fun updatePieChart(
        unnecessaryData: Long,
        hiddenCaches: Long,
        filesToReview: Long,
        totalSize: Long
    ) {
        val centerText = "Free Space\n${totalSize.formatFileSize()}"
        binding.peiChart.centerText = centerText

        binding.peiChart.setCenterTextSize(12f)
        binding.peiChart.setCenterTextColor(Color.parseColor("#000000"))
        val entries = mutableListOf<PieEntry>()
        val colors = mutableListOf<Int>()

        if (unnecessaryData > 0) {
            entries.add(PieEntry(unnecessaryData.toFloat(), ""))
            colors.add(Color.parseColor("#1B8DE3"))
        }

        if (hiddenCaches > 0) {
            entries.add(PieEntry(hiddenCaches.toFloat(), ""))
            colors.add(Color.parseColor("#EE695E"))
        }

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
}
/*
@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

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
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading && viewModel.dataSizes.value == null) {

                // Pie chart loading UI
                binding.pieChartLoading.visibility = View.VISIBLE
                binding.peiChart.visibility = View.INVISIBLE

                // Existing shimmer logic
                binding.shimmerQuickStats.visibility = View.VISIBLE
                binding.shimmerQuickStats.startShimmer()
                binding.shimmerQuickClean.visibility = View.VISIBLE
                binding.shimmerQuickClean.startShimmer()

            } else {
                // Hide shimmer
                binding.shimmerQuickStats.visibility = View.GONE
                binding.shimmerQuickStats.stopShimmer()
                binding.shimmerQuickClean.visibility = View.GONE
                binding.shimmerQuickClean.stopShimmer()
            }
        }

        */
/*        viewModel.dataSizes.observe(viewLifecycleOwner) { dataSizes ->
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
                }*//*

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

        // Update individual values
        binding.tvUnnecessaryDataValue.text = unnecessaryData.formatFileSize()
        binding.tvHiddenCachesValue.text = hiddenCaches.formatFileSize()
        binding.tvFileToReviewValue.text = filesToReview.formatFileSize()

        // Update pie chart
        updatePieChart(unnecessaryData, hiddenCaches, filesToReview, totalSize)
    }

    private fun updateFreeStorageSpace() {
        val freeSpace = getFreeExternalMemoryImproved()
        binding.tvFreeSpaceInStorage.text = freeSpace.formatFileSize()
    }

    private fun getFreeExternalMemoryImproved(): Long {
        val results = mutableListOf<Pair<File, Long>>()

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


    fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format("%.2f GB", gb)
    }

    private fun updatePieChart(
        unnecessaryData: Long,
        hiddenCaches: Long,
        filesToReview: Long,
        totalSize: Long
    ) {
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
            navigateFragment(R.id.homeFragment, R.id.deepCleanFragment)
        }

        binding.btnSleepMode.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.sleepFragment)
        }

        binding.btnQuickClean.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.quickCleanFragment)
        }

        binding.clCleanGuide.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.cleanguideFragment)
        }

        binding.clFileManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.fileManagerFragment)
        }

        binding.clAppManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.appManagerFragment)
        }

        binding.clWhatsAppManager.setOnClickListener {
            navigateFragment(R.id.homeFragment, R.id.whatsappCleanerFragment)
        }
    }
}*/
