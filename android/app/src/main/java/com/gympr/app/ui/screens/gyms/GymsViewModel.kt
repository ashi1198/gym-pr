package com.gympr.app.ui.screens.gyms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.AttendanceDto
import com.gympr.app.network.GymDto
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.MemberRowDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.network.PlanDto
import com.gympr.app.network.ProofSummary
import com.gympr.app.network.friendlyMessage
import java.io.File
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GymsTab { MY_GYM, FIND, MANAGE }

data class GymsUiState(
    val loading: Boolean = true,
    val role: String = "MEMBER",
    val tab: GymsTab = GymsTab.MY_GYM,

    // member side
    val memberships: List<MembershipDto> = emptyList(),
    val myRequests: List<JoinRequestDto> = emptyList(),
    val visitsThisMonth: Map<String, Int> = emptyMap(),
    val busyGymId: String? = null,

    // find gyms
    val query: String = "",
    val nextCursor: String? = null,
    val results: List<GymDto> = emptyList(),
    val searching: Boolean = false,

    // owner side
    val ownedGyms: List<GymDto> = emptyList(),
    val selectedGymId: String? = null,
    val pendingRequests: List<JoinRequestDto> = emptyList(),
    val members: List<MemberRowDto> = emptyList(),
    val todayCheckIns: List<AttendanceDto> = emptyList(),
    val proofs: List<ProofSummary> = emptyList(),
    val plans: List<PlanDto> = emptyList(),


    val message: String? = null
) {
    val isOwner: Boolean get() = role == "OWNER"
}

/**
 * Everything gym-related in one place:
 *  - members: their membership(s), check in, pay fees, find & request to join gyms
 *  - owners: approve join requests, see members and today's check-ins, manage fee plans
 */
class GymsViewModel(
    private val repository: GymprRepository,
    private val token: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(GymsUiState())
    val uiState: StateFlow<GymsUiState> = _uiState

    private var initialised = false
    private var searchJob: Job? = null

    private var refreshJob: Job? = null

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val me = TokenStore.user(token)
            val role = me?.role ?: _uiState.value.role
            _uiState.update {
                it.copy(
                    role = role,
                    // Pick the starting tab once; afterwards keep whatever the user chose.
                    tab = if (initialised) it.tab else if (role == "OWNER") GymsTab.MANAGE else GymsTab.MY_GYM
                )
            }
            initialised = true

            if (role == "OWNER") loadOwner() else loadMember()
            if (_uiState.value.tab == GymsTab.FIND) onQueryChange(_uiState.value.query)
            _uiState.update { it.copy(loading = false) }
        }
    }

    // ---- loading ----

    private suspend fun loadMember() = coroutineScope {
        val membershipsCall = async { repository.getMyMemberships(token) }
        val requestsCall = async { repository.getMyJoinRequests(token) }
        val attendanceCall = async { repository.getMyAttendance(token) }

        val memberships = membershipsCall.await().getOrNull() ?: _uiState.value.memberships
        val months = memberships.associate { membership ->
            val zone = runCatching { ZoneId.of(membership.gym?.timeZone ?: "UTC") }.getOrDefault(ZoneId.of("UTC"))
            membership.gymId to YearMonth.now(zone).toString()
        }
        val visits = attendanceCall.await().getOrNull().orEmpty()
            .filter { (it.localDay ?: it.scannedAt).take(7) == months[it.gymId] }
            .groupingBy { it.gymId }
            .eachCount()

        _uiState.update {
            it.copy(
                memberships = memberships,
                myRequests = requestsCall.await().getOrNull() ?: it.myRequests,
                visitsThisMonth = visits
            )
        }
    }

    private suspend fun loadOwner() {
        val gyms = repository.getMyGyms(token).getOrNull().orEmpty()
        val current = _uiState.value.selectedGymId
        val selected = gyms.firstOrNull { it.id == current }?.id ?: gyms.firstOrNull()?.id
        _uiState.update { it.copy(ownedGyms = gyms, selectedGymId = selected) }
        if (selected != null) loadOwnerData(selected)
    }

    private suspend fun loadOwnerData(gymId: String) = coroutineScope {
        val requestsCall = async { repository.getGymJoinRequests(token, gymId) }
        val membersCall = async { repository.getGymMembers(token, gymId) }
        val attendanceCall = async { repository.getGymAttendance(token, gymId) }
        val gymCall = async { repository.getGym(gymId) }
        val proofs = async { repository.proofQueue(token, gymId) }
        val requests = requestsCall.await().getOrNull()
        val members = membersCall.await().getOrNull()
        val attendance = attendanceCall.await().getOrNull()
        val plans = gymCall.await().getOrNull()?.plans
        val queue = proofs.await()
        if (_uiState.value.selectedGymId != gymId) return@coroutineScope

        _uiState.update {
            it.copy(
                pendingRequests = requests.orEmpty(), members = members.orEmpty(),
                todayCheckIns = attendance.orEmpty(), plans = plans.orEmpty(),
                proofs = queue.getOrNull().orEmpty(),
                message = queue.exceptionOrNull()?.friendlyMessage("Cannot load video reviews") ?: it.message
            )
        }
    }

    // ---- UI actions ----

    fun setTab(tab: GymsTab) {
        _uiState.update { it.copy(tab = tab) }
        if (tab == GymsTab.FIND) onQueryChange(_uiState.value.query)
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query, searching = true, nextCursor = null, results = emptyList()) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350) // wait for a pause in typing before hitting the server
            runSearch(query)
        }
    }

    fun moreGyms() {
        val state = _uiState.value
        val cursor = state.nextCursor ?: return
        if (!state.searching) searchJob = viewModelScope.launch { runSearch(state.query, cursor) }
    }

    private suspend fun runSearch(query: String, after: String? = null) {
        _uiState.update { it.copy(searching = true) }
        repository.searchGyms(query, after)
            .onSuccess { page -> _uiState.update {
                it.copy(results = if (after == null) page.gyms else it.results + page.gyms,
                    nextCursor = page.next, searching = false)
            } }
            .onFailure { error ->
                _uiState.update {
                    it.copy(searching = false, message = error.friendlyMessage("Couldn't search gyms"))
                }
            }
    }

    // ---- member actions ----

    /** Direct check-in uses the same server membership and local-day checks as a scan. */
    fun checkIn(gymId: String) {
        if (_uiState.value.busyGymId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyGymId = gymId) }
            repository.checkIn(token, gymId)
                .onSuccess { record ->
                    val text = if (record.alreadyCheckedIn) "You're already checked in today" else "Checked in — nice work!"
                    _uiState.update { it.copy(message = text) }
                    if (_uiState.value.isOwner) {
                        _uiState.value.selectedGymId?.let { loadOwnerData(it) }
                    } else {
                        loadMember()
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't check in")) }
                }
            _uiState.update { it.copy(busyGymId = null) }
        }
    }

    suspend fun loadVideo(id: String, target: File) = repository.proofVideo(token, id, target)

    fun review(id: String, approve: Boolean) {
        viewModelScope.launch {
            repository.review(token, id, approve)
                .onSuccess { _uiState.value.selectedGymId?.let { loadOwnerData(it) } }
                .onFailure { error -> _uiState.update { it.copy(message = error.friendlyMessage("Review failed")) } }
        }
    }

    // ---- owner actions ----

    fun selectOwnedGym(gymId: String) {
        _uiState.update { it.copy(selectedGymId = gymId, proofs = emptyList(), members = emptyList(),
            plans = emptyList(), pendingRequests = emptyList(), todayCheckIns = emptyList()) }
        viewModelScope.launch { loadOwnerData(gymId) }
    }

    fun decide(request: JoinRequestDto, approve: Boolean) {
        viewModelScope.launch {
            repository.decideJoinRequest(token, request.id, approve)
                .onSuccess {
                    val who = request.member?.name ?: "Member"
                    _uiState.update { it.copy(message = if (approve) "$who approved" else "$who rejected") }
                    _uiState.value.selectedGymId?.let { loadOwnerData(it) }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't update the request")) }
                }
        }
    }

    fun addPlan(name: String, priceText: String, daysText: String) {
        val gymId = _uiState.value.selectedGymId ?: return
        val price = priceText.toDoubleOrNull()
        val days = daysText.toIntOrNull() ?: 30
        if (name.isBlank() || price == null || !price.isFinite() || price < 0 || days <= 0) {
            _uiState.update { it.copy(message = "Enter a plan name, a price and a number of days") }
            return
        }
        viewModelScope.launch {
            repository.createPlan(token, gymId, name.trim(), price, days)
                .onSuccess {
                    _uiState.update { it.copy(message = "Plan added") }
                    loadOwnerData(gymId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(message = error.friendlyMessage("Couldn't add the plan")) }
                }
        }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
