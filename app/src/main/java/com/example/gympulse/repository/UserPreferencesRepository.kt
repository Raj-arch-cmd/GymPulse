package com.example.gympulse.repository

import android.content.Context
import android.content.SharedPreferences

class UserPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var cachedUserName: String
        get() = prefs.getString(KEY_CACHED_USER_NAME, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_CACHED_USER_NAME, value).apply()
        }

    var quietGymAlerts: Boolean
        get() = prefs.getBoolean(KEY_QUIET_GYM_ALERTS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_QUIET_GYM_ALERTS, value).apply()
        }

    var geofenceAutoCheckIn: Boolean
        get() = prefs.getBoolean(KEY_GEOFENCE_AUTO_CHECKIN, true)
        set(value) {
            prefs.edit().putBoolean(KEY_GEOFENCE_AUTO_CHECKIN, value).apply()
        }

    var aiWorkoutInsights: Boolean
        get() = prefs.getBoolean(KEY_AI_WORKOUT_INSIGHTS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AI_WORKOUT_INSIGHTS, value).apply()
        }

    var lastSubscribedGymId: String
        get() = prefs.getString(KEY_LAST_SUBSCRIBED_GYM_ID, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LAST_SUBSCRIBED_GYM_ID, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "gympulse_user_prefs"
        private const val KEY_CACHED_USER_NAME = "cached_user_name"
        private const val KEY_QUIET_GYM_ALERTS = "quiet_gym_alerts"
        private const val KEY_GEOFENCE_AUTO_CHECKIN = "geofence_auto_checkin"
        private const val KEY_AI_WORKOUT_INSIGHTS = "ai_workout_insights"
        private const val KEY_LAST_SUBSCRIBED_GYM_ID = "last_subscribed_gym_id"
    }
}
