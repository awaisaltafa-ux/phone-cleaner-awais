package com.example.phonecleaner.data.model

data class AppManagerGraphData(
    val weeklyGraphMap: HashMap<Int, Long>,
    val dailyGraphMap: HashMap<Int, Long>
)
