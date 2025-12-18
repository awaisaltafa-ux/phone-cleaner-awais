package com.example.phonecleaner.ui.fragments.permisssion_screen

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.ERainAd
import com.ads.module.ads.wrapper.ApInterstitialAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentPermissionBinding
import com.example.phonecleaner.utils.navigateFragment
import dagger.hilt.android.AndroidEntryPoint
import androidx.fragment.app.activityViewModels
import com.example.phonecleaner.ui.viewmodel.FileManagerViewModel
import com.example.phonecleaner.ui.viewmodel.QuickScanViewModel
import com.example.phonecleaner.ui.viewmodel.AppManagerViewModel

@AndroidEntryPoint
class PermissionFragment : BaseFragment<FragmentPermissionBinding>(FragmentPermissionBinding::inflate) {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Toast.makeText(requireContext(), "Permission granted", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), "Permission denied", Toast.LENGTH_SHORT).show()
        }
    }
    private var mInterstitialAd: ApInterstitialAd? = null

    private val fileManagerViewModel: FileManagerViewModel by activityViewModels()
    private val quickScanViewModel: QuickScanViewModel by activityViewModels()
    private val appManagerViewModel: AppManagerViewModel by activityViewModels()

    private val usageAccessSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Refresh UI after returning from settings
        setupPermissionStates()
        updateCtaState()
        // If usage access is granted now, immediately refresh App Manager data
        if (checkUsageAccessPermission()) {
            appManagerViewModel.loadAppManagerData(forceRefresh = true)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupPermissionStates()
        updateCtaState()
    }

    override fun setUpClickListeners() {
        ERainAd.getInstance().getInterstitialAds(
            requireActivity(), BuildConfig.ad_interstitial_splash, object : AdCallback() {
                override fun onApInterstitialLoad(apInterstitialAd: ApInterstitialAd?) {
                    super.onApInterstitialLoad(apInterstitialAd)
                    mInterstitialAd = apInterstitialAd
                    // Toast.makeText(requireContext(), "Ads Ready", Toast.LENGTH_SHORT).show()
                }
            })
        binding.btnClose.setOnClickListener {
            // If all granted, proceed to Home; else delegate back (MainActivity exits on first-open)
            if (areAllPermissionsGranted()) {
                proceedToHomeWithAd()
            } else {
                requireActivity().onBackPressedDispatcher.onBackPressed()
            }
        }

        binding.btnSubscribe.setOnClickListener {
            if (areAllPermissionsGranted()) {
                proceedToHomeWithAd()
            } else {
                // Request the next missing permission in order
                when {
                    !checkFilesAccessPermission() -> requestFilesAccessPermission()
                    !checkUsageAccessPermission() -> requestUsageAccessPermission()
                    !checkNotificationPermission() -> requestNotificationPermission()
                }
            }
        }

        binding.switchFilesAccess.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!checkFilesAccessPermission()) {
                    requestFilesAccessPermission()
                }
            }
            // Update CTA after any change
            updateCtaState()
        }

        binding.switchUsageAccess.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!checkUsageAccessPermission()) {
                    requestUsageAccessPermission()
                }
            }
            updateCtaState()
        }

        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!checkNotificationPermission()) {
                    requestNotificationPermission()
                }
            }
            updateCtaState()
        }
    }

    private fun setupPermissionStates() {
        // Set initial states based on current permissions
        binding.switchFilesAccess.isChecked = checkFilesAccessPermission()
        binding.switchUsageAccess.isChecked = checkUsageAccessPermission()
        binding.switchNotifications.isChecked = checkNotificationPermission()
    }

    private fun updateCtaState() {
        val allGranted = areAllPermissionsGranted()
        binding.btnSubscribe.text =
            if (allGranted) getString(R.string.get_started) else getString(R.string.allow_permission)
    }

    private fun areAllPermissionsGranted(): Boolean {
        return checkFilesAccessPermission() && checkUsageAccessPermission() && checkNotificationPermission()
    }

    private fun checkFilesAccessPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // For Android 11+ (API 30+), check if MANAGE_EXTERNAL_STORAGE is granted
            Environment.isExternalStorageManager()
        } else {
            // For older versions, check READ_EXTERNAL_STORAGE
            ContextCompat.checkSelfPermission(
                requireContext(),
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkUsageAccessPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val appOps = requireContext().packageManager.getPackageInfo(
                requireContext().packageName,
                android.content.pm.PackageManager.GET_PERMISSIONS
            )
            val appOpsManager =
                requireContext().getSystemService(android.content.Context.APP_OPS_SERVICE) as android.app.AppOpsManager
            val mode = appOpsManager.checkOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                requireContext().packageName
            )
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } else {
            false
        }
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                requireContext(),
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true // For older versions, notifications are enabled by default
        }
    }

    private fun requestFilesAccessPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // For Android 11+, request MANAGE_EXTERNAL_STORAGE
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = "package:${requireContext().packageName}".toUri()
                startActivity(intent)
            } catch (e: Exception) {
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                startActivity(intent)
            }
        } else {
            // For older versions, request READ_EXTERNAL_STORAGE
            requestPermissionLauncher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun requestUsageAccessPermission() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        usageAccessSettingsLauncher.launch(intent)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Toast.makeText(requireContext(), "Notifications are enabled by default", Toast.LENGTH_SHORT).show()
        }
    }

    private fun proceedToHomeWithAd() {
        AppOpenManager.getInstance().enableAppResume()

        // Preload file manager data to speed up first navigation
        fileManagerViewModel.preloadAfterPermission()
        // Preload quick scan so Home top stats render instantly
        quickScanViewModel.performQuickScan()
        navigateFragment(R.id.permissionFragment, R.id.homeFragment)
        // You can navigate to next screen
//        ERainAd.getInstance()
//            .forceShowInterstitial(requireActivity(), mInterstitialAd, object : AdCallback() {
//                override fun onNextAction() {
//                    super.onNextAction()
//                    navigateFragment(R.id.permissionFragment, R.id.homeFragment)
//                }
//            }, true)
    }

    override fun onResume() {
        super.onResume()
        setupPermissionStates()
        updateCtaState()
    }
}
