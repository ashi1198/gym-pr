package com.gympr.app.ui.screens.register

import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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
import com.gympr.app.ui.components.Pill
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.SurfaceCard
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

@Composable
fun RegisterScreen(
    viewModel: RegisterViewModel,
    onBackToLogin: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Create your account", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text("Start chasing PRs", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

        OutlinedTextField(
            value = uiState.name,
            onValueChange = viewModel::onNameChange,
            label = { Text("Name") },
            singleLine = true,
            colors = registerFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        )

        OutlinedTextField(
            value = uiState.email,
            onValueChange = viewModel::onEmailChange,
            label = { Text("Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
            singleLine = true,
            colors = registerFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        OutlinedTextField(
            value = uiState.password,
            onValueChange = viewModel::onPasswordChange,
            label = { Text("Password") },
            supportingText = { Text("Use at least 12 characters") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            singleLine = true,
            colors = registerFieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
            Pill("I'm a member", selected = !uiState.isOwner, onClick = { viewModel.onOwnerChange(false) })
            Pill("I own a gym", selected = uiState.isOwner, onClick = { viewModel.onOwnerChange(true) })
        }
        if (uiState.isOwner) {
            OutlinedTextField(
                value = uiState.gymName,
                onValueChange = viewModel::onGymNameChange,
                label = { Text("Gym name") },
                singleLine = true,
                colors = registerFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            OutlinedTextField(
                value = uiState.gymAddress,
                onValueChange = viewModel::onGymAddressChange,
                label = { Text("Address or area (optional)") },
                singleLine = true,
                colors = registerFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
        Spacer(Modifier.height(4.dp))

        uiState.errorMessage?.let { message ->
            Text(message, color = AccentLime, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }

        Button(
            onClick = viewModel::register,
            enabled = !uiState.isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = Background),
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp)
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp), color = Background)
            }
            Text(if (uiState.isLoading) "Creating account..." else "Create account", fontWeight = FontWeight.Bold)
        }

        TextButton(onClick = onBackToLogin, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Already have an account? Log in", color = TextSecondary)
        }
    }
}

@Composable
private fun registerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SurfaceCard,
    unfocusedContainerColor = SurfaceCard,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = AccentLime,
    unfocusedLabelColor = TextSecondary,
    focusedBorderColor = AccentLime,
    unfocusedBorderColor = TextSecondary
)
