package com.gympr.app.ui.screens.login

import androidx.compose.runtime.*
import com.gympr.app.ui.components.AuthPage

@Composable
fun LoginScreen(viewModel: LoginViewModel, onNavigateToRegister: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    AuthPage(false, state.email, viewModel::onEmailChange, state.password, viewModel::onPasswordChange,
        state.isLoading, state.errorMessage, viewModel::login, onNavigateToRegister)
}
