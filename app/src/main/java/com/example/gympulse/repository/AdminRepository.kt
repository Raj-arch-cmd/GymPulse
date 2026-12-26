package com.example.gympulse.repository

import android.util.Log
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.model.Gym
import com.example.gympulse.model.Session
import com.example.gympulse.model.User
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AdminRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val gymsCollection = firestore.collection("gyms")
    private val sessionsCollection = firestore.collection("sessions")
    private val usersCollection = firestore.collection("users")

    suspend fun getOwnerGym(ownerId: String): Result<Gym?> {
        if (ownerId.isBlank()) return Result.success(null)
        return try {
            val snapshot = gymsCollection
                .whereEqualTo("ownerId", ownerId)
                .get()
                .await()

            com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()
            val gym = snapshot.documents.firstOrNull()?.toObject(Gym::class.java)
            Result.success(gym)
        } catch (e: Exception) {
            com.example.gympulse.util.NetworkMonitor.reportFirestoreError(e)
            Log.e("AdminRepo", "Error fetching owner gym: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Real-time flow listening for active sessions at the specified gym.
     * Resolves user display names and photoBase64 without blocking main thread.
     */
    fun listenToActiveMembers(gymId: String): Flow<List<ActiveMemberUiModel>> = callbackFlow {
        if (gymId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val registration = sessionsCollection
            .whereEqualTo("gymId", gymId)
            .whereEqualTo("sessionStatus", "ACTIVE")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    com.example.gympulse.util.NetworkMonitor.reportFirestoreError(error)
                    val isSignedOut = auth.currentUser == null
                    val isPermissionDenied = error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true

                    if (isSignedOut || isPermissionDenied) {
                        Log.d("AdminRepo", "Active members listener stopped due to teardown or permission")
                        return@addSnapshotListener
                    }
                    Log.e("AdminRepo", "Active members listener error: ${error.message}")
                    return@addSnapshotListener
                }

                com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()

                if (snapshot == null || snapshot.isEmpty) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val activeSessions = snapshot.documents.mapNotNull { it.toObject(Session::class.java) }
                val now = System.currentTimeMillis()

                // Fetch user details for active sessions
                val userIds = activeSessions.map { it.userId }.filter { it.isNotBlank() }.distinct()
                if (userIds.isEmpty()) {
                    val models = activeSessions.map { session ->
                        val checkInMillis = session.checkInTime?.toDate()?.time ?: now
                        val elapsed = ((now - checkInMillis) / 60000).coerceAtLeast(0)
                        ActiveMemberUiModel(
                            sessionId = session.sessionId,
                            userId = session.userId,
                            displayName = "Member",
                            checkInTimeMillis = checkInMillis,
                            elapsedMinutes = elapsed
                        )
                    }.sortedByDescending { it.checkInTimeMillis }
                    trySend(models)
                    return@addSnapshotListener
                }

                // Resolve user profiles in batch or document lookup
                usersCollection.whereIn("uid", userIds.take(10)).get()
                    .addOnSuccessListener { userDocs ->
                        val userMap = userDocs.documents.mapNotNull { it.toObject(User::class.java) }
                            .associateBy { it.uid }

                        val models = activeSessions.map { session ->
                            val checkInMillis = session.checkInTime?.toDate()?.time ?: now
                            val elapsed = ((now - checkInMillis) / 60000).coerceAtLeast(0)
                            val user = userMap[session.userId]
                            ActiveMemberUiModel(
                                sessionId = session.sessionId,
                                userId = session.userId,
                                displayName = user?.name?.ifBlank { "Member" } ?: "Member",
                                checkInTimeMillis = checkInMillis,
                                elapsedMinutes = elapsed,
                                photoBase64 = user?.photoBase64 ?: ""
                            )
                        }.sortedByDescending { it.checkInTimeMillis }

                        trySend(models)
                    }
                    .addOnFailureListener {
                        // Fallback without user map if query fails
                        val models = activeSessions.map { session ->
                            val checkInMillis = session.checkInTime?.toDate()?.time ?: now
                            val elapsed = ((now - checkInMillis) / 60000).coerceAtLeast(0)
                            ActiveMemberUiModel(
                                sessionId = session.sessionId,
                                userId = session.userId,
                                displayName = "Member",
                                checkInTimeMillis = checkInMillis,
                                elapsedMinutes = elapsed
                            )
                        }.sortedByDescending { it.checkInTimeMillis }
                        trySend(models)
                    }
            }

        awaitClose {
            registration.remove()
        }
    }
}
