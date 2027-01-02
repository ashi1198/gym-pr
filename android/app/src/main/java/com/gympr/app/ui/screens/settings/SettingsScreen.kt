package com.gympr.app.ui.screens.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gympr.app.BuildConfig
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*

@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    onNavigate: (String) -> Unit,
    userName: String = "",
    userRole: String = ""
) {
    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.SETTINGS, onNavigate = onNavigate) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = Gutter, vertical = 16.dp)) {
            PageTitle("Settings")
            val owner = userRole == "OWNER"
            Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).background(AccentLimeMuted, CircleShape), contentAlignment = Alignment.Center) {
                    Text(userName.trim().take(1).uppercase(), color = AccentLime, style = type(21, 500))
                }
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(userName, style = type(18, 500))
                    Text(if (owner) "Gym owner" else "Member", color = TextSecondary, style = type(14))
                }
            }
            Column(Modifier.fillMaxWidth().background(SurfaceCard,
                androidx.compose.foundation.shape.RoundedCornerShape(PanelRadius)).padding(vertical = 4.dp)) {
                SettingLink(if (owner) "Manage gyms" else "My gym",
                    if (owner) "Members, requests and fee plans" else "Membership and check-ins",
                    Icons.Outlined.Place) { onNavigate(Routes.GYMS) }
                SettingLink("Reminders", "Training, water and meals", Icons.Outlined.Notifications) {
                    onNavigate(Routes.REMINDERS)
                }
                SettingLink("Diet", "Daily targets and food log", Icons.Outlined.Restaurant) {
                    onNavigate(Routes.DIET)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onLogout)
                .heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(22.dp), tint = TextSecondary)
                Text("Log out", Modifier.padding(start = 16.dp), style = type(16))
            }
            Spacer(Modifier.weight(1f))
            Text("GymPR  ·  ${BuildConfig.VERSION_NAME}", Modifier.align(Alignment.CenterHorizontally)
                .padding(top = 32.dp, bottom = 8.dp), color = TextSecondary, style = type(12))
        }
    }
}

@Composable
private fun SettingLink(title: String, detail: String, icon: ImageVector, go: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = go)
        .padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = TextPrimary)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = type(16, 500))
            Spacer(Modifier.height(2.dp))
            Text(detail, style = type(13), color = TextSecondary)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = TextSecondary)
    }
}
