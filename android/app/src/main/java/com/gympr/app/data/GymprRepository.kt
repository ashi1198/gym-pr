package com.gympr.app.data

import com.gympr.app.network.ApiService
import com.gympr.app.network.AttendanceDto
import com.gympr.app.network.AuthResponse
import com.gympr.app.network.CheckInRequest
import com.gympr.app.network.CreateJoinRequest
import com.gympr.app.network.CreatePlanRequest
import com.gympr.app.network.CreatePrRequest
import com.gympr.app.network.ExerciseDto
import com.gympr.app.network.GymDto
import com.gympr.app.network.JoinRequestDto
import com.gympr.app.network.LeaderboardEntryDto
import com.gympr.app.network.LoginRequest
import com.gympr.app.network.MemberRowDto
import com.gympr.app.network.MembershipDto
import com.gympr.app.network.PlanDto
import com.gympr.app.network.PrRecordDto
import com.gympr.app.network.ProgressDto
import com.gympr.app.network.RegisterRequest
import com.gympr.app.network.UserDto
import okhttp3.MediaType.Companion.toMediaType
import com.gympr.app.network.ReviewDecision
import com.gympr.app.network.ProofSummary
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

/**
 * Single point of contact between ViewModels and the network layer.
 *
 * ViewModels never talk to Retrofit directly — they only know this class's
 * method signatures, and every call returns a Result instead of throwing.
 * That keeps ViewModels testable: hand them a repository built on a fake
 * ApiService and no real network is involved.
 *
 * Every authenticated call resolves the screen session handle
 * here, so no screen or ViewModel has to remember that detail.
 */
class GymprRepository(private val api: ApiService) {

    private suspend inline fun <T> request(handle: String? = null, block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        if (handle != null && error is retrofit2.HttpException && error.code() == 401) TokenStore.invalidate(handle)
        Result.failure(error)
    }

    private suspend fun bearer(token: String) = TokenStore.bearer(token, api)

    suspend fun logout(handle: String) = TokenStore.logout(handle, api)

    // ---- Auth ----
    suspend fun login(email: String, password: String): Result<AuthResponse> = request {
        TokenStore.start(api.login(LoginRequest(email, password)))
    }

    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String = "MEMBER",
        gymName: String? = null,
        gymAddress: String? = null
    ): Result<AuthResponse> = request {
        TokenStore.start(api.register(RegisterRequest(name, email, password, role, gymName, gymAddress)))
    }

    suspend fun getMe(token: String): Result<UserDto> = request(token) { api.me(bearer(token)) }

    // ---- Exercises & PRs ----
    suspend fun getExercises(): Result<List<ExerciseDto>> = request { api.getExercises() }

    suspend fun getLeaderboard(
        token: String,
        exerciseId: String,
        gymId: String? = null
    ): Result<List<LeaderboardEntryDto>> = request(token) {
        api.getLeaderboard(authHeader = bearer(token), exerciseId = exerciseId, gymId = gymId)
    }

    suspend fun createPrRecord(
        token: String,
        exerciseId: String,
        gymId: String?,
        value: Double,
        proofId: String?
    ): Result<PrRecordDto> = request(token) {
        api.createPrRecord(bearer(token), CreatePrRequest(exerciseId, gymId, value, proofId))
    }

    suspend fun uploadPrVideo(token: String, file: File): Result<String> = request(token) {
        api.uploadPrVideo(bearer(token), file.asRequestBody("video/mp4".toMediaType())).id
    }

    suspend fun proofQueue(token: String, gymId: String): Result<List<ProofSummary>> =
        request(token) { api.proofQueue(bearer(token), gymId) }

    suspend fun proofVideo(token: String, id: String, target: File) = request(token) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            api.proofVideo(bearer(token), id).use { body ->
                require(body.contentLength() in 1L..16L * 1024 * 1024)
                target.outputStream().use { body.byteStream().copyTo(it) }
            }
        }
    }

    suspend fun review(token: String, id: String, approve: Boolean) = request(token) {
        api.review(bearer(token), id, ReviewDecision(if (approve) "APPROVED" else "REJECTED"))
    }

    suspend fun getPrHistory(token: String, memberId: String): Result<List<PrRecordDto>> = request(token) {
        api.getPrHistory(bearer(token), memberId)
    }

    // ---- Progress ----
    suspend fun getProgress(token: String): Result<ProgressDto> = request(token) { api.getProgress(bearer(token)) }

    // ---- Gyms ----
    data class GymPage(val gyms: List<GymDto>, val next: String?)

    suspend fun searchGyms(query: String, after: String?): Result<GymPage> = request {
        val response = api.searchGyms(query.trim().ifEmpty { null }, after)
        if (!response.isSuccessful) throw retrofit2.HttpException(response)
        GymPage(checkNotNull(response.body()), response.headers()["X-Next-Cursor"])
    }

    suspend fun getGym(id: String): Result<GymDto> = request { api.getGym(id) }

    suspend fun getMyGyms(token: String): Result<List<GymDto>> = request(token) { api.getMyGyms(bearer(token)) }

    suspend fun createPlan(
        token: String,
        gymId: String,
        name: String,
        price: Double,
        durationDays: Int
    ): Result<PlanDto> = request(token) {
        api.createPlan(bearer(token), CreatePlanRequest(gymId, name, price, durationDays))
    }

    // ---- Memberships & join requests ----
    suspend fun getMyMemberships(token: String): Result<List<MembershipDto>> = request(token) {
        api.getMyMemberships(bearer(token))
    }

    suspend fun getGymMembers(token: String, gymId: String): Result<List<MemberRowDto>> = request(token) {
        api.getGymMembers(bearer(token), gymId)
    }

    suspend fun createJoinRequest(token: String, gymId: String, planId: String?): Result<JoinRequestDto> = request(token) {
        api.createJoinRequest(bearer(token), CreateJoinRequest(gymId, planId))
    }

    suspend fun getMyJoinRequests(token: String): Result<List<JoinRequestDto>> = request(token) {
        api.getMyJoinRequests(bearer(token))
    }

    suspend fun getGymJoinRequests(token: String, gymId: String): Result<List<JoinRequestDto>> = request(token) {
        api.getGymJoinRequests(bearer(token), gymId)
    }

    suspend fun decideJoinRequest(token: String, requestId: String, approve: Boolean): Result<JoinRequestDto> =
        request(token) {
            if (approve) api.approveJoinRequest(bearer(token), requestId)
            else api.rejectJoinRequest(bearer(token), requestId)
        }

    // ---- Attendance ----
    suspend fun checkIn(token: String, gymId: String): Result<AttendanceDto> = request(token) {
        api.checkIn(bearer(token), CheckInRequest(gymId))
    }

    suspend fun getMyAttendance(token: String, gymId: String? = null): Result<List<AttendanceDto>> = request(token) {
        api.getMyAttendance(bearer(token), gymId)
    }

    suspend fun getGymAttendance(token: String, gymId: String): Result<List<AttendanceDto>> =
        request(token) { api.getGymAttendance(bearer(token), gymId) }
}
