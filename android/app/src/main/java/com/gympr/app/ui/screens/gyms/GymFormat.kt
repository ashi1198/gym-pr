package com.gympr.app.ui.screens.gyms

import androidx.compose.ui.graphics.Color
import com.gympr.app.network.MembershipDto
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class FeeLevel { OK, DUE_SOON, EXPIRED }

/** What a membership looks like to the member right now. */
data class FeeState(val level: FeeLevel, val label: String, val canCheckIn: Boolean)

val FeeOkColor = Color(0xFF5BE3A5)
val FeeSoonColor = Color(0xFFFFC857)
val FeeExpiredColor = Color(0xFFFF6B6B)

fun FeeLevel.color(): Color = when (this) {
    FeeLevel.OK -> FeeOkColor
    FeeLevel.DUE_SOON -> FeeSoonColor
    FeeLevel.EXPIRED -> FeeExpiredColor
}

fun feeState(membership: MembershipDto, now: Instant = Instant.now()): FeeState {
    if (membership.status != "active") return FeeState(FeeLevel.EXPIRED, "Inactive", false)
    if (membership.startDate?.let { runCatching { Instant.parse(it).isAfter(now) }.getOrDefault(true) } == true) {
        return FeeState(FeeLevel.EXPIRED, "Not started", false)
    }
    val end = membership.endDate?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?: return FeeState(FeeLevel.OK, "Active", true)
    if (!end.isAfter(now)) return FeeState(FeeLevel.EXPIRED, "Expired — pay to renew", false)

    val days = ChronoUnit.DAYS.between(now, end)
    return when {
        days <= 0 -> FeeState(FeeLevel.DUE_SOON, "Fee due today", true)
        days <= 7 -> FeeState(FeeLevel.DUE_SOON, "Fee due in $days ${if (days == 1L) "day" else "days"}", true)
        else -> FeeState(FeeLevel.OK, "Active · $days days left", true)
    }
}

/** 1200.0 -> "₹1,200" */
fun rupees(amount: Double): String {
    val whole = amount.toLong()
    return if (amount == whole.toDouble()) "₹%,d".format(whole) else "₹%,.2f".format(amount)
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy").withZone(ZoneId.systemDefault())
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())

fun formatDate(iso: String?): String =
    iso?.let { runCatching { dateFormat.format(Instant.parse(it)) }.getOrNull() } ?: "—"

fun formatTime(iso: String?): String =
    iso?.let { runCatching { timeFormat.format(Instant.parse(it)) }.getOrNull() } ?: "—"
