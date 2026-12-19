package com.example.gympulse.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.UnknownHostException

class NetworkMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            Log.d("GymPulseNetwork", "Network available")
            _isOffline.value = false
        }

        override fun onLost(network: Network) {
            Log.w("GymPulseNetwork", "Network lost")
            _isOffline.value = true
        }

        override fun onUnavailable() {
            Log.w("GymPulseNetwork", "Network unavailable")
            _isOffline.value = true
        }
    }

    init {
        _isOffline.value = !isCurrentlyConnected()
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            Log.e("GymPulseNetwork", "Failed to register network callback: ${e.message}")
        }
    }

    private fun isCurrentlyConnected(): Boolean {
        return try {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    fun unregister() {
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            // Ignore if already unregistered
        }
    }

    companion object {
        private val _isOffline = MutableStateFlow(false)
        val globalIsOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

        fun reportFirestoreError(e: Throwable?) {
            if (e == null) return
            val isUnavailable = e is UnknownHostException ||
                    (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) ||
                    e.message?.contains("UNAVAILABLE", ignoreCase = true) == true ||
                    e.message?.contains("firestore.googleapis.com", ignoreCase = true) == true ||
                    e.message?.contains("UnknownHostException", ignoreCase = true) == true

            if (isUnavailable) {
                Log.w("GymPulseNetwork", "Firestore UNAVAILABLE error detected: ${e.message}")
                _isOffline.value = true
            }
        }

        fun reportFirestoreSuccess() {
            _isOffline.value = false
        }
    }
}
