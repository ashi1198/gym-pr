package com.gympr.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gympr.app.navigation.Routes
import com.gympr.app.network.LeaderboardEntryDto
import com.gympr.app.ui.components.EmptyNote
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.components.GymprButton
import com.gympr.app.ui.components.GymprCard
import com.gympr.app.ui.components.InfoBanner
import com.gympr.app.ui.components.Pill
import com.gympr.app.ui.components.SectionLabel
import com.gympr.app.ui.components.rememberQrScanner
import com.gympr.app.ui.components.unitLabel
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.AccentLimeMuted
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.SurfaceCard
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

private val Gold = Color(0xFFFFC857)
private val Silver = Color(0xFFC0C7CC)
private val Bronze = Color(0xFFD08C5B)

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    currentUserName: String,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val scanQr = rememberQrScanner(viewModel::onQrScanned, viewModel::showMessage)

    // Come back from Record PR / Gyms and the numbers update by themselves.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.HOME, onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }
            item { HomeHeader(currentUserName) { onNavigate(Routes.REMINDERS) } }

            state.message?.let { message ->
                item { InfoBanner(message = message, onDismiss = viewModel::dismissMessage) }
            }

            if (state.isLoading) {
                item {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentLime)
                    }
                }
            } else if (state.errorMessage != null) {
                item {
                    GymprCard {
                        Text(state.errorMessage.orEmpty(), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        GymprButton("Try again", onClick = viewModel::refresh, secondary = true)
                    }
                }
            } else {
                item { LeagueCard(state = state, onClick = { onNavigate(Routes.PROGRESS) }) }
                item {
                    QuickActions(
                        onNavigate = onNavigate,
                        onScan = scanQr
                    )
                }
                item { LeaderboardSection(state = state, viewModel = viewModel) }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HomeHeader(name: String, onNotifications: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Welcome back", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                text = name.ifBlank { "Athlete" },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
        }
        IconButton(onClick = onNotifications) {
            Icon(Icons.Filled.Notifications, contentDescription = "Notifications and reminders", tint = TextSecondary)
        }
    }
}

@Composable
private fun LeagueCard(state: HomeUiState, onClick: () -> Unit) {
    val progress = state.progress
    GymprCard(
        background = AccentLimeMuted,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
    ) {
        if (progress == null) {
            Text("Your league", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("Record a PR or check in to start earning points.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            return@GymprCard
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                SectionLabel("Your league")
                Text(
                    text = progress.league.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = AccentLime
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF8A5B), modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(4.dp))
                Text("${progress.streak.current} day streak", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress.league.progress.toFloat() },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = AccentLime,
            trackColor = SurfaceCard
        )
        Spacer(Modifier.height(6.dp))
        val next = progress.league.next
        Text(
            text = if (next != null) "${progress.points} pts · ${progress.league.pointsToNext} to ${next.name}" else "${progress.points} pts · top league",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun QuickActions(onNavigate: (String) -> Unit, onScan: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        GymprButton("Record PR", onClick = { onNavigate(Routes.RECORD_PR) }, modifier = Modifier.weight(1f))
        GymprButton("Scan QR", onClick = onScan, secondary = true, modifier = Modifier.weight(1f))
        GymprButton("Diet", onClick = { onNavigate(Routes.DIET) }, secondary = true, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LeaderboardSection(state: HomeUiState, viewModel: HomeViewModel) {
    GymprCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Leaderboard", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                text = if (state.scopedToMyGym) state.gymName.orEmpty() else "All gyms",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.exercises, key = { it.id }) { exercise ->
                Pill(
                    text = exercise.name,
                    selected = exercise.id == state.selectedExerciseId,
                    onClick = { viewModel.selectExercise(exercise.id) }
                )
            }
        }

        if (state.gymId != null) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("My gym", selected = !state.showAllGyms, onClick = { viewModel.setShowAllGyms(false) })
                Pill("All gyms", selected = state.showAllGyms, onClick = { viewModel.setShowAllGyms(true) })
            }
        }

        Spacer(Modifier.height(12.dp))

        val unit = unitLabel(state.selectedExercise?.unit ?: "REPS")
        when {
            state.leaderboardLoading && state.leaderboard.isEmpty() -> {
                Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentLime)
                }
            }
            state.leaderboard.isEmpty() -> EmptyNote("No PRs here yet — be the first to set one.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.leaderboard.forEachIndexed { index, entry ->
                    LeaderboardRow(
                        rank = index + 1,
                        entry = entry,
                        unit = unit,
                        isMe = entry.memberId == state.userId,
                        showGym = !state.scopedToMyGym
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardRow(rank: Int, entry: LeaderboardEntryDto, unit: String, isMe: Boolean, showGym: Boolean) {
    val medal = when (rank) {
        1 -> Gold
        2 -> Silver
        3 -> Bronze
        else -> TextSecondary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isMe) AccentLimeMuted else Background)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(26.dp).clip(CircleShape).background(medal.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text("$rank", style = MaterialTheme.typography.labelSmall, color = medal)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isMe) "${entry.member.name} (you)" else entry.member.name,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            if (showGym && entry.gym != null) {
                Text(entry.gym.name, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Text(
            text = "${formatValue(entry.value)} $unit",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (isMe) AccentLime else TextPrimary
        )
    }
}

/** 32.0 -> "32", 62.5 -> "62.5" */
internal fun formatValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
