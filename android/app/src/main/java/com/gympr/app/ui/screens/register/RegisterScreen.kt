package com.gympr.app.ui.screens.register

import androidx.compose.runtime.*
import com.gympr.app.ui.components.AuthPage

@Composable
fun RegisterScreen(viewModel: RegisterViewModel, onBackToLogin: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    AuthPage(true, state.email, viewModel::onEmailChange, state.password, viewModel::onPasswordChange,
        state.isLoading, state.errorMessage, viewModel::register, onBackToLogin, viewModel)
}
