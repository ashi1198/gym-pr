package com.gympr.app.ui.screens.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.network.friendlyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val isOwner: Boolean = false,
    val gymName: String = "",
    val gymAddress: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class RegisterViewModel(private val repository: GymprRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errorMessage = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, errorMessage = null) }
    fun onOwnerChange(value: Boolean) = _uiState.update { it.copy(isOwner = value, errorMessage = null) }
    fun onGymNameChange(value: String) = _uiState.update { it.copy(gymName = value, errorMessage = null) }
    fun onGymAddressChange(value: String) = _uiState.update { it.copy(gymAddress = value, errorMessage = null) }

    fun register() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.name.isBlank() || state.email.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Fill in every field") }
            return
        }
        if (state.password.trim().length < 12 || state.password.toByteArray().size > 72) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 12 characters and at most 72 bytes") }
            return
        }

        if (state.isOwner && state.gymName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your gym's name") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            repository.register(
                name = state.name.trim(),
                email = state.email.trim(),
                password = state.password,
                role = if (state.isOwner) "OWNER" else "MEMBER",
                gymName = if (state.isOwner) state.gymName.trim() else null,
                gymAddress = if (state.isOwner) state.gymAddress.trim().ifBlank { null } else null
            )
                .onSuccess { _uiState.update { it.copy(password = "") } }
                .onFailure { error ->
                    // The backend explains itself, e.g. "Email already registered"
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = error.friendlyMessage("Registration failed — try again"))
                    }
                }
        }
    }
}
