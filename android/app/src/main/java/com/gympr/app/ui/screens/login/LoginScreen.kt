package com.gympr.app.ui.screens.login

import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.SurfaceCard
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onNavigateToRegister: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Welcome back",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary
        )
        Text(
            text = "Log in to chase your next PR",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        OutlinedTextField(
            value = uiState.email,
            onValueChange = viewModel::onEmailChange,
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
            singleLine = true,
            colors = gymprTextFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        )

        OutlinedTextField(
            value = uiState.password,
            onValueChange = viewModel::onPasswordChange,
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            singleLine = true,
            colors = gymprTextFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                color = AccentLime,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Button(
            onClick = viewModel::login,
            enabled = !uiState.isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = Background),
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), color = Background)
            }
            Text(
                text = if (uiState.isLoading) "Logging in..." else "Log in",
                fontWeight = FontWeight.Bold
            )
        }

        TextButton(onClick = onNavigateToRegister, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("New here? Create an account", color = TextSecondary)
        }
    }
}

@Composable
private fun gymprTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SurfaceCard,
    unfocusedContainerColor = SurfaceCard,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = AccentLime,
    unfocusedLabelColor = TextSecondary,
    focusedBorderColor = AccentLime,
    unfocusedBorderColor = TextSecondary
)
