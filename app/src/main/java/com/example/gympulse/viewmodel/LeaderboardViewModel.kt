package com.example.gympulse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.User
import com.example.gympulse.repository.LeaderboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class LeaderboardUiState {
    object Loading : LeaderboardUiState()
    data class Success(val members: List<User>) : LeaderboardUiState()
    object Empty : LeaderboardUiState()
    data class Error(val message: String) : LeaderboardUiState()
}

class LeaderboardViewModel : ViewModel() {

    private val repository = LeaderboardRepository()

    private val _uiState = MutableStateFlow<LeaderboardUiState>(LeaderboardUiState.Loading)
    val uiState: StateFlow<LeaderboardUiState> = _uiState

    fun loadLeaderboard(gymId: String) {
        viewModelScope.launch {
            _uiState.value = LeaderboardUiState.Loading
            val result = repository.getGymLeaderboard(gymId)
            if (result.isSuccess) {
                val members = result.getOrDefault(emptyList())
                if (members.isEmpty()) {
                    _uiState.value = LeaderboardUiState.Empty
                } else {
                    _uiState.value = LeaderboardUiState.Success(members)
                }
            } else {
                _uiState.value = LeaderboardUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to load leaderboard"
                )
            }
        }
    }
}
