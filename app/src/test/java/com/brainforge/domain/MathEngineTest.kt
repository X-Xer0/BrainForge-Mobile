package com.brainforge.domain

import com.brainforge.domain.engines.MathEngine
import com.brainforge.domain.engines.MathFamily
import com.brainforge.domain.engines.MathMastery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathEngineTest {

    private fun numbers(text: String): List<Int> =
        Regex("""\d+""").findAll(text).map { it.value.toInt() }.toList()

    private fun checkCommon(problem: com.brainforge.domain.engines.MathProblem, family: MathFamily) {
        assertEquals(family, problem.family)
        assertTrue(problem.text.endsWith("= ?"))
        assertTrue(problem.hint.isNotBlank())
    }

    @Test
    fun addFactRespectsTierSums() {
        val random = Random(42)
        for ((tier, maxSum) in listOf(1 to 20, 2 to 50, 3 to 100)) {
            repeat(200) {
                val p = MathEngine.generate(MathFamily.ADD_FACT, tier, random)
                checkCommon(p, MathFamily.ADD_FACT)
                val (a, b) = numbers(p.text)
                assertTrue(a >= 1 && b >= 1)
                assertEquals(a + b, p.answer)
                assertTrue("sum=$a+$b tier=$tier", a + b <= maxSum)
                assertTrue(p.text.contains("+"))
            }
        }
    }

    @Test
    fun subFactPositiveWithinTier() {
        val random = Random(42)
        for ((tier, maxSum) in listOf(1 to 20, 2 to 50, 3 to 100)) {
            repeat(200) {
                val p = MathEngine.generate(MathFamily.SUB_FACT, tier, random)
                checkCommon(p, MathFamily.SUB_FACT)
                val (a, b) = numbers(p.text)
                assertTrue(p.answer > 0)
                assertEquals(a - b, p.answer)
                assertTrue(a <= maxSum && b < a)
                assertTrue(p.text.contains("−"))
            }
        }
    }

    @Test
    fun mulFactTierRanges() {
        val random = Random(7)
        repeat(200) {
            val p1 = MathEngine.generate(MathFamily.MUL_FACT, 1, random)
            checkCommon(p1, MathFamily.MUL_FACT)
            val (a1, b1) = numbers(p1.text)
            assertEquals(a1 * b1, p1.answer)
            assertTrue("t1 $a1,$b1", minOf(a1, b1) in 2..5 && maxOf(a1, b1) in 2..9)

            val p2 = MathEngine.generate(MathFamily.MUL_FACT, 2, random)
            val (a2, b2) = numbers(p2.text)
            assertEquals(a2 * b2, p2.answer)
            assertTrue("t2 $a2,$b2", maxOf(a2, b2) in 6..9 && minOf(a2, b2) in 2..9)

            val p3 = MathEngine.generate(MathFamily.MUL_FACT, 3, random)
            val (a3, b3) = numbers(p3.text)
            assertEquals(a3 * b3, p3.answer)
            assertTrue("t3 $a3,$b3", maxOf(a3, b3) in 11..19 && minOf(a3, b3) in 2..9)
            assertTrue(p3.text.contains("×"))
        }
    }

    @Test
    fun divFactConstructedBackwards() {
        val random = Random(123)
        val ranges = listOf(2..5, 6..9, 11..19)
        for (tier in 1..3) {
            repeat(200) {
                val p = MathEngine.generate(MathFamily.DIV_FACT, tier, random)
                checkCommon(p, MathFamily.DIV_FACT)
                val (a, b) = numbers(p.text)
                assertTrue("divisor $b tier$tier", b in ranges[tier - 1])
                assertTrue(p.answer in 2..9)
                assertEquals(a, b * p.answer)
                assertEquals(a / b, p.answer)
                assertTrue(p.text.contains("÷"))
            }
        }
    }

    @Test
    fun add2dDecompositionHint() {
        val random = Random(42)
        repeat(200) {
            val p = MathEngine.generate(MathFamily.ADD_2D, 2, random)
            checkCommon(p, MathFamily.ADD_2D)
            val (a, b) = numbers(p.text)
            assertTrue(a in 10..99 && b in 10..99)
            assertEquals(a + b, p.answer)
            assertEquals("$a + $b = $a + ${b / 10 * 10} + ${b % 10}", p.hint)
        }
    }

    @Test
    fun sub2dPositiveAndBorrowing() {
        val random = Random(42)
        var sawBorrow = false
        var sawPlain = false
        repeat(300) {
            val p = MathEngine.generate(MathFamily.SUB_2D, 2, random)
            checkCommon(p, MathFamily.SUB_2D)
            val (a, b) = numbers(p.text)
            assertTrue(a in 10..99 && b in 10..99)
            assertTrue(p.answer > 0)
            assertEquals(a - b, p.answer)
            if (a % 10 < b % 10) {
                sawBorrow = true
                assertTrue(p.hint.contains("Borrow"))
            } else {
                sawPlain = true
            }
        }
        assertTrue(sawBorrow)
        assertTrue(sawPlain)
    }

    @Test
    fun mul2dDecompositionHint() {
        val random = Random(99)
        repeat(200) {
            val p = MathEngine.generate(MathFamily.MUL_2D, 2, random)
            checkCommon(p, MathFamily.MUL_2D)
            val (x, y) = numbers(p.text)
            assertTrue(x in 10..99)
            assertTrue(y in 2..9)
            assertEquals(x * y, p.answer)
            assertEquals("$x × $y = ${x / 10 * 10 * y} + ${x % 10 * y}", p.hint)
        }
    }

    @Test
    fun addChainMultipliesFirst() {
        val random = Random(5)
        var sawAdd = false
        var sawSub = false
        repeat(300) {
            val p = MathEngine.generate(MathFamily.ADD_CHAIN, 2, random)
            checkCommon(p, MathFamily.ADD_CHAIN)
            val (x, y, c) = numbers(p.text)
            if (p.text.contains("+")) {
                sawAdd = true
                assertEquals(x * y + c, p.answer)
                assertTrue(p.hint.contains("Multiply first"))
            } else {
                sawSub = true
                assertTrue(p.text.contains("−"))
                assertEquals(x * y - c, p.answer)
                assertTrue(p.answer > 0)
            }
        }
        assertTrue(sawAdd)
        assertTrue(sawSub)
    }

    @Test
    fun tierClamped() {
        val random = Random(1)
        val low = MathEngine.generate(MathFamily.ADD_FACT, 0, random)
        val (a, b) = numbers(low.text)
        assertTrue(a + b <= 20)
        val high = MathEngine.generate(MathFamily.ADD_FACT, 99, random)
        val (c, d) = numbers(high.text)
        assertTrue(c + d <= 100)
    }

    @Test
    fun masteryFreshState() {
        val m = MathMastery()
        assertEquals(1, m.tierFor(MathFamily.ADD_FACT))
        assertEquals(0, m.stat(MathFamily.ADD_FACT).attempts)
        assertEquals(0, m.stat(MathFamily.ADD_FACT).correct)
        assertNull(m.stat(MathFamily.ADD_FACT).medianLatencyMs)
        assertEquals(8, m.allStats().size)
        assertEquals(MathFamily.values().toSet(), m.allStats().keys)
    }

    @Test
    fun masteryMedianLatency() {
        val m = MathMastery()
        m.record(MathFamily.ADD_FACT, true, 300)
        m.record(MathFamily.ADD_FACT, false, 100)
        m.record(MathFamily.ADD_FACT, true, 200)
        assertEquals(200L, m.stat(MathFamily.ADD_FACT).medianLatencyMs)
        m.record(MathFamily.ADD_FACT, true, 400)
        assertEquals(250L, m.stat(MathFamily.ADD_FACT).medianLatencyMs)
        assertEquals(4, m.stat(MathFamily.ADD_FACT).attempts)
        assertEquals(3, m.stat(MathFamily.ADD_FACT).correct)
    }

    @Test
    fun masteryPromotesAtEightOfNinePlus() {
        val m = MathMastery()
        repeat(7) { m.record(MathFamily.MUL_FACT, true, 100) }
        assertEquals(1, m.tierFor(MathFamily.MUL_FACT))
        m.record(MathFamily.MUL_FACT, true, 100) // 8/8 correct -> promote
        assertEquals(2, m.tierFor(MathFamily.MUL_FACT))
        repeat(8) { m.record(MathFamily.MUL_FACT, true, 100) }
        assertEquals(3, m.tierFor(MathFamily.MUL_FACT))
        // Capped at 3.
        repeat(8) { m.record(MathFamily.MUL_FACT, true, 100) }
        assertEquals(3, m.tierFor(MathFamily.MUL_FACT))
    }

    @Test
    fun masteryPromoteThresholdUsesWindowAccuracy() {
        val m = MathMastery()
        repeat(7) { m.record(MathFamily.SUB_FACT, true, 100) }
        m.record(MathFamily.SUB_FACT, false, 100) // 7/8 = 0.875 < 0.9
        assertEquals(1, m.tierFor(MathFamily.SUB_FACT))
        m.record(MathFamily.SUB_FACT, true, 100) // 8/9 = 0.889 < 0.9
        assertEquals(1, m.tierFor(MathFamily.SUB_FACT))
        m.record(MathFamily.SUB_FACT, true, 100) // 9/10 = 0.9 -> promote
        assertEquals(2, m.tierFor(MathFamily.SUB_FACT))
    }

    @Test
    fun masteryDemotesAfterBadWindow() {
        val m = MathMastery()
        repeat(8) { m.record(MathFamily.DIV_FACT, true, 100) }
        assertEquals(2, m.tierFor(MathFamily.DIV_FACT))
        repeat(8) { m.record(MathFamily.DIV_FACT, false, 100) }
        assertEquals(1, m.tierFor(MathFamily.DIV_FACT))
        // Floor at 1.
        repeat(8) { m.record(MathFamily.DIV_FACT, false, 100) }
        assertEquals(1, m.tierFor(MathFamily.DIV_FACT))
    }

    @Test
    fun pickFamilyNonInterleavedPicksWeakest() {
        val m = MathMastery()
        for (fam in MathFamily.values()) {
            repeat(4) { m.record(fam, fam != MathFamily.SUB_FACT, 100) }
        }
        assertEquals(MathFamily.SUB_FACT, MathEngine.pickFamily(m, Random(42), interleaved = false))
    }

    @Test
    fun pickFamilyInterleavedCoversFamilies() {
        val m = MathMastery()
        val random = Random(1)
        val seen = mutableSetOf<MathFamily>()
        repeat(100) { seen.add(MathEngine.pickFamily(m, random, interleaved = true)) }
        assertTrue("seen=$seen", seen.size >= 4)
        assertNotNull(MathEngine.pickFamily(m, Random(3), interleaved = false))
    }
}
