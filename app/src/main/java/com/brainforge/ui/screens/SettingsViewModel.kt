package com.brainforge.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.ThemeMode
import com.brainforge.data.UiSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repo: BrainForgeRepository
) : ViewModel() {

    val settings: StateFlow<UiSettings> = repo.observeSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiSettings()
        )

    fun setDailyMinutes(minutes: Int) {
        val value = minutes.coerceIn(1, 60)
        viewModelScope.launch { repo.updateSettings { it.copy(dailyMinutes = value) } }
    }

    fun setWeeklyGoal(days: Int) {
        val value = days.coerceIn(1, 7)
        viewModelScope.launch { repo.updateSettings { it.copy(weeklyGoalDays = value) } }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        viewModelScope.launch {
            repo.updateSettings { it.copy(reminderHour = h, reminderMinute = m) }
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.updateSettings { it.copy(remindersEnabled = enabled) } }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.updateSettings { it.copy(themeMode = mode) } }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { repo.updateSettings { it.copy(haptics = enabled) } }
    }

    fun setSound(enabled: Boolean) {
        viewModelScope.launch { repo.updateSettings { it.copy(sound = enabled) } }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { repo.updateSettings { it.copy(reduceMotion = enabled) } }
    }

    fun markOnboardingDone() {
        viewModelScope.launch { repo.updateSettings { it.copy(onboardingDone = true) } }
    }

    /** Applies the finished onboarding choices in one write and marks onboarding done. */
    fun applyOnboarding(finished: UiSettings) {
        viewModelScope.launch {
            repo.updateSettings { finished.copy(onboardingDone = true) }
        }
    }

    suspend fun exportJson(): String = repo.exportJson()

    suspend fun importJson(json: String): Result<Int> = repo.importJson(json)

    companion object {
        fun factory(repo: BrainForgeRepository): ViewModelProvider.Factory =
            settingsFactory(repo)
    }
}

fun settingsFactory(repo: BrainForgeRepository): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                return SettingsViewModel(repo) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
