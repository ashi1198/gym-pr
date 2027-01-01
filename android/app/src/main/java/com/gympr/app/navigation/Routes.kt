package com.gympr.app.navigation

/**
 * Centralizing route names here (rather than scattering string literals
 * across composables) means a typo shows up as a compile error at the
 * call site instead of a silent runtime navigation failure.
 */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"

    // The five bottom-navigation tabs
    const val HOME = "home"
    const val PROGRESS = "progress"
    const val GYMS = "gyms"
    const val TRAIN = "train"
    const val SETTINGS = "settings"

    // Screens opened from the tabs
    const val RECORD_PR = "record_pr"
    const val REMINDERS = "reminders"
    const val DIET = "diet"
    const val GYM_DETAIL = "gym/{gymId}"

    fun gymDetail(gymId: String) = "gym/$gymId"

    val TAB_ROUTES = listOf(HOME, PROGRESS, GYMS, TRAIN, SETTINGS)
}
