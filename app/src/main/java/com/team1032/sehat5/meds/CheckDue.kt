package com.team1032.sehat5.meds

import com.team1032.sehat5.core.model.Measurement
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * When the next check is due (daily in Family mode; the product owner changed this from the PRD's weekly on 12-20). Pure, so it is unit-tested.
 * The due day is [CADENCE_DAYS] calendar day after the last check; the reminder rings once that day at
 * [minuteOfDay], and once a day after that until a check is done. Nobody is nagged twice a day.
 */
object CheckDue {
    const val CADENCE_DAYS = 1L

    /** 9:00, an hour after the default morning medicine time, so the two don't ring together. */
    const val DEFAULT_MINUTE = 9 * 60

    private fun date(t: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()

    /** When something was last really measured. A check stopped at once leaves only "not done" rows and must not push the reminder out. */
    fun lastDone(history: List<Measurement>): Long? = history.filter { !it.notDone }.maxOfOrNull { it.takenAt }

    fun dueDate(lastCheckAt: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = date(lastCheckAt, zone).plusDays(CADENCE_DAYS)

    /** Calendar days until the check is due; 0 means today, negative means overdue. Null before the first check. */
    fun daysLeft(lastCheckAt: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? =
        lastCheckAt?.let { ChronoUnit.DAYS.between(date(now, zone), dueDate(it, zone)) }

    /**
     * The next time to ring, strictly after [now]. Before the first check: tomorrow at [minuteOfDay]
     * (the first check is usually done at setup, so this is a gentle nudge if it was skipped).
     */
    fun nextRing(lastCheckAt: Long?, now: Long, minuteOfDay: Int = DEFAULT_MINUTE, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = date(now, zone)
        var day = lastCheckAt?.let { maxOf(dueDate(it, zone), today) } ?: today.plusDays(1)
        var t = ReminderPlan.at(day, minuteOfDay, zone)
        if (t <= now) { day = day.plusDays(1); t = ReminderPlan.at(day, minuteOfDay, zone) }
        return t
    }
}
