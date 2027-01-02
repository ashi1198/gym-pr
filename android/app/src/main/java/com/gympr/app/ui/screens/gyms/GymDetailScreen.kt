package com.gympr.app.ui.screens.gyms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gympr.app.network.PlanDto
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*

@Composable
fun GymDetailScreen(viewModel: GymDetailViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Gutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BackAction(onBack)

        state.message?.let { InfoBanner(message = it, onDismiss = viewModel::dismissMessage) }

        val gym = state.gym
        when {
            state.loading -> CircularProgressIndicator(color = AccentLime)

            gym == null -> GymprCard {
                Text(state.errorMessage ?: "Gym not found", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            }

            else -> {
                Column {
                    PageTitle(gym.name)
                    gym.address?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
                }

                GymprCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Column {
                            Text("${gym.memberCount}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                            Text("members", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        if (gym.avgRating > 0) {
                            Column {
                                Text("★ ${"%.1f".format(gym.avgRating)}", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                Text("rating", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                    gym.topPr?.let { top ->
                        Spacer(Modifier.height(10.dp))
                        Text("GYM RECORD", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text(
                            "${top.exerciseName}: ${if (top.value % 1.0 == 0.0) top.value.toLong() else top.value} ${unitLabel(top.unit)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }

                // Where the member stands with this gym
                val membership = state.membership
                when {
                    state.isOwner -> GymprCard {
                        Text("This is your gym — manage it from the Gyms tab.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    membership != null -> {
                        val fee = feeState(membership)
                        GymprCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("You're a member", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                StatusChip(fee.label, fee.level.color())
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${membership.planType} · ${rupees(membership.feeAmount)} · until ${formatDate(membership.endDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    state.pendingRequest != null -> GymprCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Request sent", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusChip("Waiting for approval", FeeSoonColor)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("The owner will review it. You'll see the gym under My gym once approved.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }

                // Fee plans, with a join button each (only when I'm not already in / waiting)
                val canJoin = !state.isOwner && membership == null && state.pendingRequest == null
                GymprCard {
                    SectionLabel("Fee plans")
                    Spacer(Modifier.height(8.dp))
                    if (gym.plans.isEmpty()) {
                        EmptyNote("This gym hasn't published plans yet.")
                        if (canJoin) {
                            GymprButton(
                                text = if (state.joining) "Sending..." else "Request to join",
                                onClick = { viewModel.requestToJoin(null) },
                                enabled = !state.joining,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            gym.plans.forEach { plan ->
                                PlanRow(
                                    plan = plan,
                                    canJoin = canJoin,
                                    joining = state.joining,
                                    onJoin = { viewModel.requestToJoin(plan.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanRow(plan: PlanDto, canJoin: Boolean, joining: Boolean, onJoin: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("${plan.durationDays} ${if (plan.durationDays == 1) "day" else "days"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(rupees(plan.price), style = MaterialTheme.typography.titleMedium, color = AccentLime)
        }
        plan.perks?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
        if (canJoin) {
            Spacer(Modifier.height(8.dp))
            GymprButton(
                text = if (joining) "Sending..." else "Request this plan",
                onClick = onJoin,
                enabled = !joining,
                secondary = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
