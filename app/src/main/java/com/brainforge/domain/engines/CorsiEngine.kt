package com.brainforge.domain.engines

import kotlin.math.hypot
import kotlin.random.Random

object CorsiEngine {
    /** Nine jittered cells in 0f..1f; pairwise distance >= 0.22 guaranteed by construction. */
    val GRID: List<Pair<Float, Float>> = listOf(
        0.18f to 0.82f, 0.50f to 0.86f, 0.82f to 0.80f,
        0.14f to 0.50f, 0.52f to 0.46f, 0.84f to 0.52f,
        0.20f to 0.18f, 0.48f to 0.14f, 0.80f to 0.20f,
    )

    /** [span] distinct cell indices (0..8) in shuffled order. */
    fun sequence(span: Int, random: Random): List<Int> {
        val length = span.coerceIn(1, 9)
        val indices = (0..8).toMutableList()
        for (i in indices.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = indices[i]; indices[i] = indices[j]; indices[j] = tmp
        }
        return indices.take(length)
    }

    fun backwardOf(seq: List<Int>): List<Int> = seq.reversed()
}

/**
 * Corsi staircase: 3 trials per span. >= 2 correct advances (finishing at span 9);
 * failure descends once, then a second failure finishes.
 */
class CorsiStaircase(initialSpan: Int = 4) {
    var span: Int = initialSpan.coerceIn(2, 9)
    var bestSpan: Int = 0
    var finished: Boolean = false
    var trialsAtSpan: Int = 0
        private set
    var correctAtSpan: Int = 0
        private set
    private var descended: Boolean = false

    fun record(correct: Boolean) {
        if (finished) return
        trialsAtSpan++
        if (correct) correctAtSpan++
        if (trialsAtSpan < 3) return

        if (correctAtSpan >= 2) {
            bestSpan = span
            if (span == 9) {
                finished = true
            } else {
                span++
                resetCounters()
            }
        } else if (!descended && span > 2) {
            bestSpan = maxOf(bestSpan, span - 1)
            span--
            descended = true
            resetCounters()
        } else {
            bestSpan = maxOf(bestSpan, span - 1)
            finished = true
        }
    }

    private fun resetCounters() {
        trialsAtSpan = 0
        correctAtSpan = 0
    }

    companion object {
        /** Minimum pairwise GRID distance exposed for invariant checks. */
        fun minGridDistance(): Double {
            var min = Double.MAX_VALUE
            val grid = CorsiEngine.GRID
            for (i in grid.indices) for (j in i + 1 until grid.size) {
                val d = hypot((grid[i].first - grid[j].first).toDouble(), (grid[i].second - grid[j].second).toDouble())
                if (d < min) min = d
            }
            return min
        }
    }
}
