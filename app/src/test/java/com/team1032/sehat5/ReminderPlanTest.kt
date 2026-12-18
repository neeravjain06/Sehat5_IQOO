package com.team1032.sehat5

import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.meds.ReminderPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlanTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    private fun t(h: Int, m: Int = 0, day: Int = 18) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, ist).toInstant().toEpochMilli()

    @Test fun nothingWhenNoSlots() = assertNull(ReminderPlan.next(t(7), 0, zone = ist))

    @Test fun nextMorningBeforeEight() {
        val n = ReminderPlan.next(t(7), Slots.MORNING or Slots.NIGHT, zone = ist)!!
        assertEquals(Slots.MORNING, n.slot); assertEquals(t(8), n.at); assertEquals(20261218, n.day)
    }

    @Test fun afterMorningGoesToNight() = assertEquals(Slots.NIGHT, ReminderPlan.next(t(9), Slots.MORNING or Slots.NIGHT, zone = ist)!!.slot)

    @Test fun afterLastSlotGoesToTomorrowMorning() {
        val n = ReminderPlan.next(t(22), Slots.MORNING or Slots.NIGHT, zone = ist)!!
        assertEquals(t(8, day = 19), n.at); assertEquals(20261219, n.day)
    }

    @Test fun skipsSlotAlreadyTakenToday() =
        assertEquals(Slots.NIGHT, ReminderPlan.next(t(12), Slots.NOON or Slots.NIGHT, zone = ist, doneToday = Slots.NOON)!!.slot)

    @Test fun customTimes() {
        val m = ReminderPlan.DEFAULTS + (Slots.MORNING to 6 * 60 + 30)
        assertEquals(t(6, 30), ReminderPlan.next(t(5), Slots.MORNING, m, ist)!!.at)
    }

    @Test fun encodeDecodeRoundTrip() {
        val m = ReminderPlan.DEFAULTS + (Slots.EVENING to 18 * 60 + 45)
        assertEquals(m, ReminderPlan.decode(ReminderPlan.encode(m)))
        assertEquals(ReminderPlan.DEFAULTS, ReminderPlan.decode("garbage"))
    }

    @Test fun weekCounts() = assertEquals(10 to 21, ReminderPlan.weekCounts(listOf(Slots.MORNING or Slots.NIGHT, Slots.NOON), 10))
}
