package com.gympr.app.ui.screens.gyms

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.gympr.app.navigation.Routes
import com.gympr.app.network.GymDto
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.MemberRowDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.ui.components.EmptyNote
import com.gympr.app.ui.components.GymQr
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.components.GymprButton
import com.gympr.app.ui.components.GymprCard
import com.gympr.app.ui.components.GymprTextField
import com.gympr.app.ui.components.InfoBanner
import com.gympr.app.ui.components.Pill
import com.gympr.app.ui.components.QrCodeImage
import com.gympr.app.ui.components.SectionLabel
import com.gympr.app.ui.components.StatusChip
import com.gympr.app.ui.components.unitLabel
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.SurfaceCard
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

@Composable
fun GymsScreen(
    viewModel: GymsViewModel,
    onOpenGym: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.refresh() }

    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.GYMS, onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }
            item { Text("Gyms", style = MaterialTheme.typography.headlineMedium, color = TextPrimary) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isOwner) {
                        Pill("Manage", state.tab == GymsTab.MANAGE, { viewModel.setTab(GymsTab.MANAGE) })
                    } else {
                        Pill("My gym", state.tab == GymsTab.MY_GYM, { viewModel.setTab(GymsTab.MY_GYM) })
                    }
                    Pill("Find gyms", state.tab == GymsTab.FIND, { viewModel.setTab(GymsTab.FIND) })
                }
            }

            state.message?.let { message ->
                item { InfoBanner(message = message, onDismiss = viewModel::dismissMessage) }
            }

            if (state.loading) {
                item {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AccentLime)
                    }
                }
            } else {
                when (state.tab) {
                    GymsTab.MY_GYM -> myGymItems(state, viewModel, onOpenGym)
                    GymsTab.FIND -> findItems(state, viewModel, onOpenGym)
                    GymsTab.MANAGE -> manageItems(state, viewModel)
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ---------------------------------------------------------------------------
// Member: My gym
// ---------------------------------------------------------------------------

private fun LazyListScope.myGymItems(state: GymsUiState, viewModel: GymsViewModel, onOpenGym: (String) -> Unit) {
    if (state.memberships.isEmpty() && state.myRequests.none { it.status == "PENDING" }) {
        item {
            GymprCard {
                Text("You haven't joined a gym yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Find a gym, pick a plan and send a request. Once the owner approves, you can check in and record PRs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                GymprButton("Find gyms", onClick = { viewModel.setTab(GymsTab.FIND) })
            }
        }
    }

    items(state.memberships.size) { index ->
        val membership = state.memberships[index]
        MembershipCard(
            membership = membership,
            visits = state.visitsThisMonth[membership.gymId] ?: 0,
            busy = state.busyGymId == membership.gymId,
            onOpen = { onOpenGym(membership.gymId) },
            onCheckIn = { viewModel.checkIn(membership.gymId) },
        )
    }

    val visibleRequests = state.myRequests.filter { it.status == "PENDING" || it.status == "REJECTED" }
    if (visibleRequests.isNotEmpty()) {
        item { SectionLabel("Your requests") }
        items(visibleRequests.size) { index -> RequestStatusCard(visibleRequests[index], onOpenGym) }
    }
}

@Composable
private fun MembershipCard(
    membership: MembershipDto,
    visits: Int,
    busy: Boolean,
    onOpen: () -> Unit,
    onCheckIn: () -> Unit,
) {
    val fee = feeState(membership)
    GymprCard {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(membership.gym?.name ?: "Your gym", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                membership.gym?.address?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            StatusChip(fee.label, fee.level.color())
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                SectionLabel("Plan")
                Text("${membership.planType} · ${rupees(membership.feeAmount)}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
            Column(horizontalAlignment = Alignment.End) {
                SectionLabel("Valid until")
                Text(formatDate(membership.endDate), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$visits ${if (visits == 1) "visit" else "visits"} this month",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            GymprButton(
                text = if (busy) "Please wait..." else "Check in",
                onClick = onCheckIn,
                enabled = fee.canCheckIn && !busy,
                modifier = Modifier.weight(1f)
            )
        }
        if (membership.feeAmount > 0) {
            Text("Contact your gym for fee payments.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun RequestStatusCard(request: JoinRequestDto, onOpenGym: (String) -> Unit) {
    GymprCard(modifier = Modifier.clickable { onOpenGym(request.gymId) }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(request.gym?.name ?: "Gym", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    request.plan?.let { "${it.name} · ${rupees(it.price)}" } ?: "No plan chosen",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (request.status == "PENDING") StatusChip("Waiting for approval", FeeSoonColor)
            else StatusChip("Rejected", FeeExpiredColor)
        }
    }
}

// ---------------------------------------------------------------------------
// Everyone: Find gyms
// ---------------------------------------------------------------------------

private fun LazyListScope.findItems(state: GymsUiState, viewModel: GymsViewModel, onOpenGym: (String) -> Unit) {
    item {
        GymprTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            label = "Search by gym name or area",
            modifier = Modifier.fillMaxWidth()
        )
    }
    if (state.searching && state.results.isEmpty()) {
        item { EmptyNote("Searching...") }
    } else if (state.results.isEmpty()) {
        item { EmptyNote("No gyms found. Try a different name or area.") }
    }
    items(state.results.size) { index -> GymResultCard(state.results[index], onClick = { onOpenGym(state.results[index].id) }) }
    if (state.nextCursor != null) item {
        GymprButton("Load more gyms", onClick = viewModel::moreGyms, enabled = !state.searching)
    }
}

@Composable
private fun GymResultCard(gym: GymDto, onClick: () -> Unit) {
    GymprCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gym.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                gym.address?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            }
            if (gym.avgRating > 0) {
                Text("★ ${"%.1f".format(gym.avgRating)}", style = MaterialTheme.typography.bodyMedium, color = AccentLime)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "${gym.memberCount} ${if (gym.memberCount == 1) "member" else "members"}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        gym.topPr?.let { top ->
            Text(
                "Top PR: ${top.exerciseName} ${if (top.value % 1.0 == 0.0) top.value.toLong() else top.value} ${unitLabel(top.unit)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Owner: Manage
// ---------------------------------------------------------------------------

private fun LazyListScope.manageItems(state: GymsUiState, viewModel: GymsViewModel) {
    if (state.ownedGyms.isEmpty()) {
        item { EmptyNote("You don't own a gym yet. Create one from the backend (POST /gyms) or register as an owner with a gym name.") }
        return
    }

    if (state.ownedGyms.size > 1) {
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.ownedGyms.forEach { gym ->
                    Pill(gym.name, gym.id == state.selectedGymId, { viewModel.selectOwnedGym(gym.id) })
                }
            }
        }
    }

    items(state.proofs.size, key = { state.proofs[it].id }) { index ->
        val proof = state.proofs[index]
        var open by remember { mutableStateOf(false) }
        GymprCard {
            Text("Pending proof · " + proof.exercise + " · " + proof.value, color = TextPrimary)
            GymprButton("Review video", onClick = { open = true })
            if (open) ProofDialog(proof.id, viewModel) { open = false }
        }
    }

    val gym = state.ownedGyms.firstOrNull { it.id == state.selectedGymId } ?: state.ownedGyms.first()

    item {
        GymprCard {
            Text(gym.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            gym.address?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text("${state.members.size}", style = MaterialTheme.typography.headlineMedium, color = AccentLime)
                    Text("members", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Column {
                    Text("${state.todayCheckIns.size}", style = MaterialTheme.typography.headlineMedium, color = AccentLime)
                    Text("checked in today", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Column {
                    Text("${state.pendingRequests.size}", style = MaterialTheme.typography.headlineMedium, color = AccentLime)
                    Text("waiting", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }

    item {
        GymprCard {
            SectionLabel("Gym QR code")
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QrCodeImage(content = GymQr.encode(gym.id))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Members scan this from Home → Scan QR to check in. Print it and put it at the front desk.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }

    item {
        GymprCard {
            SectionLabel("Join requests")
            Spacer(Modifier.height(8.dp))
            if (state.pendingRequests.isEmpty()) {
                EmptyNote("No requests waiting.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.pendingRequests.forEach { request ->
                        Column {
                            Text(request.member?.name ?: "Member", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                request.plan?.let { "Wants ${it.name} · ${rupees(it.price)}" } ?: "No plan chosen",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GymprButton("Approve", onClick = { viewModel.decide(request, true) })
                                GymprButton("Reject", onClick = { viewModel.decide(request, false) }, secondary = true)
                            }
                        }
                    }
                }
            }
        }
    }

    item {
        GymprCard {
            SectionLabel("Checked in today")
            Spacer(Modifier.height(8.dp))
            if (state.todayCheckIns.isEmpty()) {
                EmptyNote("Nobody yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.todayCheckIns.forEach { record ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(record.member?.name ?: "Member", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(formatTime(record.scannedAt), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }

    item {
        GymprCard {
            SectionLabel("Members")
            Spacer(Modifier.height(8.dp))
            if (state.members.isEmpty()) {
                EmptyNote("No members yet.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.members.forEach { MemberRow(it) }
                }
            }
        }
    }

    item {
        GymprCard {
            SectionLabel("Fee plans")
            Spacer(Modifier.height(8.dp))
            if (state.plans.isEmpty()) {
                EmptyNote("No plans yet — add one so members can choose it when they join.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.plans.forEach { plan ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(plan.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("${rupees(plan.price)} / ${plan.durationDays} days", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            AddPlanForm(onAdd = viewModel::addPlan)
        }
    }
}

@Composable
private fun MemberRow(row: MemberRowDto) {
    val membership = MembershipDto(
        id = row.id, gymId = row.gymId, memberId = row.memberId, planType = row.planType,
        endDate = row.endDate, status = row.status, feeAmount = row.feeAmount
    )
    val fee = feeState(membership)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(row.member?.name ?: "Member", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text("${row.planType} · until ${formatDate(row.endDate)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        StatusChip(fee.label, fee.level.color())
    }
}

@Composable
private fun AddPlanForm(onAdd: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("30") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GymprTextField(name, { name = it }, "Plan name (e.g. Monthly)", Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GymprTextField(price, { price = it }, "Price", Modifier.weight(1f), KeyboardType.Decimal, suffix = "₹")
            GymprTextField(days, { days = it }, "Days", Modifier.weight(1f), KeyboardType.Number)
        }
        GymprButton(
            "Add plan",
            onClick = {
                onAdd(name, price, days)
                name = ""
                price = ""
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ProofDialog(id: String, viewModel: GymsViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val file = remember(id) { java.io.File(context.cacheDir, "review-" + java.util.UUID.randomUUID() + ".mp4") }
    var ready by remember(id) { mutableStateOf(false) }
    var played by remember(id) { mutableStateOf(false) }
    var failed by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        try {
            failed = viewModel.loadVideo(id, file).isFailure
            ready = !failed
            kotlinx.coroutines.awaitCancellation()
        } finally {
            file.delete()
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        GymprCard {
            when {
                failed -> Text("Cannot play this video. Close and retry.", color = TextPrimary)
                !ready -> CircularProgressIndicator(color = AccentLime)
                else -> {
                    androidx.compose.ui.viewinterop.AndroidView(
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        factory = { ctx -> android.widget.VideoView(ctx).apply {
                            setOnErrorListener { _, _, _ -> failed = true; true }
                            setOnCompletionListener { played = true }
                            setVideoPath(file.path)
                            start()
                        } },
                        onRelease = { it.stopPlayback() }
                    )
                    Row {
                        GymprButton("Approve", enabled = played, onClick = { viewModel.review(id, true); close() })
                        GymprButton("Reject", enabled = played, onClick = { viewModel.review(id, false); close() }, secondary = true)
                    }
                }
            }
            GymprButton("Close", onClick = close, secondary = true)
        }
    }
}
