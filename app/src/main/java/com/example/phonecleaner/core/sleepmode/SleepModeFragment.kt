package com.example.phonecleaner.core.sleepmode

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.RequiresPermission
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.databinding.FragmentSleepModeBinding

class SleepModeFragment : Fragment() {

    private var _binding: FragmentSleepModeBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: SleepModeAdapter
    private val appList = mutableListOf<AppInfo>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSleepModeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupFooterButtons()
        loadInstalledApps()
        binding.imBack.setOnClickListener {
            findNavController().popBackStack()
        }
    }


    private fun setupRecyclerView() {
        adapter = SleepModeAdapter(
            appList,
            onAppSelected = { app, isSelected ->
                // Selection handled in adapter, just update footer
                updateFooter()
            },
            onSelectAll = { selectAll ->
                adapter.selectAll(selectAll)
                updateFooter()
            },
            onSelectionChanged = { selectedCount, selectedSize ->
                updateFooterInfo(selectedCount, selectedSize)
            }
        )

        binding.recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SleepModeFragment.adapter
        }
    }

    private fun setupFooterButtons() {
        binding.imDeep.setOnClickListener {
            performDeepClean()
        }

        binding.imForce.setOnClickListener {
            performForceStop()
        }

        binding.imUninstall.setOnClickListener {
            performUninstall()
        }
    }

    private fun updateFooter() {
        // This will trigger the onSelectionChanged callback in adapter
        val selectedCount = appList.count { it.isSelected }
        val selectedSize = appList.filter { it.isSelected }.sumOf { it.size }
        updateFooterInfo(selectedCount, selectedSize)
    }

    private fun updateFooterInfo(selectedCount: Int, selectedSize: Long) {
        binding.tvSelectedInfo.text = "$selectedCount SELECTED (${formatFileSize(selectedSize)})"


    }

    private fun formatFileSize(size: Long): String {
        return when {
            size >= 1024 * 1024 * 1024 -> String.format(
                "%.2f GB",
                size / (1024.0 * 1024.0 * 1024.0)
            )

            size >= 1024 * 1024 -> String.format("%.2f MB", size / (1024.0 * 1024.0))
            size >= 1024 -> String.format("%.2f KB", size / 1024.0)
            else -> "$size B"
        }
    }

    private fun loadInstalledApps() {
        val packageManager = requireContext().packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val packages = packageManager.queryIntentActivities(mainIntent, 0)

        appList.clear()
        packages.forEach { resolveInfo ->
            val appInfo = AppInfo(
                packageName = resolveInfo.activityInfo.packageName,
                name = resolveInfo.loadLabel(packageManager).toString(),
                lastUsed = getLastUsedTime(resolveInfo.activityInfo.packageName),
                size = getAppSize(resolveInfo.activityInfo.packageName),
                isSystemApp = isSystemApp(resolveInfo.activityInfo.applicationInfo)
            )
            appList.add(appInfo)
        }

        // Sort by last used
        appList.sortByDescending { it.lastUsed }

        adapter.updateAppList(appList)
    }

    private fun getLastUsedTime(packageName: String): String {
        return when ((0..3).random()) {
            0 -> "Never used"
            1 -> "Aug 28 at 11:02 PM"
            2 -> "Yesterday"
            else -> "2 days ago"
        }
    }

    private fun getAppSize(packageName: String): Long {
        return (50L * 1024 * 1024..500L * 1024 * 1024).random()
    }

    private fun isSystemApp(appInfo: ApplicationInfo): Boolean {
        return (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    private fun performDeepClean() {
        val selectedApps = appList.filter { it.isSelected }
        if (selectedApps.isEmpty()) return

        AlertDialog.Builder(requireContext())
            .setTitle("Deep Clean")
            .setMessage("Clear cache and data for ${selectedApps.size} selected apps?")
            .setPositiveButton("Clean") { _, _ ->
                selectedApps.forEach { app ->
                    clearAppData(app.packageName)
                }
                Toast.makeText(requireContext(), "Deep clean completed", Toast.LENGTH_SHORT).show()
                // Clear selection after operation
                adapter.selectAll(false)
                updateFooter()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performForceStop() {
        val selectedApps = appList.filter { it.isSelected }
        if (selectedApps.isEmpty()) return

        AlertDialog.Builder(requireContext())
            .setTitle("Force Stop")
            .setMessage("Force stop ${selectedApps.size} selected apps?")
            .setPositiveButton("Stop") { _, _ ->
                selectedApps.forEach { app ->
                    forceStopApp(app.packageName)
                }
                Toast.makeText(requireContext(), "Apps force stopped", Toast.LENGTH_SHORT).show()
                // Clear selection after operation
                adapter.selectAll(false)
                updateFooter()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performUninstall() {
        val selectedApps = appList.filter { it.isSelected && !it.isSystemApp }
        if (selectedApps.isEmpty()) {
            Toast.makeText(
                requireContext(),
                "No user apps selected or system apps cannot be uninstalled",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Uninstall")
            .setMessage("Uninstall ${selectedApps.size} selected apps?")
            .setPositiveButton("Uninstall") { _, _ ->
                selectedApps.forEach { app ->
                    uninstallApp(app.packageName)
                }
                // Clear selection after operation
                adapter.selectAll(false)
                updateFooter()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun clearAppData(packageName: String) {
        try {
            val runtime = Runtime.getRuntime()
            runtime.exec("pm clear $packageName")
        } catch (e: Exception) {
            Log.e("SleepMode", "Error clearing app data: ${e.message}")
        }
    }

    @RequiresPermission(Manifest.permission.KILL_BACKGROUND_PROCESSES)
    private fun forceStopApp(packageName: String) {
        try {
            val activityManager =
                requireContext().getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            activityManager.killBackgroundProcesses(packageName)
        } catch (e: Exception) {
            Log.e("SleepMode", "Error force stopping app: ${e.message}")
        }
    }

    private fun uninstallApp(packageName: String) {
        try {
            val packageUri = Uri.parse("package:$packageName")
            val uninstallIntent = Intent(Intent.ACTION_UNINSTALL_PACKAGE, packageUri)
            uninstallIntent.putExtra(Intent.EXTRA_RETURN_RESULT, true)
            startActivityForResult(uninstallIntent, UNINSTALL_REQUEST_CODE)
        } catch (e: Exception) {
            Log.e("SleepMode", "Error uninstalling app: ${e.message}")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == UNINSTALL_REQUEST_CODE) {
            if (resultCode == Activity.RESULT_OK) {
                Toast.makeText(requireContext(), "App uninstalled successfully", Toast.LENGTH_SHORT)
                    .show()
                // Reload the app list
                loadInstalledApps()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val UNINSTALL_REQUEST_CODE = 1001
        fun newInstance(): SleepModeFragment {
            return SleepModeFragment()
        }
    }
}
