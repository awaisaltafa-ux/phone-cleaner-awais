package com.example.phonecleaner.ui.fragments.on_boarding_screen

import android.os.Bundle
import android.view.View
import androidx.annotation.Nullable
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.ERainAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.base.BaseFragment
import com.example.phonecleaner.data.model.OnBoardingData
import com.example.phonecleaner.data.model.OnBoardingIconType
import com.example.phonecleaner.databinding.FragmentOnBoardingBinding
import com.example.phonecleaner.helpers.SharePrefHelper
import com.example.phonecleaner.ui.adapters.OnBoardingAdapter
import com.example.phonecleaner.utils.navigateFragment
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class OnBoardingFragment :
    BaseFragment<FragmentOnBoardingBinding>(FragmentOnBoardingBinding::inflate) {

    @Inject
    lateinit var sharePrefHelper: SharePrefHelper

    private lateinit var onBoardingAdapter: OnBoardingAdapter
    private var currentPage = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViewPager()
        setupDotsIndicator()
        AppOpenManager.getInstance().enableAppResume()


        ERainAd.getInstance().loadNativeAd(
            requireActivity(),
            BuildConfig.ad_native,
            R.layout.layout_native_ad_small,
            binding.bannerContainer,
            binding.shimmerNative,
            object : AdCallback() {
                override fun onAdFailedToLoad(@Nullable i: LoadAdError?) {
                    super.onAdFailedToLoad(i)
                    binding.bannerContainer.removeAllViews()
                }

                override fun onAdFailedToShow(@Nullable adError: AdError?) {
                    super.onAdFailedToShow(adError)
                    binding.bannerContainer.removeAllViews()
                }
            })
    }

    private fun setupViewPager() {
        val onBoardingList = getOnBoardingData()
        onBoardingAdapter = OnBoardingAdapter(onBoardingList)
        
        binding.viewPagerOnBoarding.adapter = onBoardingAdapter
        
        // Add page change listener
        binding.viewPagerOnBoarding.registerOnPageChangeCallback(object : 
            androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                currentPage = position
                binding.rectangularIndicator.setCurrentPage(position)
                updateButtonText()
            }
        })
    }

    private fun setupDotsIndicator() {
        binding.rectangularIndicator.setPageCount(4)
        binding.rectangularIndicator.setCurrentPage(0)
    }

    private fun getOnBoardingData(): List<OnBoardingData> {
        return listOf(
            OnBoardingData(
                title = getString(R.string.onboarding_title_1),
                mainText = getString(R.string.onboarding_main_text_1),
                description = getString(R.string.onboarding_description_1),
                iconType = OnBoardingIconType.PIE_CHART
            ),
            OnBoardingData(
                title = getString(R.string.onboarding_title_2),
                mainText = getString(R.string.onboarding_main_text_2),
                description = getString(R.string.onboarding_description_2),
                iconType = OnBoardingIconType.CLOCK
            ),
            OnBoardingData(
                title = getString(R.string.onboarding_title_3),
                mainText = getString(R.string.onboarding_main_text_3),
                description = getString(R.string.onboarding_description_3),
                iconType = OnBoardingIconType.COMPRESSOR
            ),
            OnBoardingData(
                title = getString(R.string.onboarding_title_4),
                mainText = getString(R.string.onboarding_main_text_4),
                description = getString(R.string.onboarding_description_4),
                iconType = OnBoardingIconType.SPEEDOMETER
            )
        )
    }

    private fun updateButtonText() {
        binding.btnContinue.text = getString(R.string.continue_text)
    }

    override fun setUpClickListeners() {
        binding.btnContinue.setOnClickListener {
            if (currentPage < onBoardingAdapter.itemCount - 1) {
                // Move to next page
                binding.viewPagerOnBoarding.currentItem = currentPage + 1
            } else {
                // Set intro screen as showed and navigate to permission fragment
                sharePrefHelper.isIntroScreenShowed = true
                navigateFragment(R.id.onBoardingFragment, R.id.permissionFragment)
            }
        }
    }
}