package com.example.gympulse.navigation

import android.net.Uri

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MEMBER_HOME = "member_home/{gymId}"
    const val OWNER_HOME = "owner_home"
    const val SELECT_GYM = "select_gym"
    const val SESSION_HISTORY = "session_history/{gymId}/{gymName}"
    const val PROFILE_SETTINGS = "profile_settings/{gymId}"
    const val LEADERBOARD = "leaderboard/{gymId}/{gymName}"
    const val ACTIVE_MEMBERS = "active_members/{gymId}/{gymName}"

    fun memberHome(gymId: String) = "member_home/$gymId"
    fun sessionHistory(gymId: String, gymName: String) = "session_history/$gymId/${Uri.encode(gymName)}"
    fun profileSettings(gymId: String) = "profile_settings/$gymId"
    fun leaderboard(gymId: String, gymName: String) = "leaderboard/$gymId/${Uri.encode(gymName)}"
    fun activeMembers(gymId: String, gymName: String) = "active_members/$gymId/${Uri.encode(gymName)}"
}