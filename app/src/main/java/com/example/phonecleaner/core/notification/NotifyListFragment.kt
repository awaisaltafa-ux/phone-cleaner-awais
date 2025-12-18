package com.example.phonecleaner.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.FragmentNotifyListBinding

class NotifyListFragment : Fragment() {

    private var _binding: FragmentNotifyListBinding? = null
    private val binding get() = _binding!!

    private lateinit var notificationAdapter: NotificationAdapter
    private val notificationList = mutableListOf<NotificationInfo>()

    private var packageName: String = ""
    private var appName: String = ""
    private lateinit var notificationManager: NotificationManager

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NotificationListenerService.ACTION_NOTIFICATION) {
                val pkg = intent.getStringExtra(NotificationListenerService.EXTRA_PACKAGE) ?: return
                if (pkg != packageName) return

                val id = intent.getStringExtra(NotificationListenerService.EXTRA_ID) ?: return
                val title = intent.getStringExtra(NotificationListenerService.EXTRA_TITLE) ?: ""
                val text = intent.getStringExtra(NotificationListenerService.EXTRA_TEXT) ?: ""
                val removed =
                    intent.getBooleanExtra(NotificationListenerService.EXTRA_REMOVED, false)

                if (removed) {
                    notificationList.removeAll { it.id == id }
                } else {
                    val existing = notificationList.find { it.id == id }
                    if (existing == null) {
                        notificationList.add(0, NotificationInfo(id, title, text))
                    } else {
                        val index = notificationList.indexOf(existing)
                        notificationList[index] = NotificationInfo(id, title, text)
                    }
                }
                notificationAdapter.notifyDataSetChanged()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNotifyListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = NotifyListFragmentArgs.fromBundle(requireArguments())
        packageName = args.packageName
        appName = args.appName

        notificationManager = requireContext().getSystemService(NotificationManager::class.java)

        setupViews()
        setupRecyclerView()
        loadActiveNotifications()
        registerReceiver()
    }

    private fun setupViews() {
        binding.tvName.text = appName
        binding.switchNotification.isChecked = areNotificationsEnabled()

        binding.switchNotification.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) enableNotifications() else disableNotifications()
        }

        binding.btnClearNotifications.setOnClickListener {
            clearAllNotifications()
        }

        binding.imBack.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun setupRecyclerView() {
        notificationAdapter = NotificationAdapter(notificationList)
        binding.recyclerViewNotifications.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = notificationAdapter
        }
    }

    private fun loadActiveNotifications() {
        notificationList.clear()

        try {
            val active = notificationManager.activeNotifications
            active.filter { it.packageName == packageName }.forEach { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getString(Notification.EXTRA_TITLE) ?: "No Title"
                val text = extras.getString(Notification.EXTRA_TEXT) ?: "No Text"
                notificationList.add(NotificationInfo(sbn.id.toString(), title, text))
            }
        } catch (e: Exception) {
            Log.e("NotifyList", "Failed to load active notifications", e)
        }

        notificationAdapter.notifyDataSetChanged()

        if (notificationList.isEmpty()) {
            binding.tvNotify.setText("No active notifications")
            binding.btnClearNotifications.visibility = View.GONE
            Toast.makeText(requireContext(), "No active notifications", Toast.LENGTH_SHORT).show()
        }
    }

    private fun registerReceiver() {
        LocalBroadcastManager.getInstance(requireContext()).registerReceiver(
            broadcastReceiver,
            IntentFilter(NotificationListenerService.ACTION_NOTIFICATION)
        )
    }

    private fun areNotificationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = notificationManager.getNotificationChannel("default")
            channel?.importance != NotificationManager.IMPORTANCE_NONE
        } else true
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                NotificationChannel("default", "Default", NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }
        Toast.makeText(requireContext(), "Enabled for $appName", Toast.LENGTH_SHORT).show()
    }

    private fun disableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel("default")
        }
        Toast.makeText(requireContext(), "Disabled for $appName", Toast.LENGTH_SHORT).show()
    }

    private fun clearAllNotifications() {
        notificationManager.cancelAll()
        notificationList.clear()
        notificationAdapter.notifyDataSetChanged()
        Toast.makeText(requireContext(), "Cleared all for $appName", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        LocalBroadcastManager.getInstance(requireContext()).unregisterReceiver(broadcastReceiver)
        _binding = null
    }
}
/*
class NotifyListFragment : Fragment() {

    private lateinit var tvAppName: TextView
    private lateinit var switchNotification: Switch
    private lateinit var btnClearNotifications: Button
    private lateinit var recyclerView: RecyclerView
    private lateinit var notificationAdapter: NotificationAdapter

    private var packageName: String = ""
    private var appName: String = ""
    private lateinit var notificationManager: NotificationManager
    private var notificationList = mutableListOf<NotificationInfo>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_notify_list, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Get data from arguments
        packageName = arguments?.getString("packageName") ?: ""
        appName = arguments?.getString("appName") ?: ""

        initViews(view)
        setupRecyclerView(view)
        loadNotifications()
        setupNotificationToggle()
    }

    private fun initViews(view: View) {
        tvAppName = view.findViewById(R.id.tvAppName)
        switchNotification = view.findViewById(R.id.switchNotification)
        btnClearNotifications = view.findViewById(R.id.btnClearNotifications)
        recyclerView = view.findViewById(R.id.recyclerViewNotifications)

        tvAppName.text = appName
        notificationManager = requireContext().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Set initial state of notification switch
        switchNotification.isChecked = areNotificationsEnabled()

        btnClearNotifications.setOnClickListener {
            clearAllNotifications()
        }

        // Add back button functionality
        view.findViewById<Button>(R.id.btnBack).setOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun setupRecyclerView(view: View) {
        notificationAdapter = NotificationAdapter(notificationList)
        recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = notificationAdapter
        }
    }

    private fun loadNotifications() {
        notificationList.clear()

        // For demo purposes, adding some sample notifications
        // In a real app, you would use NotificationListenerService to get actual notifications
        if (packageName == requireContext().packageName) {
            notificationList.add(NotificationInfo("1", "Welcome Notification", "Welcome to Notification Manager"))
            notificationList.add(NotificationInfo("2", "Update Available", "New features are available"))
            notificationList.add(NotificationInfo("3", "Reminder", "Don't forget to explore all features"))
        }

        notificationAdapter.notifyDataSetChanged()

        if (notificationList.isEmpty()) {
            Toast.makeText(requireContext(), "No notifications found for this app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupNotificationToggle() {
        switchNotification.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                enableNotifications()
            } else {
                disableNotifications()
            }
        }
    }

    private fun areNotificationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = notificationManager.getNotificationChannel("default")
            channel?.importance != NotificationManager.IMPORTANCE_NONE
        } else {
            true
        }
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                "default",
                "Default Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            notificationManager.createNotificationChannel(channel)
        }
        Toast.makeText(requireContext(), "Notifications enabled for $appName", Toast.LENGTH_SHORT).show()
    }

    private fun disableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.deleteNotificationChannel("default")
        }
        Toast.makeText(requireContext(), "Notifications disabled for $appName", Toast.LENGTH_SHORT).show()
    }

    private fun clearAllNotifications() {
        notificationManager.cancelAll()
        notificationList.clear()
        notificationAdapter.notifyDataSetChanged()
        Toast.makeText(requireContext(), "All notifications cleared for $appName", Toast.LENGTH_SHORT).show()
    }
}*/
