package com.brainforge.domain.engines

import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** One dual n-back stimulus: [position] 0..8, [letter] 'A'..'H'. */
data class NBackTrial(val position: Int, val letter: Char)

/** A generated sequence with honest target flags (indices >= [n] only). */
data class NBackSequence(
    val trials: List<NBackTrial>,
    val positionTargets: Set<Int>,
    val soundTargets: Set<Int>,
    val n: Int,
)

object NBackEngine {
    /**
     * Generates [trialCount] trials. Each channel gets
     * max(4, round(trialCount * 0.25)) targets at indices >= n (capped only when
     * the eligible range cannot hold both disjoint target sets). The two sets are
     * disjoint: at a target index in one channel the other channel is a non-match.
     * Every non-target index >= n is a non-match (differs from i-n and from i-1);
     * indices < n only avoid an immediate repeat.
     */
    fun generate(n: Int, trialCount: Int = 26, random: Random): NBackSequence {
        val level = n.coerceAtLeast(1)
        val count = trialCount.coerceAtLeast(0)
        val eligible = (level until count).toMutableList()
        // Fisher-Yates shuffle with the injected random.
        for (i in eligible.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = eligible[i]; eligible[i] = eligible[j]; eligible[j] = tmp
        }
        val wanted = maxOf(4, (count * 0.25).roundToInt())
        val perChannel = minOf(wanted, eligible.size / 2)
        val positionTargets = eligible.take(perChannel).toSortedSet()
        val soundTargets = eligible.drop(perChannel).take(perChannel).toSortedSet()

        val positions = mutableListOf<Int>()
        val letters = mutableListOf<Char>()
        for (i in 0 until count) {
            val position = when {
                i >= level && i in positionTargets -> positions[i - level]
                i >= level -> {
                    val banned = setOf(positions[i - level], positions[i - 1])
                    val candidates = (0..8).filter { it !in banned }
                    candidates[random.nextInt(candidates.size)]
                }
                i == 0 -> random.nextInt(0, 9)
                else -> {
                    val candidates = (0..8).filter { it != positions[i - 1] }
                    candidates[random.nextInt(candidates.size)]
                }
            }
            positions.add(position)

            val letter = when {
                i >= level && i in soundTargets -> letters[i - level]
                i >= level -> {
                    val banned = setOf(letters[i - level], letters[i - 1])
                    val candidates = ('A'..'H').filter { it !in banned }
                    candidates[random.nextInt(candidates.size)]
                }
                i == 0 -> 'A' + random.nextInt(0, 8)
                else -> {
                    val candidates = ('A'..'H').filter { it != letters[i - 1] }
                    candidates[random.nextInt(candidates.size)]
                }
            }
            letters.add(letter)
        }

        val trials = List(count) { NBackTrial(positions[it], letters[it]) }
        return NBackSequence(trials, positionTargets, soundTargets, level)
    }
}

/** Signal-detection score for one channel. */
data class ChannelScore(
    val hits: Int,
    val misses: Int,
    val falseAlarms: Int,
    val correctRejections: Int,
) {
    val accuracy: Float
        get() {
            val total = hits + misses + falseAlarms + correctRejections
            return if (total == 0) 0f else (hits + correctRejections).toFloat() / total
        }

    val falseAlarmRate: Float
        get() {
            val denom = falseAlarms + correctRejections
            return if (denom == 0) 0f else falseAlarms.toFloat() / denom
        }

    /** d' with log-linear correction; z via Acklam's inverse-normal approximation. */
    val dPrime: Double
        get() {
            val h = (hits + 0.5) / (hits + misses + 1.0)
            val f = (falseAlarms + 0.5) / (falseAlarms + correctRejections + 1.0)
            return inverseNormalCdf(h) - inverseNormalCdf(f)
        }

    private companion object {
        fun inverseNormalCdf(p: Double): Double {
            val a = doubleArrayOf(-3.969683028665376e+01, 2.209460984245205e+02, -2.759285984469534e+02, 1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00)
            val b = doubleArrayOf(-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02, 6.680131188771972e+01, -1.328068155288572e+01)
            val c = doubleArrayOf(-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00, -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00)
            val d = doubleArrayOf(7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00, 3.754408661907416e+00)
            val plow = 0.02425
            val phigh = 1.0 - plow
            val prob = p.coerceIn(1e-12, 1.0 - 1e-12)
            return when {
                prob < plow -> {
                    val q = sqrt(-2.0 * ln(prob))
                    (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                        ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
                }
                prob <= phigh -> {
                    val q = prob - 0.5
                    val r = q * q
                    (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q /
                        (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1.0)
                }
                else -> {
                    val q = sqrt(-2.0 * ln(1.0 - prob))
                    -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) /
                        ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0)
                }
            }
        }
    }
}

/** Combined dual n-back score. */
data class NBackScore(
    val position: ChannelScore,
    val sound: ChannelScore,
    val meanHitRtMs: Long?,
) {
    val overallAccuracy: Float
        get() {
            val total = position.hits + position.misses + position.falseAlarms + position.correctRejections +
                sound.hits + sound.misses + sound.falseAlarms + sound.correctRejections
            return if (total == 0) 0f else
                (position.hits + position.correctRejections + sound.hits + sound.correctRejections).toFloat() / total
        }

    val totalFalseAlarms: Int get() = position.falseAlarms + sound.falseAlarms
}

object NBackScoring {
    fun score(
        seq: NBackSequence,
        positionPresses: Set<Int>,
        soundPresses: Set<Int>,
        rtMsByIndex: Map<Int, Long>,
    ): NBackScore {
        fun channel(targets: Set<Int>, presses: Set<Int>): ChannelScore {
            var hits = 0; var misses = 0; var fa = 0; var cr = 0
            for (i in seq.trials.indices) {
                val pressed = i in presses
                if (i in targets) { if (pressed) hits++ else misses++ } else { if (pressed) fa++ else cr++ }
            }
            return ChannelScore(hits, misses, fa, cr)
        }
        val pos = channel(seq.positionTargets, positionPresses)
        val snd = channel(seq.soundTargets, soundPresses)

        val hitIndices = mutableListOf<Int>()
        seq.positionTargets.filter { it in positionPresses }.forEach { hitIndices.add(it) }
        seq.soundTargets.filter { it in soundPresses }.forEach { hitIndices.add(it) }
        val rts = hitIndices.mapNotNull { rtMsByIndex[it] }
        val meanHitRt = if (rts.isEmpty()) null else Math.round(rts.average())
        return NBackScore(pos, snd, meanHitRt)
    }

    /** +1 (cap 4) when overall >= 0.85 and false-alarm rate <= 0.15; -1 (floor 1) when overall < 0.70. */
    fun nextN(currentN: Int, score: NBackScore): Int {
        val totalFa = score.position.falseAlarms + score.sound.falseAlarms
        val totalCr = score.position.correctRejections + score.sound.correctRejections
        val faRate = if (totalFa + totalCr == 0) 0f else totalFa.toFloat() / (totalFa + totalCr)
        return when {
            score.overallAccuracy >= 0.85f && faRate <= 0.15f -> minOf(4, currentN + 1)
            score.overallAccuracy < 0.70f -> maxOf(1, currentN - 1)
            else -> currentN
        }
    }
}
