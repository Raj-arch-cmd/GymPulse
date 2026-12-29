package com.example.gympulse.repository

import com.example.gympulse.model.User
import com.example.gympulse.util.Constants
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val usersCollection = firestore.collection("users")

    val currentUser get() = auth.currentUser

    suspend fun loginWithEmail(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerWithEmail(
        name: String,
        email: String,
        password: String,
        role: String
    ): Result<Unit> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = result.user?.uid ?: throw Exception("User ID not found")
            val user = User(
                uid = uid,
                name = name,
                email = email,
                role = role
            )
            usersCollection.document(uid).set(user).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginWithGoogle(idToken: String): Result<Unit> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val firebaseUser = result.user ?: throw Exception("User not found")
            val uid = firebaseUser.uid

            // Check if user document exists
            val userDoc = usersCollection.document(uid).get().await()

            if (!userDoc.exists()) {
                // Create new user document only if it doesn't exist
                val user = User(
                    uid = uid,
                    name = firebaseUser.displayName ?: "",
                    email = firebaseUser.email ?: "",
                    role = Constants.ROLE_MEMBER
                )
                usersCollection.document(uid).set(user).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserRole(uid: String): String {
        return try {
            val doc = usersCollection.document(uid).get().await()
            doc.getString(Constants.FIELD_ROLE) ?: Constants.ROLE_MEMBER
        } catch (e: Exception) {
            Constants.ROLE_MEMBER
        }
    }

    suspend fun updateUserGymId(uid: String, gymId: String): Result<Unit> {
        return try {
            // Use set with merge instead of update to ensure document exists
            usersCollection.document(uid)
                .set(mapOf(Constants.FIELD_GYM_ID to gymId), SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserName(uid: String, name: String): Result<Unit> {
        return try {
            usersCollection.document(uid)
                .set(mapOf("name" to name), SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserPhotoBase64(uid: String, photoBase64: String): Result<Unit> {
        return try {
            usersCollection.document(uid)
                .set(mapOf("photoBase64" to photoBase64), SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeUserPhotoBase64(uid: String): Result<Unit> {
        return try {
            usersCollection.document(uid)
                .update("photoBase64", com.google.firebase.firestore.FieldValue.delete())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserShowActivePresence(uid: String, showPresence: Boolean): Result<Unit> {
        return try {
            usersCollection.document(uid)
                .set(mapOf("showActivePresence" to showPresence), SetOptions.merge())
                .await()
            android.util.Log.d("GymPulseDebug", "AuthRepo: Updated showActivePresence for $uid to $showPresence")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("GymPulseAuth", "Failed to update showActivePresence: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun logout() {
        auth.signOut()
    }

    suspend fun getUser(uid: String): User? {
        return try {
            val doc = usersCollection.document(uid).get().await()
            val user = doc.toObject(User::class.java)
            if (user == null) {
                android.util.Log.w("GymPulseAuth", "getUser: Document for uid $uid returned null object")
            }
            user
        } catch (e: Exception) {
            android.util.Log.e("GymPulseAuth", "getUser failed for uid $uid: ${e.message}", e)
            null
        }
    }

    /**
     * Creates a real-time Flow emitting live updates for the user document (`users/{uid}`).
     * Automatically handles snapshot registration and teardown on sign-out/cancellation.
     */
    fun listenToUser(uid: String): Flow<User?> = callbackFlow {
        if (uid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val registration = usersCollection.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                com.example.gympulse.util.NetworkMonitor.reportFirestoreError(error)
                val isSignedOut = auth.currentUser == null
                val isPermissionDenied = error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        error.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true

                if (isSignedOut || isPermissionDenied) {
                    android.util.Log.d("GymPulseAuth", "User listener stopped/ignored due to teardown or permission: ${error.message}")
                    return@addSnapshotListener
                }
                android.util.Log.e("GymPulseAuth", "User listener error: ${error.message}")
                return@addSnapshotListener
            }
            com.example.gympulse.util.NetworkMonitor.reportFirestoreSuccess()
            val user = snapshot?.toObject(User::class.java)
            trySend(user)
        }

        awaitClose {
            registration.remove()
        }
    }
}