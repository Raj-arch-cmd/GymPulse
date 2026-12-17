package com.example.gympulse.repository

import android.util.Log
import com.example.gympulse.util.Constants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class GymAnalyticsResult(
    val statsString: String,
    val hourlyMap: Map<Int, Int>
)

class AnalyticsRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val sessionsCollection = firestore.collection("sessions")

    /**
     * Fetches all finished sessions for a gym and groups them by hour.
     * Returns a GymAnalyticsResult containing the formatted string and raw hourly map.
     */
    suspend fun getGymHourlyStats(gymId: String): GymAnalyticsResult {
        return try {
            val snapshot = sessionsCollection
                .whereEqualTo(Constants.FIELD_GYM_ID, gymId)
                // Filter for completed sessions to get accurate historical data
                .whereEqualTo(Constants.FIELD_SESSION_STATUS, Constants.SESSION_STATUS_COMPLETED)
                .get()
                .await()

            val hourlyMap = mutableMapOf<Int, Int>()

            for (doc in snapshot.documents) {
                val hour = doc.getLong("hourSlot")?.toInt() ?: continue
                hourlyMap[hour] = hourlyMap.getOrDefault(hour, 0) + 1
            }

            if (hourlyMap.isEmpty()) {
                return GymAnalyticsResult("No historical data available yet.", emptyMap())
            }

            val statsString = hourlyMap.entries
                .sortedBy { it.key }
                .joinToString(", ") { "${it.key}:00 - ${it.value} visits" }

            GymAnalyticsResult(statsString, hourlyMap)

        } catch (e: Exception) {
            Log.e("Analytics", "Error fetching stats: ${e.message}")
            GymAnalyticsResult("Error retrieving gym data.", emptyMap())
        }
    }
}
