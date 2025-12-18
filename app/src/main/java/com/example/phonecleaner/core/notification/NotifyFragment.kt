package com.example.phonecleaner.core.notification

import android.app.AlertDialog
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.FragmentNotifyBinding
import com.example.phonecleaner.utils.navigateFragment

class NotifyFragment : Fragment(), AppListAdapter.OnAppClickListener {

    private var _binding: FragmentNotifyBinding? = null
    private val binding get() = _binding!!

    private lateinit var appListAdapter: AppListAdapter
    private val appList = mutableListOf<AppInfo>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotifyBinding.inflate(inflater, container, false)
        return binding.root
    }

    @RequiresApi(Build.VERSION_CODES.O_MR1)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.imBack.setOnClickListener {
            findNavController().popBackStack()
        }
        setupRecyclerView()
        loadInstalledApps()
        checkNotificationAccess()
    }

    private fun setupRecyclerView() {
        appListAdapter = AppListAdapter(appList, this)
        binding.recyclerViewApps.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = appListAdapter
        }
    }

    private fun loadInstalledApps() {
        val pm = requireContext().packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(intent, 0)

        appList.clear()
        apps.forEach { resolveInfo ->
            val packageName = resolveInfo.activityInfo.packageName
            val appName = resolveInfo.loadLabel(pm).toString()
            val icon = resolveInfo.loadIcon(pm)
            appList.add(AppInfo(appName, packageName, icon))
        }

        appList.sortBy { it.appName.lowercase() }
        appListAdapter.notifyDataSetChanged()
    }

    @RequiresApi(Build.VERSION_CODES.O_MR1)
    private fun checkNotificationAccess() {
        val nm = requireContext().getSystemService(NotificationManager::class.java)
        val componentName = ComponentName(requireContext(), NotificationListenerService::class.java)
        if (!nm.isNotificationListenerAccessGranted(componentName)) {
            AlertDialog.Builder(requireContext())
                .setTitle("Enable Notification Access")
                .setMessage("This feature requires notification access to read app notifications.")
                .setPositiveButton("Open Settings") { _, _ ->
                    startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    override fun onAppClick(appInfo: AppInfo) {
        val action = NotifyFragmentDirections
            .actionNotifyFragmentToNotifyListFragment(appInfo.packageName, appInfo.appName)
        findNavController().navigate(action)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
