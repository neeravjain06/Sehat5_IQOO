package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.ScoringEngine
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.scoring.Thresholds.BASELINE_N
import com.team1032.sehat5.scoring.Thresholds.MIN_QUALITY
import com.team1032.sehat5.scoring.Thresholds.SUSTAINED_HITS
import com.team1032.sehat5.scoring.Thresholds.SUSTAINED_MIN_DAYS
import com.team1032.sehat5.scoring.Thresholds.SUSTAINED_WINDOW
import com.team1032.sehat5.scoring.Thresholds.WHO_REPEAT_MIN_DAYS

/**
 * Drops measurements taken before a manual baseline reset of their metric (PRD §6), so the
 * baseline rebuilds from the next 3 valid checks. Call before [ScoringEngine.assess] / [ScoringEngine.decide].
 */
fun applyResets(history: List<Measurement>, resets: Map<String, Long>): List<Measurement> =
    history.filter { m -> resets[m.metric]?.let { m.takenAt >= it } ?: true }

/**
 * PRD §6 rules. One check = one sessionId. reasonKey = "<capacity>_<kind>", for example
 * "mobility_sustained_change"; kinds: ok, watch_change, watch_who, sustained_change, sustained_who,
 * not_done, not_done_twice. deltaPct is % for percent metrics and absolute dB/words for SRT and recall.
 */
class RulesScoringEngine : ScoringEngine {

    override fun assess(history: List<Measurement>, now: Long): List<CapacityAssessment> {
        // Low-quality results are ignored entirely; NOT_DONE rows are kept for the "twice" rule.
        // Room noise is context, not a capacity result: it must not mask a NOT_DONE step.
        val usable = history.filter {
            it.takenAt <= now && it.metric != Metrics.NOISE_DBFS && (it.notDone || it.quality >= MIN_QUALITY)
        }
        val sessionTime = usable.groupBy { it.sessionId }.mapValues { (_, ms) -> ms.minOf { it.takenAt } }
        return usable.groupBy { it.capacity }
            .map { (cap, ms) -> assessCapacity(cap, ms, sessionTime) }
            .sortedBy { it.capacity }
    }

    override fun decide(history: List<Measurement>, mode: Mode, now: Long): AlertDecision {
        val assessments = assess(history, now)
        val sustained = assessments.filter { it.status == Status.NEEDS_ATTENTION }

        // ASHA: any WHO flag on the latest check goes straight to referral (ICOPE Step 1 positive).
        val latest = history.filter { it.takenAt <= now }.maxByOrNull { it.takenAt }?.sessionId
        val whoNow = if (mode == Mode.ASHA && latest != null) {
            history.filter { it.sessionId == latest && it.isValid() && it.whoFlag == true }
                .map { it.capacity }.toSet()
        } else emptySet()

        val caps = (sustained.map { it.capacity } + whoNow).distinct().sorted()
        return AlertDecision(
            familyAlert = sustained.isNotEmpty(),
            ashaReferral = whoNow.isNotEmpty(),
            capacities = caps,
            reasonKeys = assessments.filter { it.capacity in caps }.map { it.reasonKey },
        )
    }

    private class Point(val sessionId: Long, val t: Long, val value: Double, val delta: Double?, val past: Boolean)
    private class Trend(val metric: String, val baseline: Double?, val points: List<Point>) {
        val sustained: Boolean
            get() = points.takeLast(SUSTAINED_WINDOW).filter { it.past }
                .let { hits -> hits.size >= SUSTAINED_HITS && days(hits.first().t, hits.last().t) >= SUSTAINED_MIN_DAYS }
    }

    private fun trend(metric: String, rule: Decline, ms: List<Measurement>): Trend {
        val valid = ms.filter { it.metric == metric && !it.notDone }.sortedBy { it.takenAt }.distinctBy { it.sessionId }
        val baseline = if (valid.size >= BASELINE_N) median(valid.take(BASELINE_N).map { it.value }) else null
        val points = valid.mapIndexed { i, m ->
            // Until the baseline exists only WHO flags apply; the baseline checks are not compared to themselves.
            val delta = if (baseline != null && i >= BASELINE_N) rule.delta(baseline, m.value) else null
            Point(m.sessionId, m.takenAt, m.value, delta, delta != null && rule.isPast(delta))
        }
        return Trend(metric, baseline, points)
    }

    private fun assessCapacity(cap: Capacity, ms: List<Measurement>, sessionTime: Map<Long, Long>): CapacityAssessment {
        val checks = ms.groupBy { it.sessionId }.entries.sortedBy { sessionTime.getValue(it.key) }
        val latestId = checks.last().key
        val trends = Thresholds.decline.mapNotNull { (metric, rule) ->
            if (ms.any { it.metric == metric }) trend(metric, rule, ms) else null
        }

        val validChecks = checks.filter { (_, c) -> c.any { !it.notDone } }
        val flagged = { c: List<Measurement> -> c.any { !it.notDone && it.whoFlag == true } }
        val sustainedWho = validChecks.size >= 2 && validChecks.takeLast(2).all { flagged(it.value) } &&
            days(sessionTime.getValue(validChecks[validChecks.size - 2].key), sessionTime.getValue(validChecks.last().key)) >= WHO_REPEAT_MIN_DAYS

        val latestNotDone = checks.last().value.all { it.notDone }
        val prevNotDone = checks.size >= 2 && checks[checks.size - 2].value.all { it.notDone }
        val pastNow = trends.firstOrNull { t -> t.points.lastOrNull()?.let { it.sessionId == latestId && it.past } == true }
        val sustainedTrend = trends.firstOrNull { it.sustained }

        // ponytail: "same step NOT_DONE twice" is checked per capacity; each capacity is one step today.
        val (status, kind) = when {
            sustainedTrend != null -> Status.NEEDS_ATTENTION to "sustained_change"
            sustainedWho -> Status.NEEDS_ATTENTION to "sustained_who"
            latestNotDone && prevNotDone -> Status.WATCH to "not_done_twice"
            latestNotDone -> Status.NOT_DONE to "not_done"
            pastNow != null -> Status.WATCH to "watch_change"
            flagged(checks.last().value) -> Status.WATCH to "watch_who"
            else -> Status.OK to "ok"
        }

        val shown = sustainedTrend ?: pastNow ?: trends.firstOrNull { it.points.isNotEmpty() }
        val lastValue = shown?.points?.lastOrNull()?.value
            ?: ms.filter { !it.notDone }.maxByOrNull { it.takenAt }?.value
        return CapacityAssessment(
            capacity = cap,
            status = status,
            baseline = shown?.baseline,
            latest = lastValue,
            deltaPct = shown?.points?.lastOrNull()?.delta,
            reasonKey = "${cap.name.lowercase()}_$kind",
        )
    }

    private fun Measurement.isValid() = !notDone && quality >= MIN_QUALITY
}

private const val DAY_MS = 86_400_000.0
// Whole days, so Mon 10:00 -> Thu 09:00 still counts as 3. ponytail: rounding, not calendar dates;
// use LocalDate in the person's zone if a check near midnight ever matters.
private fun days(from: Long, to: Long) = Math.round((to - from) / DAY_MS).toDouble()

private fun median(xs: List<Double>): Double = xs.sorted().let { s ->
    if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2.0
}
