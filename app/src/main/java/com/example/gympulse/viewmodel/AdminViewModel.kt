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

import com.example.gympulse.model.PeakHourSummaryUiModel

sealed class ActiveMembersUiState {
    object Loading : ActiveMembersUiState()
    data class Success(val members: List<ActiveMemberUiModel>) : ActiveMembersUiState()
    object Empty : ActiveMembersUiState()
    data class Error(val message: String) : ActiveMembersUiState()
}

sealed class PeakHourSummaryUiState {
    object Loading : PeakHourSummaryUiState()
    data class Success(val summary: PeakHourSummaryUiModel) : PeakHourSummaryUiState()
    object Empty : PeakHourSummaryUiState()
    data class Error(val message: String) : PeakHourSummaryUiState()
}

sealed class ResetOccupancyUiState {
    object Idle : ResetOccupancyUiState()
    object Loading : ResetOccupancyUiState()
    data class Success(val closedSessionsCount: Int, val message: String) : ResetOccupancyUiState()
    data class Error(val message: String) : ResetOccupancyUiState()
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

    private val _peakHourSummaryUiState = MutableStateFlow<PeakHourSummaryUiState>(PeakHourSummaryUiState.Loading)
    val peakHourSummaryUiState: StateFlow<PeakHourSummaryUiState> = _peakHourSummaryUiState

    private val _resetOccupancyUiState = MutableStateFlow<ResetOccupancyUiState>(ResetOccupancyUiState.Idle)
    val resetOccupancyUiState: StateFlow<ResetOccupancyUiState> = _resetOccupancyUiState

    private var activeMembersJob: Job? = null
    private var peakHourJob: Job? = null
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
                        loadPeakHourSummary(gymToSelect.gymId)
                    } else {
                        clearActiveMembersListener()
                        _activeMembersUiState.value = ActiveMembersUiState.Empty
                        _peakHourSummaryUiState.value = PeakHourSummaryUiState.Empty
                    }
                }
        }
    }

    fun selectGym(gym: Gym) {
        pendingSelectGymId = gym.gymId
        _selectedGym.value = gym
        _peakHourSummaryUiState.value = PeakHourSummaryUiState.Loading
        if (gym.gymId.isNotBlank()) {
            listenToActiveMembers(gym.gymId)
            loadPeakHourSummary(gym.gymId)
        } else {
            clearActiveMembersListener()
            _activeMembersUiState.value = ActiveMembersUiState.Empty
            _peakHourSummaryUiState.value = PeakHourSummaryUiState.Empty
        }
    }

    fun loadPeakHourSummary(gymId: String) {
        peakHourJob?.cancel()
        if (gymId.isBlank()) {
            _peakHourSummaryUiState.value = PeakHourSummaryUiState.Empty
            return
        }
        _peakHourSummaryUiState.value = PeakHourSummaryUiState.Loading
        peakHourJob = viewModelScope.launch {
            val result = repository.getPeakHourSummary(gymId)
            if (result.isSuccess) {
                val summary = result.getOrDefault(PeakHourSummaryUiModel())
                if (summary.hasEnoughData || summary.sessionsToday > 0) {
                    _peakHourSummaryUiState.value = PeakHourSummaryUiState.Success(summary)
                } else {
                    _peakHourSummaryUiState.value = PeakHourSummaryUiState.Empty
                }
            } else {
                _peakHourSummaryUiState.value = PeakHourSummaryUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to load quick stats"
                )
            }
        }
    }

    fun resetSelectedGymOccupancy(onResult: ((Boolean, String) -> Unit)? = null) {
        val gymId = _selectedGym.value?.gymId
        if (gymId.isNullOrBlank()) {
            _resetOccupancyUiState.value = ResetOccupancyUiState.Error("No gym selected")
            onResult?.invoke(false, "No gym selected")
            return
        }

        viewModelScope.launch {
            _resetOccupancyUiState.value = ResetOccupancyUiState.Loading
            val result = repository.resetGymOccupancy(gymId)
            if (result.isSuccess) {
                val closedCount = result.getOrDefault(0)
                val msg = "Occupancy reset to 0 ($closedCount session(s) closed)"
                Log.d("GymPulseDebug", "AdminViewModel: $msg")
                _resetOccupancyUiState.value = ResetOccupancyUiState.Success(closedCount, msg)
                loadPeakHourSummary(gymId)
                onResult?.invoke(true, msg)
            } else {
                val errMsg = result.exceptionOrNull()?.message ?: "Failed to reset occupancy"
                Log.e("GymPulseDebug", "AdminViewModel: Reset occupancy error: $errMsg")
                _resetOccupancyUiState.value = ResetOccupancyUiState.Error(errMsg)
                onResult?.invoke(false, errMsg)
            }
        }
    }

    fun resetResetOccupancyState() {
        _resetOccupancyUiState.value = ResetOccupancyUiState.Idle
    }

    fun updateGymAnnouncement(gymId: String, message: String, onResult: ((Boolean, String?) -> Unit)? = null) {
        if (gymId.isBlank()) {
            onResult?.invoke(false, "No gym selected")
            return
        }

        viewModelScope.launch {
            val result = repository.updateGymAnnouncement(gymId, message)
            if (result.isSuccess) {
                Log.d("GymPulseDebug", "AdminViewModel: Announcement updated for gym $gymId")
                onResult?.invoke(true, null)
            } else {
                val errMsg = result.exceptionOrNull()?.message ?: "Failed to update announcement"
                Log.e("GymPulseDebug", "AdminViewModel: Error updating announcement: $errMsg")
                onResult?.invoke(false, errMsg)
            }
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
        peakHourJob?.cancel()
        peakHourJob = null
        clearActiveMembersListener()
    }

    override fun onCleared() {
        super.onCleared()
        clearListeners()
    }
}
