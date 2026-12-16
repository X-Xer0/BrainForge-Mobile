package com.brainforge.domain

import com.brainforge.domain.engines.SearchStaircase
import com.brainforge.domain.engines.VisualSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VisualSearchEngineTest {

    private fun down(s: SearchStaircase) { s.record(true); s.record(true) }

    @Test
    fun trialsInRange() {
        val random = Random(42)
        repeat(500) {
            val t = VisualSearchEngine.nextTrial(random)
            assertTrue(t.centerShape in 0..3)
            assertTrue(t.quadrant in 0..3)
        }
        assertEquals(VisualSearchEngine.nextTrial(Random(7)), VisualSearchEngine.nextTrial(Random(7)))
    }

    @Test
    fun twoCorrectStepDownOneWrongStepsUp() {
        val s = SearchStaircase()
        assertEquals(650, s.displayMs)
        assertFalse(s.finished)
        s.record(true)
        assertEquals(650, s.displayMs) // streak of 1: no step yet
        s.record(true)
        assertEquals(570, s.displayMs)
        s.record(true)
        assertEquals(570, s.displayMs) // streak reset after step
        s.record(false) // one wrong: step up immediately
        assertEquals(650, s.displayMs)
        assertEquals(4, s.trialCount)
    }

    @Test
    fun wrongResetsStreak() {
        val s = SearchStaircase()
        s.record(true) // streak 1
        s.record(false) // up to 730, streak reset
        assertEquals(730, s.displayMs)
        s.record(true) // streak 1 again, no step
        assertEquals(730, s.displayMs)
        s.record(true) // two in a row -> down
        assertEquals(650, s.displayMs)
    }

    @Test
    fun displayClampedAtBounds() {
        val up = SearchStaircase()
        repeat(10) { up.record(false) }
        assertEquals(900, up.displayMs)

        val downStair = SearchStaircase()
        repeat(10) { down(downStair) }
        assertEquals(80, downStair.displayMs)
    }

    @Test
    fun thresholdUsesCurrentDisplayUntilTwoReversals() {
        val s = SearchStaircase()
        down(s) // 570, first step, no reversal
        assertEquals(570.0, s.thresholdMs, 1e-9)
        s.record(false) // 650, one reversal at 570 recorded
        assertEquals(650.0, s.thresholdMs, 1e-9)
    }

    @Test
    fun thresholdAveragesReversalLevels() {
        val s = SearchStaircase()
        down(s) // 570
        s.record(false) // 650, reversal at 570
        s.record(false) // 730
        down(s) // 650, reversal at 730
        down(s) // 570
        s.record(false) // 650, reversal at 570
        // Reversals: 570, 730, 570 -> mean 623.33...
        assertEquals(650, s.displayMs)
        assertEquals((570.0 + 730.0 + 570.0) / 3.0, s.thresholdMs, 1e-9)
    }

    @Test
    fun finishesAfter26Trials() {
        val s = SearchStaircase()
        repeat(25) { s.record(false) }
        assertFalse(s.finished)
        s.record(false)
        assertTrue(s.finished)
        assertEquals(26, s.trialCount)
        val display = s.displayMs
        s.record(true)
        assertEquals(26, s.trialCount)
        assertEquals(display, s.displayMs)
    }
}
