package com.brainforge.domain.engines

import com.brainforge.domain.model.SrsItem

/** Leitner-style box scheduler. Success grows the interval; failure relearns in 10 minutes. */
object SrsScheduler {
    val INTERVALS_DAYS: List<Int> = listOf(0, 1, 3, 7, 16, 35, 75, 120)

    private const val DAY_MS: Long = 86_400_000L
    private const val RELEARN_MS: Long = 10L * 60_000L

    fun apply(item: SrsItem, success: Boolean, nowMs: Long): SrsItem {
        val box = item.box.coerceIn(0, 7)
        return if (success) {
            val newBox = minOf(box + 1, 7)
            item.copy(
                box = newBox,
                dueAtMs = nowMs + INTERVALS_DAYS[newBox] * DAY_MS,
                lapses = item.lapses,
                lastSuccess = true,
                lastIntervalDays = INTERVALS_DAYS[newBox],
            )
        } else {
            item.copy(
                box = maxOf(0, box - 1),
                dueAtMs = nowMs + RELEARN_MS,
                lapses = item.lapses + 1,
                lastSuccess = false,
                lastIntervalDays = 0,
            )
        }
    }
}

/** 36 everyday word -> meaning starter pairs (front = word, back = meaning). */
object StarterDeck {
    val items: List<Pair<String, String>> = listOf(
        "serendipity" to "a happy accident",
        "ephemeral" to "lasting a very short time",
        "pragmatic" to "practical rather than idealistic",
        "meticulous" to "careful and precise",
        "candid" to "honest and straightforward",
        "resilient" to "able to recover from difficulty",
        "ambiguous" to "having more than one possible meaning",
        "concise" to "brief and clear",
        "break the ice" to "ease initial social awkwardness",
        "piece of cake" to "something very easy to do",
        "once in a blue moon" to "very rarely",
        "hit the books" to "start studying seriously",
        "photosynthesis" to "how plants make food from light",
        "gravity" to "the force that pulls objects toward each other",
        "evaporation" to "a liquid turning into vapor",
        "ecosystem" to "living things and their environment together",
        "habitat" to "the natural home of a plant or animal",
        "bacteria" to "microscopic living organisms",
        "horizon" to "the line where earth and sky appear to meet",
        "ubiquitous" to "present everywhere at once",
        "articulate" to "able to express ideas clearly",
        "diligent" to "showing steady earnest effort",
        "frugal" to "careful not to waste money",
        "generate" to "to produce or create",
        "predict" to "to say what will happen in future",
        "compare" to "to examine similarities and differences",
        "rely" to "to depend on something for support",
        "consent" to "permission to do something",
        "annual" to "happening once every year",
        "decade" to "a period of ten years",
        "century" to "a period of one hundred years",
        "miniature" to "a very small copy of something",
        "transparent" to "clear enough to see through",
        "anticipate" to "to expect or prepare for something",
        "consequence" to "a result of an action",
        "perspective" to "a particular way of seeing things",
    )
}
