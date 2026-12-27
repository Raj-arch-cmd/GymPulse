package com.example.gympulse.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.gympulse.model.ActiveMemberUiModel
import com.example.gympulse.model.Gym
import com.example.gympulse.repository.AdminRepository
import com.example.gympulse.repository.GymRepository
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
    private val gymRepository = GymRepository()

    private val _ownerGyms = MutableStateFlow<List<Gym>>(emptyList())
    val ownerGyms: StateFlow<List<Gym>> = _ownerGyms

    private val _selectedGym = MutableStateFlow<Gym?>(null)
    val selectedGym: StateFlow<Gym?> = _selectedGym

    val ownerGym: StateFlow<Gym?> get() = _selectedGym

    private val _activeMembersUiState = MutableStateFlow<ActiveMembersUiState>(ActiveMembersUiState.Loading)
    val activeMembersUiState: StateFlow<ActiveMembersUiState> = _activeMembersUiState

    private var activeMembersJob: Job? = null
    private var ownerGymsJob: Job? = null
    private var pendingSelectGymId: String? = null

    fun loadOwnerDashboard(ownerId: String) {
        ownerGymsJob?.cancel()
        ownerGymsJob = viewModelScope.launch {
            repository.listenToOwnerGyms(ownerId)
                .collect { gyms ->
                    Log.d("GymPulseDebug", "AdminViewModel: Real-time owner gyms updated. Count = ${gyms.size}")
                    _ownerGyms.value = gyms

                    val targetGymId = pendingSelectGymId
                    val gymToSelect = when {
                        !targetGymId.isNullOrBlank() && gyms.any { it.gymId == targetGymId } -> {
                            pendingSelectGymId = null
                            gyms.first { it.gymId == targetGymId }
                        }
                        _selectedGym.value != null && gyms.any { it.gymId == _selectedGym.value?.gymId } -> {
                            gyms.first { it.gymId == _selectedGym.value?.gymId }
                        }
                        else -> {
                            gyms.firstOrNull()
                        }
                    }

                    _selectedGym.value = gymToSelect

                    if (gymToSelect != null && gymToSelect.gymId.isNotBlank()) {
                        listenToActiveMembers(gymToSelect.gymId)
                    } else {
                        clearActiveMembersListener()
                        _activeMembersUiState.value = ActiveMembersUiState.Empty
                    }
                }
        }
    }

    fun selectGym(gym: Gym) {
        pendingSelectGymId = gym.gymId
        _selectedGym.value = gym
        if (gym.gymId.isNotBlank()) {
            listenToActiveMembers(gym.gymId)
        } else {
            clearActiveMembersListener()
            _activeMembersUiState.value = ActiveMembersUiState.Empty
        }
    }

    fun selectGymById(gymId: String) {
        pendingSelectGymId = gymId
        val gym = _ownerGyms.value.firstOrNull { it.gymId == gymId }
        if (gym != null) {
            selectGym(gym)
        }
    }

    fun deleteGym(gymId: String, ownerId: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = gymRepository.deleteGym(gymId)
            if (result.isSuccess) {
                Log.d("GymPulseDebug", "AdminViewModel: Gym $gymId deleted successfully")
                if (_selectedGym.value?.gymId == gymId) {
                    val remaining = _ownerGyms.value.filter { it.gymId != gymId }
                    val nextGym = remaining.firstOrNull()
                    _selectedGym.value = nextGym
                    if (nextGym != null) {
                        listenToActiveMembers(nextGym.gymId)
                    } else {
                        clearActiveMembersListener()
                        _activeMembersUiState.value = ActiveMembersUiState.Empty
                    }
                }
                onComplete(true, null)
            } else {
                val errMsg = result.exceptionOrNull()?.message ?: "Failed to delete gym"
                Log.e("GymPulseDebug", "AdminViewModel: Error deleting gym $gymId: $errMsg")
                onComplete(false, errMsg)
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

    private fun clearActiveMembersListener() {
        activeMembersJob?.cancel()
        activeMembersJob = null
    }

    fun clearListeners() {
        ownerGymsJob?.cancel()
        ownerGymsJob = null
        clearActiveMembersListener()
    }

    override fun onCleared() {
        super.onCleared()
        clearListeners()
    }
}
