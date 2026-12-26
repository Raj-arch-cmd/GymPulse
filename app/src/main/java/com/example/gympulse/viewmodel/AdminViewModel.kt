package com.example.gympulse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.model.Gym
import com.example.gympulse.repository.AdminRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class ActiveMembersUiState {
    object Loading : ActiveMembersUiState()
    data class Success(val members: List<ActiveMemberUiModel>) : ActiveMembersUiState()
    object Empty : ActiveMembersUiState()
    data class Error(val message: String) : ActiveMembersUiState()
}

class AdminViewModel : ViewModel() {

    private val repository = AdminRepository()

    private val _ownerGym = MutableStateFlow<Gym?>(null)
    val ownerGym: StateFlow<Gym?> = _ownerGym

    private val _activeMembersUiState = MutableStateFlow<ActiveMembersUiState>(ActiveMembersUiState.Loading)
    val activeMembersUiState: StateFlow<ActiveMembersUiState> = _activeMembersUiState

    private var activeMembersJob: Job? = null

    fun loadOwnerDashboard(ownerId: String) {
        viewModelScope.launch {
            val gymResult = repository.getOwnerGym(ownerId)
            val gym = gymResult.getOrNull()
            _ownerGym.value = gym

            if (gym != null && gym.gymId.isNotBlank()) {
                listenToActiveMembers(gym.gymId)
            } else {
                _activeMembersUiState.value = ActiveMembersUiState.Empty
            }
        }
    }

    fun listenToActiveMembers(gymId: String) {
        activeMembersJob?.cancel()
        activeMembersJob = viewModelScope.launch {
            _activeMembersUiState.value = ActiveMembersUiState.Loading
            repository.listenToActiveMembers(gymId)
                .collect { members ->
                    if (members.isEmpty()) {
                        _activeMembersUiState.value = ActiveMembersUiState.Empty
                    } else {
                        _activeMembersUiState.value = ActiveMembersUiState.Success(members)
                    }
                }
        }
    }

    fun clearListeners() {
        activeMembersJob?.cancel()
        activeMembersJob = null
    }

    override fun onCleared() {
        super.onCleared()
        clearListeners()
    }
}
