package com.gympr.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.LocalStore
import com.gympr.app.data.TokenStore
import com.gympr.app.ui.screens.diet.DietViewModel
import com.gympr.app.ui.screens.gyms.GymDetailViewModel
import com.gympr.app.ui.screens.gyms.GymsViewModel
import com.gympr.app.ui.screens.home.HomeViewModel
import com.gympr.app.ui.screens.login.LoginViewModel
import com.gympr.app.ui.screens.progress.ProgressViewModel
import com.gympr.app.ui.screens.recordpr.RecordPrViewModel
import com.gympr.app.ui.screens.register.RegisterViewModel
import com.gympr.app.ui.screens.train.TrainViewModel

/**
 * Manual DI for now — no Hilt/Dagger wired up yet. This factory is the one
 * place that knows how to construct each ViewModel; swapping to Hilt later
 * means deleting this file and adding @HiltViewModel annotations instead,
 * without touching the ViewModels' actual logic.
 *
 * Optional inputs: `token` for anything behind login, `gymId` for the gym
 * detail screen, `context` for the Train tab (on-phone storage + alarms).
 */
class GymprViewModelFactory(
    private val repository: GymprRepository,
    private val token: String? = null,
    private val gymId: String? = null,
    private val context: Context? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when (modelClass) {
            LoginViewModel::class.java -> LoginViewModel(repository) as T
            RegisterViewModel::class.java -> RegisterViewModel(repository) as T
            HomeViewModel::class.java -> HomeViewModel(repository, requireToken()) as T
            RecordPrViewModel::class.java -> RecordPrViewModel(repository, requireToken()) as T
            ProgressViewModel::class.java -> ProgressViewModel(repository, requireToken()) as T
            GymsViewModel::class.java -> GymsViewModel(repository, requireToken()) as T
            GymDetailViewModel::class.java ->
                GymDetailViewModel(repository, requireToken(), gymId ?: error("gymId required")) as T
            DietViewModel::class.java -> {
                val appContext = (context ?: error("context required")).applicationContext
                DietViewModel(LocalStore(appContext, checkNotNull(TokenStore.user(requireToken())).id)) as T
            }
            TrainViewModel::class.java -> {
                val appContext = (context ?: error("context required")).applicationContext
                TrainViewModel(LocalStore(appContext, checkNotNull(TokenStore.user(requireToken())).id), appContext) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    private fun requireToken(): String =
        token ?: error("Token required for this ViewModel but none was provided")
}
