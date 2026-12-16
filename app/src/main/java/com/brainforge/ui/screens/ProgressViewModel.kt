package com.brainforge.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.GoalMath
import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.GoalStatus
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.mondayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProgressUiState(
    val loading: Boolean = true,
    val settings: UiSettings = UiSettings(),
    val sessionsByExercise: Map<ExerciseId, List<SessionRecord>> = emptyMap(),
    val goalStatus: GoalStatus? = null,
    val logs: List<DailyLog> = emptyList(),
    val weekStartEpochDay: Long = mondayOfWeek(LocalDate.now().toEpochDay()),
    val epochDay: Long = LocalDate.now().toEpochDay()
) {
    fun sessionsFor(exercise: ExerciseId): List<SessionRecord> =
        sessionsByExercise[exercise].orEmpty()
}

class ProgressViewModel(
    private val repo: BrainForgeRepository
) : ViewModel() {

    private val initialEpochDay: Long = LocalDate.now().toEpochDay()

    val uiState: StateFlow<ProgressUiState> = combine(
        repo.observeSettings(),
        repo.observeDailyLogs(),
        repo.observeSessions()
    ) { settings, logs, sessions ->
        val epochDay = LocalDate.now().toEpochDay()
        val sortedSessions = sessions.sortedByDescending { it.startedAtMs }
        ProgressUiState(
            loading = false,
            settings = settings,
            sessionsByExercise = sortedSessions.groupBy { it.exercise },
            goalStatus = GoalMath.compute(logs, epochDay, settings.weeklyGoalDays),
            logs = logs.sortedBy { it.dateEpochDay },
            weekStartEpochDay = mondayOfWeek(epochDay),
            epochDay = epochDay
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProgressUiState(
            loading = true,
            epochDay = initialEpochDay,
            weekStartEpochDay = mondayOfWeek(initialEpochDay)
        )
    )

    companion object {
        fun factory(repo: BrainForgeRepository): ViewModelProvider.Factory =
            progressFactory(repo)
    }
}

fun progressFactory(repo: BrainForgeRepository): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ProgressViewModel::class.java)) {
                return ProgressViewModel(repo) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
