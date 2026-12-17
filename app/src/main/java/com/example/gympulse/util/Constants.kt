package com.example.gympulse.util

object Constants {
    // User Roles
    const val ROLE_OWNER = "owner"
    const val ROLE_MEMBER = "member"

    // Session Statuses
    const val SESSION_STATUS_ACTIVE = "active"
    const val SESSION_STATUS_COMPLETED = "completed"

    // Checkout Types
    const val CHECKOUT_TYPE_MANUAL = "MANUAL"
    const val CHECKOUT_TYPE_AUTO = "AUTO"

    // Firestore Fields (Optional but good for consistency)
    const val FIELD_ROLE = "role"
    const val FIELD_SESSION_STATUS = "sessionStatus"
    const val FIELD_GYM_ID = "gymId"
    const val FIELD_USER_ID = "userId"
    const val FIELD_CURRENT_COUNT = "currentCount"

    // Recovery Mechanism
    // NOTE: Set to seconds for active on-device testing. 
    // TODO: Restore to minutes (10L and 5L) before production release:
    // const val REMINDER_DELAY_MINUTES = 10L
    // const val AUTO_CHECKOUT_DELAY_MINUTES = 5L
    const val REMINDER_DELAY_SECONDS = 30L
    const val AUTO_CHECKOUT_DELAY_SECONDS = 30L
    const val CHANNEL_ID_RECOVERY = "gympulse_recovery"
    const val CHANNEL_NAME_RECOVERY = "Session Recovery"
    const val NOTIFICATION_ID_REMINDER = 2001
    const val NOTIFICATION_ID_AUTO_CHECKOUT = 2002

    // Check-in Proximity Gate
    // Set to 100m to account for indoor GPS drift and satellite inaccuracies.
    const val CHECK_IN_MAX_DISTANCE_METERS = 100f
}
