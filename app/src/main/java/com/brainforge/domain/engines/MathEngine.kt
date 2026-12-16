package com.brainforge.domain.engines

import kotlin.random.Random

/** Arithmetic skill families. */
enum class MathFamily { ADD_FACT, SUB_FACT, MUL_FACT, DIV_FACT, ADD_2D, SUB_2D, MUL_2D, ADD_CHAIN }

/** One generated problem. [hint] is a short strategy, shown after an error or slow answer. */
data class MathProblem(val text: String, val answer: Int, val family: MathFamily, val hint: String)

/** Aggregate stats for one family. [medianLatencyMs] is null before any attempt. */
data class FamilyStat(val attempts: Int, val correct: Int, val medianLatencyMs: Long?)

/**
 * Tracks per-family mastery. Tier (1..3) starts at 1, is promoted after at least
 * 8 attempts since the last tier change when accuracy over the last 12 results
 * is >= 0.9, and demoted likewise when that window accuracy is < 0.7. The tier
 * only moves one step at a time and the attempt counter resets on a move.
 */
class MathMastery {
    private class State {
        var tier: Int = 1
        var attempts: Int = 0
        var correct: Int = 0
        var sinceTierChange: Int = 0
        val window: ArrayDeque<Boolean> = ArrayDeque()
        val latencies: MutableList<Long> = mutableListOf()
    }

    private val states: MutableMap<MathFamily, State> = mutableMapOf()

    private fun state(family: MathFamily): State = states.getOrPut(family) { State() }

    fun record(family: MathFamily, correct: Boolean, latencyMs: Long) {
        val s = state(family)
        s.attempts++
        if (correct) s.correct++
        s.latencies.add(latencyMs.coerceAtLeast(0L))
        s.window.addLast(correct)
        while (s.window.size > WINDOW) s.window.removeFirst()
        s.sinceTierChange++
        if (s.sinceTierChange >= 8 && s.window.isNotEmpty()) {
            val accuracy = s.window.count { it }.toFloat() / s.window.size
            if (accuracy >= 0.9f && s.tier < 3) {
                s.tier++
                s.sinceTierChange = 0
            } else if (accuracy < 0.7f && s.tier > 1) {
                s.tier--
                s.sinceTierChange = 0
            }
        }
    }

    fun stat(family: MathFamily): FamilyStat {
        val s = states[family] ?: return FamilyStat(0, 0, null)
        val sorted = s.latencies.sorted()
        val median = if (sorted.isEmpty()) null else {
            val mid = sorted.size / 2
            if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
        }
        return FamilyStat(s.attempts, s.correct, median)
    }

    fun allStats(): Map<MathFamily, FamilyStat> = MathFamily.values().associateWith { stat(it) }

    fun tierFor(family: MathFamily): Int = states[family]?.tier ?: 1

    private companion object { const val WINDOW = 12 }
}

/** Problem generation and family selection. Pure, with the [Random] injected. */
object MathEngine {

    fun generate(family: MathFamily, tier: Int, random: Random): MathProblem {
        val t = tier.coerceIn(1, 3)
        return when (family) {
            MathFamily.ADD_FACT -> {
                val maxSum = when (t) { 1 -> 20; 2 -> 50; else -> 100 }
                val a = random.nextInt(1, maxSum)
                val b = random.nextInt(1, maxSum - a + 1)
                MathProblem("$a + $b = ?", a + b, family, "Count on from $a by $b")
            }
            MathFamily.SUB_FACT -> {
                val maxSum = when (t) { 1 -> 20; 2 -> 50; else -> 100 }
                val a = random.nextInt(2, maxSum + 1)
                val b = random.nextInt(1, a)
                MathProblem("$a − $b = ?", a - b, family, "Count up from $b to $a")
            }
            MathFamily.MUL_FACT -> {
                val (x, y) = mulOperands(t, random)
                MathProblem("$x × $y = ?", x * y, family, mulHint(x, y))
            }
            MathFamily.DIV_FACT -> {
                val divisor = when (t) { 1 -> random.nextInt(2, 6); 2 -> random.nextInt(6, 10); else -> random.nextInt(11, 20) }
                val quotient = random.nextInt(2, 10)
                val dividend = divisor * quotient
                MathProblem("$dividend ÷ $divisor = ?", quotient, family, "Think: $divisor × ? = $dividend")
            }
            MathFamily.ADD_2D -> {
                val a = when (t) { 1 -> random.nextInt(11, 50); 2 -> random.nextInt(21, 90); else -> random.nextInt(31, 100) }
                var b = random.nextInt(10, 100)
                while (b % 10 == 0) b = random.nextInt(10, 100)
                val tens = b / 10 * 10
                val ones = b % 10
                MathProblem("$a + $b = ?", a + b, family, "$a + $b = $a + $tens + $ones")
            }
            MathFamily.SUB_2D -> {
                val a = when (t) { 1 -> random.nextInt(31, 71); 2 -> random.nextInt(41, 100); else -> random.nextInt(51, 100) }
                val b = random.nextInt(11, a)
                val borrowing = a % 10 < b % 10
                val hint = if (borrowing) {
                    "Borrow from the tens: $a − $b"
                } else {
                    "Subtract the tens, then the ones: $a − $b"
                }
                MathProblem("$a − $b = ?", a - b, family, hint)
            }
            MathFamily.MUL_2D -> {
                val tens = when (t) { 1 -> random.nextInt(1, 6); 2 -> random.nextInt(2, 10); else -> random.nextInt(3, 10) }
                val ones = random.nextInt(1, 10)
                val x = tens * 10 + ones
                val y = if (t == 1) random.nextInt(2, 6) else random.nextInt(2, 10)
                MathProblem("$x × $y = ?", x * y, family, "$x × $y = ${tens * 10 * y} + ${ones * y}")
            }
            MathFamily.ADD_CHAIN -> {
                val (x, y) = mulOperands(t, random)
                val product = x * y
                val c = random.nextInt(2, 21)
                val add = random.nextBoolean() || product <= c
                val answer = if (add) product + c else product - c
                val op = if (add) "+" else "−"
                MathProblem(
                    "$x × $y $op $c = ?", answer, family,
                    "Multiply first: $x × $y = $product, then $op $c",
                )
            }
        }
    }

    /**
     * Picks the next family. Non-interleaved: the weakest family (lowest accuracy,
     * then fewest attempts; unseen families first). Interleaved: weighted random
     * choice favouring unseen and weaker families.
     */
    fun pickFamily(mastery: MathMastery, random: Random, interleaved: Boolean): MathFamily {
        val families = MathFamily.values().toList()
        if (!interleaved) {
            val unseen = families.filter { mastery.stat(it).attempts == 0 }
            if (unseen.isNotEmpty()) return unseen.random(random)
            return families.minWithOrNull(
                compareBy<MathFamily> { mastery.stat(it).let { s -> if (s.attempts == 0) 0f else s.correct.toFloat() / s.attempts } }
                    .thenBy { mastery.stat(it).attempts }
                    .thenByDescending { mastery.stat(it).medianLatencyMs ?: 0L },
            ) ?: families.first()
        }
        var total = 0.0
        val weights = families.map { fam ->
            val s = mastery.stat(fam)
            val w = if (s.attempts == 0) 3.0 else 1.0 + (1.0 - s.correct.toDouble() / s.attempts) * 3.0
            total += w
            w
        }
        var pick = random.nextDouble() * total
        for ((index, w) in weights.withIndex()) {
            pick -= w
            if (pick <= 0.0) return families[index]
        }
        return families.last()
    }

    /** Multiplication operands by tier: t1 a ×2–5, t2 ×6–9, t3 11–19, times a digit; order randomised. */
    private fun mulOperands(tier: Int, random: Random): Pair<Int, Int> {
        val big = when (tier) {
            1 -> random.nextInt(2, 6)
            2 -> random.nextInt(6, 10)
            else -> random.nextInt(11, 20)
        }
        val digit = random.nextInt(2, 10)
        return if (random.nextBoolean()) big to digit else digit to big
    }

    private fun mulHint(x: Int, y: Int): String {
        val big = maxOf(x, y)
        val small = minOf(x, y)
        return if (big >= 10) {
            val tens = big / 10 * 10
            val ones = big % 10
            if (ones == 0) "$x × $y = $tens × $small" else "$x × $y = ${tens}×$small + $ones×$small"
        } else {
            "$x × $y: $big groups of $small"
        }
    }
}
