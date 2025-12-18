import org.gradle.kotlin.dsl.implementation
import java.text.SimpleDateFormat
import java.util.Date

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.hiltDagger)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.firebaseCrashlytics)
    alias(libs.plugins.navigationSafeArgs)
    kotlin("kapt")
    id ("kotlin-parcelize")
}

android {
    namespace = "com.example.phonecleaner"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.updatesoftware.softwareupdateforandroid.phoneupdate.updateallapps"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"


        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        applicationVariants.all {
            outputs.all {
                val versionName = versionName
                val versionCode = versionCode
                val formattedDate = SimpleDateFormat("MMM.dd.yyyy").format(Date())

                (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                    "Phone Cleaner- Storage Cleaner$versionName($versionCode)_$formattedDate.apk"
            }
        }

    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    flavorDimensions += "default"

    productFlavors {
        create("appDev") {
            dimension = "default"

            // use id test when dev
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"

            buildConfigField("String", "ad_interstitial_splash", "\"ca-app-pub-3940256099942544/1033173712\"")
            buildConfigField("String", "ad_banner", "\"ca-app-pub-3940256099942544/9214589741\"")
            buildConfigField("String", "ad_reward", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "ad_reward_inter", "\"ca-app-pub-3940256099942544/5354046379\"")
            buildConfigField("String", "ad_appopen_resume", "\"ca-app-pub-3940256099942544/9257395921\"")
            buildConfigField("String", "ad_native", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "ads_open_app", "\"ca-app-pub-3940256099942544/3419835294\"")

            buildConfigField("String", "Test_Inter", "\"54234b223e3dfdfa\"")
            buildConfigField("String", "Test_Native", "\"9985fc9e89cd4704\"")
            buildConfigField("String", "Test_Banner", "\"9985fc9e89cd4704\"")
            buildConfigField("String", "Test_Appopenad", "\"f5d425c65f92c24a\"")
            buildConfigField("Boolean", "env_dev", "true")
        }

        create("appProd") {
            dimension = "default"

            // add your id ad here
            manifestPlaceholders["ad_app_id"] = "ca-app-pub-3940256099942544~3347511713"

            buildConfigField(
                "String",
                "ad_interstitial_splash",
                "\"ca-app-pub-3940256099942544/1033173712\""
            )
            buildConfigField("String", "ad_banner", "\"ca-app-pub-3940256099942544/9214589741\"")
            buildConfigField("String", "ad_reward", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField(
                "String",
                "ad_reward_inter",
                "\"ca-app-pub-3940256099942544/5354046379\""
            )
            buildConfigField(
                "String",
                "ad_appopen_resume",
                "\"ca-app-pub-3940256099942544/9257395921\""
            )
            buildConfigField("String", "ad_native", "\"ca-app-pub-3940256099942544/2247696110\"")
            buildConfigField("String", "ads_open_app", "\"ca-app-pub-3940256099942544/3419835294\"")
            buildConfigField("Boolean", "env_dev", "false")
        }
    }



    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }

    bundle {
        language {
            enableSplit = false
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    defaultConfig {
        multiDexEnabled = true
    }
}

dependencies {
    implementation(project(":iauModule"))
    implementation(project(":ads"))
    implementation("com.google.android.gms:play-services-ads:24.7.0")
    implementation("com.google.android.play:review:2.0.2")
    implementation("com.google.android.play:review-ktx:2.0.2")
    implementation("com.facebook.shimmer:shimmer:0.5.0")
    implementation("androidx.multidex:multidex:2.0.1")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)


    // sdp and ssp android
    implementation(libs.sdp.android)
    implementation(libs.ssp.android)

    // glide
    implementation(libs.glide)

    // Lottie
    implementation(libs.lottie)

    // fragment navigation
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)

    // ViewPager2
    implementation(libs.androidx.viewpager2)

    // hilt and dagger
    implementation(libs.hilt.dagger.android)
    kapt(libs.kapt.hilt.dagger.compiler)

    // Google Gson
    implementation(libs.gson)

    // Dot Indicator
    implementation(libs.dotsindicator)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.remote.config)
    implementation("com.google.android.play:review:2.0.2")
    implementation("com.google.android.play:app-update-ktx:2.1.0")

    val billing_version = "8.0.0"
    implementation("com.android.billingclient:billing:$billing_version")
    implementation("com.android.billingclient:billing-ktx:$billing_version")
    //chart graph
    implementation(libs.mpandroidchart)

    // ViewModel and LiveData
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.7.0")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("com.airbnb.android:lottie:6.1.0")
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Coil for image loading
    implementation("io.coil-kt:coil:2.7.0")
}