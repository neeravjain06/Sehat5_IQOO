package com.team1032.sehat5.ui.asha

import com.team1032.sehat5.core.data.LinkMerge
import com.team1032.sehat5.core.data.db.AlertKinds
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import java.time.Instant
import java.time.ZoneId

/** What one phone did over a period: the "value in numbers" an ASHA or a programme can report. */
data class ImpactNumbers(
    val eldersScreened: Int = 0,
    val checks: Int = 0,
    /** Median length of a finished check, in minutes; null with no timed checks. */
    val medianMinutes: Double? = null,
    val referralsSent: Int = 0,
    val sawDoctor: Int = 0,
)

/**
 * Counts from the phone's own records. Demo people never count, so the numbers can be quoted as real.
 * Only finished checks count; a referral counts once per person per day, so a re-send isn't double-counted.
 * Checks are the ASHA's own work: an elder's self-checks that arrived in an update file ([linkedIds] are the
 * people who send from their phone) never count, though a flagged one still puts them on the referral list.
 */
object Impact {
    const val DAY_MS = 24L * 3600 * 1000

    fun compute(
        sessions: List<CheckSessionEntity>, alerts: List<AlertLogEntity>, demoIds: Set<Long>, since: Long = 0,
        zone: ZoneId = ZoneId.systemDefault(), linkedIds: Set<Long> = emptySet(),
    ): ImpactNumbers {
        val s = sessions.filter {
            it.completed && !it.isDemo && it.personId !in demoIds && it.startedAt >= since && LinkMerge.countsAsAshaWork(it, linkedIds)
        }
        val a = alerts.filter { it.personId !in demoIds && it.at >= since }
        fun perPersonDay(kind: String) = a.filter { it.kind == kind }.map { it.personId to Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.distinct().size
        return ImpactNumbers(
            eldersScreened = s.map { it.personId }.distinct().size,
            checks = s.size,
            medianMinutes = median(s.mapNotNull { it.durationS }.filter { it > 0 })?.let { it / 60.0 },
            referralsSent = perPersonDay(AlertKinds.ASHA_REFERRAL),
            sawDoctor = perPersonDay(AlertKinds.REFERRAL_DONE),
        )
    }

    fun median(xs: List<Int>): Double? {
        if (xs.isEmpty()) return null
        val v = xs.sorted()
        val m = v.size / 2
        return if (v.size % 2 == 1) v[m].toDouble() else (v[m - 1] + v[m]) / 2.0
    }

    /** The latest "saw the doctor" for this person that is newer than their latest check, else null. */
    fun doneAt(alerts: List<AlertLogEntity>, lastCheckAt: Long): Long? =
        alerts.filter { it.kind == AlertKinds.REFERRAL_DONE && it.at >= lastCheckAt }.maxOfOrNull { it.at }
}
