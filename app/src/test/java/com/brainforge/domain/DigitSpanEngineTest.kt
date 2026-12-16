package com.brainforge.domain

import com.brainforge.domain.engines.DigitSpanEngine
import com.brainforge.domain.engines.DigitSpanStaircase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DigitSpanEngineTest {

    @Test
    fun sequencesHaveNoTripleRepeat() {
        for (seed in 1..50) {
            val seq = DigitSpanEngine.sequence(12, Random(seed))
            assertEquals(12, seq.size)
            assertTrue(seq.all { it in 0..9 })
            for (i in 2 until seq.size) {
                assertTrue(
                    "triple at $i in $seq",
                    !(seq[i] == seq[i - 1] && seq[i] == seq[i - 2]),
                )
            }
        }
        assertEquals(3, DigitSpanEngine.sequence(3, Random(42)).size)
        assertEquals(emptyList<Int>(), DigitSpanEngine.sequence(0, Random(42)))
    }

    @Test
    fun backwardReverses() {
        assertEquals(listOf(3, 2, 1), DigitSpanEngine.backwardOf(listOf(1, 2, 3)))
        assertEquals(emptyList<Int>(), DigitSpanEngine.backwardOf(emptyList()))
    }

    @Test
    fun staircaseClampsInitialLength() {
        assertEquals(2, DigitSpanStaircase(1).length)
        assertEquals(10, DigitSpanStaircase(99).length)
        assertEquals(5, DigitSpanStaircase(5).length)
    }

    @Test
    fun staircaseAdvancesOnOneOfTwo() {
        val s = DigitSpanStaircase(4)
        s.record(true)
        assertEquals(4, s.length) // only one trial so far
        s.record(false)
        assertEquals(5, s.length)
        assertEquals(4, s.best)
        assertFalse(s.finished)
        // 2/2 also advances.
        s.record(true); s.record(true)
        assertEquals(6, s.length)
        assertEquals(5, s.best)
    }

    @Test
    fun staircaseDiscontinuesOnZeroOfTwo() {
        val s = DigitSpanStaircase(4)
        s.record(true); s.record(false) // -> 5, best 4
        s.record(false); s.record(false) // discontinue at 5
        assertTrue(s.finished)
        assertEquals(5, s.length)
        assertEquals(4, s.best)
        // Ignores further records.
        s.record(true); s.record(true)
        assertEquals(4, s.best)
        assertEquals(5, s.length)
    }

    @Test
    fun staircaseFinishesAtCap12() {
        val s = DigitSpanStaircase(10)
        repeat(2) { s.record(true) } // pass 10 -> 11
        assertEquals(11, s.length)
        repeat(2) { s.record(false) } // 0/2 at 11 discontinues, best 10
        assertTrue(s.finished)
        assertEquals(10, s.best)

        val cap = DigitSpanStaircase(10)
        fun pass() { cap.record(true); cap.record(false) }
        pass() // 10 -> 11
        pass() // 11 -> 12
        assertEquals(12, cap.length)
        assertFalse(cap.finished)
        pass() // pass at 12 -> finished
        assertTrue(cap.finished)
        assertEquals(12, cap.best)
        assertEquals(12, cap.length)
    }
}
