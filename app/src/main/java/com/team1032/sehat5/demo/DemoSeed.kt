package com.team1032.sehat5.demo

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import kotlin.math.roundToInt

/**
 * Demo data for "Amma, 72" (CLAUDE.md, Demo mode). Pure Kotlin so DemoSeedTriggersAlertTest
 * (Neerav, scoring/) runs the real ScoringEngine on it.
 *
 * 7 checks over 3 weeks, days before now: 21, 18, 15, 12, 9, 4.5, 0 (the last at now minus 1 hour).
 * - First 4 steady: chair-rise about 11 s (baseline = median of the first 3).
 * - Last 3 slower: 13.6, 14.1, 14.6 s (+24% to +33%, past the +20% line) and they span 9 days.
 *   So PRD §6 rule (a) "3 of the last 4 valid checks past threshold, spanning at least 7 days"
 *   holds on the seed alone AND after one more normal live check is added (the filmed demo check),
 *   as Neerav asked on 12-18.
 * - Hearing, memory, mood and vitality stay steady, so the alert is about one thing.
 * - No grip rows: grip is P1 and may not ship, and the demo must not show a number the app can't measure.
 * sessionId is the check's ordinal (1..7); the seeder maps it to real session rows.
 */
object DemoSeed {
    const val NAME = "Amma"
    const val AGE = 72
    private const val DAY = 24L * 60 * 60 * 1000

    private val daysBefore = listOf(21.0, 18.0, 15.0, 12.0, 9.0, 4.5, 0.0)
    private val stsTime = listOf(11.2, 10.8, 11.0, 11.1, 13.6, 14.1, 14.6)
    private val din = listOf(-8.5, -8.1, -8.8, -8.3, -8.6, -8.2, -8.4)
    const val CHECKS = 7
    private const val MASS_KG = 58.0

    /** Time of check [i] (0-based), the last at now minus 1 hour. */
    fun takenAt(i: Int, now: Long): Long = now - 60 * 60 * 1000 - (daysBefore[i] * DAY).toLong()

    fun measurements(personId: Long, now: Long): List<Measurement> = (0 until CHECKS).flatMap { i ->
        val t = takenAt(i, now)
        val sid = (i + 1).toLong()
        fun m(cap: Capacity, metric: String, v: Double, unit: String, flag: Boolean?, q: Float = 0.9f) =
            Measurement(personId, sid, cap, metric, v, unit, flag, q, takenAt = t)
        val time = stsTime[i]
        // Leg power falls as time rises (power is inversely proportional to time in Alcázar's equation).
        val power = (MASS_KG * 9.81 * 0.43 * 5 / time * 10).roundToInt() / 10.0
        listOf(
            m(Capacity.HEARING, Metrics.NOISE_DBFS, -52.0, "dBFS", null),
            m(Capacity.MOBILITY, Metrics.STS_TIME_S, time, "s", time > 14.0),
            m(Capacity.MOBILITY, Metrics.STS_RISES, 5.0, "rises", null),
            m(Capacity.MOBILITY, Metrics.STS_POWER_W, power, "W", null),
            m(Capacity.MOBILITY, Metrics.STS_POWER_WKG, (power / MASS_KG * 100).roundToInt() / 100.0, "W/kg", null),
            m(Capacity.HEARING, Metrics.DIN_SRT_DB, din[i], "dB", false),
            m(Capacity.MOOD, Metrics.MOOD_YES, 0.0, "yes_count", false, 1f),
            m(Capacity.VITALITY, Metrics.VITALITY_YES, 0.0, "yes_count", false, 1f),
            m(Capacity.VISION, com.team1032.sehat5.steps.questions.Vision.VISION_YES, 0.0, "yes_count", false, 1f),
            m(Capacity.COGNITION, Metrics.RECALL_WORDS, 3.0, "words", false, 1f),
            m(Capacity.COGNITION, Metrics.ORIENTATION_CORRECT, 3.0, "of_3", false, 1f),
        )
    }
}
