package com.example.phonecleaner.application

import com.ads.module.admob.Admob
import com.ads.module.admob.AppOpenManager
import com.ads.module.ads.ERainAd
import com.ads.module.application.AdsMultiDexApplication
import com.ads.module.config.AdjustConfig
import com.ads.module.config.ERainAdConfig
import com.example.phonecleaner.BuildConfig
import com.example.phonecleaner.R
import com.example.phonecleaner.ui.activities.MainActivity
import dagger.hilt.android.HiltAndroidApp
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import com.example.phonecleaner.helpers.LocaleHelper
import com.example.phonecleaner.helpers.SharePrefHelper

@HiltAndroidApp
class MyApplication : AdsMultiDexApplication() {

    override fun onCreate() {
        super.onCreate()
        val sharePrefHelper = SharePrefHelper(this)
        val languageCode = sharePrefHelper.selectedLanguageCode ?: "en"
        LocaleHelper.setLocale(this, languageCode)
       // BillingUtils.setUpConnection(this)
//        initAds()

        // Global ViewModel is not available in Application scope; cache eviction is handled in UI layer receivers
    }
    override fun attachBaseContext(base: Context) {
        val sharePrefHelper = SharePrefHelper(base)
        val languageCode = sharePrefHelper.selectedLanguageCode ?: "en"
        super.attachBaseContext(LocaleHelper.setLocale(base, languageCode))
    }

    private fun initAds() {
        val environment = if (BuildConfig.DEBUG) ERainAdConfig.ENVIRONMENT_DEVELOP else ERainAdConfig.ENVIRONMENT_PRODUCTION
        mERainAdConfig = ERainAdConfig(this, environment)

        val adjustConfig = AdjustConfig(true, getString(R.string.adjust_token))
        mERainAdConfig.adjustConfig = adjustConfig
        mERainAdConfig.facebookClientToken = getString(R.string.facebook_client_token)
        mERainAdConfig.setAdjustTokenTiktok(getString(R.string.tiktok_token))

        mERainAdConfig.setIdAdResume(BuildConfig.ad_appopen_resume)

        ERainAd.getInstance().init(this, mERainAdConfig)
        Admob.getInstance().setDisableAdResumeWhenClickAds(true)
        Admob.getInstance().setOpenActivityAfterShowInterAds(true)
        AppOpenManager.getInstance().disableAppResume()
    }


}