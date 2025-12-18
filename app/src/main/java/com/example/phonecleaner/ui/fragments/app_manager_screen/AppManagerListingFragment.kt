package com.example.phonecleaner.ui.fragments.app_manager_screen

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.AppListingType
import com.example.phonecleaner.databinding.FragmentAppManagerListingBinding
import com.example.phonecleaner.ui.adapters.AppListingAdapter
import com.example.phonecleaner.ui.viewmodel.AppListingViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AppManagerListingFragment :
    BaseFragment<FragmentAppManagerListingBinding>(FragmentAppManagerListingBinding::inflate) {

    private val viewModel: AppListingViewModel by activityViewModels()
    private val args: AppManagerListingFragmentArgs by navArgs()

    private lateinit var adapter: AppListingAdapter

    // Queue for uninstalling apps one by one
    private val uninstallQueue = mutableListOf<String>()
    private var isUninstalling = false

    // Activity result launcher for uninstall
    private val uninstallLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleUninstallResult(result.resultCode)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val hasData = viewModel.appListingItems.value?.isNotEmpty() == true
        val isLoading = viewModel.isLoading.value == true

        binding.layoutProgress.progressLayout.isVisible = isLoading && !hasData
        setupRecyclerView()
        setupObservers()
        setupClickListeners()
        loadData()
    }

    private fun setupRecyclerView() {
        adapter = AppListingAdapter(
            items = emptyList(),
            onItemClick = { item ->
                // Handle item click - could show app details
                Toast.makeText(context, "Clicked: ${item.appName}", Toast.LENGTH_SHORT).show()
            },
            onSelectionChange = { item, isSelected ->
                // Update the adapter's local state immediately
                adapter.updateItemSelection(item.packageName, isSelected)
                // Update the ViewModel's state asynchronously
                viewModel.updateItemSelection(item.packageName, isSelected)
                updateSelectAllCheckbox()
            }
        )

        binding.rvAppList.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@AppManagerListingFragment.adapter
        }
    }
    private fun setupObservers() {
        viewModel.appListingItems.observe(viewLifecycleOwner) { items ->
            adapter.updateItems(items)
            updateSelectedSummary()

            val isLoading = viewModel.isLoading.value ?: false
            binding.layoutProgress.progressLayout.isVisible = isLoading && items.isEmpty()
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            val currentItems = viewModel.appListingItems.value.orEmpty()
            binding.layoutProgress.progressLayout.isVisible = isLoading && currentItems.isEmpty()
        }

        viewModel.summaryInfo.observe(viewLifecycleOwner) { (count, totalStorage) ->
            val formattedStorage = Formatter.formatFileSize(requireContext(), totalStorage)
            binding.tvSummaryInfo.text = "$count TOTAL ($formattedStorage)"
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.takeIf { it.isNotBlank() }?.let {
                Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            }
        }
    }

 /*   private fun setupObservers() {
        viewModel.appListingItems.observe(viewLifecycleOwner) { items ->
            adapter.updateItems(items)
            updateSelectedSummary()
            // Hide loader once items are bound; keep it if still loading and list empty
            val stillLoading = viewModel.isLoading.value == true
            binding.layoutProgress.progressLayout.isVisible = stillLoading && items.isEmpty()
        }

        viewModel.summaryInfo.observe(viewLifecycleOwner) { (count, totalStorage) ->
            val formattedStorage =
                android.text.format.Formatter.formatFileSize(requireContext(), totalStorage)
            binding.tvSummaryInfo.text = "$count TOTAL ($formattedStorage)"
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Show loader until we actually have items to render
            val show = isLoading && adapter.itemCount == 0
            binding.layoutProgress.progressLayout.isVisible = show
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    }*/


    private fun setupClickListeners() {
        binding.ifvBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.cbSelectAll.setOnCheckedChangeListener { _, isChecked ->
            adapter.selectAllFromViewModel(isChecked)
            viewModel.selectAll(isChecked)
            updateSelectedSummary()
        }

        binding.llDeepClean.setOnClickListener {
            handleDeepClean()
        }

        binding.llForceStop.setOnClickListener {
            handleForceStop()
        }

        binding.llUninstall.setOnClickListener {
            handleUninstall()
        }
    }

    private fun loadData() {
        // Show loader immediately; will hide when items arrive

        val listingType = when (args.listingType) {

            "times_opened" -> AppListingType.TIMES_OPENED
            "screen_time" -> AppListingType.SCREEN_TIME
            "unused_apps" -> AppListingType.UNUSED_APPS
            "storage_heavy" -> AppListingType.STORAGE_HEAVY
            "data_heavy" -> AppListingType.DATA_HEAVY
            else -> AppListingType.TIMES_OPENED

        }

        val timeInterval = args.timeInterval ?: "weekly"

        // Set screen title based on type and time interval
        val timeSuffix = if (timeInterval == "daily") " (24h)" else " (7d)"
        binding.tvTitle.text = when (listingType) {
            AppListingType.TIMES_OPENED -> "Times opened$timeSuffix"
            AppListingType.SCREEN_TIME -> "Screen time$timeSuffix"
            AppListingType.UNUSED_APPS -> "Unused Apps$timeSuffix"
            AppListingType.STORAGE_HEAVY -> "Storage Heavy Apps"
            AppListingType.DATA_HEAVY -> "Data Heavy Apps"
        }

        viewModel.loadAppListingData(listingType, timeInterval)
    }

    private fun updateSelectAllCheckbox() {
        val totalItems = adapter.itemCount
        val selectedItems = adapter.getSelectedCount()

        binding.cbSelectAll.apply {
            isChecked = selectedItems == totalItems && totalItems > 0
            setOnCheckedChangeListener(null) // Remove listener temporarily
            setOnCheckedChangeListener { _, isChecked ->
                adapter.selectAllFromViewModel(isChecked)
                viewModel.selectAll(isChecked)
                updateSelectedSummary()
            }
        }
    }

    private fun updateSelectedSummary() {
        val selected = viewModel.getSelectedItems()
        val count = selected.size
        val totalBytes = selected.sumOf { it.storageSize }
        val formatted = android.text.format.Formatter.formatFileSize(requireContext(), totalBytes)
        binding.tvSelectedCount.text = if (count > 0) "$count SELECTED ($formatted)" else ""
        binding.clCountAndActions.isVisible = count > 0
    }

    private fun openAppDetails(packageName: String) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun handleDeepClean() {
        val selected = viewModel.getSelectedItems()
        if (selected.isEmpty()) {
            Toast.makeText(context, "Select at least one app", Toast.LENGTH_SHORT).show()
            return
        }
        // Deep clean typically means clearing cache; third‑party apps can't do this directly.
        // Open the app details screen so users can Clear cache quickly.
        Toast.makeText(context, "Open app settings to clear cache", Toast.LENGTH_SHORT).show()
        openAppDetails(selected.first().packageName)
    }

    private fun handleForceStop() {
        val selected = viewModel.getSelectedItems()
        if (selected.isEmpty()) {
            Toast.makeText(context, "Select at least one app", Toast.LENGTH_SHORT).show()
            return
        }
        // Force stop requires privileged permission; open details so user can Force stop.
        Toast.makeText(context, "Use Force stop on the next screen", Toast.LENGTH_SHORT).show()
        openAppDetails(selected.first().packageName)
    }

    private fun handleUninstall() {
        val selected = viewModel.getSelectedItems()
        if (selected.isEmpty()) {
            Toast.makeText(context, "Select at least one app", Toast.LENGTH_SHORT).show()
            return
        }

        // Add all selected packages to the queue
        uninstallQueue.clear()
        uninstallQueue.addAll(selected.map { it.packageName })
        isUninstalling = true

        // Start uninstalling the first app
        startNextUninstall()
    }

    private fun startNextUninstall() {
        if (uninstallQueue.isEmpty()) {
            isUninstalling = false
            Toast.makeText(context, "Uninstall process completed", Toast.LENGTH_SHORT).show()
            updateSelectedSummary()
            return
        }

        val packageName = uninstallQueue.first()
        val currentItems = viewModel.appListingItems.value ?: emptyList()
        val appItem = currentItems.find { it.packageName == packageName }
        val appName = appItem?.appName ?: packageName

        try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            }
//            Toast.makeText(context, "Uninstalling $appName...", Toast.LENGTH_SHORT).show()
            uninstallLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to start uninstall for $appName", Toast.LENGTH_SHORT).show()
            // Continue with next app even if this one failed to launch
            uninstallQueue.removeAt(0)
            startNextUninstall()
        }
    }

    private fun handleUninstallResult(resultCode: Int) {
        if (uninstallQueue.isEmpty()) {
            isUninstalling = false
            return
        }

        val packageName = uninstallQueue.removeAt(0)

        // Get app name before checking if it exists
        val currentItems = viewModel.appListingItems.value ?: emptyList()
        val appItem = currentItems.find { it.packageName == packageName }
        val appName = appItem?.appName ?: packageName

        // Check if app is actually uninstalled (package manager check)
        val isActuallyUninstalled = try {
            requireContext().packageManager.getPackageInfo(packageName, PackageManager.GET_META_DATA)
            false // App still exists
        } catch (e: PackageManager.NameNotFoundException) {
            true // App not found, successfully uninstalled
        } catch (e: Exception) {
            // In case of other errors, assume not uninstalled
            false
        }

        if (isActuallyUninstalled) {
            // Remove from view model
            viewModel.removeApp(packageName)
            Toast.makeText(context, "$appName uninstalled successfully", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "$appName uninstall cancelled or failed", Toast.LENGTH_SHORT).show()
        }

        // Continue with next app
        startNextUninstall()
    }

    override fun setUpClickListeners() {
    }
}