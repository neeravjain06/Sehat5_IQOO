package com.team1032.sehat5

import com.team1032.sehat5.meds.CheckDue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CheckDueTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun t(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun noCheckYet() {
        assertNull(CheckDue.daysLeft(null, t(10, 12), zone))
        assertEquals(t(11, 9), CheckDue.nextRing(null, t(10, 12), zone = zone))  // tomorrow morning, not right now
    }

    @Test fun daysLeftCountsCalendarDays() {
        val last = t(1, 20)                                   // checked on the evening of the 1st
        assertEquals(7L, CheckDue.daysLeft(last, t(1, 21), zone))
        assertEquals(1L, CheckDue.daysLeft(last, t(7, 23, 59), zone))
        assertEquals(0L, CheckDue.daysLeft(last, t(8, 0, 1), zone))   // due on the 8th whatever the hour
        assertEquals(-2L, CheckDue.daysLeft(last, t(10, 9), zone))    // overdue
    }

    @Test fun ringsOnTheDueMorning() = assertEquals(t(8, 9), CheckDue.nextRing(t(1, 20), t(2, 10), zone = zone))

    @Test fun dueTodayButPastNineRingsTomorrow() = assertEquals(t(9, 9), CheckDue.nextRing(t(1, 20), t(8, 9, 30), zone = zone))

    @Test fun overdueRingsOnceADay() = assertEquals(t(13, 9), CheckDue.nextRing(t(1, 20), t(12, 15), zone = zone))

    @Test fun beforeNineOnOverdueDayRingsToday() = assertEquals(t(12, 9), CheckDue.nextRing(t(1, 20), t(12, 7), zone = zone))

    @Test fun customTime() = assertEquals(t(8, 18, 30), CheckDue.nextRing(t(1, 20), t(2, 10), minuteOfDay = 18 * 60 + 30, zone = zone))

    @Test fun aCheckStoppedAtOnceDoesNotPushTheReminderOut() {
        fun m(at: Long, notDone: Boolean) = com.team1032.sehat5.core.model.Measurement(1, 1, com.team1032.sehat5.core.model.Capacity.MOOD,
            "mood_yes", 0.0, "", null, 1f, notDone = notDone, takenAt = at)
        assertEquals(5L, CheckDue.lastDone(listOf(m(5, false), m(9, true))))
        assertNull(CheckDue.lastDone(listOf(m(9, true))))
        assertNull(CheckDue.lastDone(emptyList()))
    }
}
