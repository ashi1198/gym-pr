package com.gympr.app.ui.screens.gyms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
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
import com.gympr.app.ui.components.*
import com.gympr.app.ui.theme.*

@Composable
fun GymsScreen(
    userName: String,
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
                .padding(horizontal = Gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                if (state.isOwner) Masthead(userName, onNavigate, owner = true, greeting = true)
                else Masthead("Gyms", onNavigate)
            }
            item {
                val main = if (state.isOwner) GymsTab.MANAGE else GymsTab.MY_GYM
                Tabs(listOf(if (state.isOwner) "Manage" else "My gym", "Find gyms"),
                    if (state.tab == GymsTab.FIND) 1 else 0) { viewModel.setTab(if (it == 0) main else GymsTab.FIND) }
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
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "View gym", onClick = onOpen).heightIn(min = Target),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(membership.gym?.name ?: "Your gym", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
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
            Text("Contact your gym for fee payments.", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
        item { EmptyNote("There’s no gym linked to your owner account yet.") }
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
        Column {
            Text(gym.name, style = type(21, 500))
            gym.address?.let { Text(it, style = type(14), color = TextSecondary) }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val metrics = listOf(Triple(Icons.Outlined.People, state.members.size, "Members"),
                    Triple(Icons.Outlined.PersonAdd, state.pendingRequests.size, "Requests"),
                    Triple(Icons.Outlined.EventAvailable, state.todayCheckIns.size, "In today"))
                metrics.forEach { (icon, value, label) ->
                    Column(Modifier.weight(1f)) {
                        Icon(icon, null, Modifier.size(22.dp), tint = TextSecondary)
                        Spacer(Modifier.height(8.dp))
                        Metric(value.toString(), label, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
    item(key = "tools-${gym.id}") {
        var tool by rememberSaveable { mutableStateOf("") }
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OwnerTool("Gym QR code", Icons.Outlined.QrCode, AccentLime, tool == "qr",
                    Modifier.weight(1f)) { tool = if (tool == "qr") "" else "qr" }
                OwnerTool("Fee plans", Icons.Outlined.Layers, Ivory, tool == "plans",
                    Modifier.weight(1f)) { tool = if (tool == "plans") "" else "plans" }
            }
            if (tool == "qr") {
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    QrCodeImage(content = GymQr.encode(gym.id))
                }
                Spacer(Modifier.height(12.dp))
                Text("Members can use Scan QR on Home to check in.", style = type(14), color = TextSecondary)
            }
            if (tool == "plans") {
                Spacer(Modifier.height(16.dp))
                if (state.plans.isEmpty()) {
                    EmptyNote("No plans yet — add one so members can choose it when they join.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.plans.forEach { plan ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(plan.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("${rupees(plan.price)} / ${plan.durationDays} ${if (plan.durationDays == 1) "day" else "days"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                AddPlanForm(onAdd = viewModel::addPlan)
            }
        }
    }

    item {
        Disclosure("Join requests", initiallyOpen = state.pendingRequests.isNotEmpty()) {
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
        Disclosure("Checked in today") {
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
        Disclosure("Members") {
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

}

@Composable
private fun OwnerTool(title: String, icon: ImageVector, color: Color, open: Boolean,
    modifier: Modifier, toggle: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(color).clickable(role = Role.Button, onClick = toggle)
        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Ink)
            Spacer(Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Ink)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = type(17, 500), color = Ink)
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
