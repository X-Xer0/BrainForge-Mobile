package com.brainforge.domain.engines

import kotlin.random.Random

object DigitSpanEngine {
    /**
     * [length] digits 0..9. Repeats are allowed, but three identical digits in a
     * row are never generated (a third repeat of the same digit is excluded).
     */
    fun sequence(length: Int, random: Random): List<Int> {
        val count = length.coerceAtLeast(0)
        val result = mutableListOf<Int>()
        while (result.size < count) {
            val banned = if (result.size >= 2 && result[result.size - 1] == result[result.size - 2]) {
                result[result.size - 1]
            } else {
                -1
            }
            var digit = random.nextInt(0, 10)
            while (digit == banned) digit = random.nextInt(0, 10)
            result.add(digit)
        }
        return result
    }

    fun backwardOf(seq: List<Int>): List<Int> = seq.reversed()
}

/**
 * Digit-span staircase: 2 trials per length. At least 1 correct advances
 * (finishing at length 12); zero correct discontinues.
 */
class DigitSpanStaircase(initialLength: Int) {
    var length: Int = initialLength.coerceIn(2, 10)
    var best: Int = 0
    var finished: Boolean = false
    private var trialsAtLength: Int = 0
    private var correctAtLength: Int = 0

    fun record(correct: Boolean) {
        if (finished) return
        trialsAtLength++
        if (correct) correctAtLength++
        if (trialsAtLength < 2) return

        if (correctAtLength >= 1) {
            best = length
            if (length == 12) {
                finished = true
            } else {
                length++
                trialsAtLength = 0
                correctAtLength = 0
            }
        } else {
            best = maxOf(best, length - 1)
            finished = true
        }
    }
}
