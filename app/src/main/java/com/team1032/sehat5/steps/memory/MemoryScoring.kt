package com.team1032.sehat5.steps.memory

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/** Pure scoring for the memory step (PRD §5.4). Flag: fewer than 3 words, or any orientation answer wrong. */
object MemoryScoring {
    /** Word keys, matching R.array.memory_words and Grammars.RECALL_WORDS: flower, door, rice, leaf, window, lentils, tree, chair, roti. */
    val WORD_KEYS = listOf("flower", "door", "rice", "leaf", "window", "dal", "tree", "chair", "roti")

    /** Three categories of three: plants, household things, food. */
    val CATEGORIES = listOf(listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8))

    /**
     * The 3 words to learn this check: one from each category, chosen from [seed]. New words every
     * check stop people learning the list (Neerav, after phone runs, 12-18); one per category keeps every
     * check equally hard, so recall stays comparable against the person's baseline.
     */
    fun pick(seed: Long): List<Int> {
        val r = kotlin.random.Random(seed)
        return CATEGORIES.map { it[r.nextInt(it.size)] }
    }

    /** Correct words recalled. Tapping a distractor never subtracts (we score memory, not caution). */
    fun recall(picked: Set<Int>, targets: Collection<Int>): Int = picked.count { it in targets }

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
