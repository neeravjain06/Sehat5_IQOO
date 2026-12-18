package com.team1032.sehat5.steps.memory

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** Pure scoring for the memory step (PRD §5.4). Flag: fewer than 3 words, or any orientation answer wrong. */
object MemoryScoring {
    /** Index of the 3 target words in [WORD_KEYS]; the other 6 are same-category distractors. */
    val TARGETS = setOf(0, 1, 2)

    /** Word keys in grid order before shuffling: flower, door, rice, then leaf, window, lentils, tree, chair, roti. */
    val WORD_KEYS = listOf("flower", "door", "rice", "leaf", "window", "dal", "tree", "chair", "roti")

    /** Correct words recalled. Tapping a distractor never subtracts (we score memory, not caution). */
    fun recall(picked: Set<Int>): Int = picked.count { it in TARGETS }

    fun recallFlag(recalled: Int) = recalled < 3

    /** Month 1..12 and weekday (Monday = 1) as of [now] in [zone]. */
    fun truth(now: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Int, Int> {
        val d = Instant.ofEpochMilli(now).atZone(zone)
        return d.monthValue to d.dayOfWeek.value
    }

    /**
     * Orientation answers: month 1..12, weekday 1..7 (Monday = 1), place key.
     * Returns how many of the 3 are right.
     */
    fun orientation(month: Int, weekday: Int, place: String, now: Long, usualPlace: String = "home", zone: ZoneId = ZoneId.systemDefault()): Int {
        val (m, w) = truth(now, zone)
        return listOf(month == m, weekday == w, place == usualPlace).count { it }
    }

    fun orientationFlag(correct: Int) = correct < 3

    /** A stable shuffle per session, so the grid doesn't put the 3 targets first. */
    fun gridOrder(seed: Long): List<Int> = WORD_KEYS.indices.shuffled(kotlin.random.Random(seed))

    val WEEKDAYS: List<DayOfWeek> = DayOfWeek.entries
}
