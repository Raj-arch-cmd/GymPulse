package com.example.gympulse.model

data class ActiveMemberDisplayModel(
    val userId: String = "",
    val displayName: String = "Member",
    val photoBase64: String = "",
    val isCurrentUser: Boolean = false
)

data class ActiveMembersDisplayResult(
    val visibleMembers: List<ActiveMemberDisplayModel> = emptyList(),
    val anonymousCount: Int = 0,
    val totalLiveCount: Int = 0
)
