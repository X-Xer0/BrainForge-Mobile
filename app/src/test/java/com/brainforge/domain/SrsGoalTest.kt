package com.brainforge.domain

import com.brainforge.domain.engines.DailyRotation
import com.brainforge.domain.engines.GoalMath
import com.brainforge.domain.engines.SrsScheduler
import com.brainforge.domain.engines.StarterDeck
import com.brainforge.domain.model.DailyLog
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SrsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsGoalTest {

    private fun item(box: Int, lapses: Int = 0) = SrsItem(
        id = 7, front = "word", back = "meaning", box = box,
        dueAtMs = 0L, createdAtMs = 0L, lapses = lapses,
    )

    @Test
    fun srsIntervalsTable() {
        assertEquals(listOf(0, 1, 3, 7, 16, 35, 75, 120), SrsScheduler.INTERVALS_DAYS)
    }

    @Test
    fun srsSuccessAdvancesBoxAndInterval() {
        val now = 1_000_000L
        val day = 86_400_000L

        val from0 = SrsScheduler.apply(item(0), true, now)
        assertEquals(1, from0.box)
        assertEquals(now + 1 * day, from0.dueAtMs)
        assertEquals(1, from0.lastIntervalDays)
        assertEquals(true, from0.lastSuccess)
        assertEquals(0, from0.lapses)
        assertEquals(7L, from0.id)
        assertEquals("word", from0.front)

        val from1 = SrsScheduler.apply(item(1), true, now)
        assertEquals(2, from1.box)
        assertEquals(now + 3 * day, from1.dueAtMs)

        val from6 = SrsScheduler.apply(item(6), true, now)
        assertEquals(7, from6.box)
        assertEquals(120, from6.lastIntervalDays)
        assertEquals(now + 120 * day, from6.dueAtMs)

        // Box caps at 7.
        val from7 = SrsScheduler.apply(item(7), true, now)
        assertEquals(7, from7.box)
        assertEquals(now + 120 * day, from7.dueAtMs)
    }

    @Test
    fun srsFailureDemotesAndRelearnsInTenMinutes() {
        val now = 1_000_000L

        val from3 = SrsScheduler.apply(item(3, lapses = 2), false, now)
        assertEquals(2, from3.box)
        assertEquals(now + 600_000L, from3.dueAtMs)
        assertEquals(3, from3.lapses)
        assertEquals(false, from3.lastSuccess)
        assertEquals(0, from3.lastIntervalDays)

        // Box floors at 0, still relearns in 10 minutes.
        val from0 = SrsScheduler.apply(item(0, lapses = 5), false, now)
        assertEquals(0, from0.box)
        assertEquals(now + 600_000L, from0.dueAtMs)
        assertEquals(6, from0.lapses)
    }

    @Test
    fun starterDeckShape() {
        assertEquals(36, StarterDeck.items.size)
        val fronts = StarterDeck.items.map { it.first }
        val backs = StarterDeck.items.map { it.second }
        assertEquals(fronts.size, fronts.toSet().size)
        assertEquals(backs.size, backs.toSet().size)
        for ((front, back) in StarterDeck.items) {
            assertTrue(front.isNotBlank())
            assertTrue(back.isNotBlank())
            assertTrue(front != back)
        }
        assertTrue(StarterDeck.items.contains("serendipity" to "a happy accident"))
    }

    @Test
    fun weekStartMondayAnchors() {
        assertEquals(-3L, GoalMath.weekStart(0L)) // Thu 1970-01-01 -> Mon 1969-12-29
        assertEquals(-3L, GoalMath.weekStart(3L)) // Sun of that week
        assertEquals(4L, GoalMath.weekStart(4L)) // Mon 1970-01-05
        assertEquals(4L, GoalMath.weekStart(10L)) // Sun 1970-01-11, same Monday
        assertEquals(11L, GoalMath.weekStart(11L)) // next Monday
        assertEquals(-3L, GoalMath.weekStart(-1L))
        assertEquals(-10L, GoalMath.weekStart(-4L))
    }

    @Test
    fun goalMathWeekRunAndFreezeSemantics() {
        // Week Mon=4 .. Sun=10, today = Sun (10).
        val logs = listOf(
            DailyLog(3, completed = true), // Sunday before, extends longest run only
            DailyLog(4, completed = true),
            DailyLog(5, completed = true),
            DailyLog(6, completed = false, freezeUsed = true),
            DailyLog(7, completed = true),
            // 8: gap
            DailyLog(9, completed = true),
            DailyLog(10, completed = false, freezeUsed = true),
        )
        val status = GoalMath.compute(logs, todayEpochDay = 10, goalDays = 5)
        assertEquals(6, status.completedThisWeek) // 4,5,6,7,9,10
        assertEquals(5, status.goalDays)
        assertEquals(0, status.freezesLeftThisWeek) // 2 freezes used this week
        assertFalse(status.todayDone)
        assertTrue(status.todayCountsViaFreeze)
        assertEquals(2, status.currentRun) // 10 (freeze), 9; gap at 8
        assertEquals(5, status.longestRun) // 3,4,5,6,7
    }

    @Test
    fun goalMathTodayCompletedAndPartialFreezes() {
        val logs = listOf(
            DailyLog(8, completed = true),
            DailyLog(9, completed = false, freezeUsed = true),
            DailyLog(10, completed = true),
        )
        val status = GoalMath.compute(logs, todayEpochDay = 10, goalDays = 4)
        assertTrue(status.todayDone)
        assertFalse(status.todayCountsViaFreeze)
        assertEquals(1, status.freezesLeftThisWeek)
        assertEquals(3, status.currentRun) // starts today, 10-9-8 covered
        assertEquals(3, status.longestRun)
        assertEquals(3, status.completedThisWeek)
    }

    @Test
    fun goalMathNoLogsAndRunFromYesterday() {
        val empty = GoalMath.compute(emptyList(), todayEpochDay = 10, goalDays = 5)
        assertEquals(0, empty.completedThisWeek)
        assertEquals(2, empty.freezesLeftThisWeek)
        assertEquals(0, empty.currentRun)
        assertEquals(0, empty.longestRun)
        assertFalse(empty.todayDone)
        assertFalse(empty.todayCountsViaFreeze)

        // Today uncovered: run starts yesterday.
        val logs = listOf(
            DailyLog(8, completed = true),
            DailyLog(9, completed = true),
        )
        val status = GoalMath.compute(logs, todayEpochDay = 10, goalDays = 5)
        assertEquals(2, status.currentRun)
        assertEquals(2, status.longestRun)
    }

    @Test
    fun dailyRotationKnownWeek() {
        // epochDay 4 = Mon 1970-01-05 ... epochDay 10 = Sun.
        assertEquals(listOf(ExerciseId.MATH, ExerciseId.CORSI), DailyRotation.drillsFor(4))
        assertEquals(listOf(ExerciseId.NBACK, ExerciseId.VISUAL_SEARCH), DailyRotation.drillsFor(5))
        assertEquals(listOf(ExerciseId.MATH, ExerciseId.DIGIT_SPAN), DailyRotation.drillsFor(6))
        assertEquals(listOf(ExerciseId.NBACK, ExerciseId.CORSI), DailyRotation.drillsFor(7))
        assertEquals(listOf(ExerciseId.MATH, ExerciseId.VISUAL_SEARCH), DailyRotation.drillsFor(8))
        assertEquals(listOf(ExerciseId.DIGIT_SPAN, ExerciseId.NBACK), DailyRotation.drillsFor(9))
        assertEquals(emptyList<ExerciseId>(), DailyRotation.drillsFor(10))
        // Epoch day 0 was a Thursday.
        assertEquals(listOf(ExerciseId.NBACK, ExerciseId.CORSI), DailyRotation.drillsFor(0))
    }
}
