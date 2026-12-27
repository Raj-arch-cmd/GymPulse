package com.example.gympulse.repository

import com.example.gympulse.model.Gym
import com.example.gympulse.util.Constants
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

class GymRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val gymsCollection = firestore.collection("gyms")

    suspend fun registerGym(gym: Gym): Result<String> {
        val normalizedName = gym.name.trim().lowercase()
        if (normalizedName.isBlank()) {
            return Result.failure(Exception("Gym name cannot be blank"))
        }

        return try {
            // Check for duplicate gym name using nameLower or case-insensitive matching
            val existingByNameLower = gymsCollection
                .whereEqualTo("nameLower", normalizedName)
                .get()
                .await()

            if (!existingByNameLower.isEmpty) {
                return Result.failure(Exception("This gym name is already in use"))
            }

            // Fallback check against existing docs where name matches case-insensitively
            val allGymsSnapshot = gymsCollection.get().await()
            val hasDuplicate = allGymsSnapshot.documents.any { doc ->
                val name = doc.getString("name") ?: ""
                name.trim().lowercase() == normalizedName
            }

            if (hasDuplicate) {
                return Result.failure(Exception("This gym name is already in use"))
            }

            val docRef = gymsCollection.document()
            val gymWithId = gym.copy(
                gymId = docRef.id,
                name = gym.name.trim(),
                nameLower = normalizedName
            )
            docRef.set(gymWithId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteGym(gymId: String): Result<Unit> {
        if (gymId.isBlank()) return Result.failure(Exception("Invalid Gym ID"))
        return try {
            gymsCollection.document(gymId).delete().await()
            com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()
            Result.success(Unit)
        } catch (e: Exception) {
            com.example.gympulse.util.NetworkMonitor.reportFirestoreError(e)
            android.util.Log.e("GymRepository", "Error deleting gym $gymId: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getAllGyms(): Result<List<Gym>> {
        return try {
            val snapshot = gymsCollection.get().await()
            val gyms = snapshot.documents.mapNotNull { it.toObject(Gym::class.java) }
            Result.success(gyms)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getGymById(gymId: String): Result<Gym> {
        return try {
            val doc = gymsCollection.document(gymId).get().await()
            val gym = doc.toObject(Gym::class.java) ?: throw Exception("Gym not found")
            Result.success(gym)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun listenToGymCount(gymId: String, onUpdate: (Int) -> Unit): ListenerRegistration =
        gymsCollection.document(gymId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    com.example.gympulse.util.NetworkMonitor.reportFirestoreError(error)
                    val isSignedOut = FirebaseAuth.getInstance().currentUser == null
                    val isPermissionDenied = error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                            error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true

                    if (isSignedOut || isPermissionDenied) {
                        android.util.Log.d("GymPulse", "Gym count listener stopped/ignored due to teardown or permission: ${error.message}")
                        return@addSnapshotListener
                    }

                    android.util.Log.e("GymPulse", "Gym Count Listener Error: ${error.message}")
                    return@addSnapshotListener
                }
                com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()
                val count = snapshot?.getLong(Constants.FIELD_CURRENT_COUNT)?.toInt() ?: 0
                onUpdate(count)
            }
}