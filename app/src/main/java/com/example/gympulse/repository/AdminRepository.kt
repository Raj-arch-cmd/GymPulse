package com.example.gympulse.repository

import android.util.Log
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.model.Gym
import com.example.gympulse.model.Session
import com.example.gympulse.model.User
import com.example.gympulse.util.Constants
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
            var gym = snapshot.documents.firstOrNull()?.toObject(Gym::class.java)

            if (gym == null) {
                // Check if user document has a gymId associated
                val userDoc = usersCollection.document(ownerId).get().await()
                val userGymId = userDoc.getString(Constants.FIELD_GYM_ID) ?: ""
                if (userGymId.isNotBlank()) {
                    val gymDoc = gymsCollection.document(userGymId).get().await()
                    gym = gymDoc.toObject(Gym::class.java)
                }
            }

            Log.d("GymPulseDebug", "AdminRepo: Resolved owner gymId = ${gym?.gymId} for ownerId = $ownerId")
            Result.success(gym)
        } catch (e: Exception) {
            com.example.gympulse.util.NetworkMonitor.reportFirestoreError(e)
            Log.e("GymPulseDebug", "AdminRepo: Error fetching owner gym: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun getOwnerGyms(ownerId: String): Result<List<Gym>> {
        if (ownerId.isBlank()) return Result.success(emptyList())
        return try {
            val snapshot = gymsCollection
                .whereEqualTo("ownerId", ownerId)
                .get()
                .await()

            com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()
            var gyms = snapshot.documents.mapNotNull { it.toObject(Gym::class.java) }

            if (gyms.isEmpty()) {
                val userDoc = usersCollection.document(ownerId).get().await()
                val userGymId = userDoc.getString(Constants.FIELD_GYM_ID) ?: ""
                if (userGymId.isNotBlank()) {
                    val gymDoc = gymsCollection.document(userGymId).get().await()
                    val fallbackGym = gymDoc.toObject(Gym::class.java)
                    if (fallbackGym != null) {
                        gyms = listOf(fallbackGym)
                    }
                }
            }

            Log.d("GymPulseDebug", "AdminRepo: getOwnerGyms returned ${gyms.size} gyms for ownerId = $ownerId")
            Result.success(gyms)
        } catch (e: Exception) {
            com.example.gympulse.util.NetworkMonitor.reportFirestoreError(e)
            Log.e("GymPulseDebug", "AdminRepo: Error fetching owner gyms: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Real-time flow emitting the list of gyms owned by ownerId.
     * Automatically syncs changes when a new gym is added or deleted.
     */
    fun listenToOwnerGyms(ownerId: String): Flow<List<Gym>> = callbackFlow {
        if (ownerId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        Log.d("GymPulseDebug", "AdminRepo: Starting real-time gyms listener for ownerId = $ownerId")

        val registration = gymsCollection
            .whereEqualTo("ownerId", ownerId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    com.example.gympulse.util.NetworkMonitor.reportFirestoreError(error)
                    val isSignedOut = auth.currentUser == null
                    val isPermissionDenied = error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true

                    if (isSignedOut || isPermissionDenied) {
                        Log.d("GymPulseDebug", "AdminRepo: Owner gyms listener stopped due to teardown or permission")
                        return@addSnapshotListener
                    }
                    Log.e("GymPulseDebug", "AdminRepo: Owner gyms listener error: ${error.message}")
                    return@addSnapshotListener
                }

                com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()

                val gyms = snapshot?.documents?.mapNotNull { it.toObject(Gym::class.java) } ?: emptyList()

                if (gyms.isEmpty()) {
                    usersCollection.document(ownerId).get().addOnSuccessListener { userDoc ->
                        val userGymId = userDoc.getString(Constants.FIELD_GYM_ID) ?: ""
                        if (userGymId.isNotBlank()) {
                            gymsCollection.document(userGymId).get().addOnSuccessListener { gymDoc ->
                                val fallbackGym = gymDoc.toObject(Gym::class.java)
                                val resultList = if (fallbackGym != null) listOf(fallbackGym) else emptyList()
                                trySend(resultList)
                            }
                        } else {
                            trySend(emptyList())
                        }
                    }
                } else {
                    Log.d("GymPulseDebug", "AdminRepo: Owner gyms real-time update -> ${gyms.size} gyms")
                    trySend(gyms)
                }
            }

        awaitClose {
            registration.remove()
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

        Log.d("GymPulseDebug", "AdminRepo: Listening to active sessions for gymId = $gymId")

        val registration = sessionsCollection
            .whereEqualTo(Constants.FIELD_GYM_ID, gymId)
            .whereEqualTo(Constants.FIELD_SESSION_STATUS, Constants.SESSION_STATUS_ACTIVE)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    com.example.gympulse.util.NetworkMonitor.reportFirestoreError(error)
                    val isSignedOut = auth.currentUser == null
                    val isPermissionDenied = error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true

                    if (isSignedOut || isPermissionDenied) {
                        Log.d("GymPulseDebug", "AdminRepo: Active members listener stopped due to teardown or permission")
                        return@addSnapshotListener
                    }
                    Log.e("GymPulseDebug", "AdminRepo: Active members listener error: ${error.message}")
                    return@addSnapshotListener
                }

                com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()

                val docCount = snapshot?.size() ?: 0
                Log.d("GymPulseDebug", "AdminRepo: Active sessions query for gymId $gymId returned $docCount docs")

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
