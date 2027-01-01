package com.gympr.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.TextSecondary
import com.gympr.app.ui.theme.type

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

// Uses Icons from the material-icons-extended artifact (see build.gradle.kts.snippet).
private val navItems = listOf(
    NavItem(Routes.HOME, "Home", Icons.Outlined.Home),
    NavItem(Routes.PROGRESS, "Progress", Icons.Outlined.EmojiEvents),
    NavItem(Routes.GYMS, "Gyms", Icons.Outlined.Place),
    NavItem(Routes.TRAIN, "Train", Icons.Outlined.FitnessCenter),
    NavItem(Routes.SETTINGS, "Settings", Icons.Outlined.Settings)
)

@Composable
fun GymprBottomNav(currentRoute: String?, onNavigate: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color(0xFF171819)).navigationBarsPadding()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).selectableGroup()) {
        navItems.forEach { item ->
            val selected = currentRoute == item.route
            val color = if (selected) AccentLime else TextSecondary
            Column(Modifier.weight(1f).selectable(selected, role = Role.Tab) {
                if (!selected) onNavigate(item.route)
            }.heightIn(min = 64.dp).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(item.icon, null, Modifier.size(23.dp), tint = color)
                Spacer(Modifier.height(4.dp))
                Text(item.label, style = type(12, if (selected) 500 else 400, 16), color = color)
            }
        }
    }
}
