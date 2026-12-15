package com.brainforge.data

import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.domain.model.SrsItem
import kotlinx.coroutines.flow.Flow

/** Theme preference persisted in DataStore. SYSTEM follows the device. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UiSettings(
    val dailyMinutes: Int = 5,
    val weeklyGoalDays: Int = 5,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val remindersEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val sound: Boolean = true,
    val reduceMotion: Boolean = false,
    val onboardingDone: Boolean = false
)

/** Single persistence facade. Implemented by [BrainForgeRepository]. */
interface BrainForgeRepository {
    fun observeSettings(): Flow<UiSettings>
    suspend fun updateSettings(transform: (UiSettings) -> UiSettings)

    fun observeSessions(): Flow<List<SessionRecord>>
    fun observeSessions(exercise: ExerciseId): Flow<List<SessionRecord>>
    suspend fun saveSession(record: SessionRecord): Long
    suspend fun latestLevel(exercise: ExerciseId): Int

    fun observeDueSrs(nowMs: Long): Flow<List<SrsItem>>
    fun observeAllSrs(): Flow<List<SrsItem>>
    suspend fun addSrsItems(items: List<SrsItem>)
    suspend fun updateSrs(item: SrsItem)
    suspend fun srsCount(): Int

    fun observeDailyLogs(): Flow<List<DailyLog>>
    suspend fun markDay(epochDay: Long, completed: Boolean, freezeUsed: Boolean)
    suspend fun todayLog(epochDay: Long): DailyLog?

    /** Full JSON backup of everything. Returns the JSON text. */
    suspend fun exportJson(): String

    /** Restores a backup produced by [exportJson]; returns number of records imported. */
    suspend fun importJson(json: String): Result<Int>
}
