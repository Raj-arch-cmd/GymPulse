package com.example.gympulse.fcm

import android.content.Context
import android.util.Log
import com.example.gympulse.repository.UserPreferencesRepository
import com.google.firebase.messaging.FirebaseMessaging

object FcmTopicManager {

    private const val TAG = "FcmTopicManager"
    const val TOPIC_PREFIX = "quiet_gym_"

    @Volatile
    private var lastSubscribedTopic: String? = null

    fun getTopicName(gymId: String): String = "$TOPIC_PREFIX$gymId"

    fun subscribeToQuietGym(gymId: String) {
        if (gymId.isBlank()) return
        val topic = getTopicName(gymId)
        if (lastSubscribedTopic == topic) {
            Log.d(TAG, "Already subscribed to FCM topic: $topic. Skipping duplicate subscription.")
            return
        }
        FirebaseMessaging.getInstance().subscribeToTopic(topic)
            .addOnSuccessListener {
                lastSubscribedTopic = topic
                Log.d(TAG, "Successfully subscribed to FCM topic: $topic")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to subscribe to FCM topic $topic: ${e.message}")
            }
    }

    fun unsubscribeFromQuietGym(gymId: String) {
        if (gymId.isBlank()) return
        val topic = getTopicName(gymId)
        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
            .addOnSuccessListener {
                if (lastSubscribedTopic == topic) {
                    lastSubscribedTopic = null
                }
                Log.d(TAG, "Successfully unsubscribed from FCM topic: $topic")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Failed to unsubscribe from FCM topic $topic: ${e.message}")
            }
    }

    /**
     * Synchronizes FCM topic subscription state based on Quiet Gym Alerts preference.
     */
    fun syncQuietGymSubscription(context: Context, isEnabled: Boolean, currentGymId: String) {
        val prefs = UserPreferencesRepository(context)
        val lastGymId = prefs.lastSubscribedGymId

        if (isEnabled) {
            if (lastGymId.isNotBlank() && lastGymId != currentGymId) {
                unsubscribeFromQuietGym(lastGymId)
            }
            if (currentGymId.isNotBlank()) {
                subscribeToQuietGym(currentGymId)
                prefs.lastSubscribedGymId = currentGymId
            }
        } else {
            if (lastGymId.isNotBlank()) {
                unsubscribeFromQuietGym(lastGymId)
            }
            if (currentGymId.isNotBlank()) {
                unsubscribeFromQuietGym(currentGymId)
            }
            prefs.lastSubscribedGymId = ""
            lastSubscribedTopic = null
        }
    }
}
