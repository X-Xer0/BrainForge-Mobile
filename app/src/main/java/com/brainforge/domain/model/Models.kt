package com.brainforge.domain.model

/** The six core drills. Retrieval runs daily from the due queue, not the rotation. */
enum class ExerciseId(val label: String, val shortLabel: String, val tagline: String) {
    MATH("Mental Math", "Math", "Arithmetic fluency"),
    RETRIEVAL("Spaced Retrieval", "Recall", "Words & facts, remembered"),
    NBACK("Dual N-Back", "N-Back", "Updating — memory under motion"),
    CORSI("Corsi Span", "Corsi", "Visuospatial sequence span"),
    VISUAL_SEARCH("Visual Search", "Search", "Find it faster, at a glance"),
    DIGIT_SPAN("Digit Span", "Span", "Hold numbers in mind")
}

/**
 * One finished block. [accuracy] is 0..1. [primaryMetricLabel]/[primaryMetricValue]
 * carry the honest headline number (e.g. "Span", "Threshold ms", "Correct/min");
 * accuracy and speed are never blended into one opaque score.
 */
data class SessionRecord(
    val id: Long = 0,
    val exercise: ExerciseId,
    val startedAtMs: Long,
    val durationSec: Int,
    val level: Int,
    val accuracy: Float,
    val correct: Int,
    val total: Int,
    val primaryMetricLabel: String,
    val primaryMetricValue: Double
)

data class SrsItem(
    val id: Long = 0,
    val front: String,
    val back: String,
    val box: Int,
    val dueAtMs: Long,
    val createdAtMs: Long,
    val lapses: Int = 0,
    val lastSuccess: Boolean? = null,
    val lastIntervalDays: Int = 0
)

/** One local calendar day. [freezeUsed] means the day counts via an auto-freeze. */
data class DailyLog(
    val dateEpochDay: Long,
    val completed: Boolean,
    val freezeUsed: Boolean = false
)

data class GoalStatus(
    val completedThisWeek: Int,
    val goalDays: Int,
    val freezesLeftThisWeek: Int,
    val currentRun: Int,
    val longestRun: Int,
    val todayDone: Boolean,
    val todayCountsViaFreeze: Boolean
)
