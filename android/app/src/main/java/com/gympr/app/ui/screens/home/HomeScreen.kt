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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gympr.app.navigation.Routes
import com.gympr.app.network.LeaderboardEntryDto
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*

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
                .padding(horizontal = Gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Masthead(currentUserName.ifBlank { "Athlete" }, onNavigate, owner = state.role == "OWNER", greeting = true, subtitle = state.gymName) }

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
private fun LeagueCard(state: HomeUiState, onClick: () -> Unit) {
    val progress = state.progress
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(PanelRadius)).background(SurfaceCard)
        .clickable(role = Role.Button, onClickLabel = "View progress", onClick = onClick)
        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (progress == null) {
            Text("Record a PR or check in to start earning points.", style = type(15))
            return@Row
        }
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { progress.league.progress.toFloat() },
                modifier = Modifier.size(68.dp), strokeWidth = 4.dp, color = AccentLime,
                trackColor = BorderSubtle, strokeCap = StrokeCap.Round)
            Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(28.dp), tint = TextPrimary)
        }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text("${progress.league.name} league", style = type(18, 500))
            Spacer(Modifier.height(4.dp))
            Text("${progress.points} pts · ${progress.streak.current} day streak", style = type(14))
            val next = progress.league.next
            Text(if (next == null) "Top league" else "${progress.league.pointsToNext} pts to ${next.name}",
                style = type(13), color = TextSecondary)
        }
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp), tint = TextSecondary)
    }
}

@Composable
private fun QuickActions(onNavigate: (String) -> Unit, onScan: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        val shortcuts = listOf(
            Triple("Record PR", Icons.Outlined.Add, { onNavigate(Routes.RECORD_PR) }),
            Triple("Scan QR", Icons.Outlined.QrCodeScanner, onScan),
            Triple("Diet", Icons.Outlined.Restaurant, { onNavigate(Routes.DIET) })
        )
        shortcuts.forEachIndexed { i, (label, symbol, action) ->
            val tint = if (i == 0) Ink else TextPrimary
            Row(Modifier.weight(listOf(1.35f, 1.12f, .85f)[i]).heightIn(min = Target)
                .clip(RoundedCornerShape(12.dp)).background(if (i == 0) AccentLime else SurfaceCard)
                .clickable(role = Role.Button, onClick = action).padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(symbol, null, Modifier.size(19.dp), tint = tint)
                Spacer(Modifier.width(6.dp))
                Text(label, style = type(14, 500), color = tint)
            }
        }
    }
}

@Composable
private fun LeaderboardSection(state: HomeUiState, viewModel: HomeViewModel) {
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Leaderboard", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (state.scopedToMyGym) Text(state.gymName.orEmpty(), style = type(13), color = TextSecondary,
                modifier = Modifier.weight(.8f, fill = false))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Exercise", state.exercises.map { it.name },
                state.exercises.indexOfFirst { it.id == state.selectedExerciseId }, Modifier.weight(1.3f)) {
                viewModel.selectExercise(state.exercises[it].id)
            }
            if (state.gymId != null) {
                Choice("Ranking", listOf("My gym", "All gyms"), if (state.showAllGyms) 1 else 0, Modifier.weight(1f)) {
                    viewModel.setShowAllGyms(it == 1)
                }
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
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("$rank", style = type(14, 500), color = medal)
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
            fontWeight = FontWeight.Medium,
            color = if (isMe) AccentLime else TextPrimary
        )
    }
}

/** 32.0 -> "32", 62.5 -> "62.5" */
internal fun formatValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
