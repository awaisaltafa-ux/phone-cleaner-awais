package com.example.phonecleaner.data.model

data class OnBoardingData(
    val title: String,
    val mainText: String,
    val description: String,
    val iconType: OnBoardingIconType
)

enum class OnBoardingIconType {
    PIE_CHART,
    CLOCK,
    COMPRESSOR,
    SPEEDOMETER
}
