package com.brainforge.domain.engines

import kotlin.random.Random

/** Shapes 0..3 (circle, square, triangle, diamond); quadrants 0..3. */
data class SearchTrial(val centerShape: Int, val quadrant: Int)

object VisualSearchEngine {
    fun nextTrial(random: Random): SearchTrial =
        SearchTrial(random.nextInt(0, 4), random.nextInt(0, 4))
}

/**
 * Adaptive display-time staircase over 26 trials. Two consecutive correct
 * answers step the display down 80 ms (min 80); one wrong answer steps it up
 * 80 ms (max 900). A reversal (level before a step whose direction changed)
 * is recorded on each direction change.
 */
class SearchStaircase {
    var displayMs: Int = 650
    private var trials: Int = 0
    private var correctStreak: Int = 0
    private var lastStepDirection: Int = 0
    private val reversals: MutableList<Int> = mutableListOf()

    val finished: Boolean get() = trials >= 26

    /** Trials recorded so far. */
    val trialCount: Int get() = trials

    /** Mean of the last up to 6 reversal levels; current [displayMs] if fewer than 2 reversals. */
    val thresholdMs: Double
        get() = if (reversals.size < 2) displayMs.toDouble() else reversals.takeLast(6).average()

    fun record(bothCorrect: Boolean) {
        if (finished) return
        trials++
        if (bothCorrect) {
            correctStreak++
            if (correctStreak >= 2) {
                step(-1)
                correctStreak = 0
            }
        } else {
            correctStreak = 0
            step(1)
        }
    }

    private fun step(direction: Int) {
        val next = (displayMs + direction * 80).coerceIn(80, 900)
        if (next == displayMs) return
        if (lastStepDirection != 0 && direction != lastStepDirection) {
            reversals.add(displayMs)
        }
        displayMs = next
        lastStepDirection = direction
    }
}
