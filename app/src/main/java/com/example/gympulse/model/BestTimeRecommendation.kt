package com.example.gympulse.model

data class BestTimeRecommendation(
    val timeRangeLabel: String = "",
    val isToday: Boolean = true,
    val tagText: String = "Usually quiet",
    val hasEnoughData: Boolean = false
)
