package com.example.gympulse.model

data class ActiveMemberUiModel(
    val sessionId: String = "",
    val userId: String = "",
    val displayName: String = "Member",
    val checkInTimeMillis: Long = System.currentTimeMillis(),
    val elapsedMinutes: Long = 0,
    val photoBase64: String = ""
)
