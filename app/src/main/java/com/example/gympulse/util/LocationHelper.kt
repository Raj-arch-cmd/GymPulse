package com.example.gympulse.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await

sealed class ProximityResult {
    data class WithinRange(val distanceMeters: Float) : ProximityResult()
    data class TooFar(val distanceMeters: Float) : ProximityResult()
    data class LocationUnavailable(val reason: String) : ProximityResult()
}

object LocationHelper {

    suspend fun checkProximity(
        context: Context,
        gymLat: Double,
        gymLng: Double
    ): ProximityResult {
        // 1. Check permissions
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            return ProximityResult.LocationUnavailable("Location permission not granted.")
        }

        try {
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
            val cancellationTokenSource = CancellationTokenSource()

            // Request high accuracy current location
            val location = fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cancellationTokenSource.token
            ).await() ?: return ProximityResult.LocationUnavailable("Unable to retrieve current GPS location. Ensure GPS is enabled.")

            // Compute distance in meters
            val results = FloatArray(1)
            Location.distanceBetween(
                location.latitude,
                location.longitude,
                gymLat,
                gymLng,
                results
            )

            val distanceMeters = results[0]

            return if (distanceMeters <= Constants.CHECK_IN_MAX_DISTANCE_METERS) {
                ProximityResult.WithinRange(distanceMeters)
            } else {
                ProximityResult.TooFar(distanceMeters)
            }
        } catch (e: Exception) {
            return ProximityResult.LocationUnavailable("Location error: ${e.message}")
        }
    }
}
