package com.example.gympulse.repository

import android.util.Log
import com.example.gympulse.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class LeaderboardRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val usersCollection = firestore.collection("users")

    suspend fun getGymLeaderboard(gymId: String): Result<List<User>> {
        if (gymId.isBlank()) return Result.success(emptyList())
        return try {
            val snapshot = usersCollection
                .whereEqualTo("gymId", gymId)
                .get()
                .await()

            com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()

            val members = snapshot.documents.mapNotNull { it.toObject(User::class.java) }
                .sortedByDescending { it.points }
                .take(20)

            Result.success(members)
        } catch (e: Exception) {
            com.example.gympulse.util.NetworkMonitor.reportFirestoreError(e)
            val isSignedOut = auth.currentUser == null
            val isPermissionDenied = e is com.google.firebase.firestore.FirebaseFirestoreException &&
                    e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED

            if (isSignedOut || isPermissionDenied) {
                Log.d("LeaderboardRepo", "Leaderboard query cancelled due to signout or permission")
                return Result.success(emptyList())
            }
            Log.e("LeaderboardRepo", "Error fetching gym leaderboard: ${e.message}")
            Result.failure(e)
        }
    }
}
