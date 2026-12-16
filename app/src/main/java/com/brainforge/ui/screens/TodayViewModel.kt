package com.brainforge.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.DailyRotation
import com.brainforge.domain.engines.GoalMath
import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.GoalStatus
import com.brainforge.ui.components.mondayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TodayUiState(
    val loading: Boolean = true,
    val settings: UiSettings = UiSettings(),
    val dueCount: Int = 0,
    val drillsToday: List<ExerciseId> = emptyList(),
    val goalStatus: GoalStatus? = null,
    val logs: List<DailyLog> = emptyList(),
    val weekStartEpochDay: Long = mondayOfWeek(LocalDate.now().toEpochDay()),
    val sessionsTodayCount: Int = 0,
    val epochDay: Long = LocalDate.now().toEpochDay()
) {
    val weeklyGoalDays: Int get() = settings.weeklyGoalDays
}

class TodayViewModel(
    private val repo: BrainForgeRepository
) : ViewModel() {

    private val initialEpochDay: Long = LocalDate.now().toEpochDay()

    val uiState: StateFlow<TodayUiState> = combine(
        repo.observeSettings(),
        repo.observeDailyLogs(),
        repo.observeDueSrs(System.currentTimeMillis()),
        repo.observeSessions()
    ) { settings, logs, dueItems, sessions ->
        val today = LocalDate.now()
        val epochDay = today.toEpochDay()
        val zone = ZoneId.systemDefault()
        val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        TodayUiState(
            loading = false,
            settings = settings,
            dueCount = dueItems.size,
            drillsToday = DailyRotation.drillsFor(epochDay),
            goalStatus = GoalMath.compute(logs, epochDay, settings.weeklyGoalDays),
            logs = logs.sortedBy { it.dateEpochDay },
            weekStartEpochDay = mondayOfWeek(epochDay),
            sessionsTodayCount = sessions.count { it.startedAtMs in startMs until endMs },
            epochDay = epochDay
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(
            loading = true,
            drillsToday = DailyRotation.drillsFor(initialEpochDay),
            epochDay = initialEpochDay,
            weekStartEpochDay = mondayOfWeek(initialEpochDay)
        )
    )

    companion object {
        fun factory(repo: BrainForgeRepository): ViewModelProvider.Factory =
            todayFactory(repo)
    }
}

fun todayFactory(repo: BrainForgeRepository): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TodayViewModel::class.java)) {
                return TodayViewModel(repo) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
