package com.example.gympulse.model

data class Gym(
    val gymId: String = "",
    val name: String = "",
    val nameLower: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val currentCount: Int = 0,
    val maxCapacity: Int = 30,
    val ownerId: String = ""
)