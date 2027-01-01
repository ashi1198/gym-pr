package com.gympr.app.navigation

import android.app.NotificationManager
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.LocalStore
import com.gympr.app.data.TokenStore
import com.gympr.app.network.ApiService
import com.gympr.app.network.RetrofitClient
import com.gympr.app.reminders.ReminderScheduler
import com.gympr.app.ui.GymprViewModelFactory
import com.gympr.app.ui.screens.diet.DietScreen
import com.gympr.app.ui.screens.diet.DietViewModel
import com.gympr.app.ui.screens.gyms.GymDetailScreen
import com.gympr.app.ui.screens.gyms.GymDetailViewModel
import com.gympr.app.ui.screens.gyms.GymsScreen
import com.gympr.app.ui.screens.gyms.GymsViewModel
import com.gympr.app.ui.screens.home.HomeScreen
import com.gympr.app.ui.screens.home.HomeViewModel
import com.gympr.app.ui.screens.login.LoginScreen
import com.gympr.app.ui.screens.login.LoginViewModel
import com.gympr.app.ui.screens.progress.ProgressScreen
import com.gympr.app.ui.screens.progress.ProgressViewModel
import com.gympr.app.ui.screens.recordpr.RecordPrScreen
import com.gympr.app.ui.screens.recordpr.RecordPrViewModel
import com.gympr.app.ui.screens.register.RegisterScreen
import com.gympr.app.ui.screens.register.RegisterViewModel
import com.gympr.app.ui.screens.settings.SettingsScreen
import com.gympr.app.ui.screens.train.TrainScreen
import com.gympr.app.ui.screens.train.TrainViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun GymprNavGraph(api: ApiService = RetrofitClient.api) {
    val context = LocalContext.current.applicationContext
    val repository = remember(api) { GymprRepository(api) }
    val coroutineScope = rememberCoroutineScope()
    val authToken by TokenStore.handle.collectAsState()
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        TokenStore.restore(context)
        ready = true
    }
    if (!ready) return
    val token = authToken
    val user = token?.let(TokenStore::user)
    LaunchedEffect(token) {
        if (user == null) context.getSystemService(NotificationManager::class.java).cancelAll()
        if (user != null) {
            val reminders = LocalStore(context, user.id).reminders.first()
            ReminderScheduler.scheduleAll(context, reminders, user.id)
        }
    }
    // A new controller also discards saved tab stacks from the previous account.
    key(token) {
        SessionNavigation(repository, token, user?.name.orEmpty(), user?.role.orEmpty()) {
            if (token != null) coroutineScope.launch { repository.logout(token) }
        }
    }
}

@Composable
private fun SessionNavigation(
    repository: GymprRepository,
    authToken: String?,
    userName: String,
    userRole: String,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    // Tabs switch without piling up on the back stack; everything else is a normal push.
    val navigateTo: (String) -> Unit = { route ->
        if (route == Routes.HOME) {
            navController.popBackStack(Routes.HOME, inclusive = false)
        } else if (route in Routes.TAB_ROUTES) {
            val saveTab = navController.currentDestination?.route in Routes.TAB_ROUTES
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = saveTab }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    NavHost(
        navController = navController,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        startDestination = if (authToken != null) Routes.HOME else Routes.LOGIN
    ) {

        composable(Routes.LOGIN) {
            val viewModel: LoginViewModel = viewModel(factory = GymprViewModelFactory(repository))
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { navController.navigate(Routes.REGISTER) }
            )
        }

        composable(Routes.REGISTER) {
            val viewModel: RegisterViewModel = viewModel(factory = GymprViewModelFactory(repository))
            RegisterScreen(
                viewModel = viewModel,
                onBackToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.HOME) {
            val token = authToken ?: return@composable
            val viewModel: HomeViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            HomeScreen(viewModel = viewModel, currentUserName = userName, onNavigate = navigateTo)
        }

        composable(Routes.PROGRESS) {
            val token = authToken ?: return@composable
            val viewModel: ProgressViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            ProgressScreen(viewModel = viewModel, onNavigate = navigateTo)
        }

        composable(Routes.GYMS) {
            val token = authToken ?: return@composable
            val viewModel: GymsViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            GymsScreen(
                userName = userName,
                viewModel = viewModel,
                onOpenGym = { gymId -> navController.navigate(Routes.gymDetail(gymId)) },
                onNavigate = navigateTo
            )
        }

        composable(
            route = Routes.GYM_DETAIL,
            arguments = listOf(navArgument("gymId") { type = NavType.StringType })
        ) { backStackEntry ->
            val token = authToken ?: return@composable
            val gymId = backStackEntry.arguments?.getString("gymId") ?: return@composable
            val viewModel: GymDetailViewModel =
                viewModel(factory = GymprViewModelFactory(repository, token, gymId = gymId))
            GymDetailScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        listOf(Routes.TRAIN, Routes.REMINDERS).forEach { route ->
            composable(route) {
                val token = authToken ?: return@composable
                val viewModel: TrainViewModel =
                    viewModel(factory = GymprViewModelFactory(repository, token, context = context))
                TrainScreen(viewModel, navigateTo, reminders = route == Routes.REMINDERS)
            }
        }

        composable(Routes.RECORD_PR) {
            val token = authToken ?: return@composable
            val viewModel: RecordPrViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            RecordPrScreen(
                viewModel = viewModel,
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
                onFindGym = { navigateTo(Routes.GYMS) }
            )
        }

        composable(Routes.DIET) {
            val token = authToken ?: return@composable
            val viewModel: DietViewModel =
                viewModel(factory = GymprViewModelFactory(repository, token, context = context))
            DietScreen(viewModel = viewModel, onNavigate = navigateTo)
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onLogout = onLogout,
                onNavigate = navigateTo,
                userName = userName,
                userRole = userRole
            )
        }
    }
}
