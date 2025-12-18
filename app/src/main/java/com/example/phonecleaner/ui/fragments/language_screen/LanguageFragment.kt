package com.example.phonecleaner.ui.fragments.language_screen

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.ERainAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.Language
import com.example.phonecleaner.databinding.FragmentLanguageBinding
import com.example.phonecleaner.helpers.LocaleHelper
import com.example.phonecleaner.helpers.SharePrefHelper
import com.example.phonecleaner.ui.adapters.LanguageAdapter
import com.example.phonecleaner.utils.navigateFragment
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

class LanguageFragment : BaseFragment<FragmentLanguageBinding>(FragmentLanguageBinding::inflate) {

    // Option 1: If you're using Dagger/Hilt, keep @Inject
    // @Inject
    // lateinit var sharePrefHelper: SharePrefHelper

    // Option 2: Initialize manually (RECOMMENDED if not using DI)
    private lateinit var sharePrefHelper: SharePrefHelper

    private lateinit var languageAdapter: LanguageAdapter
    private var selectedLanguage: Language? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Initialize sharePrefHelper before anything else
        sharePrefHelper = SharePrefHelper(requireContext())
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun setUpClickListeners() {
        setupRecyclerView()
        setupClickListeners()
        loadLanguages()
        AppOpenManager.getInstance().enableAppResume()
        ERainAd.getInstance().loadNativeAd(
            requireActivity(),
            BuildConfig.ad_native,
            R.layout.native_small,
            binding.bannerContainer,
            binding.shimmerNative,
            object : AdCallback() {
                override fun onAdFailedToLoad(i: LoadAdError?) {
                    super.onAdFailedToLoad(i)
                    binding.bannerContainer.removeAllViews()
                }

                override fun onAdFailedToShow(adError: AdError?) {
                    super.onAdFailedToShow(adError)
                    binding.bannerContainer.removeAllViews()
                }
            })
    }

    private fun setupRecyclerView() {
        languageAdapter = LanguageAdapter { language ->
            selectedLanguage = language
        }

        binding.rvLanguages.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = languageAdapter
        }
    }

    private fun setupClickListeners() {
        binding.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.ivConfirm.setOnClickListener {
            selectedLanguage?.let { language ->

                // Save selected language
                sharePrefHelper.selectedLanguageCode = language.languageCode

                // Apply language immediately
                LocaleHelper.setLocale(requireContext(), language.languageCode)

                if (sharePrefHelper.isLanguageScreenShowed) {
                    // Second time → tell MainActivity to go to splash after recreate
                    sharePrefHelper.afterLanguageSelectionDestination = "splash"
                } else {
                    // First time → mark as shown & tell MainActivity to go to onboarding
                    sharePrefHelper.isLanguageScreenShowed = true
                    sharePrefHelper.afterLanguageSelectionDestination = "onboarding"
                }

                // Recreate Activity and let MainActivity handle navigation
                requireActivity().recreate()
            }
        }

        /*        binding.ivConfirm.setOnClickListener {
            selectedLanguage?.let { language ->
                // Save the selected language
                sharePrefHelper.selectedLanguageCode = language.languageCode

                // Apply the language change immediately
                LocaleHelper.setLocale(requireContext(), language.languageCode)

                if (sharePrefHelper.isLanguageScreenShowed) {
                    // 2nd time → Restart MainActivity to apply language to all fragments
                    requireActivity().recreate()
                } else {
                    // First time → Mark as shown and navigate to onboarding
                    sharePrefHelper.isLanguageScreenShowed = true

                    // Recreate activity to apply language, then navigate
                    requireActivity().recreate()

                    // Navigate after recreation (you may need to handle this in MainActivity)
                    // Or navigate without recreation for first time
                    navigateFragment(R.id.languageFragment, R.id.onBoardingFragment)
                }
            }
        }*/
    }

    private fun restartApp() {
        // Restart MainActivity - this will refresh all 20-25 fragments
        requireActivity().recreate()
    }

    private fun loadLanguages() {
        val savedLanguageCode = sharePrefHelper.selectedLanguageCode

        val languages = listOf(
            Language(
                "United States",
                "English",
                "en",
                R.drawable.ic_langauge_english,
                savedLanguageCode == "en"
            ),
            Language(
                "Mexico",
                "Español",
                "es",
                R.drawable.ic_langauge_maxico,
                savedLanguageCode == "es"
            ),
            Language(
                "Brazil",
                "Portuguese",
                "pt",
                R.drawable.ic_langauge_brazil,
                savedLanguageCode == "pt"
            ),
            Language(
                "South Africa",
                "Afrikaans",
                "af",
                R.drawable.ic_langauge_south__africe,
                savedLanguageCode == "af"
            ),
            Language(
                "Germany",
                "Deutsch",
                "de",
                R.drawable.ic_langauge_germany,
                savedLanguageCode == "de"
            ),
            Language(
                "Portugal",
                "Português",
                "pt",
                R.drawable.ic_langauge_portugal,
                savedLanguageCode == "pt-PT"
            ),
            Language(
                "Spanish",
                "Español",
                "es",
                R.drawable.ic_langauge_spanish,
                savedLanguageCode == "es-ES"
            ),
            Language(
                "China",
                "中文",
                "zh",
                R.drawable.ic_langauge_china,
                savedLanguageCode == "zh"
            ),
            Language(
                "Japan",
                "日本語",
                "ja",
                R.drawable.ic_langauge_japan,
                savedLanguageCode == "ja"
            ),
            Language(
                "Italy",
                "Italiano",
                "it",
                R.drawable.ic_langauge_italy,
                savedLanguageCode == "it"
            ),
            Language(
                "Saudi Arabia",
                "العربية",
                "ar",
                R.drawable.ic_langauge_saudi_arabia,
                savedLanguageCode == "ar"
            ),
            Language(
                "India",
                "हिन्दी",
                "hi",
                R.drawable.ic_langauge_india,
                savedLanguageCode == "hi"
            ),
            Language(
                "Malaysia",
                "Bahasa Melayu",
                "ms",
                R.drawable.ic_langauge_malaysia,
                savedLanguageCode == "ms"
            ),
            Language(
                "Türkiye",
                "Türkçe",
                "tr",
                R.drawable.ic_langauge_turky,
                savedLanguageCode == "tr"
            ),
            Language(
                "France",
                "Français",
                "fr",
                R.drawable.ic_langauge_france,
                savedLanguageCode == "fr"
            )
        )

        languageAdapter.updateLanguages(languages)
        selectedLanguage = languages.find { it.isSelected }
    }
}
