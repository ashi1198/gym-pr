package com.gympr.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.ExerciseDto
import com.gympr.app.network.LeaderboardEntryDto
import com.gympr.app.network.ProgressDto
import com.gympr.app.network.friendlyMessage
import com.gympr.app.ui.components.GymQr
import com.gympr.app.ui.screens.gyms.feeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val userId: String = "",
    val role: String = "",
    val exercises: List<ExerciseDto> = emptyList(),
    val selectedExerciseId: String? = null,
    /** True = show every gym; false = only my gym (falls back to all when I have none). */
    val showAllGyms: Boolean = false,
    val gymId: String? = null,
    val gymName: String? = null,
    val leaderboard: List<LeaderboardEntryDto> = emptyList(),
    val leaderboardLoading: Boolean = false,
    val progress: ProgressDto? = null,
    val message: String? = null,
    val errorMessage: String? = null
) {
    val selectedExercise: ExerciseDto? get() = exercises.firstOrNull { it.id == selectedExerciseId }

    /** The leaderboard is gym-wide only when I belong to a gym and haven't switched to "All gyms". */
    val scopedToMyGym: Boolean get() = !showAllGyms && gymId != null
}

class HomeViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState

    private var refreshJob: Job? = null

    /** Reloads everything. Called on first open and every time the screen comes back into view. */
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val me = TokenStore.user(token) ?: return@launch
            val membershipsCall = async { repository.getMyMemberships(token) }
            val exercisesCall = async { repository.getExercises() }
            val progressCall = async { repository.getProgress(token) }

            val exercisesResult = exercisesCall.await()
            val exercises = exercisesResult.getOrNull()
            if (exercises == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = exercisesResult.exceptionOrNull()
                            ?.friendlyMessage("Couldn't load the leaderboard")
                    )
                }
                return@launch
            }

            val myGym = membershipsCall.await().getOrNull()
                ?.firstOrNull { feeState(it).canCheckIn }
            // Owners aren't members of their own gym, but it's still "their" gym on the board.
            val ownedGym = if (me.role == "OWNER") repository.getMyGyms(token).getOrNull()?.firstOrNull() else null
            val progress = progressCall.await().getOrNull()

            _uiState.update { state ->
                val keepSelection = exercises.any { it.id == state.selectedExerciseId }
                val selected = if (keepSelection) {
                    state.selectedExerciseId
                } else {
                    (exercises.firstOrNull { it.name.contains("pull", ignoreCase = true) } ?: exercises.firstOrNull())?.id
                }
                state.copy(
                    isLoading = false,
                    errorMessage = null,
                    userId = me.id,
                    role = me.role,
                    exercises = exercises,
                    selectedExerciseId = selected,
                    gymId = myGym?.gymId ?: ownedGym?.id,
                    gymName = myGym?.gym?.name ?: ownedGym?.name,
                    progress = progress ?: state.progress
                )
            }
            loadLeaderboard()
        }
    }

    fun selectExercise(exerciseId: String) {
        _uiState.update { it.copy(selectedExerciseId = exerciseId) }
        loadLeaderboard()
    }

    fun setShowAllGyms(all: Boolean) {
        _uiState.update { it.copy(showAllGyms = all) }
        loadLeaderboard()
    }

    private var leaderboardJob: Job? = null

    private fun loadLeaderboard() {
        leaderboardJob?.cancel()
        val state = _uiState.value
        val exerciseId = state.selectedExerciseId ?: return
        val gymFilter = if (state.scopedToMyGym) state.gymId else null

        _uiState.update { it.copy(leaderboardLoading = true) }
        leaderboardJob = viewModelScope.launch {
            repository.getLeaderboard(token, exerciseId, gymFilter)
                .onSuccess { entries ->
                    _uiState.update { it.copy(leaderboard = entries, leaderboardLoading = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            leaderboardLoading = false,
                            message = error.friendlyMessage("Couldn't load the leaderboard")
                        )
                    }
                }
        }
    }

    /** A QR code was scanned: it must be a gympr gym code, then we check in at that gym. */
    fun onQrScanned(raw: String) {
        val gymId = GymQr.decode(raw)
        if (gymId == null) {
            _uiState.update { it.copy(message = "That isn't a gympr gym QR code") }
            return
        }
        checkInAt(gymId)
    }

    fun showMessage(text: String) {
        _uiState.update { it.copy(message = text) }
    }

    private var checkInJob: Job? = null

    private fun checkInAt(gymId: String) {
        if (checkInJob?.isActive == true) return
        checkInJob = viewModelScope.launch {
            repository.checkIn(token, gymId)
                .onSuccess { record ->
                    val text = if (record.alreadyCheckedIn) "You're already checked in today" else "Checked in — keep the streak going!"
                    _uiState.update { it.copy(message = text) }
                    repository.getProgress(token).onSuccess { p -> _uiState.update { s -> s.copy(progress = p) } }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't check in")) }
                }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
