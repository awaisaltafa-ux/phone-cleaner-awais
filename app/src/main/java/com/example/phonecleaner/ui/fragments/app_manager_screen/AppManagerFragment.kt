package com.example.phonecleaner.ui.fragments.app_manager_screen

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.util.Log
import android.view.View
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.RequiresApi
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.AppManagerGraphData
import com.example.phonecleaner.data.model.AppManagerSummaryModel
import com.example.phonecleaner.databinding.FragmentAppManagerBinding
import com.example.phonecleaner.ui.viewmodel.AppManagerViewModel
import com.example.phonecleaner.ui.viewmodel.AppListingViewModel
import com.example.phonecleaner.data.model.AppListingType
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import androidx.core.graphics.toColorInt

@AndroidEntryPoint
class AppManagerFragment :
    BaseFragment<FragmentAppManagerBinding>(FragmentAppManagerBinding::inflate) {

    private val viewModel: AppManagerViewModel by activityViewModels()
    private val appListingViewModel: AppListingViewModel by activityViewModels()

    private var loadingHandler: Handler? = null
    private var loadingRunnable: Runnable? = null
    private val loadingMessages by lazy {
        listOf(
            getString(R.string.loading_installed_apps),
            getString(R.string.analyzing_usage),
            getString(R.string.preparing_insights),
            getString(R.string.loading_charts),
            getString(R.string.almost_done)
        )
    }
    private var loadingMessageIndex = 0
    private var packageAddedReceiver: BroadcastReceiver? = null
    private var hasDataBeenShown = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupObservers()
        setupChart()

        // Check if we already have valid data
        val hasSummary = viewModel.appManagerSummary.value != null
        val hasGraphData = viewModel.appManagerGraphData.value != null

        if (hasSummary && hasGraphData) {
            // Data already exists, show it immediately
            showCardsHideLoading()
            hasDataBeenShown = true
        } else {
            // No data yet, show loading
            hideCardsShowLoading()
            hasDataBeenShown = false
        }

        // Load data (will use cache if available or fetch fresh)
        viewModel.loadAppManagerData()
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cvStorageHeavyApps.setOnClickListener {
            navigateToAppListing("storage_heavy")
        }

        binding.cvDataHeavyApps.setOnClickListener {
            navigateToAppListing("data_heavy")
        }

        binding.cvTimesOpened.setOnClickListener {
            navigateToAppListing("times_opened")
        }

        binding.cvScreenTime.setOnClickListener {
            navigateToAppListing("screen_time")
        }

        binding.cvUnUsedApps.setOnClickListener {
            navigateToAppListing("unused_apps")
        }

        binding.btnInfoAppUsage.setOnClickListener {
            Toast.makeText(context, "App Usage Info", Toast.LENGTH_SHORT).show()
        }

        binding.btnGraphDataSelection.setOnClickListener {
            viewModel.toggleTimePeriod()
        }
    }

    override fun onStart() {
        super.onStart()
        // Listen for newly installed apps to refresh data immediately
        if (packageAddedReceiver == null) {
            packageAddedReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    try {
                        when (intent?.action) {
                            Intent.ACTION_PACKAGE_ADDED -> viewModel.refreshData()
                            Intent.ACTION_PACKAGE_REMOVED -> {
                                val pkg = intent.data?.schemeSpecificPart
                                if (!pkg.isNullOrBlank()) {
                                    appListingViewModel.onExternalAppUninstalled(pkg)
                                }
                                viewModel.refreshData()
                            }
                        }
                    } catch (_: Exception) { }
                }
            }
            requireContext().registerReceiver(
                packageAddedReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addDataScheme("package")
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Only reload data if we haven't shown any data yet
        // This prevents unnecessary reloading on configuration changes
        if (!hasDataBeenShown) {
            viewModel.loadAppManagerData()
        }
    }

    override fun onStop() {
        super.onStop()
        packageAddedReceiver?.let {
            try { requireContext().unregisterReceiver(it) } catch (_: Exception) {}
        }
        packageAddedReceiver = null
    }

    private fun setupObservers() {
        viewModel.appManagerSummary.observe(viewLifecycleOwner) { summary ->
            if (summary != null) {
                updateSummaryData(summary)
                // Check if we should hide loading after summary data arrives
                checkAndHideLoading()
            }
        }

        viewModel.appManagerGraphData.observe(viewLifecycleOwner) { graphData ->
            if (graphData != null) {
                updateChartData(graphData)
                // Check if we should hide loading after graph data arrives
                checkAndHideLoading()
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Show loading only if we don't have data yet
            if (isLoading && !hasDataBeenShown) {
                hideCardsShowLoading()
                startLoadingMessageRotation()
            } else if (!isLoading) {
                // When loading stops, check if we have data
                checkAndHideLoading()
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                // On error, check if we have any data to show
                checkAndHideLoading()
            }
        }

        viewModel.isWeeklyView.observe(viewLifecycleOwner) { isWeekly ->
            updateTimePeriodUI(isWeekly)
        }
    }

    private fun checkAndHideLoading() {
        val hasSummary = viewModel.appManagerSummary.value != null
        val hasGraphData = viewModel.appManagerGraphData.value != null
        val isLoading = viewModel.isLoading.value ?: false

        // Hide loading and show cards only when we have both data sets
        if (hasSummary && hasGraphData) {
            showCardsHideLoading()
            hasDataBeenShown = true
        } else if (!isLoading && !hasSummary && !hasGraphData) {
            // If not loading but still no data, keep showing loading
            // This handles the case where data hasn't arrived yet
            hideCardsShowLoading()
        }
    }

    private fun hideCardsShowLoading() {
        binding.layoutProgress.progressLayout.isVisible = true
        binding.cardTopRow.isVisible = false
        binding.cvCardSecondRow.isVisible = false
        // Keep other sections visible (Drainers, Usage, etc.)
    }

    private fun showCardsHideLoading() {
        binding.layoutProgress.progressLayout.isVisible = false
        binding.cardTopRow.isVisible = true
        binding.cvCardSecondRow.isVisible = true
        stopLoadingMessageRotation()
    }

    private fun startLoadingMessageRotation() {
        try {
            loadingHandler?.removeCallbacksAndMessages(null)
            loadingHandler = Handler(Looper.getMainLooper())
            loadingMessageIndex = 0
            binding.layoutProgress.tvMessage.text = loadingMessages[loadingMessageIndex]
            loadingRunnable = object : Runnable {
                override fun run() {
                    loadingMessageIndex = (loadingMessageIndex + 1) % loadingMessages.size
                    binding.layoutProgress.tvMessage.text = loadingMessages[loadingMessageIndex]
                    loadingHandler?.postDelayed(this, 1500)
                }
            }
            loadingHandler?.postDelayed(loadingRunnable!!, 1500)
        } catch (_: Exception) {
            // no-op
        }
    }

    private fun stopLoadingMessageRotation() {
        loadingHandler?.removeCallbacksAndMessages(null)
        loadingRunnable = null
        loadingHandler = null
    }

    override fun onDestroyView() {
        stopLoadingMessageRotation()
        super.onDestroyView()
    }

    private fun navigateToAppListing(listingType: String) {
        try {
            val isWeekly = viewModel.isWeeklyView.value ?: true
            val timeInterval = if (isWeekly) "weekly" else "daily"

            val type = when (listingType) {
                "storage_heavy" -> AppListingType.STORAGE_HEAVY
                "data_heavy" -> AppListingType.DATA_HEAVY
                "times_opened" -> AppListingType.TIMES_OPENED
                "screen_time" -> AppListingType.SCREEN_TIME
                "unused_apps" -> AppListingType.UNUSED_APPS
                else -> AppListingType.TIMES_OPENED
            }
            appListingViewModel.loadAppListingData(type, timeInterval)

            val action = AppManagerFragmentDirections.actionAppManagerFragmentToAppManagerListingFragment(
                    listingType,
                    timeInterval
                )
            findNavController().navigate(action)
        } catch (_: Exception) {
            try {
                val isWeekly = viewModel.isWeeklyView.value ?: true
                val timeInterval = if (isWeekly) "weekly" else "daily"

                val bundle = Bundle().apply {
                    putString("listingType", listingType)
                    putString("timeInterval", timeInterval)
                }
                findNavController().navigate(R.id.appManagerListingFragment, bundle)
            } catch (_: Exception) {
                Toast.makeText(context, "Navigate to $listingType", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun getTotalInternalStorage(): Long {
        val path = Environment.getDataDirectory()
        val stat = StatFs(path.path)
        val blockSize = stat.blockSizeLong
        val totalBlocks = stat.blockCountLong
        return totalBlocks * blockSize
    }

    private fun updateTimePeriodUI(isWeekly: Boolean) {
        binding.btnGraphDataSelection.text = if (isWeekly) {
            getString(R.string.last_7_days)
        } else {
            getString(R.string.last_24_hours)
        }

        viewModel.appManagerGraphData.value?.let { graphData ->
            updateChartData(graphData)
        }

        viewModel.appManagerSummary.value?.let { summary ->
            updateSummaryData(summary)
        }
    }

    private fun updateSummaryData(summary: AppManagerSummaryModel) {
        val totalStorage = getTotalStorageSize()
        val storagePercentage = if (totalStorage > 0) {
            (summary.totalStorageUsedByApps * 100) / totalStorage
        } else {
            0
        }

        Log.d(
            "StorageInfo",
            "Total Storage: ${
                android.text.format.Formatter.formatFileSize(
                    requireContext(),
                    totalStorage
                )
            }"
        )
        Log.d(
            "StorageInfo",
            "Used by Apps: ${
                android.text.format.Formatter.formatFileSize(
                    requireContext(),
                    summary.totalStorageUsedByApps
                )
            }"
        )
        Log.d("StorageInfo", "Percentage: ${storagePercentage}%")

        val formattedStorage = android.text.format.Formatter.formatFileSize(
            requireContext(),
            summary.totalStorageUsedByApps
        )
        val storageParts = formattedStorage.split(" ")

        if (storageParts.size > 1) {
            binding.tvStorageUsed.text = storageParts[0]
            binding.tvFormat.text = storageParts[1]
        } else {
            binding.tvStorageUsed.text = formattedStorage
            binding.tvFormat.text = ""
        }

        binding.tvStorageUsedPercentage.text = "${storagePercentage}%"
        binding.tvInstalledAppsValue.text = summary.totalInstalledApps.toString()
        binding.tvSystemAppsValue.text = summary.totalSystemApps.toString()

        updateAppIcons(
            listOf(
                binding.ivStorageUsingApp1,
                binding.ivStorageUsingApp2,
                binding.ivStorageUsingApp3,
                binding.ivStorageUsingApp4
            ),
            summary.first4StorageDrainerApps
        )

        updateAppIcons(
            listOf(
                binding.ivDataUsingApp1,
                binding.ivDataUsingApp2,
                binding.ivDataUsingApp3,
                binding.ivDataUsingApp4
            ),
            summary.first4DataDrainerApps
        )

        val isWeekly = viewModel.isWeeklyView.value ?: true

        val timesOpenedApps = if (isWeekly) {
            summary.first4WeeklyTimesOpenedApps
        } else {
            summary.first4DailyTimesOpenedApps
        }
        updateAppIcons(
            listOf(
                binding.ivTimesOpenedApp1,
                binding.ivTimesOpenedApp2,
                binding.ivTimesOpenedApp3,
                binding.ivTimesOpenedApp4
            ),
            timesOpenedApps
        )

        val screenTimeApps = if (isWeekly) {
            summary.first4WeeklyScreenTimeApps
        } else {
            summary.first4DailyScreenTimeApps
        }
        updateAppIcons(
            listOf(
                binding.ivScreenTimeApp1,
                binding.ivScreenTimeApp2,
                binding.ivScreenTimeApp3,
                binding.ivScreenTimeApp4
            ),
            screenTimeApps
        )

        updateAppIcons(
            listOf(
                binding.ivUnUsedApp1,
                binding.ivUnUsedApp2,
                binding.ivUnUsedApp3,
                binding.ivUnUsedApp4
            ),
            summary.first4WeeklyUnUsedApps
        )

        val storageDrainerValue = android.text.format.Formatter.formatFileSize(
            requireContext(),
            summary.storageDrainedByFirstFourApps
        )

        Log.d("dataDrain", "updateSummaryData: ${summary.storageDrainedByFirstFourApps}")
        binding.tvStorageDrainerValue.text = "$storageDrainerValue ${getString(R.string.data)}"
    }

    private fun updateAppIcons(
        imageViews: List<com.google.android.material.imageview.ShapeableImageView>,
        packageNames: List<String>
    ) {
        imageViews.forEachIndexed { index, imageView ->
            if (index < packageNames.size) {
                imageView.visibility = View.VISIBLE
                loadAppIcon(imageView, packageNames[index])
            } else {
                imageView.visibility = View.GONE
            }
        }
    }

    private fun loadAppIcon(
        imageView: com.google.android.material.imageview.ShapeableImageView,
        packageName: String
    ) {
        try {
            val packageManager = requireContext().packageManager
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            val appIcon = packageManager.getApplicationIcon(appInfo)

            Glide.with(this)
                .load(appIcon)
                .into(imageView)
        } catch (_: Exception) {
            // If app icon can't be loaded, keep the default background
        }
    }

    private fun setupChart() {
        binding.barChart.apply {
            description.isEnabled = false
            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            setDrawGridBackground(false)
            setDrawBorders(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                granularity = 1f
                textSize = 10f
                textColor = Color.GRAY
            }

            axisLeft.apply {
                setDrawGridLines(true)
                setDrawAxisLine(false)
                textSize = 10f
                textColor = Color.GRAY
                gridColor = Color.LTGRAY
                gridLineWidth = 0.5f
            }

            axisRight.isEnabled = false
            legend.isEnabled = false
            animateY(1000)
        }
    }

    private fun updateChartData(graphData: AppManagerGraphData) {
        val isWeekly = viewModel.isWeeklyView.value ?: true

        val chartData = if (isWeekly) {
            graphData.weeklyGraphMap
        } else {
            graphData.dailyGraphMap
        }
        val entries = chartData.map { (index, value) ->
            BarEntry(index.toFloat(), value.toFloat())
        }

        val dataSet = BarDataSet(entries, "Data Usage").apply {
            color = "#4CAF50".toColorInt()
            setDrawValues(false)
            barBorderWidth = 0.5f
            barBorderColor = Color.WHITE
        }

        val barData = BarData(dataSet).apply {
            barWidth = 0.6f
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val dateLabels = generateDateLabels(isWeekly)
            binding.barChart.apply {
                data = barData
                xAxis.valueFormatter = IndexAxisValueFormatter(dateLabels)
                invalidate()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun generateDateLabels(isWeekly: Boolean): List<String> {
        val labels = mutableListOf<String>()
        val today = java.time.LocalDate.now()

        if (isWeekly) {
            for (i in 6 downTo 0) {
                val date = today.minusDays(i.toLong())
                labels.add(date.format(java.time.format.DateTimeFormatter.ofPattern("MMM dd")))
            }
        } else {
            val now = java.time.LocalDateTime.now()
            for (i in 23 downTo 0) {
                val hour = now.minusHours(i.toLong())
                labels.add(hour.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
            }
        }
        return labels
    }

    private fun getTotalStorageSize(): Long {
        return try {
            val internalStorage = getTotalInternalStorage()

            Log.d(
                "StorageInfo",
                "Internal Storage: ${
                    android.text.format.Formatter.formatFileSize(
                        requireContext(),
                        internalStorage
                    )
                }"
            )

            if (internalStorage < 1024L * 1024 * 1024) {
                Log.d("StorageInfo", "Internal storage too small, trying StatFs fallback")
                getTotalStorageSizeLegacy()
            } else {
                internalStorage
            }
        } catch (e: Exception) {
            Log.e("StorageInfo", "Error getting total storage size", e)
            getTotalStorageSizeLegacy()
        }
    }

    private fun getTotalStorageSizeLegacy(): Long {
        return try {
            val externalStorage = android.os.Environment.getExternalStorageDirectory()
            val stat = StatFs(externalStorage.absolutePath)

            val totalBlocks = stat.blockCountLong
            val blockSize = stat.blockSizeLong

            val totalSize = totalBlocks * blockSize

            Log.d(
                "StorageInfo",
                "StatFs - External Storage: ${
                    android.text.format.Formatter.formatFileSize(
                        requireContext(),
                        totalSize
                    )
                }"
            )

            if (totalSize < 1024L * 1024 * 1024) {
                val rootPath = File("/")
                val rootStat = StatFs(rootPath.absolutePath)
                val rootTotalBlocks = rootStat.blockCountLong
                val rootBlockSize = rootStat.blockSizeLong
                val rootTotalSize = rootTotalBlocks * rootBlockSize

                Log.d(
                    "StorageInfo",
                    "StatFs - Root Storage: ${
                        android.text.format.Formatter.formatFileSize(
                            requireContext(),
                            rootTotalSize
                        )
                    }"
                )

                if (rootTotalSize > totalSize) {
                    rootTotalSize
                } else {
                    totalSize
                }
            } else {
                totalSize
            }
        } catch (e: Exception) {
            Log.e("StorageInfo", "Error getting storage size with StatFs", e)
            256L * 1024 * 1024 * 1024
        }
    }
}

/*
class AppManagerFragment :
    BaseFragment<FragmentAppManagerBinding>(FragmentAppManagerBinding::inflate) {

    private val viewModel: AppManagerViewModel by activityViewModels()
    private val appListingViewModel: AppListingViewModel by activityViewModels()

    private var loadingHandler: Handler? = null
    private var loadingRunnable: Runnable? = null
    private val loadingMessages by lazy {
        listOf(
            getString(R.string.loading_installed_apps),
            getString(R.string.analyzing_usage),
            getString(R.string.preparing_insights),
            getString(R.string.loading_charts),
            getString(R.string.almost_done)
        )
    }
    private var loadingMessageIndex = 0
    private var packageAddedReceiver: BroadcastReceiver? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupObservers()
        setupChart()
        // Only load data if not already loaded (cached in ViewModel)
        // Check if data already exists in LiveData to avoid unnecessary loading
        if (viewModel.appManagerSummary.value == null || viewModel.appManagerGraphData.value == null) {
            viewModel.loadAppManagerData()
        }
    }

    override fun setUpClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }


        binding.cvStorageHeavyApps.setOnClickListener {
            navigateToAppListing("storage_heavy")
        }

        binding.cvDataHeavyApps.setOnClickListener {
            navigateToAppListing("data_heavy")
        }

        binding.cvTimesOpened.setOnClickListener {
            navigateToAppListing("times_opened")
        }

        binding.cvScreenTime.setOnClickListener {
            navigateToAppListing("screen_time")
        }

        binding.cvUnUsedApps.setOnClickListener {
            navigateToAppListing("unused_apps")
        }
        */
/*
                binding.btnInfoStorageDrainers.setOnClickListener {
                    Toast.makeText(context, "Storage Drainers Info", Toast.LENGTH_SHORT).show()
                }

                binding.btnInfoDataDrainers.setOnClickListener {
                    Toast.makeText(context, "Data Drainers Info", Toast.LENGTH_SHORT).show()
                }*//*


        binding.btnInfoAppUsage.setOnClickListener {
            Toast.makeText(context, "App Usage Info", Toast.LENGTH_SHORT).show()
        }

        binding.btnGraphDataSelection.setOnClickListener {
            viewModel.toggleTimePeriod()
        }



    }

    override fun onStart() {
        super.onStart()
        // Listen for newly installed apps to refresh data immediately
        if (packageAddedReceiver == null) {
            packageAddedReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    try {
                        when (intent?.action) {
                            Intent.ACTION_PACKAGE_ADDED -> viewModel.refreshData()
                            Intent.ACTION_PACKAGE_REMOVED -> {
                                val pkg = intent.data?.schemeSpecificPart
                                if (!pkg.isNullOrBlank()) {
                                    appListingViewModel.onExternalAppUninstalled(pkg)
                                }
                                viewModel.refreshData()
                            }
                        }
                    } catch (_: Exception) { }
                }
            }
            requireContext().registerReceiver(
                packageAddedReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_PACKAGE_ADDED)
                    addAction(Intent.ACTION_PACKAGE_REMOVED)
                    addDataScheme("package")
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Show cached data instantly; background refresh is driven by receivers or manual refresh
        viewModel.loadAppManagerData()
    }

    override fun onStop() {
        super.onStop()
        packageAddedReceiver?.let {
            try { requireContext().unregisterReceiver(it) } catch (_: Exception) {}
        }
        packageAddedReceiver = null
    }

    private fun setupObservers() {
        viewModel.appManagerSummary.observe(viewLifecycleOwner) { summary ->
            updateSummaryData(summary)
        }

        viewModel.appManagerGraphData.observe(viewLifecycleOwner) { graphData ->
            updateChartData(graphData)
        }

//        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
//            // Allow top summary to show as soon as it's ready; keep loader only until summary arrives
//            val hasSummary = viewModel.appManagerSummary.value != null
//            val showLoader = isLoading && !hasSummary
//            binding.layoutProgress.progressLayout.isVisible = showLoader
//            if (showLoader) startLoadingMessageRotation() else stopLoadingMessageRotation()
//        }
//
//        viewModel.error.observe(viewLifecycleOwner) { error ->
//            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
//        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                showLoadingState()
                startLoadingMessageRotation()
            } else {
                // Don't hide loading immediately, wait for data to be populated
                checkAndHideLoading()
            }
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                // Even on error, hide loading to show whatever data we have
                hideLoadingState()
            }
        }


        viewModel.isWeeklyView.observe(viewLifecycleOwner) { isWeekly ->
            updateTimePeriodUI(isWeekly)
        }
    }
    private fun checkAndHideLoading() {
        val hasSummary = viewModel.appManagerSummary.value != null
        val hasGraphData = viewModel.appManagerGraphData.value != null
        val isLoading = viewModel.isLoading.value ?: false

        // Hide loading only when we have both data sets and not loading
        if (hasSummary && hasGraphData && !isLoading) {
            hideLoadingState()
        }
    }

    private fun startLoadingMessageRotation() {
        try {
            loadingHandler?.removeCallbacksAndMessages(null)
            loadingHandler = Handler(Looper.getMainLooper())
            loadingMessageIndex = 0
            binding.layoutProgress.tvMessage.text = loadingMessages[loadingMessageIndex]
            loadingRunnable = object : Runnable {
                override fun run() {
                    loadingMessageIndex = (loadingMessageIndex + 1) % loadingMessages.size
                    binding.layoutProgress.tvMessage.text = loadingMessages[loadingMessageIndex]
                    loadingHandler?.postDelayed(this, 1500)
                }
            }
            loadingHandler?.postDelayed(loadingRunnable!!, 1500)
        } catch (_: Exception) {
            // no-op
        }
    }

    private fun stopLoadingMessageRotation() {
        loadingHandler?.removeCallbacksAndMessages(null)
        loadingRunnable = null
        loadingHandler = null
    }

    override fun onDestroyView() {
        stopLoadingMessageRotation()
        super.onDestroyView()
    }

    private fun navigateToAppListing(listingType: String) {
        try {
            // Get current time interval preference
            val isWeekly = viewModel.isWeeklyView.value ?: true
            val timeInterval = if (isWeekly) "weekly" else "daily"

            // Preload listing data so next screen can show immediately from cache
            val type = when (listingType) {
                "storage_heavy" -> AppListingType.STORAGE_HEAVY
                "data_heavy" -> AppListingType.DATA_HEAVY
                "times_opened" -> AppListingType.TIMES_OPENED
                "screen_time" -> AppListingType.SCREEN_TIME
                "unused_apps" -> AppListingType.UNUSED_APPS
                else -> AppListingType.TIMES_OPENED
            }
            appListingViewModel.loadAppListingData(type, timeInterval)

            // Try to use Safe Args if available
            val action =
                AppManagerFragmentDirections.actionAppManagerFragmentToAppManagerListingFragment(
                    listingType,
                    timeInterval
                )
            findNavController().navigate(action)
        } catch (_: Exception) {
            // Fallback navigation using bundle if Safe Args is not generated yet
            try {
                val isWeekly = viewModel.isWeeklyView.value ?: true
                val timeInterval = if (isWeekly) "weekly" else "daily"

                val bundle = Bundle().apply {
                    putString("listingType", listingType)
                    putString("timeInterval", timeInterval)
                }
                findNavController().navigate(R.id.appManagerListingFragment, bundle)
            } catch (_: Exception) {
                Toast.makeText(context, "Navigate to $listingType", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun getTotalInternalStorage(): Long {
        val path = Environment.getDataDirectory() // /data
        val stat = StatFs(path.path)
        val blockSize = stat.blockSizeLong
        val totalBlocks = stat.blockCountLong
        return totalBlocks * blockSize // bytes
    }

    private fun updateTimePeriodUI(isWeekly: Boolean) {
        binding.btnGraphDataSelection.text = if (isWeekly) {
            getString(R.string.last_7_days)
        } else {
            getString(R.string.last_24_hours)
        }

        // Update the chart data based on the current time period
        viewModel.appManagerGraphData.value?.let { graphData ->
            updateChartData(graphData)
        }

        // Update the app icons based on the current time period
        viewModel.appManagerSummary.value?.let { summary ->
            updateSummaryData(summary)
        }
    }

    private fun updateSummaryData(summary: AppManagerSummaryModel) {
        // Get actual total storage from phone
        val totalStorage = getTotalStorageSize()
        val storagePercentage = if (totalStorage > 0) {
            (summary.totalStorageUsedByApps * 100) / totalStorage
        } else {
            0
        }

        Log.d(
            "StorageInfo",
            "Total Storage: ${
                android.text.format.Formatter.formatFileSize(
                    requireContext(),
                    totalStorage
                )
            }"
        )
        Log.d(
            "StorageInfo",
            "Used by Apps: ${
                android.text.format.Formatter.formatFileSize(
                    requireContext(),
                    summary.totalStorageUsedByApps
                )
            }"
        )
        Log.d("StorageInfo", "Percentage: ${storagePercentage}%")

        // Format storage with locale support (matching original implementation)
        val formattedStorage = android.text.format.Formatter.formatFileSize(
            requireContext(),
            summary.totalStorageUsedByApps
        )
        val storageParts = formattedStorage.split(" ")

        if (storageParts.size > 1) {
            // Split storage value and unit (e.g., "15.2 GB" -> "15.2" and "GB")
            binding.tvStorageUsed.text = storageParts[0]
            binding.tvFormat.text = storageParts[1]
        } else {
            binding.tvStorageUsed.text = formattedStorage
            binding.tvFormat.text = ""
        }

        binding.tvStorageUsedPercentage.text = "${storagePercentage}%"
        binding.tvInstalledAppsValue.text = summary.totalInstalledApps.toString()
        binding.tvSystemAppsValue.text = summary.totalSystemApps.toString()

        // Update storage heavy apps
        updateAppIcons(
            listOf(
                binding.ivStorageUsingApp1,
                binding.ivStorageUsingApp2,
                binding.ivStorageUsingApp3,
                binding.ivStorageUsingApp4
            ),
            summary.first4StorageDrainerApps
        )

        // Update data heavy apps
        updateAppIcons(
            listOf(
                binding.ivDataUsingApp1,
                binding.ivDataUsingApp2,
                binding.ivDataUsingApp3,
                binding.ivDataUsingApp4
            ),
            summary.first4DataDrainerApps
        )

        // Get current time period preference
        val isWeekly = viewModel.isWeeklyView.value ?: true

        // Update times opened apps (using appropriate data based on time period)
        val timesOpenedApps = if (isWeekly) {
            summary.first4WeeklyTimesOpenedApps
        } else {
            summary.first4DailyTimesOpenedApps
        }
        updateAppIcons(
            listOf(
                binding.ivTimesOpenedApp1,
                binding.ivTimesOpenedApp2,
                binding.ivTimesOpenedApp3,
                binding.ivTimesOpenedApp4
            ),
            timesOpenedApps
        )

        // Update screen time apps (using appropriate data based on time period)
        val screenTimeApps = if (isWeekly) {
            summary.first4WeeklyScreenTimeApps
        } else {
            summary.first4DailyScreenTimeApps
        }
        updateAppIcons(
            listOf(
                binding.ivScreenTimeApp1,
                binding.ivScreenTimeApp2,
                binding.ivScreenTimeApp3,
                binding.ivScreenTimeApp4
            ),
            screenTimeApps
        )

        // Update unused apps (always use weekly data as it's more meaningful)
        updateAppIcons(
            listOf(
                binding.ivUnUsedApp1,
                binding.ivUnUsedApp2,
                binding.ivUnUsedApp3,
                binding.ivUnUsedApp4
            ),
            summary.first4WeeklyUnUsedApps
        )



        // Update drainer values with proper formatting (matching original)
        val storageDrainerValue = android.text.format.Formatter.formatFileSize(
            requireContext(),
            summary.storageDrainedByFirstFourApps
        )

        Log.d("dataDrain", "updateSummaryData: ${summary.storageDrainedByFirstFourApps}")
        binding.tvStorageDrainerValue.text = "$storageDrainerValue ${getString(R.string.data)}"

//        val dataDrainerValue = android.text.format.Formatter.formatFileSize(
//            requireContext(),
//            summary.dataDrainedByFirstFourApps
//        )
//        binding.tvDataDrainerValue.text = "$dataDrainerValue ${getString(R.string.data)}"
    }

    private fun updateAppIcons(
        imageViews: List<com.google.android.material.imageview.ShapeableImageView>,
        packageNames: List<String>
    ) {
        imageViews.forEachIndexed { index, imageView ->
            if (index < packageNames.size) {
                imageView.visibility = View.VISIBLE
                loadAppIcon(imageView, packageNames[index])
            } else {
                imageView.visibility = View.GONE
            }
        }
    }

    private fun loadAppIcon(
        imageView: com.google.android.material.imageview.ShapeableImageView,
        packageName: String
    ) {
        try {
            val packageManager = requireContext().packageManager
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            val appIcon = packageManager.getApplicationIcon(appInfo)

            Glide.with(this)
                .load(appIcon)
                .into(imageView)
        } catch (_: Exception) {
            // If app icon can't be loaded, keep the default background
        }
    }

    private fun setupChart() {
        binding.barChart.apply {
            description.isEnabled = false
            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            setDrawGridBackground(false)
            setDrawBorders(false)

            // Configure X-axis
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                granularity = 1f
                textSize = 10f
                textColor = Color.GRAY
            }

            // Configure left axis
            axisLeft.apply {
                setDrawGridLines(true)
                setDrawAxisLine(false)
                textSize = 10f
                textColor = Color.GRAY
                gridColor = Color.LTGRAY
                gridLineWidth = 0.5f
            }

            // Configure right axis
            axisRight.isEnabled = false

            // Configure legend
            legend.isEnabled = false

            // Configure animation
            animateY(1000)
        }
    }

    private fun updateChartData(graphData: AppManagerGraphData) {
        // Get current time period preference
        val isWeekly = viewModel.isWeeklyView.value ?: true

        // Use appropriate data based on time period
        val chartData = if (isWeekly) {
            graphData.weeklyGraphMap
        } else {
            graphData.dailyGraphMap
        }
        val entries = chartData.map { (index, value) ->
            BarEntry(index.toFloat(), value.toFloat())
        }

        val dataSet = BarDataSet(entries, "Data Usage").apply {
            color = "#4CAF50".toColorInt()
            setDrawValues(false)
            barBorderWidth = 0.5f
            barBorderColor = Color.WHITE
        }

        val barData = BarData(dataSet).apply {
            barWidth = 0.6f
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val dateLabels = generateDateLabels(isWeekly)
            binding.barChart.apply {
                data = barData
                xAxis.valueFormatter = IndexAxisValueFormatter(dateLabels)
                invalidate()
            }
        }

    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun generateDateLabels(isWeekly: Boolean): List<String> {
        val labels = mutableListOf<String>()
        val today = java.time.LocalDate.now()

        if (isWeekly) {
            // Generate labels for last 7 days
            for (i in 6 downTo 0) {
                val date = today.minusDays(i.toLong())
                labels.add(date.format(java.time.format.DateTimeFormatter.ofPattern("MMM dd")))
            }
        } else {
            // Generate labels for last 24 hours (hourly)
            val now = java.time.LocalDateTime.now()
            for (i in 23 downTo 0) {
                val hour = now.minusHours(i.toLong())
                labels.add(hour.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")))
            }
        }
        return labels
    }

    private fun getTotalStorageSize(): Long {
        return try {
            // Primary method: Use internal storage directory (/data) - no permissions required
            val internalStorage = getTotalInternalStorage()

            Log.d(
                "StorageInfo",
                "Internal Storage: ${
                    android.text.format.Formatter.formatFileSize(
                        requireContext(),
                        internalStorage
                    )
                }"
            )

            // If internal storage seems too small, try StatFs fallback
            if (internalStorage < 1024L * 1024 * 1024) { // Less than 1GB
                Log.d("StorageInfo", "Internal storage too small, trying StatFs fallback")
                getTotalStorageSizeLegacy()
            } else {
                internalStorage
            }
        } catch (e: Exception) {
            Log.e("StorageInfo", "Error getting total storage size", e)
            // Fallback to StatFs method
            getTotalStorageSizeLegacy()
        }
    }
    private fun showLoadingState() {
        binding.layoutProgress.progressLayout.isVisible = true
        binding.csLoadsDta.isVisible = false // Hide the main content container
    }

    private fun hideLoadingState() {
        binding.layoutProgress.progressLayout.isVisible = false
        binding.csLoadsDta.isVisible = true // Show the main content container
        stopLoadingMessageRotation()
    }

    private fun getTotalStorageSizeLegacy(): Long {
        return try {
            // Try to get storage from external storage first (usually the main storage)
            val externalStorage = android.os.Environment.getExternalStorageDirectory()
            val stat = StatFs(externalStorage.absolutePath)

            // Get total blocks and block size
            val totalBlocks = stat.blockCountLong
            val blockSize = stat.blockSizeLong

            val totalSize = totalBlocks * blockSize

            Log.d(
                "StorageInfo",
                "StatFs - External Storage: ${
                    android.text.format.Formatter.formatFileSize(
                        requireContext(),
                        totalSize
                    )
                }"
            )

            // If external storage is too small (less than 1GB), try root filesystem
            if (totalSize < 1024L * 1024 * 1024) {
                val rootPath = File("/")
                val rootStat = StatFs(rootPath.absolutePath)
                val rootTotalBlocks = rootStat.blockCountLong
                val rootBlockSize = rootStat.blockSizeLong
                val rootTotalSize = rootTotalBlocks * rootBlockSize

                Log.d(
                    "StorageInfo",
                    "StatFs - Root Storage: ${
                        android.text.format.Formatter.formatFileSize(
                            requireContext(),
                            rootTotalSize
                        )
                    }"
                )

                // Return the larger of the two
                if (rootTotalSize > totalSize) {
                    rootTotalSize
                } else {
                    totalSize
                }
            } else {
                totalSize
            }
        } catch (e: Exception) {
            Log.e("StorageInfo", "Error getting storage size with StatFs", e)
            // Fallback to a reasonable default (256GB)
            256L * 1024 * 1024 * 1024
        }
    }
}*/
