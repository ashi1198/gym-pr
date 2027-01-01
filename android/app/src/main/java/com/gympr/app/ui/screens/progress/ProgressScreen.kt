package com.gympr.app.ui.screens.progress

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.gympr.app.network.AchievementDto
import com.gympr.app.network.ProgressDto
import com.gympr.app.ui.components.EmptyNote
import com.gympr.app.ui.components.ExerciseIconBadge
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.components.GymprButton
import com.gympr.app.ui.components.GymprCard
import com.gympr.app.ui.components.SectionLabel
import com.gympr.app.ui.components.StatusChip
import com.gympr.app.ui.components.achievementColor
import com.gympr.app.ui.components.achievementIcon
import com.gympr.app.ui.components.categoryTitle
import com.gympr.app.ui.components.unitLabel
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.AccentLimeMuted
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.BorderSubtle
import com.gympr.app.ui.theme.SurfaceCard
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

private val categoryOrder = listOf("PR", "STREAK", "BADGE", "RANK")

@Composable
fun ProgressScreen(
    viewModel: ProgressViewModel,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.PROGRESS, onNavigate = onNavigate) }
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
            item { Text("Progress", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }

            val progress = state.progress
            when {
                state.isLoading && progress == null -> item {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentLime)
                    }
                }

                progress == null || state.errorMessage != null -> item {
                    GymprCard {
                        Text(state.errorMessage ?: "Nothing to show yet", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        GymprButton("Try again", onClick = viewModel::refresh, secondary = true)
                    }
                }

                else -> {
                    item { LeagueHero(progress) }
                    item { StatsRow(progress) }
                    item { RecordsCard(state.bests, onRecord = { onNavigate(Routes.RECORD_PR) }) }

                    val byCategory = progress.achievements.groupBy { it.category }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Achievements", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "${progress.unlockedCount} / ${progress.totalAchievements} unlocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    categoryOrder.forEach { category ->
                        val list = byCategory[category].orEmpty()
                        if (list.isNotEmpty()) {
                            item {
                                GymprCard {
                                    SectionLabel(categoryTitle(category))
                                    Spacer(Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        list.forEach { AchievementRow(it) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LeagueHero(progress: ProgressDto) {
    val league = progress.league
    GymprCard(background = AccentLimeMuted) {
        SectionLabel("Your league")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(league.name, style = MaterialTheme.typography.headlineMedium, color = AccentLime)
            Text("${progress.points} pts", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { league.progress.toFloat() },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = AccentLime,
            trackColor = SurfaceCard
        )
        Spacer(Modifier.height(6.dp))
        val next = league.next
        Text(
            text = if (next != null) "${league.pointsToNext} points to ${next.name}" else "You're in the top league",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(Modifier.height(14.dp))
        // The whole ladder, with the current tier lit up.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            league.ladder.forEach { tier ->
                val reached = progress.points >= tier.min
                val current = tier.key == league.key
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (current) AccentLime.copy(alpha = 0.22f) else SurfaceCard)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        tier.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reached) AccentLime else TextSecondary,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal
                    )
                    Text("${tier.min}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Earn points: 50 per PR, 10 per gym day, 100 per achievement.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun StatsRow(progress: ProgressDto) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        StatTile("PRs", "${progress.stats.prCount}", Modifier.weight(1f))
        StatTile("Gym days", "${progress.stats.gymDays}", Modifier.weight(1f))
        StatTile("Best streak", "${progress.streak.longest}", Modifier.weight(1f), icon = true)
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier, icon: Boolean = false) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color(0xFFFF8A5B), modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
            }
            Text(value, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun RecordsCard(bests: List<BestLift>, onRecord: () -> Unit) {
    GymprCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Your records", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            GymprButton("Record PR", onClick = onRecord)
        }
        Spacer(Modifier.height(8.dp))
        if (bests.isEmpty()) {
            EmptyNote("No records yet. Set your first PR to start climbing the leagues.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                bests.forEach { best ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ExerciseIconBadge(name = best.exerciseName, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(best.exerciseName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            if (best.evidence != "NONE") {
                                Text("Proof: " + best.evidence.lowercase(), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            best.gymName?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        Text(
                            "${formatBest(best.value)} ${unitLabel(best.unit)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentLime
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementRow(a: AchievementDto) {
    val color = achievementColor(a.category)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (a.unlocked) color.copy(alpha = 0.2f) else BorderSubtle.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (a.unlocked) achievementIcon(a.icon) else Icons.Filled.Lock,
                contentDescription = a.title,
                tint = if (a.unlocked) color else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    a.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (a.unlocked) TextPrimary else TextSecondary
                )
                if (a.unlocked) StatusChip("Unlocked", color)
            }
            Text(a.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            if (!a.unlocked && a.target > 1) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (a.current / a.target).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = color,
                    trackColor = BorderSubtle
                )
                Text(
                    "${formatBest(a.current)} / ${formatBest(a.target)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun formatBest(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(value)
