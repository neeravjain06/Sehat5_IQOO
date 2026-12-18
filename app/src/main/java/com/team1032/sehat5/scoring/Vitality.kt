package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Measurement

/**
 * Vitality from weekly weight and daily meal taps (Neerav's call 12-18, replacing the appetite question over time).
 * Metric names are proposed for core/model `Metrics`; TODO(both): move them there once Sahil agrees (rule 8).
 */
object Vitality {
    const val WEIGHT_KG = "weight_kg"
    /** Mean meals per day over the last 7 days of taps, written once per check. */
    const val MEALS_PER_DAY = "meals_per_day"

    private const val DAY_MS = 86_400_000.0

    /**
     * ICOPE vitality: weight loss of more than [Thresholds.WEIGHT_LOSS_KG] in the last
     * [Thresholds.WEIGHT_WINDOW_DAYS]. Compares [newKg] with the heaviest valid weight in that window, so a slow
     * slide over several weeks counts as well as a sudden drop. Call it when saving a weight; put the result
     * in that Measurement's whoFlag.
     */
    fun weightLossFlag(history: List<Measurement>, newKg: Double, now: Long): Boolean {
        val from = now - Thresholds.WEIGHT_WINDOW_DAYS * DAY_MS
        val heaviest = history
            .filter { it.metric == WEIGHT_KG && !it.notDone && it.takenAt in from.toLong()..<now }
            .maxOfOrNull { it.value } ?: return false
        return heaviest - newKg > Thresholds.WEIGHT_LOSS_KG
    }
}
