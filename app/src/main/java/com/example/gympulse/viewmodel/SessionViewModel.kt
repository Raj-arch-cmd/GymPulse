package com.example.gympulse.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.Session
import com.example.gympulse.repository.SessionRepository
import com.example.gympulse.worker.RecoveryWorkManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class SessionState {
    object Idle : SessionState()
    object Loading : SessionState()
    object CheckedIn : SessionState()
    object CheckedOut : SessionState()
    data class Error(val message: String) : SessionState()
}

sealed class HistoryUiState {
    object Loading : HistoryUiState()
    data class Success(
        val sessions: List<Session>,
        val totalVisits: Int,
        val totalMinutes: Long,
        val avgMinutes: Int
    ) : HistoryUiState()
    object Empty : HistoryUiState()
    data class Error(val message: String) : HistoryUiState()
}

class SessionViewModel : ViewModel() {

    init {
        Log.d("GymPulseDebug", "SessionViewModel initialized")
    }

    private val repository = SessionRepository()

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Idle)
    val sessionState: StateFlow<SessionState> = _sessionState

    private val _isCheckedIn = MutableStateFlow(false)
    val isCheckedIn: StateFlow<Boolean> = _isCheckedIn

    private val _visitCount = MutableStateFlow(0)
    val visitCount: StateFlow<Int> = _visitCount

    private val _sessionHistory = MutableStateFlow<HistoryUiState>(HistoryUiState.Loading)
    val sessionHistory: StateFlow<HistoryUiState> = _sessionHistory

    private var sessionListenerJob: kotlinx.coroutines.Job? = null

    /**
     * Sets up the real-time observer for the user's session status.
     * When the Repository emits a change, this StateFlow updates the UI.
     */
    fun listenToActiveSession(userId: String, gymId: String) {
        sessionListenerJob?.cancel()
        sessionListenerJob = viewModelScope.launch {
            repository.listenToActiveSession(userId, gymId)
                .collect { hasActiveSession ->
                    _isCheckedIn.value = hasActiveSession
                    Log.d("GymPulse", "UI State Updated: isCheckedIn = $hasActiveSession")
                }
        }
    }

    fun clearListeners() {
        sessionListenerJob?.cancel()
        sessionListenerJob = null
        _isCheckedIn.value = false
    }

    override fun onCleared() {
        super.onCleared()
        clearListeners()
    }

    fun loadVisitCount(userId: String) {
        viewModelScope.launch {
            val count = repository.getUserSessionCount(userId)
            Log.d("GymPulseDebug", "SessionViewModel: Visit count loaded = $count")
            _visitCount.value = count
        }
    }

    fun loadGymSessionHistory(userId: String, gymId: String) {
        viewModelScope.launch {
            _sessionHistory.value = HistoryUiState.Loading
            val result = repository.getGymSessionsForUser(userId, gymId)
            if (result.isSuccess) {
                val sessions = result.getOrDefault(emptyList())
                if (sessions.isEmpty()) {
                    _sessionHistory.value = HistoryUiState.Empty
                } else {
                    val totalVisits = sessions.size
                    val totalMinutes = sessions.sumOf { it.duration }
                    val avgMinutes = if (totalVisits > 0) (totalMinutes / totalVisits).toInt() else 0
                    _sessionHistory.value = HistoryUiState.Success(
                        sessions = sessions,
                        totalVisits = totalVisits,
                        totalMinutes = totalMinutes,
                        avgMinutes = avgMinutes
                    )
                }
            } else {
                _sessionHistory.value = HistoryUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to load session history"
                )
            }
        }
    }

    fun checkIn(userId: String, gymId: String) {
        viewModelScope.launch {
            _sessionState.value = SessionState.Loading
            val result = repository.checkIn(userId, gymId)
            if (result.isSuccess) {
                // We don't manually set _isCheckedIn = true here
                // because the Flow listener will pick it up automatically!
                _sessionState.value = SessionState.CheckedIn
            } else {
                _sessionState.value = SessionState.Error(
                    result.exceptionOrNull()?.message ?: "Check in failed"
                )
            }
        }
    }

    private val _rewardMessage = MutableStateFlow<String?>(null)
    val rewardMessage: StateFlow<String?> = _rewardMessage

    fun clearRewardMessage() {
        _rewardMessage.value = null
    }

    fun checkOut(context: Context, userId: String, gymId: String, silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _sessionState.value = SessionState.Loading
            val result = repository.checkOut(userId, gymId)
            if (result.isSuccess) {
                val reward = result.getOrNull()
                if (reward != null && reward.reason.isNotBlank()) {
                    _rewardMessage.value = reward.reason
                }
                if (!silent) {
                    _sessionState.value = SessionState.CheckedOut
                    // Manual checkout successful, cancel any pending recovery work
                    RecoveryWorkManager.cancelRecovery(context, userId)
                }
            } else {
                if (!silent) {
                    _sessionState.value = SessionState.Error(
                        result.exceptionOrNull()?.message ?: "Check out failed"
                    )
                }
            }
        }
    }

    fun resetState() {
        _sessionState.value = SessionState.Idle
    }
}