package com.brainforge.domain

import com.brainforge.domain.engines.CorsiEngine
import com.brainforge.domain.engines.CorsiStaircase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class CorsiEngineTest {

    @Test
    fun gridSpacing() {
        assertEquals(9, CorsiEngine.GRID.size)
        for ((x, y) in CorsiEngine.GRID) {
            assertTrue(x in 0f..1f && y in 0f..1f)
        }
        val grid = CorsiEngine.GRID
        for (i in grid.indices) {
            for (j in i + 1 until grid.size) {
                val d = hypot(
                    (grid[i].first - grid[j].first).toDouble(),
                    (grid[i].second - grid[j].second).toDouble(),
                )
                assertTrue("grid[$i]-grid[$j] dist=$d", d >= 0.22)
            }
        }
        assertTrue(CorsiStaircase.minGridDistance() >= 0.22)
    }

    @Test
    fun sequencesDistinctAndBackward() {
        for (span in 1..9) {
            val seq = CorsiEngine.sequence(span, Random(42 + span))
            assertEquals(span, seq.size)
            assertEquals(seq.size, seq.toSet().size)
            assertTrue(seq.all { it in 0..8 })
        }
        val full = CorsiEngine.sequence(9, Random(1))
        assertEquals((0..8).toSet(), full.toSet())
        assertEquals(listOf(3, 1, 4), CorsiEngine.backwardOf(listOf(4, 1, 3)))
        assertEquals(emptyList<Int>(), CorsiEngine.backwardOf(emptyList()))
    }

    @Test
    fun staircaseClampsInitialSpan() {
        assertEquals(2, CorsiStaircase(1).span)
        assertEquals(9, CorsiStaircase(99).span)
        assertEquals(4, CorsiStaircase().span)
    }

    @Test
    fun staircaseAdvanceResetsCounters() {
        val s = CorsiStaircase(4)
        s.record(true)
        s.record(true)
        assertEquals(4, s.span) // not yet 3 trials
        s.record(false)
        assertEquals(5, s.span)
        assertEquals(4, s.bestSpan)
        assertEquals(0, s.trialsAtSpan)
        assertEquals(0, s.correctAtSpan)
        assertFalse(s.finished)
    }

    @Test
    fun staircaseDescendsOnceThenFinishes() {
        val s = CorsiStaircase(4)
        // Fail at 4 -> descend to 3, best = 3.
        s.record(false); s.record(false); s.record(true)
        assertEquals(3, s.span)
        assertEquals(3, s.bestSpan)
        assertFalse(s.finished)
        assertEquals(0, s.trialsAtSpan)
        // Fail again at 3 -> finished, best stays 3.
        s.record(false); s.record(true); s.record(false)
        assertTrue(s.finished)
        assertEquals(3, s.bestSpan)
        assertEquals(3, s.span)
    }

    @Test
    fun staircasePassAfterDescentThenFailureFinishes() {
        val s = CorsiStaircase(5)
        s.record(false); s.record(false); s.record(false) // descend to 4, best 4
        assertEquals(4, s.span)
        s.record(true); s.record(true); s.record(false) // pass at 4 -> back to 5
        assertEquals(5, s.span)
        assertEquals(4, s.bestSpan)
        s.record(false); s.record(false); s.record(true) // no second descent
        assertTrue(s.finished)
        assertEquals(5, s.span)
        assertEquals(4, s.bestSpan)
    }

    @Test
    fun staircaseFinishesAtSpan9() {
        val s = CorsiStaircase(9)
        s.record(true); s.record(true); s.record(true)
        assertTrue(s.finished)
        assertEquals(9, s.bestSpan)
        assertEquals(9, s.span)
    }

    @Test
    fun staircaseFailsAtSpan2AndIgnoresAfterFinish() {
        val s = CorsiStaircase(2)
        s.record(false); s.record(false); s.record(false)
        assertTrue(s.finished)
        assertEquals(1, s.bestSpan)
        s.record(true); s.record(true)
        assertEquals(1, s.bestSpan)
        assertEquals(2, s.span)
    }
}
