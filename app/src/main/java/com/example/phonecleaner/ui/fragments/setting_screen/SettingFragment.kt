package com.example.phonecleaner.ui.fragments.setting_screen

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentSettingBinding
import com.example.phonecleaner.ui.adapters.SettingItem
import com.example.phonecleaner.ui.adapters.SettingsAdapter
import com.example.phonecleaner.utils.navigateFragment
import com.example.phonecleaner.utils.openUrl
import com.example.phonecleaner.utils.rateUs
import com.example.phonecleaner.utils.shareAppURL
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingFragment : BaseFragment<FragmentSettingBinding>(FragmentSettingBinding::inflate) {

    private lateinit var settingsAdapter: SettingsAdapter

    override fun setUpClickListeners() {

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupSettingsRecyclerView()
    }

    private fun setupSettingsRecyclerView() {
        val settings = listOf(
            SettingItem(
                name = getString(R.string.life_time),
                iconResId = R.drawable.ic_setting_life_time,
                hasSwitch = false,
                hasArrow = true
            ),
            SettingItem(
                name = getString(R.string.go_premium),
                iconResId = R.drawable.ic_setting_premium,
                hasSwitch = false,
                hasArrow = true
            ),
            SettingItem(
                name = getString(R.string.languages),
                iconResId = R.drawable.ic_setting_langauge,
                hasSwitch = false,
                hasArrow = true
            ),
            SettingItem(
                name = getString(R.string.notificationss),
                iconResId = R.drawable.ic_setting_notification,
                hasSwitch = true,
                hasArrow = false,
                isEnabled = false
            ),
            SettingItem(
                name = getString(R.string.rate_us),
                iconResId = R.drawable.ic_setting_rate_us,
                hasSwitch = false,
                hasArrow = true
            ),
            SettingItem(
                name = getString(R.string.share),
                iconResId = R.drawable.ic_setting_share,
                hasSwitch = false,
                hasArrow = true
            ),
            SettingItem(
                name = getString(R.string.privacy_policy),
                iconResId = R.drawable.ic_setting_privacy_policy,
                hasSwitch = false,
                hasArrow = true
            )
        )

        settingsAdapter = SettingsAdapter(
            settings = settings,
            onSettingClick = { setting ->
                handleSettingClick(setting)
            },
            onSwitchChanged = { setting, isEnabled ->
                handleSwitchChanged(setting, isEnabled)
            }
        )

        binding.rvSettings.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = settingsAdapter
            setHasFixedSize(true)
        }
    }

    private fun handleSettingClick(setting: SettingItem) {
        when (setting.name) {
            getString(R.string.life_time) -> {
                // Navigate to lifetime access screen
                navigateFragment(R.id.settingFragment, R.id.lifetimePremiumFragment)
            }

            getString(R.string.go_premium)-> {
                // Navigate to premium screen
                navigateFragment(R.id.settingFragment, R.id.subscriptionsFragment)

            }

            getString(R.string.languages) -> {
                // Navigate to language screen
                navigateFragment(R.id.settingFragment, R.id.languageFragment)
            }

            "Rate Us" -> {
                // Open play store for rating
                rateUs(requireContext())
            }

            "Share" -> {
                // Open share dialog
                shareAppURL(requireContext())
            }

            "Privacy Policy" -> {
                // Navigate to privacy policy screen
                openUrl(requireContext(), "https://policies.google.com/privacy?hl=en-US")
            }
        }
    }

    private fun handleSwitchChanged(setting: SettingItem, isEnabled: Boolean) {
        when (setting.name) {
            "Notification" -> {
                Toast.makeText(
                    context,
                    "Notifications ${if (isEnabled) "enabled" else "disabled"}",
                    Toast.LENGTH_SHORT
                ).show()
                // Handle notification preference change
            }
        }
    }

}