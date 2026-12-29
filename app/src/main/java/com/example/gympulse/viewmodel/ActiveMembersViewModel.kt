package com.example.gympulse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.ActiveMembersDisplayResult
import com.example.gympulse.repository.ActiveMembersRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class ActiveMembersScreenUiState {
    object Loading : ActiveMembersScreenUiState()
    data class Success(val result: ActiveMembersDisplayResult) : ActiveMembersScreenUiState()
    object Empty : ActiveMembersScreenUiState()
    data class Error(val message: String) : ActiveMembersScreenUiState()
}

class ActiveMembersViewModel : ViewModel() {

    private val repository = ActiveMembersRepository()

    private val _uiState = MutableStateFlow<ActiveMembersScreenUiState>(ActiveMembersScreenUiState.Loading)
    val uiState: StateFlow<ActiveMembersScreenUiState> = _uiState

    private var activeJob: Job? = null

    fun loadActiveMembers(gymId: String, currentUserId: String) {
        activeJob?.cancel()
        if (gymId.isBlank()) {
            _uiState.value = ActiveMembersScreenUiState.Empty
            return
        }
        _uiState.value = ActiveMembersScreenUiState.Loading
        activeJob = viewModelScope.launch {
            repository.listenToGymActiveMembers(gymId, currentUserId)
                .collect { result ->
                    if (result.totalLiveCount == 0 && result.visibleMembers.isEmpty()) {
                        _uiState.value = ActiveMembersScreenUiState.Empty
                    } else {
                        _uiState.value = ActiveMembersScreenUiState.Success(result)
                    }
                }
        }
    }

    fun clearListeners() {
        activeJob?.cancel()
        activeJob = null
    }

    override fun onCleared() {
        super.onCleared()
        clearListeners()
    }
}
