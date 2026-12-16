package com.brainforge.domain.engines

import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.GoalStatus

object GoalMath {
    /**
     * Monday of the week containing [epochDay]. Epoch day 0 (1970-01-01) was a
     * Thursday, so its Monday is epochDay -3. Days-since-Monday =
     * floorMod(epochDay + 3, 7).
     */
    fun weekStart(epochDay: Long): Long {
        val sinceMonday = floorMod(epochDay + 3L, 7L)
        return epochDay - sinceMonday
    }

    fun compute(logs: List<DailyLog>, todayEpochDay: Long, goalDays: Int): GoalStatus {
        val start = weekStart(todayEpochDay)

        fun covered(day: Long): Boolean =
            logs.any { it.dateEpochDay == day && (it.completed || it.freezeUsed) }

        // Distinct covered days is impossible to exceed the week length with;
        // iterate the week range so duplicates in logs cannot inflate counts.
        var completedThisWeek = 0
        var d = start
        while (d <= todayEpochDay) {
            if (covered(d)) completedThisWeek++
            d++
        }

        val freezesUsed = logs.count { it.dateEpochDay in start..todayEpochDay && it.freezeUsed }
        val freezesLeft = (2 - freezesUsed).coerceIn(0, 2)

        val todayLogs = logs.filter { it.dateEpochDay == todayEpochDay }
        val todayDone = todayLogs.any { it.completed }
        val todayCountsViaFreeze = todayLogs.any { it.freezeUsed && !it.completed }

        var currentRun = 0
        var cursor = if (covered(todayEpochDay)) todayEpochDay else todayEpochDay - 1L
        while (covered(cursor)) {
            currentRun++
            cursor--
        }

        val coveredDays = logs.filter { it.completed || it.freezeUsed }
            .map { it.dateEpochDay }
            .distinct()
            .sorted()
        var longestRun = 0
        var run = 0
        var prev: Long? = null
        for (day in coveredDays) {
            run = if (prev != null && day == prev + 1L) run + 1 else 1
            if (run > longestRun) longestRun = run
            prev = day
        }

        return GoalStatus(
            completedThisWeek = completedThisWeek,
            goalDays = goalDays,
            freezesLeftThisWeek = freezesLeft,
            currentRun = currentRun,
            longestRun = longestRun,
            todayDone = todayDone,
            todayCountsViaFreeze = todayCountsViaFreeze,
        )
    }

    private fun floorMod(value: Long, modulus: Long): Long {
        val r = value % modulus
        return if (r < 0L) r + modulus else r
    }
}

/** Weekday drill rotation, Monday-start (Mon = 0 .. Sun = 6). Sunday rests. */
object DailyRotation {
    fun drillsFor(epochDay: Long): List<ExerciseId> {
        val weekday = (epochDay - GoalMath.weekStart(epochDay)).toInt()
        return when (weekday) {
            0 -> listOf(ExerciseId.MATH, ExerciseId.CORSI)
            1 -> listOf(ExerciseId.NBACK, ExerciseId.VISUAL_SEARCH)
            2 -> listOf(ExerciseId.MATH, ExerciseId.DIGIT_SPAN)
            3 -> listOf(ExerciseId.NBACK, ExerciseId.CORSI)
            4 -> listOf(ExerciseId.MATH, ExerciseId.VISUAL_SEARCH)
            5 -> listOf(ExerciseId.DIGIT_SPAN, ExerciseId.NBACK)
            else -> emptyList()
        }
    }
}
