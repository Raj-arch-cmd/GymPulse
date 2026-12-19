package com.example.gympulse.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object GamificationManager {

    private const val TAG = "GamificationManager"
    const val MIN_WORKOUT_MINUTES = 15L
    const val BASE_REWARD_POINTS = 10

    private val firestore = FirebaseFirestore.getInstance()
    private val sessionsCollection = firestore.collection("sessions")
    private val usersCollection = firestore.collection("users")

    /**
     * Atomically awards gamification rewards (points, streak, lastWorkoutDate, totalVisits) for a completed session.
     * Guaranteed to be idempotent using a Firestore transaction check on `pointsAwarded`.
     */
    suspend fun awardSessionRewards(
        userId: String,
        sessionId: String,
        durationMinutes: Long,
        checkOutTimeMillis: Long
    ): Result<Unit> {
        if (userId.isBlank() || sessionId.isBlank()) {
            return Result.failure(Exception("Invalid user ID or session ID"))
        }

        return try {
            val sessionRef = sessionsCollection.document(sessionId)
            val userRef = usersCollection.document(userId)

            firestore.runTransaction { transaction ->
                // 1. ALL READS FIRST (Firestore requires all reads before any writes)
                val sessionDoc = transaction.get(sessionRef)
                val userDoc = transaction.get(userRef)

                if (!sessionDoc.exists()) {
                    Log.w(TAG, "Session document $sessionId does not exist")
                    return@runTransaction null
                }

                val pointsAwarded = sessionDoc.getBoolean("pointsAwarded") ?: false
                if (pointsAwarded) {
                    Log.d(TAG, "Session $sessionId already awarded points. Skipping for idempotency.")
                    return@runTransaction null
                }

                // 2. COMPUTE LOGIC
                val isWorkoutValid = durationMinutes >= MIN_WORKOUT_MINUTES
                val pointsToEarn = if (isWorkoutValid) BASE_REWARD_POINTS else 0

                // 3. ALL WRITES AT THE END
                transaction.update(
                    sessionRef,
                    mapOf(
                        "pointsAwarded" to true,
                        "pointsEarned" to pointsToEarn
                    )
                )

                if (!isWorkoutValid) {
                    Log.d(TAG, "Workout duration ($durationMinutes min) < $MIN_WORKOUT_MINUTES min. Points/streak not awarded.")
                    return@runTransaction null
                }

                // Calculate Streak & Date strictly from userDoc snapshot
                val currentPoints = if (userDoc.exists()) userDoc.getLong("points")?.toInt() ?: 0 else 0
                val currentStreak = if (userDoc.exists()) userDoc.getLong("streakCount")?.toInt() ?: 0 else 0
                val currentVisits = if (userDoc.exists()) userDoc.getLong("totalVisits")?.toInt() ?: 0 else 0
                val lastWorkoutDate = if (userDoc.exists()) userDoc.getString("lastWorkoutDate") ?: "" else ""

                val checkOutDate = Date(checkOutTimeMillis)
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val todayStr = dateFormat.format(checkOutDate)

                val calendar = Calendar.getInstance().apply {
                    time = checkOutDate
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                val yesterdayStr = dateFormat.format(calendar.time)

                val newStreak = when (lastWorkoutDate) {
                    todayStr -> currentStreak // Same day workout: maintain streak
                    yesterdayStr -> currentStreak + 1 // Consecutive day: increment streak
                    else -> 1 // First workout or missed days: reset streak to 1
                }

                val newPoints = currentPoints + pointsToEarn
                val newVisits = currentVisits + 1

                val userUpdates = mapOf<String, Any>(
                    "points" to newPoints,
                    "streakCount" to newStreak,
                    "lastWorkoutDate" to todayStr,
                    "totalVisits" to newVisits
                )

                if (userDoc.exists()) {
                    transaction.update(userRef, userUpdates)
                } else {
                    transaction.set(userRef, userUpdates, com.google.firebase.firestore.SetOptions.merge())
                }

                Log.d(TAG, "Successfully awarded $pointsToEarn points to user $userId. Streak: $newStreak, Total Visits: $newVisits")
                null
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error awarding session rewards: ${e.message}", e)
            Result.failure(e)
        }
    }
}
