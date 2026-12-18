package com.team1032.sehat5.ui.results

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics

/**
 * The one number per capacity that the trend line shows (PRD §5.7, P0 #11). Mood and vitality are
 * yes/no answers, so they get no line. Hearing gets a line but no number: rule 5, a trend not a grade.
 */
enum class TrendKind(val metric: String, val showNumber: Boolean, val higherIsWorse: Boolean) {
    STANDING(Metrics.STS_TIME_S, showNumber = true, higherIsWorse = true),
    RECALL(Metrics.RECALL_WORDS, showNumber = true, higherIsWorse = false),
    HEARING(Metrics.DIN_SRT_DB, showNumber = false, higherIsWorse = true),
    ;

    companion object {
        fun of(c: Capacity): TrendKind? = when (c) {
            Capacity.MOBILITY -> STANDING
            Capacity.COGNITION -> RECALL
            Capacity.HEARING -> HEARING
            else -> null
        }
    }
}

data class TrendPoint(val takenAt: Long, val value: Double)

/** Valid points only (same rule as scoring: done, quality ≥ 0.5), oldest first, last [max]. */
fun trendPoints(history: List<Measurement>, metric: String, max: Int = 12): List<TrendPoint> =
    history.asSequence()
        .filter { it.metric == metric && !it.notDone && it.quality >= 0.5f }
        .sortedBy { it.takenAt }
        .map { TrendPoint(it.takenAt, it.value) }
        .toList()
        .takeLast(max)

/** "11.0" for seconds, "3" for words. */
fun formatValue(kind: TrendKind, v: Double): String = when (kind) {
    TrendKind.RECALL -> v.toInt().toString()
    else -> String.format(java.util.Locale.US, "%.1f", v)
}
