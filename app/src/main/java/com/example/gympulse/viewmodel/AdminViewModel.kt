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

    private val _ownerGyms = MutableStateFlow<List<Gym>>(emptyList())
    val ownerGyms: StateFlow<List<Gym>> = _ownerGyms

    private val _selectedGym = MutableStateFlow<Gym?>(null)
    val selectedGym: StateFlow<Gym?> = _selectedGym

    val ownerGym: StateFlow<Gym?> get() = _selectedGym

    private val _activeMembersUiState = MutableStateFlow<ActiveMembersUiState>(ActiveMembersUiState.Loading)
    val activeMembersUiState: StateFlow<ActiveMembersUiState> = _activeMembersUiState

    private var activeMembersJob: Job? = null

    fun loadOwnerDashboard(ownerId: String) {
        viewModelScope.launch {
            val gymsResult = repository.getOwnerGyms(ownerId)
            val gyms = gymsResult.getOrDefault(emptyList())
            _ownerGyms.value = gyms

            val currentSelected = _selectedGym.value
            val gymToSelect = if (currentSelected != null && gyms.any { it.gymId == currentSelected.gymId }) {
                gyms.first { it.gymId == currentSelected.gymId }
            } else {
                gyms.firstOrNull() ?: repository.getOwnerGym(ownerId).getOrNull()
            }

            _selectedGym.value = gymToSelect

            if (gymToSelect != null && gymToSelect.gymId.isNotBlank()) {
                listenToActiveMembers(gymToSelect.gymId)
            } else {
                _activeMembersUiState.value = ActiveMembersUiState.Empty
            }
        }
    }

    fun selectGym(gym: Gym) {
        _selectedGym.value = gym
        if (gym.gymId.isNotBlank()) {
            listenToActiveMembers(gym.gymId)
        } else {
            clearListeners()
            _activeMembersUiState.value = ActiveMembersUiState.Empty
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
