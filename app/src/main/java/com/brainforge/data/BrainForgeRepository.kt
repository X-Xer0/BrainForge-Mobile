package com.brainforge.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.brainforge.data.db.BrainForgeDb
import com.brainforge.data.db.toDomain
import com.brainforge.data.db.toEntity
import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.domain.model.SrsItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore("brainforge_settings")

class RoomBrainForgeRepository(
    context: Context,
    private val db: BrainForgeDb
) : BrainForgeRepository {

    private val store = context.applicationContext.settingsStore

    // ---- settings -----------------------------------------------------------

    override fun observeSettings(): Flow<UiSettings> = store.data.map { p ->
        UiSettings(
            dailyMinutes = p[Keys.DAILY_MINUTES] ?: 5,
            weeklyGoalDays = p[Keys.WEEKLY_GOAL] ?: 5,
            reminderHour = p[Keys.REMINDER_HOUR] ?: 19,
            reminderMinute = p[Keys.REMINDER_MINUTE] ?: 0,
            remindersEnabled = p[Keys.REMINDERS_ENABLED] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            haptics = p[Keys.HAPTICS] ?: true,
            sound = p[Keys.SOUND] ?: true,
            reduceMotion = p[Keys.REDUCE_MOTION] ?: false,
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false
        )
    }

    override suspend fun updateSettings(transform: (UiSettings) -> UiSettings) {
        val current = observeSettings().first()
        val next = transform(current)
        store.edit { p ->
            p[Keys.DAILY_MINUTES] = next.dailyMinutes
            p[Keys.WEEKLY_GOAL] = next.weeklyGoalDays
            p[Keys.REMINDER_HOUR] = next.reminderHour
            p[Keys.REMINDER_MINUTE] = next.reminderMinute
            p[Keys.REMINDERS_ENABLED] = next.remindersEnabled
            p[Keys.THEME] = next.themeMode.name
            p[Keys.HAPTICS] = next.haptics
            p[Keys.SOUND] = next.sound
            p[Keys.REDUCE_MOTION] = next.reduceMotion
            p[Keys.ONBOARDING_DONE] = next.onboardingDone
        }
    }

    // ---- sessions -----------------------------------------------------------

    override fun observeSessions(): Flow<List<SessionRecord>> =
        db.sessions().observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSessions(exercise: ExerciseId): Flow<List<SessionRecord>> =
        db.sessions().observeByExercise(exercise.name).map { list -> list.map { it.toDomain() } }

    override suspend fun saveSession(record: SessionRecord): Long =
        db.sessions().insert(record.toEntity())

    override suspend fun latestLevel(exercise: ExerciseId): Int =
        db.sessions().latestLevel(exercise.name) ?: defaultLevel(exercise)

    private fun defaultLevel(exercise: ExerciseId): Int = when (exercise) {
        ExerciseId.NBACK -> 2
        ExerciseId.CORSI -> 4
        ExerciseId.DIGIT_SPAN -> 4
        else -> 1
    }

    // ---- SRS ----------------------------------------------------------------

    override fun observeDueSrs(nowMs: Long): Flow<List<SrsItem>> =
        db.srs().observeDue(nowMs).map { list -> list.map { it.toDomain() } }

    override fun observeAllSrs(): Flow<List<SrsItem>> =
        db.srs().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun addSrsItems(items: List<SrsItem>) {
        if (items.isNotEmpty()) db.srs().insertAll(items.map { it.toEntity() })
    }

    override suspend fun updateSrs(item: SrsItem) = db.srs().update(item.toEntity())

    override suspend fun srsCount(): Int = db.srs().count()

    // ---- daily log ----------------------------------------------------------

    override fun observeDailyLogs(): Flow<List<DailyLog>> =
        db.daily().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun markDay(epochDay: Long, completed: Boolean, freezeUsed: Boolean) {
        db.daily().upsert(DailyLog(epochDay, completed, freezeUsed).toEntity())
    }

    override suspend fun todayLog(epochDay: Long): DailyLog? =
        db.daily().get(epochDay)?.toDomain()

    // ---- export / import ------------------------------------------------------

    override suspend fun exportJson(): String {
        val sessions = JSONArray()
        db.sessions().observeAll().first().forEach { e ->
            sessions.put(JSONObject().apply {
                put("exercise", e.exercise); put("startedAtMs", e.startedAtMs)
                put("durationSec", e.durationSec); put("level", e.level)
                put("accuracy", e.accuracy.toDouble()); put("correct", e.correct)
                put("total", e.total); put("primaryMetricLabel", e.primaryMetricLabel)
                put("primaryMetricValue", e.primaryMetricValue)
            })
        }
        val srs = JSONArray()
        db.srs().observeAll().first().forEach { e ->
            srs.put(JSONObject().apply {
                put("front", e.front); put("back", e.back); put("box", e.box)
                put("dueAtMs", e.dueAtMs); put("createdAtMs", e.createdAtMs)
                put("lapses", e.lapses); put("lastSuccess", e.lastSuccess)
                put("lastIntervalDays", e.lastIntervalDays)
            })
        }
        val daily = JSONArray()
        db.daily().observeAll().first().forEach { e ->
            daily.put(JSONObject().apply {
                put("dateEpochDay", e.dateEpochDay); put("completed", e.completed)
                put("freezeUsed", e.freezeUsed)
            })
        }
        val s = observeSettings().first()
        return JSONObject().apply {
            put("app", "BrainForge"); put("version", 1)
            put("sessions", sessions); put("srs", srs); put("daily", daily)
            put("settings", JSONObject().apply {
                put("dailyMinutes", s.dailyMinutes); put("weeklyGoalDays", s.weeklyGoalDays)
                put("reminderHour", s.reminderHour); put("reminderMinute", s.reminderMinute)
                put("remindersEnabled", s.remindersEnabled); put("themeMode", s.themeMode.name)
                put("haptics", s.haptics); put("sound", s.sound)
                put("reduceMotion", s.reduceMotion); put("onboardingDone", s.onboardingDone)
            })
        }.toString()
    }

    override suspend fun importJson(json: String): Result<Int> = runCatching {
        val root = JSONObject(json)
        require(root.optString("app") == "BrainForge") { "Not a BrainForge backup" }
        require(root.optInt("version") == 1) { "Unsupported backup version" }

        val sessionArr = root.getJSONArray("sessions")
        val sessions = List(sessionArr.length()) { i ->
            val o = sessionArr.getJSONObject(i)
            com.brainforge.data.db.SessionEntity(
                exercise = o.getString("exercise"),
                startedAtMs = o.getLong("startedAtMs"),
                durationSec = o.optInt("durationSec"),
                level = o.optInt("level", 1),
                accuracy = o.optDouble("accuracy").toFloat(),
                correct = o.optInt("correct"),
                total = o.optInt("total"),
                primaryMetricLabel = o.optString("primaryMetricLabel", ""),
                primaryMetricValue = o.optDouble("primaryMetricValue")
            )
        }
        val srsArr = root.getJSONArray("srs")
        val srsItems = List(srsArr.length()) { i ->
            val o = srsArr.getJSONObject(i)
            com.brainforge.data.db.SrsEntity(
                front = o.getString("front"), back = o.getString("back"),
                box = o.optInt("box"), dueAtMs = o.getLong("dueAtMs"),
                createdAtMs = o.optLong("createdAtMs"),
                lapses = o.optInt("lapses"), lastSuccess = o.optInt("lastSuccess", -1),
                lastIntervalDays = o.optInt("lastIntervalDays")
            )
        }
        val dailyArr = root.getJSONArray("daily")
        val dailyLogs = List(dailyArr.length()) { i ->
            val o = dailyArr.getJSONObject(i)
            com.brainforge.data.db.DailyEntity(
                dateEpochDay = o.getLong("dateEpochDay"),
                completed = o.optBoolean("completed"),
                freezeUsed = o.optBoolean("freezeUsed")
            )
        }

        db.sessions().clear(); db.srs().clear(); db.daily().clear()
        if (sessions.isNotEmpty()) db.sessions().insertAll(sessions)
        if (srsItems.isNotEmpty()) db.srs().insertAll(srsItems)
        dailyLogs.forEach { db.daily().upsert(it) }

        root.optJSONObject("settings")?.let { s ->
            updateSettings {
                it.copy(
                    dailyMinutes = s.optInt("dailyMinutes", it.dailyMinutes),
                    weeklyGoalDays = s.optInt("weeklyGoalDays", it.weeklyGoalDays),
                    reminderHour = s.optInt("reminderHour", it.reminderHour),
                    reminderMinute = s.optInt("reminderMinute", it.reminderMinute),
                    remindersEnabled = s.optBoolean("remindersEnabled", it.remindersEnabled),
                    themeMode = runCatching { ThemeMode.valueOf(s.optString("themeMode", "SYSTEM")) }
                        .getOrDefault(it.themeMode),
                    haptics = s.optBoolean("haptics", it.haptics),
                    sound = s.optBoolean("sound", it.sound),
                    reduceMotion = s.optBoolean("reduceMotion", it.reduceMotion),
                    onboardingDone = s.optBoolean("onboardingDone", it.onboardingDone)
                )
            }
        }
        sessions.size + srsItems.size + dailyLogs.size
    }

    private object Keys {
        val DAILY_MINUTES = intPreferencesKey("daily_minutes")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val THEME = stringPreferencesKey("theme_mode")
        val HAPTICS = booleanPreferencesKey("haptics")
        val SOUND = booleanPreferencesKey("sound")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }
}
