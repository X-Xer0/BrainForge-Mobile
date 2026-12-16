package com.brainforge.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.domain.model.SrsItem
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions", indices = [androidx.room.Index("exercise", "startedAtMs")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exercise: String,
    val startedAtMs: Long,
    val durationSec: Int,
    val level: Int,
    val accuracy: Float,
    val correct: Int,
    val total: Int,
    val primaryMetricLabel: String,
    val primaryMetricValue: Double
)

@Entity(tableName = "srs_items", indices = [androidx.room.Index("dueAtMs")])
data class SrsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val front: String,
    val back: String,
    val box: Int,
    val dueAtMs: Long,
    val createdAtMs: Long,
    val lapses: Int = 0,
    /** -1 null, 0 fail, 1 success */
    val lastSuccess: Int = -1,
    val lastIntervalDays: Int = 0
)

@Entity(tableName = "daily_log")
data class DailyEntity(
    @PrimaryKey val dateEpochDay: Long,
    val completed: Boolean,
    val freezeUsed: Boolean = false
)

fun SessionEntity.toDomain() = SessionRecord(
    id = id, exercise = ExerciseId.valueOf(exercise), startedAtMs = startedAtMs,
    durationSec = durationSec, level = level, accuracy = accuracy, correct = correct,
    total = total, primaryMetricLabel = primaryMetricLabel,
    primaryMetricValue = primaryMetricValue
)

fun SessionRecord.toEntity() = SessionEntity(
    id = id, exercise = exercise.name, startedAtMs = startedAtMs, durationSec = durationSec,
    level = level, accuracy = accuracy, correct = correct, total = total,
    primaryMetricLabel = primaryMetricLabel, primaryMetricValue = primaryMetricValue
)

fun SrsEntity.toDomain() = SrsItem(
    id = id, front = front, back = back, box = box, dueAtMs = dueAtMs,
    createdAtMs = createdAtMs, lapses = lapses,
    lastSuccess = when (lastSuccess) { 1 -> true; 0 -> false; else -> null },
    lastIntervalDays = lastIntervalDays
)

fun SrsItem.toEntity() = SrsEntity(
    id = id, front = front, back = back, box = box, dueAtMs = dueAtMs,
    createdAtMs = createdAtMs, lapses = lapses,
    lastSuccess = when (lastSuccess) { true -> 1; false -> 0; null -> -1 },
    lastIntervalDays = lastIntervalDays
)

fun DailyEntity.toDomain() = DailyLog(dateEpochDay, completed, freezeUsed)
fun DailyLog.toEntity() = DailyEntity(dateEpochDay, completed, freezeUsed)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE exercise = :exercise ORDER BY startedAtMs DESC")
    fun observeByExercise(exercise: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun latest(): SessionEntity?

    @Query("SELECT level FROM sessions WHERE exercise = :exercise ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun latestLevel(exercise: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<SessionEntity>)

    @Query("DELETE FROM sessions")
    suspend fun clear()
}

@Dao
interface SrsDao {
    @Query("SELECT * FROM srs_items WHERE dueAtMs <= :nowMs ORDER BY dueAtMs ASC")
    fun observeDue(nowMs: Long): Flow<List<SrsEntity>>

    @Query("SELECT * FROM srs_items ORDER BY dueAtMs ASC")
    fun observeAll(): Flow<List<SrsEntity>>

    @Query("SELECT COUNT(*) FROM srs_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SrsEntity>)

    @Update
    suspend fun update(item: SrsEntity)

    @Query("DELETE FROM srs_items")
    suspend fun clear()
}

@Dao
interface DailyDao {
    @Query("SELECT * FROM daily_log ORDER BY dateEpochDay ASC")
    fun observeAll(): Flow<List<DailyEntity>>

    @Query("SELECT * FROM daily_log WHERE dateEpochDay = :day LIMIT 1")
    suspend fun get(day: Long): DailyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(log: DailyEntity)

    @Query("DELETE FROM daily_log")
    suspend fun clear()
}

@Database(
    entities = [SessionEntity::class, SrsEntity::class, DailyEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BrainForgeDb : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun srs(): SrsDao
    abstract fun daily(): DailyDao
}
