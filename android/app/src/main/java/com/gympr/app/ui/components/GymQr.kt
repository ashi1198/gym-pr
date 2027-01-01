package com.gympr.app.ui.components

/**
 * What a gym's check-in QR code contains. The gym's owner shows it (Gyms ->
 * Manage); members scan it from Home. The prefix means a random QR code from
 * somewhere else is recognised and refused instead of being treated as a gym id.
 *
 * The static code identifies a gym. It cannot establish physical presence.
 * The backend still requires an active membership.
 */
object GymQr {
    private const val PREFIX = "gympr://checkin/"

    fun encode(gymId: String): String = PREFIX + gymId

    /** The gym id inside a scanned code, or null if it isn't a gympr gym QR. */
    fun decode(raw: String?): String? {
        val text = raw?.trim() ?: return null
        if (!text.startsWith(PREFIX)) return null
        return text.removePrefix(PREFIX).takeIf { it.matches(Regex("[A-Za-z0-9_-]{1,100}")) }
    }
}
