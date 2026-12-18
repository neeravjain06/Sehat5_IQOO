package com.team1032.sehat5.sensing.pose

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.scoring.Thresholds

private const val G = 9.81

/**
 * Mean sit-to-stand power, Alcázar et al. 2018 (Exp Gerontol 112:38-43), defined on 5 full repetitions:
 * P = 0.9 · m · g · (0.5 · height − chair) / (t_full5 · 0.1). Null when it can't be computed honestly.
 */
fun legPowerW(weightKg: Double?, heightCm: Int?, chairCm: Int, tFull5S: Double?): Double? {
    if (weightKg == null || heightCm == null || tFull5S == null || weightKg <= 0 || tFull5S <= 0) return null
    val lift = 0.5 * heightCm / 100.0 - chairCm / 100.0
    if (lift <= 0) return null
    return 0.9 * weightKg * G * lift / (tFull5S * 0.1)
}

/**
 * Detector result -> Measurements, per the 12-18 conventions in SYNC.md:
 * completed -> sts_time_s (WHO flag > 14 s) + rises + full time + power if known;
 * not completed -> sts_rises = n with whoFlag = true, no time; STOP / tracking lost -> NOT_DONE.
 * sessionId = 0: the orchestrator stamps the real one.
 */
fun StsResult.toMeasurements(person: Person, takenAt: Long, quality: Float): List<Measurement> {
    fun m(metric: String, value: Double, unit: String, who: Boolean?) = Measurement(
        personId = person.id, sessionId = 0, capacity = Capacity.MOBILITY, metric = metric, value = value,
        unit = unit, whoFlag = who, quality = quality, takenAt = takenAt,
    )
    if (stopped) return listOf(notDone(person, takenAt, NotDoneReasons.STOP))
    if (trackingLost) return listOf(notDone(person, takenAt, NotDoneReasons.TRACKING))
    if (!completed || tStand5S == null) return listOf(m(Metrics.STS_RISES, rises.toDouble(), "rises", true))

    val out = mutableListOf(
        m(Metrics.STS_TIME_S, tStand5S, "s", tStand5S > Thresholds.STS_WHO_MAX_S),
        m(Metrics.STS_RISES, rises.toDouble(), "rises", null),
    )
    tFull5S?.let { out += m(Metrics.STS_FULL_TIME_S, it, "s", null) }
    legPowerW(person.weightKg, person.heightCm, person.chairCm, tFull5S)?.let { p ->
        out += m(Metrics.STS_POWER_W, p, "W", null)
        out += m(Metrics.STS_POWER_WKG, p / person.weightKg!!, "W/kg", null)
    }
    return out
}

/** STOP, safety-gate "no", or tracking lost: one NOT_DONE row so "couldn't measure twice" can fire. */
fun notDone(person: Person, takenAt: Long, reason: String) = Measurement(
    personId = person.id, sessionId = 0, capacity = Capacity.MOBILITY, metric = Metrics.STS_TIME_S,
    value = 0.0, unit = "s", whoFlag = null, quality = 0f, notDone = true, notDoneReason = reason, takenAt = takenAt,
)
