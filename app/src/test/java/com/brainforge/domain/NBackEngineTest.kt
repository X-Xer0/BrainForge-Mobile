package com.brainforge.domain

import com.brainforge.domain.engines.ChannelScore
import com.brainforge.domain.engines.NBackEngine
import com.brainforge.domain.engines.NBackScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

class NBackEngineTest {

    private fun assertHonest(seq: com.brainforge.domain.engines.NBackSequence) {
        val n = seq.n
        val posTargets = seq.trials.indices.filter { i ->
            i >= n && seq.trials[i].position == seq.trials[i - n].position
        }.toSet()
        val sndTargets = seq.trials.indices.filter { i ->
            i >= n && seq.trials[i].letter == seq.trials[i - n].letter
        }.toSet()
        assertEquals(posTargets, seq.positionTargets)
        assertEquals(sndTargets, seq.soundTargets)
        assertTrue(seq.positionTargets.intersect(seq.soundTargets).isEmpty())
        for (t in seq.trials) {
            assertTrue(t.position in 0..8)
            assertTrue(t.letter in 'A'..'H')
        }
        for (i in seq.trials.indices) {
            if (i >= n) {
                if (i !in seq.positionTargets) {
                    assertTrue("pos non-match $i", seq.trials[i].position != seq.trials[i - n].position)
                    assertTrue("pos non-match prev $i", seq.trials[i].position != seq.trials[i - 1].position)
                }
                if (i !in seq.soundTargets) {
                    assertTrue("snd non-match $i", seq.trials[i].letter != seq.trials[i - n].letter)
                    assertTrue("snd non-match prev $i", seq.trials[i].letter != seq.trials[i - 1].letter)
                }
            } else if (i > 0) {
                assertTrue(seq.trials[i].position != seq.trials[i - 1].position)
                assertTrue(seq.trials[i].letter != seq.trials[i - 1].letter)
            }
        }
    }

    @Test
    fun generationInvariantsAcrossLevels() {
        for (n in 1..4) {
            for (seed in 1..20) {
                val seq = NBackEngine.generate(n, 26, Random(seed * 10 + n))
                assertEquals(26, seq.trials.size)
                assertEquals(n, seq.n)
                val expected = maxOf(4, (26 * 0.25).roundToInt())
                assertEquals("n=$n seed=$seed", expected, seq.positionTargets.size)
                assertEquals(expected, seq.soundTargets.size)
                assertTrue(seq.positionTargets.all { it >= n })
                assertTrue(seq.soundTargets.all { it >= n })
                assertHonest(seq)
            }
        }
    }

    @Test
    fun generationDeterministicAndSized() {
        val a = NBackEngine.generate(2, 26, Random(42))
        val b = NBackEngine.generate(2, 26, Random(42))
        assertEquals(a, b)
        val seq20 = NBackEngine.generate(2, 20, Random(42))
        assertEquals(20, seq20.trials.size)
        assertEquals(5, seq20.positionTargets.size)
        assertHonest(seq20)
    }

    @Test
    fun scoringPerfectPresses() {
        val seq = NBackEngine.generate(2, 26, Random(42))
        val rts = (seq.positionTargets + seq.soundTargets).associateWith { 500L }
        val score = NBackScoring.score(seq, seq.positionTargets, seq.soundTargets, rts)
        assertEquals(7, score.position.hits)
        assertEquals(0, score.position.misses)
        assertEquals(0, score.position.falseAlarms)
        assertEquals(19, score.position.correctRejections)
        assertEquals(7, score.sound.hits)
        assertEquals(1f, score.overallAccuracy, 1e-6f)
        assertEquals(0, score.totalFalseAlarms)
        assertEquals(500L, score.meanHitRtMs)
        assertTrue(score.position.dPrime > 3.0)
    }

    @Test
    fun scoringNoPressesAndFalseAlarm() {
        val seq = NBackEngine.generate(3, 26, Random(9))
        val none = NBackScoring.score(seq, emptySet(), emptySet(), emptyMap())
        assertEquals(0, none.position.hits)
        assertEquals(seq.positionTargets.size, none.position.misses)
        assertEquals(0, none.position.falseAlarms)
        assertEquals(null, none.meanHitRtMs)

        val somePos = seq.positionTargets.first()
        val faIndex = seq.trials.indices.first { it !in seq.soundTargets }
        val score = NBackScoring.score(seq, setOf(somePos), setOf(faIndex), mapOf(somePos to 100L))
        assertEquals(1, score.position.hits)
        assertEquals(1, score.sound.falseAlarms)
        assertEquals(1, score.totalFalseAlarms)
        assertEquals(100L, score.meanHitRtMs)
    }

    @Test
    fun scoringMeanHitRtAveragesHitsOnly() {
        val seq = NBackEngine.generate(2, 26, Random(42))
        val p = seq.positionTargets.first()
        val s = seq.soundTargets.first()
        val score = NBackScoring.score(seq, setOf(p), setOf(s), mapOf(p to 100L, s to 300L, 0 to 9999L))
        assertEquals(200L, score.meanHitRtMs)
    }

    @Test
    fun channelScoreMath() {
        val perfect = ChannelScore(9, 1, 1, 9)
        assertEquals(0.9f, perfect.accuracy, 1e-6f)
        assertEquals(0.1f, perfect.falseAlarmRate, 1e-6f)
        assertEquals(2.196, perfect.dPrime, 0.02)

        val chance = ChannelScore(5, 5, 5, 5)
        assertEquals(0.0, chance.dPrime, 1e-6)

        val empty = ChannelScore(0, 0, 0, 0)
        assertEquals(0f, empty.accuracy, 1e-6f)
        assertEquals(0f, empty.falseAlarmRate, 1e-6f)
        assertEquals(0.0, empty.dPrime, 1e-6)
    }

    @Test
    fun nextNThresholds() {
        fun score(pos: ChannelScore, snd: ChannelScore) =
            com.brainforge.domain.engines.NBackScore(pos, snd, null)

        // Perfect: accuracy 1, fa-rate 0 -> up, capped at 4.
        val perfect = score(ChannelScore(7, 0, 0, 19), ChannelScore(7, 0, 0, 19))
        assertEquals(3, NBackScoring.nextN(2, perfect))
        assertEquals(4, NBackScoring.nextN(4, perfect))

        // Middling: accuracy 0.8, low fa-rate -> stay.
        val mid = score(ChannelScore(7, 3, 1, 9), ChannelScore(7, 3, 1, 9))
        assertEquals(0.8f, mid.overallAccuracy, 1e-6f)
        assertEquals(2, NBackScoring.nextN(2, mid))

        // High accuracy but fa-rate > 0.15 -> stay (no promotion).
        val noisy = score(ChannelScore(9, 1, 4, 6), ChannelScore(9, 1, 4, 6))
        assertEquals(2, NBackScoring.nextN(2, noisy))

        // Low accuracy -> down, floored at 1.
        val low = score(ChannelScore(2, 8, 5, 5), ChannelScore(2, 8, 5, 5))
        assertEquals(1, NBackScoring.nextN(2, low))
        assertEquals(1, NBackScoring.nextN(1, low))
    }
}
