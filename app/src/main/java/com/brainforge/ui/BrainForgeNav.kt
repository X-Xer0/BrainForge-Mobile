package com.brainforge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.DailyRotation
import com.brainforge.domain.engines.GoalMath
import com.brainforge.domain.model.ExerciseId
import com.brainforge.ui.screens.HonestScreen
import com.brainforge.ui.screens.OnboardingScreen
import com.brainforge.ui.screens.ProgressScreen
import com.brainforge.ui.screens.ProgressViewModel
import com.brainforge.ui.screens.SettingsScreen
import com.brainforge.ui.screens.exercises.ExerciseSessionRoute
import kotlinx.coroutines.flow.first
import com.brainforge.ui.screens.SettingsViewModel
import com.brainforge.ui.screens.SummaryScreen
import com.brainforge.ui.screens.TodayScreen
import com.brainforge.ui.screens.TodayViewModel
import com.brainforge.ui.screens.progressFactory
import com.brainforge.ui.screens.settingsFactory
import com.brainforge.ui.screens.todayFactory
import java.time.LocalDate
import kotlinx.coroutines.launch

private object Routes {
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val HONEST = "honest"
    const val SESSION = "session/{exerciseId}"
    const val SUMMARY = "summary/{sessionId}"

    fun session(exercise: ExerciseId): String = "session/${exercise.name}"
    fun summary(sessionId: Long): String = "summary/$sessionId"
}

private val TabRoutes = setOf(Routes.TODAY, Routes.PROGRESS, Routes.SETTINGS)

/**
 * Root navigation. The parent (MainActivity) owns the theme and passes the
 * repository; this host picks the start destination from the persisted
 * onboarding flag once settings have loaded.
 */
@Composable
fun BrainForgeNav(
    repository: BrainForgeRepository,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf<UiSettings?>(null) }
    LaunchedEffect(repository) {
        repository.observeSettings().collect { settings = it }
    }

    val currentSettings = settings
    if (currentSettings == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.semantics { contentDescription = "Loading BrainForge" }
            )
        }
        return
    }

    // Captured once, when settings first load: flipping onboardingDone later
    // must not rebuild the graph under the user.
    val startDestination = remember {
        if (currentSettings.onboardingDone) Routes.TODAY else Routes.ONBOARDING
    }

    // Kind recovery: if yesterday was missed and a weekly freeze remains,
    // cover it automatically (max 2/week, GoalMath semantics). Never burns
    // freezes for days before the user ever opened the app beyond yesterday.
    LaunchedEffect(Unit) {
        runCatching {
            val today = LocalDate.now().toEpochDay()
            val monday = GoalMath.weekStart(today)
            val yesterday = today - 1
            if (yesterday >= monday) {
                val logs = repository.observeDailyLogs().first()
                val yLog = logs.firstOrNull { it.dateEpochDay == yesterday }
                val freezesUsed = logs.count {
                    it.dateEpochDay in monday..today && it.freezeUsed
                }
                if ((yLog == null || (!yLog.completed && !yLog.freezeUsed)) && freezesUsed < 2) {
                    repository.markDay(yesterday, completed = false, freezeUsed = true)
                }
            }
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.TODAY) {
                saveState = true
                inclusive = false
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun goToday() {
        navController.navigate(Routes.TODAY) {
            popUpTo(Routes.TODAY) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute in TabRoutes) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.TODAY,
                        onClick = { navigateTab(Routes.TODAY) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Today"
                            )
                        },
                        label = { Text(text = "Today") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROGRESS,
                        onClick = { navigateTab(Routes.PROGRESS) },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = "Progress"
                            )
                        },
                        label = { Text(text = "Progress") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = { navigateTab(Routes.SETTINGS) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings"
                            )
                        },
                        label = { Text(text = "Settings") }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        initial = currentSettings,
                        onFinish = { finished ->
                            scope.launch {
                                runCatching {
                                    repository.updateSettings {
                                        finished.copy(onboardingDone = true)
                                    }
                                }
                                navController.navigate(Routes.TODAY) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    )
                }

                composable(Routes.TODAY) {
                    val todayViewModel: TodayViewModel =
                        viewModel(factory = todayFactory(repository))
                    val todayState by todayViewModel.uiState
                        .collectAsStateWithLifecycle()
                    TodayScreen(
                        state = todayState,
                        onStartSession = { exercise ->
                            navController.navigate(Routes.session(exercise))
                        },
                        onOpenRetrieval = {
                            navController.navigate(Routes.session(ExerciseId.RETRIEVAL))
                        },
                        onOpenProgress = { navigateTab(Routes.PROGRESS) },
                        onOpenSettings = { navigateTab(Routes.SETTINGS) },
                        onOpenHonest = { navController.navigate(Routes.HONEST) }
                    )
                }

                composable(Routes.PROGRESS) {
                    val progressViewModel: ProgressViewModel =
                        viewModel(factory = progressFactory(repository))
                    val progressState by progressViewModel.uiState
                        .collectAsStateWithLifecycle()
                    ProgressScreen(state = progressState)
                }

                composable(Routes.SETTINGS) {
                    val settingsViewModel: SettingsViewModel =
                        viewModel(factory = settingsFactory(repository))
                    // Root settings are already loaded (no default-value flash);
                    // the VM writes through the same repository flow.
                    SettingsScreen(
                        settings = currentSettings,
                        onDailyMinutes = settingsViewModel::setDailyMinutes,
                        onWeeklyGoal = settingsViewModel::setWeeklyGoal,
                        onReminderTime = settingsViewModel::setReminderTime,
                        onRemindersToggle = settingsViewModel::setRemindersEnabled,
                        onThemeMode = settingsViewModel::setThemeMode,
                        onHaptics = settingsViewModel::setHaptics,
                        onSound = settingsViewModel::setSound,
                        onReduceMotion = settingsViewModel::setReduceMotion,
                        onExport = { settingsViewModel.exportJson() },
                        onImport = { json -> settingsViewModel.importJson(json) },
                        onShowHonest = { navController.navigate(Routes.HONEST) }
                    )
                }

                composable(Routes.HONEST) {
                    HonestScreen(
                        onBack = {
                            if (!navController.popBackStack()) goToday()
                        }
                    )
                }

                composable(
                    route = Routes.SESSION,
                    arguments = listOf(
                        navArgument("exerciseId") {
                            type = NavType.StringType
                            nullable = true
                        }
                    )
                ) { entry ->
                    val exerciseName = entry.arguments?.getString("exerciseId")
                    val exercise = ExerciseId.entries.firstOrNull { it.name == exerciseName }
                        ?: ExerciseId.MATH
                    ExerciseSessionRoute(
                        exerciseId = exercise,
                        repository = repository,
                        settings = currentSettings,
                        onFinished = { sessionId ->
                            navController.navigate(Routes.summary(sessionId)) {
                                popUpTo(Routes.SESSION) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                        onQuit = {
                            if (!navController.popBackStack()) goToday()
                        }
                    )
                }

                composable(
                    route = Routes.SUMMARY,
                    arguments = listOf(
                        navArgument("sessionId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val sessionId = entry.arguments?.getLong("sessionId") ?: -1L
                    val sessions by repository.observeSessions()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val record = if (sessionId == -1L) {
                        null
                    } else {
                        sessions.firstOrNull { it.id == sessionId }
                    }
                    val tomorrowDrills = DailyRotation.drillsFor(
                        LocalDate.now().plusDays(1).toEpochDay()
                    )
                    SummaryScreen(
                        record = record,
                        tomorrowDrills = tomorrowDrills,
                        onDone = { goToday() },
                        onOpenProgress = { navigateTab(Routes.PROGRESS) }
                    )
                }
            }
        }
    }
}
