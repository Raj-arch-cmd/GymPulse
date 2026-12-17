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
        return try {
            val docRef = gymsCollection.document()
            val gymWithId = gym.copy(gymId = docRef.id)
            docRef.set(gymWithId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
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
                    if (FirebaseAuth.getInstance().currentUser == null) {
                        // User signed out, ignore permission denied errors during teardown
                        return@addSnapshotListener
                    }
                    android.util.Log.e("GymPulse", "Gym Count Listener Error: ${error.message}")
                    return@addSnapshotListener
                }
                val count = snapshot?.getLong(Constants.FIELD_CURRENT_COUNT)?.toInt() ?: 0
                onUpdate(count)
            }
}