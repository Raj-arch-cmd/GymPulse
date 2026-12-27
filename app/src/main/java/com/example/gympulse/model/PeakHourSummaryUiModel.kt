package com.example.gympulse.model

data class PeakHourSummaryUiModel(
    val sessionsToday: Int = 0,
    val peakHourLabel: String? = null,
    val peakHourCount: Int = 0,
    val quietHourLabel: String? = null,
    val quietHourCount: Int = 0,
    val hasEnoughData: Boolean = false
)
