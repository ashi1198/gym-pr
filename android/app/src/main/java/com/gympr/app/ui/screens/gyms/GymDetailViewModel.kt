package com.gympr.app.ui.screens.gyms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.GymDto
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GymDetailUiState(
    val loading: Boolean = true,
    val gym: GymDto? = null,
    val isOwner: Boolean = false,
    val membership: MembershipDto? = null,
    val pendingRequest: JoinRequestDto? = null,
    val joining: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null
)

class GymDetailViewModel(
    private val repository: GymprRepository,
    private val token: String,
    private val gymId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(GymDetailUiState())
    val uiState: StateFlow<GymDetailUiState> = _uiState

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val gymCall = async { repository.getGym(gymId) }
            val membershipsCall = async { repository.getMyMemberships(token) }
            val requestsCall = async { repository.getMyJoinRequests(token) }
            val owned = async {
                if (TokenStore.user(token)?.role == "OWNER")
                    repository.getMyGyms(token).getOrNull()?.any { it.id == gymId } == true
                else false
            }

            val gymResult = gymCall.await()
            val gym = gymResult.getOrNull()
            if (gym == null) {
                _uiState.update {
                    it.copy(loading = false, errorMessage = gymResult.exceptionOrNull()?.friendlyMessage("Couldn't load this gym"))
                }
                return@launch
            }

            val membership = membershipsCall.await().getOrNull()
                ?.firstOrNull { it.gymId == gymId && feeState(it).canCheckIn }
            val pending = requestsCall.await().getOrNull()
                ?.firstOrNull { it.gymId == gymId && it.status == "PENDING" }
            val isOwner = owned.await()

            _uiState.update {
                it.copy(
                    loading = false,
                    gym = gym,
                    isOwner = isOwner,
                    membership = membership,
                    pendingRequest = pending,
                    errorMessage = null
                )
            }
        }
    }

    /** Ask to join, optionally choosing a fee plan. The owner approves it later. */
    fun requestToJoin(planId: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(joining = true) }
            repository.createJoinRequest(token, gymId, planId)
                .onSuccess {
                    _uiState.update { it.copy(message = "Request sent — the gym owner will review it") }
                    load()
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't send the request")) }
                }
            _uiState.update { it.copy(joining = false) }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
