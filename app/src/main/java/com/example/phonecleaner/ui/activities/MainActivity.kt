package com.example.phonecleaner.ui.activities

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.ads.module.ads.ERainAd
import com.ads.module.funtion.AdCallback
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.databinding.ActivityMainBinding
import com.example.phonecleaner.helpers.LocaleHelper
import com.example.phonecleaner.helpers.SharePrefHelper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.LoadAdError
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private var lastBackPressedAt: Long = 0L
    private var hasReachedHomeOnce: Boolean = false

    private lateinit var sharePrefHelper: SharePrefHelper

    override fun attachBaseContext(newBase: Context) {
        val sharePrefHelper = SharePrefHelper(newBase)
        val languageCode = sharePrefHelper.selectedLanguageCode ?: "en"
        super.attachBaseContext(LocaleHelper.setLocale(newBase, languageCode))
    }
        override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // Initialize SharePrefHelper
            sharePrefHelper = SharePrefHelper(this)

            // Apply locale when activity is created
            val languageCode = sharePrefHelper.selectedLanguageCode ?: "en"
            LocaleHelper.setLocale(this, languageCode)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

            setupBottomNavigation()
        setupBackPressBehavior()

//        ERainAd.getInstance().loadBanner(this, BuildConfig.ad_banner, object : AdCallback() {
//            override fun onAdFailedToLoad(i: LoadAdError?) {
//                binding.bannerContainer.removeAllViews()
//                super.onAdFailedToLoad(i)
//            }
//            override fun onAdFailedToShow(adError: AdError?) {
//                binding.bannerContainer.removeAllViews()
//                super.onAdFailedToShow(adError)
//            }
//        })
        // Banner Ads

    }
    fun refreshFragmentsAfterLanguageChange() {
        // This will recreate the activity and all fragments
        recreate()
    }
    private fun setupBottomNavigation() {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.navContainer) as NavHostFragment
        val navController = navHostFragment.navController

        val dest = sharePrefHelper.afterLanguageSelectionDestination

        if (!dest.isNullOrEmpty()) {
            when (dest) {
                "onboarding" -> {
                    sharePrefHelper.afterLanguageSelectionDestination = ""
                    navController.navigate(R.id.onBoardingFragment)
                }
                "splash" -> {
                    sharePrefHelper.afterLanguageSelectionDestination = ""
                    navController.navigate(R.id.splashFragment)
                }
            }
        }
        binding.bottomNavigation.setupWithNavController(navController)
        
        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.homeFragment,
                R.id.toolsFragment,
                R.id.settingFragment -> {
                    showBottomNavigation()
                    if (destination.id == R.id.homeFragment) {
                        hasReachedHomeOnce = true
                    }

                    /*ERainAd.getInstance().loadCollapsibleBanner(this, BuildConfig.ad_banner, AppConstant.CollapsibleGravity.BOTTOM, new AdCallback());*/

                    // Native Ads: Load And Show
//                    ERainAd.getInstance().loadNativeAd(
//                        this,
//                        BuildConfig.ad_native,
//                        R.layout.native_small,
//                        binding.bannerContainer,
//                        binding.shimmerContainerBanner,
//                        object : AdCallback() {
//                            override fun onAdFailedToLoad(i: LoadAdError?) {
//                                super.onAdFailedToLoad(i)
//                                binding.bannerContainer.removeAllViews()
//                            }
//
//                            override fun onAdFailedToShow(adError: AdError?) {
//                                super.onAdFailedToShow(adError)
//                                binding.bannerContainer.removeAllViews()
//                            }
//                        })

                }
                else -> {
                    hideBottomNavigation()
                }
            }
        }
    }

    private fun setupBackPressBehavior() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val navHostFragment = supportFragmentManager
                    .findFragmentById(R.id.navContainer) as NavHostFragment
                val navController = navHostFragment.navController
                val currentId = navController.currentDestination?.id

                when (currentId) {
                    // Double back to exit on Home
                    R.id.homeFragment -> {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressedAt < 1500) {
                            finishAffinity()
                        } else {
                            lastBackPressedAt = now
                            Toast.makeText(this@MainActivity, R.string.press_back_again_to_exit, Toast.LENGTH_SHORT).show()
                        }
                    }

                    // From Tools/Settings, go to Home first; then user can exit from Home
                    R.id.toolsFragment,
                    R.id.settingFragment -> {
                        binding.bottomNavigation.selectedItemId = R.id.homeFragment
                    }

                    // Exit app during first-open flow (before ever reaching Home)
                    R.id.splashFragment,
                    R.id.languageFragment,
                    R.id.onBoardingFragment,
                    R.id.permissionFragment -> {
                        if (!hasReachedHomeOnce) {
                            finishAffinity()
                        } else {
                            navController.navigateUp()
                        }
                    }

                    else -> {
                        if (!navController.navigateUp()) {
                            finishAffinity()
                        }
                    }
                }
            }
        })
    }

    private fun showBottomNavigation() {
        binding.bottomNavigation.visibility = View.VISIBLE
        val layoutParams = binding.navContainer.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        layoutParams.bottomToTop = R.id.bottomNavigation
        binding.navContainer.layoutParams = layoutParams
    }
    
    private fun hideBottomNavigation() {
        binding.bottomNavigation.visibility = View.GONE
        val layoutParams = binding.navContainer.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        layoutParams.bottomToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        layoutParams.bottomToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
        binding.navContainer.layoutParams = layoutParams
    }
}