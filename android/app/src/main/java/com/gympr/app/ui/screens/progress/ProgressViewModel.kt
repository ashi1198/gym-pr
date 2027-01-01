package com.gympr.app.ui.screens.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.ProgressDto
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** My best result on one exercise. */
data class BestLift(val exerciseName: String, val unit: String, val value: Double, val gymName: String?, val evidence: String)

data class ProgressUiState(
    val isLoading: Boolean = true,
    val progress: ProgressDto? = null,
    val bests: List<BestLift> = emptyList(),
    val errorMessage: String? = null
)

class ProgressViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState

    private var refreshJob: Job? = null

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val user = TokenStore.user(token) ?: return@launch
            val summary = async { repository.getProgress(token) }
            val history = repository.getPrHistory(token, user.id)
            val progress = summary.await()
            val error = progress.exceptionOrNull() ?: history.exceptionOrNull()
            if (error != null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = error.friendlyMessage("Couldn't load progress and records"))
                }
                return@launch
            }
            val bests = history.getOrThrow().filter { it.exercise != null }
                .groupBy { it.exerciseId }.values.map { list ->
                    val top = list.maxBy { it.value }
                    BestLift(top.exercise!!.name, top.exercise.unit, top.value, top.gym?.name, top.evidenceStatus)
                }.sortedBy { it.exerciseName }
            _uiState.value = ProgressUiState(false, progress.getOrThrow(), bests)
        }
    }
}
