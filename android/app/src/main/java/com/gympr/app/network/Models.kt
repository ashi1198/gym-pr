package com.gympr.app.network

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val role: String = "MEMBER",
    /** Only for role = "OWNER": the gym created together with the account. */
    val gymName: String? = null,
    val gymAddress: String? = null
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto,
    val refreshToken: String,
    val expiresAt: String
)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    val role: String
)

@Serializable
data class ExerciseDto(
    val id: String,
    val name: String,
    val category: String? = null,
    val unit: String // "REPS", "TIME_SECONDS", or "WEIGHT_KG"
)

@Serializable
data class LeaderboardEntryDto(
    val id: String,
    val memberId: String,
    val value: Double,
    val videoUrl: String,
    val member: UserSummaryDto,
    val gym: GymBriefDto? = null
)

@Serializable
data class UserSummaryDto(
    val id: String,
    val name: String,
    val profilePhotoUrl: String? = null
)

@Serializable
data class CreatePrRequest(
    val exerciseId: String,
    /** Leave null to record the PR on its own; set it to also count on that gym's leaderboard. */
    val gymId: String? = null,
    val value: Double,
    val proofId: String? = null
)

// ---------------------------------------------------------------------------
// Gyms, plans, memberships, requests
// ---------------------------------------------------------------------------

@Serializable
data class GymBriefDto(val id: String, val name: String)

@Serializable
data class TopPrDto(val exerciseName: String, val unit: String, val value: Double)

@Serializable
data class PlanDto(
    val id: String,
    val gymId: String,
    val name: String,
    val price: Double,
    val durationDays: Int = 30,
    val perks: String? = null
)

@Serializable
data class GymDto(
    val id: String,
    val name: String,
    val address: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val avgRating: Double = 0.0,
    val timeZone: String = "UTC",
    val memberCount: Int = 0,
    val topPr: TopPrDto? = null,
    val distanceKm: Double? = null,
    val plans: List<PlanDto> = emptyList()
)

@Serializable
data class MembershipDto(
    val id: String,
    val gymId: String,
    val memberId: String,
    val planType: String,
    val startDate: String? = null,
    val endDate: String? = null,
    val status: String = "active",
    val feeAmount: Double = 0.0,
    val gym: GymDto? = null
)

/** One row of the owner's member list (a membership plus who it belongs to). */
@Serializable
data class MemberRowDto(
    val id: String,
    val gymId: String,
    val memberId: String,
    val planType: String,
    val endDate: String? = null,
    val status: String = "active",
    val feeAmount: Double = 0.0,
    val member: UserSummaryDto? = null
)

@Serializable
data class JoinRequestDto(
    val id: String,
    val gymId: String,
    val memberId: String,
    val planId: String? = null,
    val status: String,
    val createdAt: String? = null,
    val gym: GymDto? = null,
    val plan: PlanDto? = null,
    val member: UserSummaryDto? = null
)

@Serializable
data class CreateJoinRequest(val gymId: String, val planId: String? = null)

@Serializable
data class CreatePlanRequest(
    val gymId: String,
    val name: String,
    val price: Double,
    val durationDays: Int = 30
)

// ---------------------------------------------------------------------------
// Attendance & payments
// ---------------------------------------------------------------------------

@Serializable
data class CheckInRequest(val gymId: String)

@Serializable
data class AttendanceDto(
    val id: String,
    val gymId: String,
    val memberId: String? = null,
    val scannedAt: String,
    val localDay: String? = null,
    val alreadyCheckedIn: Boolean = false,
    val member: UserSummaryDto? = null
)

@Serializable
data class UploadDto(val id: String)
@Serializable
data class ProofSummary(val id: String, val exercise: String, val value: Double)
@Serializable
data class ReviewDecision(val status: String)

// ---------------------------------------------------------------------------
// PR history & progress (points, leagues, achievements)
// ---------------------------------------------------------------------------

/** A single logged PR. Used for history and as the response to "record a PR". */
@Serializable
data class PrRecordDto(
    val id: String,
    val exerciseId: String,
    val gymId: String? = null,
    val value: Double,
    val evidenceStatus: String = "NONE",
    val recordedAt: String? = null,
    val previousBest: Double? = null,
    val exercise: ExerciseDto? = null,
    val gym: GymBriefDto? = null
)

@Serializable
data class LeagueTierDto(val key: String, val name: String, val min: Int)

@Serializable
data class LeagueDto(
    val key: String,
    val name: String,
    val min: Int = 0,
    val next: LeagueTierDto? = null,
    val progress: Double = 0.0,
    val pointsToNext: Int = 0,
    val ladder: List<LeagueTierDto> = emptyList()
)

@Serializable
data class StreakDto(val current: Int = 0, val longest: Int = 0)

@Serializable
data class ProgressStatsDto(val prCount: Int = 0, val gymDays: Int = 0, val bestRank: Int? = null)

@Serializable
data class AchievementDto(
    val id: String,
    val category: String, // PR | STREAK | BADGE | RANK
    val icon: String,
    val title: String,
    val description: String,
    val target: Double,
    val current: Double,
    val unlocked: Boolean
)

@Serializable
data class ProgressDto(
    val points: Int = 0,
    val league: LeagueDto,
    val streak: StreakDto = StreakDto(),
    val stats: ProgressStatsDto = ProgressStatsDto(),
    val achievements: List<AchievementDto> = emptyList(),
    val unlockedCount: Int = 0,
    val totalAchievements: Int = 0
)
