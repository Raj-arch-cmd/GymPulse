package com.example.gympulse.repository

import android.util.Log
import com.example.gympulse.model.ActiveMemberDisplayModel
import com.example.gympulse.model.ActiveMembersDisplayResult
import com.example.gympulse.model.Session
import com.example.gympulse.model.User
import com.example.gympulse.util.Constants
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class ActiveMembersRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val sessionsCollection = firestore.collection("sessions")
    private val usersCollection = firestore.collection("users")

    fun listenToGymActiveMembers(
        gymId: String,
        currentUserId: String
    ): Flow<ActiveMembersDisplayResult> = callbackFlow {
        if (gymId.isBlank()) {
            trySend(ActiveMembersDisplayResult())
            close()
            return@callbackFlow
        }

        Log.d("GymPulseDebug", "ActiveMembersRepo: Listening for active members at gymId = $gymId")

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
                        Log.d("GymPulseDebug", "ActiveMembersRepo: Listener stopped due to teardown or permission")
                        return@addSnapshotListener
                    }
                    Log.e("GymPulseDebug", "ActiveMembersRepo: Listener error: ${error.message}")
                    return@addSnapshotListener
                }

                com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()

                if (snapshot == null || snapshot.isEmpty) {
                    trySend(ActiveMembersDisplayResult(totalLiveCount = 0))
                    return@addSnapshotListener
                }

                val activeSessions = snapshot.documents.mapNotNull { it.toObject(Session::class.java) }
                val totalLiveCount = activeSessions.size
                val userIds = activeSessions.map { it.userId }.filter { it.isNotBlank() }.distinct()

                if (userIds.isEmpty()) {
                    trySend(ActiveMembersDisplayResult(totalLiveCount = totalLiveCount))
                    return@addSnapshotListener
                }

                usersCollection.whereIn("uid", userIds.take(10)).get()
                    .addOnSuccessListener { userDocs ->
                        val userMap = userDocs.documents.mapNotNull { doc ->
                            val u = doc.toObject(User::class.java)
                            if (u != null) u.copy(uid = doc.id) else null
                        }.associateBy { it.uid }

                        val visibleMembers = mutableListOf<ActiveMemberDisplayModel>()
                        var anonymousCount = 0

                        userIds.forEach { userId ->
                            val user = userMap[userId]
                            val isCurrentUser = userId == currentUserId
                            val isVisible = user?.showActivePresence != false || isCurrentUser

                            if (isVisible) {
                                val name = user?.name?.ifBlank { "Member" } ?: "Member"
                                val photo = user?.photoBase64 ?: ""
                                visibleMembers.add(
                                    ActiveMemberDisplayModel(
                                        userId = userId,
                                        displayName = name,
                                        photoBase64 = photo,
                                        isCurrentUser = isCurrentUser
                                    )
                                )
                            } else {
                                anonymousCount++
                            }
                        }

                        val sortedVisible = visibleMembers.sortedWith(
                            compareByDescending<ActiveMemberDisplayModel> { it.isCurrentUser }
                                .thenBy { it.displayName }
                        )

                        Log.d("GymPulseDebug", "ActiveMembersRepo: Total = $totalLiveCount, Visible = ${sortedVisible.size}, Anonymous = $anonymousCount")
                        trySend(
                            ActiveMembersDisplayResult(
                                visibleMembers = sortedVisible,
                                anonymousCount = anonymousCount,
                                totalLiveCount = totalLiveCount
                            )
                        )
                    }
                    .addOnFailureListener {
                        trySend(ActiveMembersDisplayResult(totalLiveCount = totalLiveCount))
                    }
            }

        awaitClose {
            registration.remove()
        }
    }
}
