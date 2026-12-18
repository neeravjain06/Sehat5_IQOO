package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Metrics
import kotlin.math.abs

/** Every scoring constant (PRD §6). Tune here, nowhere else. */
object Thresholds {
    /** A step counts only with quality at or above this, and not NOT_DONE. */
    const val MIN_QUALITY = 0.5f

    /** Baseline = median of the first N valid values per metric. Fixed, never rolling. */
    const val BASELINE_N = 3

    /** Sustained (a): past threshold on HITS of the last WINDOW valid checks, hits spanning MIN_DAYS. */
    const val SUSTAINED_WINDOW = 4
    const val SUSTAINED_HITS = 3
    const val SUSTAINED_MIN_DAYS = 7.0

    /** Sustained (b): WHO flag on 2 valid checks in a row, at least this many days apart. */
    const val WHO_REPEAT_MIN_DAYS = 3.0

    /** ICOPE chair-rise cut-off: 5 rises slower than this (or not completed) is a WHO flag. */
    const val STS_WHO_MAX_S = 14.0

    /** ICOPE vitality: losing more than this many kg within the window is a WHO flag ([Vitality.weightLossFlag]). */
    const val WEIGHT_LOSS_KG = 3.0
    const val WEIGHT_WINDOW_DAYS = 90.0

    /** Decline against own baseline. Sign says which way is worse. */
    val decline: Map<String, Decline> = linkedMapOf(
        Metrics.STS_TIME_S to Decline(limit = +20.0, percent = true),   // slower
        Metrics.STS_POWER_WKG to Decline(limit = -15.0, percent = true), // weaker
        Metrics.DIN_SRT_DB to Decline(limit = +3.0, percent = false),    // dB, above test-retest noise
        Metrics.RECALL_WORDS to Decline(limit = -1.0, percent = false),  // words
        Metrics.GRIP_INDEX to Decline(limit = -20.0, percent = true),
        Vitality.MEALS_PER_DAY to Decline(limit = -1.0, percent = false), // a whole meal a day fewer than usual
    )
}

/**
 * [limit] > 0 means a rise is worse, < 0 means a drop is worse.
 * [percent]: delta is % of baseline; otherwise it is the absolute difference (dB, words).
 */
data class Decline(val limit: Double, val percent: Boolean) {
    fun delta(baseline: Double, value: Double): Double = when {
        !percent -> value - baseline
        abs(baseline) < 1e-9 -> 0.0 // no meaningful % change from a zero baseline
        else -> (value - baseline) / abs(baseline) * 100.0
    }

    fun isPast(delta: Double): Boolean = if (limit > 0) delta >= limit else delta <= limit
}
