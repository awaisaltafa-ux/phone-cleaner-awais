package com.example.phonecleaner.ui.fragments.splash_screen

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.ads.module.ads.ERainAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.databinding.FragmentSplashBinding
import com.example.phonecleaner.helpers.SharePrefHelper
import com.example.phonecleaner.utils.EasyPreferences
import com.example.phonecleaner.utils.navigateFragment
import com.google.android.ump.ConsentInformation
import com.google.android.ump.FormError
import com.itg.iaumodule.IAdConsentCallBack
import com.itg.iaumodule.ITGAdConsent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import androidx.core.net.toUri
import com.ads.module.admob.AppOpenManager
import androidx.fragment.app.activityViewModels
import com.example.phonecleaner.ui.viewmodel.AppManagerViewModel
import com.example.phonecleaner.ui.viewmodel.AppListingViewModel
import com.example.phonecleaner.data.model.AppListingType
import com.example.phonecleaner.ui.viewmodel.QuickScanViewModel

@AndroidEntryPoint
class SplashFragment : BaseFragment<FragmentSplashBinding>(FragmentSplashBinding::inflate) {

    @Inject
    lateinit var sharePrefHelper: SharePrefHelper


    private var canPersonalized: Boolean = true
    private lateinit var prefs: SharedPreferences

    private val appManagerViewModel: AppManagerViewModel by activityViewModels()
    private val appListingViewModel: AppListingViewModel by activityViewModels()
    private val quickScanViewModel: QuickScanViewModel by activityViewModels()


    override fun setUpClickListeners() {
        AppOpenManager.getInstance().disableAppResume()
        prefs = EasyPreferences.defaultPrefs(requireActivity())

        // Prefetch app manager data for session cache
        appManagerViewModel.loadAppManagerData()

        // Prefetch key app listings for instant open from menu
        appListingViewModel.loadAppListingData(AppListingType.TIMES_OPENED, "weekly")
        appListingViewModel.loadAppListingData(AppListingType.SCREEN_TIME, "weekly")
        appListingViewModel.loadAppListingData(AppListingType.UNUSED_APPS, "weekly")
        appListingViewModel.loadAppListingData(AppListingType.STORAGE_HEAVY, "weekly")
        appListingViewModel.loadAppListingData(AppListingType.DATA_HEAVY, "weekly")

        if (!prefs.getBoolean(
                "KEY_IS_USER_GLOBAL",
                false
            ) && !prefs.getBoolean("KEY_CONFIRM_CONSENT", false)
        ) {
            checkNeedToLoadConsent()
        } else {
            loadingRemoteConfig()
        }
        setupTermsAndPrivacyLinks()
       // setupGetStartedButton()
    }

    private fun checkNeedToLoadConsent() {
        ITGAdConsent.loadAndShowConsent(true, object : IAdConsentCallBack {
            override fun getCurrentActivity(): Activity = requireActivity()

            override fun isDebug(): Boolean = BuildConfig.DEBUG

            override fun isUnderAgeAd(): Boolean = false

            override fun onConsentError(formError: FormError) {
                canPersonalized = true
                loadingRemoteConfig()
            }

            override fun onConsentStatus(consentStatus: Int) {
                canPersonalized = consentStatus != ConsentInformation.ConsentStatus.REQUIRED
            }

            override fun onConsentSuccess(b: Boolean) {
                canPersonalized = b
                handleClickConsent(canPersonalized)
            }


            override fun onNotUsingAdConsent() {
                prefs.edit().putBoolean("KEY_IS_USER_GLOBAL", true).apply()
                canPersonalized = true
                loadingRemoteConfig()
            }

            override fun onRequestShowDialog() {}

            override fun testDeviceID(): String = "ED3576D8FCF2F8C52AD8E98B4CFA4005"
        })
    }

    private fun handleClickConsent(canPersonalized: Boolean) {
        if (canPersonalized) {
            prefs.edit { putBoolean("KEY_CONFIRM_CONSENT", true) }
        } else {
            ITGAdConsent.resetConsentDialog()
        }
        loadingRemoteConfig()
    }

    private fun loadingRemoteConfig() {
        ERainAd.getInstance().loadSplashInterstitialAds(
            requireActivity(),
            BuildConfig.ad_interstitial_splash,
            25000,
            5000,
            object : AdCallback() {
                override fun onNextAction() {
                    super.onNextAction()
                    navigateToMainScreen()
                  //  binding.btnGetStarted.visibility = View.VISIBLE
                   // binding.tvTermsPrivacy.visibility = View.VISIBLE
                }
            }
        )
    }

    private fun setupTermsAndPrivacyLinks() {
        val fullText = getString(R.string.terms_privacy_text)
        val termsText = getString(R.string.terms_of_service)
        val privacyText = getString(R.string.privacy_policy)

        val spannableString = SpannableString(fullText)

        // Find the positions of the clickable text
        val termsStart = fullText.indexOf(termsText)
        val termsEnd = termsStart + termsText.length
        val privacyStart = fullText.indexOf(privacyText)
        val privacyEnd = privacyStart + privacyText.length

        // Make "Terms of Service" clickable
        if (termsStart >= 0) {
            val termsClickableSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    openTermsOfService()
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.color = Color.parseColor("#1976D2")
                    ds.isUnderlineText = true
                }
            }

            spannableString.setSpan(
                termsClickableSpan,
                termsStart,
                termsEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannableString.setSpan(
                ForegroundColorSpan(Color.parseColor("#1976D2")),
                termsStart,
                termsEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannableString.setSpan(
                UnderlineSpan(),
                termsStart,
                termsEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        // Make "Privacy Policy" clickable
        if (privacyStart >= 0) {
            val privacyClickableSpan = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    openPrivacyPolicy()
                }

                override fun updateDrawState(ds: TextPaint) {
                    super.updateDrawState(ds)
                    ds.color = Color.parseColor("#1976D2")
                    ds.isUnderlineText = true
                }
            }

            spannableString.setSpan(
                privacyClickableSpan,
                privacyStart,
                privacyEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannableString.setSpan(
                ForegroundColorSpan(Color.parseColor("#1976D2")),
                privacyStart,
                privacyEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannableString.setSpan(
                UnderlineSpan(),
                privacyStart,
                privacyEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        binding.tvTermsPrivacy.text = spannableString
        binding.tvTermsPrivacy.movementMethod = LinkMovementMethod.getInstance()
    }

//    private fun setupGetStartedButton() {
//        binding.btnGetStarted.setOnClickListener {
//            // Navigate to main screen or next fragment
//            navigateToMainScreen()
//        }
//    }

    private fun openTermsOfService() {
        // Open Terms of Service URL or show dialog
        try {
            val intent = Intent(Intent.ACTION_VIEW, "https://example.com/terms".toUri())
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Terms of Service", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openPrivacyPolicy() {
        // Open Privacy Policy URL or show dialog
        try {
            val intent = Intent(Intent.ACTION_VIEW, "https://example.com/privacy".toUri())
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Privacy Policy", Toast.LENGTH_SHORT).show()
        }
    }

    private fun navigateToMainScreen() {
        if (!sharePrefHelper.isLanguageScreenShowed) {
            navigateFragment(R.id.splashFragment, R.id.languageFragment)
        } else if (!sharePrefHelper.isIntroScreenShowed) {
            navigateFragment(R.id.splashFragment, R.id.onBoardingFragment)
        } else {
            // Both language and intro are completed, check permissions
            if (areAllPermissionsGranted()) {
                // Prefetch quick scan as permissions are granted
                quickScanViewModel.performQuickScan()
                navigateFragment(R.id.splashFragment, R.id.homeFragment)
            } else {
                // Some permissions are missing, navigate to permission fragment
                navigateFragment(R.id.splashFragment, R.id.permissionFragment)
            }
        }
    }

    private fun areAllPermissionsGranted(): Boolean {
        return checkFilesAccessPermission() &&
                checkUsageAccessPermission() &&
                checkNotificationPermission()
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
}