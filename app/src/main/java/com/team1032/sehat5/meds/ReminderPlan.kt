package com.team1032.sehat5.meds

import com.team1032.sehat5.core.data.db.Slots
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Pure timing for medicine reminders (no Android), so it is unit-tested. */
object ReminderPlan {
    /** Default minutes after midnight per slot: 08:00, 13:00, 19:00, 21:00. Family can change them. */
    val DEFAULTS = mapOf(Slots.MORNING to 8 * 60, Slots.NOON to 13 * 60, Slots.EVENING to 19 * 60, Slots.NIGHT to 21 * 60)

    data class Next(val at: Long, val slot: Int, val day: Int)

    /**
     * The next reminder after [now] for the slots in [usedSlots] (bitmask), or null if no slot is used.
     * [doneToday]: slots already marked taken today are skipped for today.
     */
    fun next(now: Long, usedSlots: Int, minutes: Map<Int, Int> = DEFAULTS, zone: ZoneId = ZoneId.systemDefault(), doneToday: Int = 0): Next? {
        if (usedSlots == 0) return null
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        for (d in 0..1) {
            val date = today.plusDays(d.toLong())
            val candidates = Slots.ALL.filter { usedSlots and it != 0 }
                .filter { d > 0 || doneToday and it == 0 }
                .map { it to at(date, minutes.getValue(it), zone) }
                .filter { it.second > now }
                .sortedBy { it.second }
            candidates.firstOrNull()?.let { (slot, t) -> return Next(t, slot, dayKey(date)) }
        }
        return null
    }

    /**
     * The slots to remind about when the alarm for [slot] rings at [now]. Alarms are inexact, so by the
     * time it rings another slot (set to the same time, or a few minutes later) may be due as well; it
     * would never get its own alarm, because [next] only looks ahead.
     */
    fun ringNow(slot: Int, day: Int, now: Long, usedSlots: Int, minutes: Map<Int, Int> = DEFAULTS, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        if (day != dayKey(now, zone)) return listOf(slot)
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val from = minutes.getValue(slot)
        return listOf(slot) + Slots.ALL.filter { it != slot && usedSlots and it != 0 && minutes.getValue(it) >= from && at(date, minutes.getValue(it), zone) <= now }
    }

    fun at(date: LocalDate, minuteOfDay: Int, zone: ZoneId): Long =
        date.atStartOfDay(zone).plusMinutes(minuteOfDay.toLong()).toInstant().toEpochMilli()

    fun dayKey(date: LocalDate): Int = date.year * 10000 + date.monthValue * 100 + date.dayOfMonth

    fun dayKey(now: Long, zone: ZoneId = ZoneId.systemDefault()): Int = dayKey(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())

    /** "08:00,13:00,19:00,21:00" <-> per-slot minutes (DataStore keeps it as text). */
    fun encode(m: Map<Int, Int>): String = Slots.ALL.joinToString(",") { s -> m.getValue(s).let { "%02d:%02d".format(it / 60, it % 60) } }

    fun decode(s: String?): Map<Int, Int> {
        val parts = s?.split(",")?.mapNotNull { p -> p.split(":").takeIf { it.size == 2 }?.let { (h, m) -> h.toIntOrNull()?.times(60)?.plus(m.toIntOrNull() ?: 0) } }
        return if (parts == null || parts.size != 4 || parts.any { it !in 0 until 24 * 60 }) DEFAULTS else Slots.ALL.zip(parts).toMap()
    }

    /** Taken doses / expected doses over the last 7 days (information only, never scored). */
    fun weekCounts(slotsPerMedicine: List<Int>, takenCount: Int): Pair<Int, Int> =
        takenCount to slotsPerMedicine.sumOf { Integer.bitCount(it) } * 7
}
