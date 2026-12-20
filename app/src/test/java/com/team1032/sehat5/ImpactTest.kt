package com.team1032.sehat5

import com.team1032.sehat5.core.data.db.AlertKinds
import com.team1032.sehat5.core.data.db.AlertLogEntity
import com.team1032.sehat5.core.data.db.CheckSessionEntity
import com.team1032.sehat5.ui.asha.Impact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImpactTest {
    private val day = Impact.DAY_MS
    private val now = 100 * day

    private fun check(person: Long, atDay: Double, durS: Int? = 300, done: Boolean = true, demo: Boolean = false) =
        CheckSessionEntity(personId = person, startedAt = (atDay * day).toLong(), durationS = durS, mode = "asha", completed = done, isDemo = demo)
    private fun alert(person: Long, atDay: Double, kind: String) =
        AlertLogEntity(personId = person, at = (atDay * day).toLong(), kind = kind, capacities = "MOBILITY", text = "")

    private val sessions = listOf(
        check(1, 10.0, 240), check(1, 80.0, 360), check(2, 90.0, 300), check(3, 95.0, 600),
        check(2, 96.0, durS = null, done = false),   // abandoned: never counts
        check(9, 97.0, 120, demo = true),            // demo session
        check(7, 98.0, 200),                         // a demo person's live check
    )
    private val alerts = listOf(
        alert(1, 80.5, AlertKinds.ASHA_REFERRAL), alert(1, 80.6, AlertKinds.ASHA_REFERRAL),  // re-sent same day
        alert(3, 95.5, AlertKinds.ASHA_REFERRAL), alert(1, 85.0, AlertKinds.REFERRAL_DONE),
        alert(1, 20.0, AlertKinds.ASHA_REFERRAL), alert(7, 98.5, AlertKinds.ASHA_REFERRAL),
        alert(2, 91.0, AlertKinds.FAMILY),
    )

    @Test fun allTime() {
        val n = Impact.compute(sessions, alerts, demoIds = setOf(7, 9))
        assertEquals(3, n.eldersScreened)
        assertEquals(4, n.checks)
        assertEquals(5.5, n.medianMinutes!!, 1e-9)  // median of 240, 300, 360, 600 s = 330 s
        assertEquals(3, n.referralsSent)            // person 1 on day 20 and day 80 (re-send not counted), person 3
        assertEquals(1, n.sawDoctor)
    }

    @Test fun last30Days() {
        val n = Impact.compute(sessions, alerts, demoIds = setOf(7, 9), since = now - 30 * day)
        assertEquals(3, n.eldersScreened)
        assertEquals(3, n.checks)
        assertEquals(2, n.referralsSent)
        assertEquals(1, n.sawDoctor)
    }

    @Test fun emptyPhone() {
        val n = Impact.compute(emptyList(), emptyList(), emptySet())
        assertEquals(0, n.checks)
        assertNull(n.medianMinutes)
    }

    @Test fun doneClosesUntilANewerCheck() {
        val a = listOf(alert(1, 85.0, AlertKinds.REFERRAL_DONE))
        assertEquals((85.0 * day).toLong(), Impact.doneAt(a, lastCheckAt = (80.0 * day).toLong()))
        assertNull(Impact.doneAt(a, lastCheckAt = (90.0 * day).toLong()))  // flagged again after the visit: open
    }

    /** Elder 4 checks at home and sends files; only the ASHA's own visit to them counts, never their self-checks. */
    @Test fun selfChecksFromAPhoneDoNotCount() {
        val linked = sessions + listOf(
            check(4, 91.0, 900).copy(mode = "FAMILY"), check(4, 92.0, 900).copy(mode = "FAMILY"),
            check(4, 93.0, 420).copy(mode = "ASHA"),
        )
        val n = Impact.compute(linked, alerts, demoIds = setOf(7, 9), linkedIds = setOf(4))
        assertEquals(4, n.eldersScreened)            // 1, 2, 3 and the visit to 4
        assertEquals(5, n.checks)
        assertEquals(6.0, n.medianMinutes!!, 1e-9)  // 240, 300, 360, 420, 600 s: the 900 s self-checks stay out
        // Without the link (an ordinary person on this phone) every finished check counts, as before.
        assertEquals(7, Impact.compute(linked, alerts, demoIds = setOf(7, 9)).checks)
    }

    @Test fun medianOdd() = assertEquals(3.0, Impact.median(listOf(5, 1, 3))!!, 0.0)

    /** 00:30 and 23:30 on one Indian day fall on two UTC days; it is still one referral. */
    @Test fun daysAreLocalDays() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        fun t(d: Int, h: Int) = java.time.LocalDateTime.of(2026, 12, d, h, 30).atZone(zone).toInstant().toEpochMilli()
        fun ref(at: Long) = AlertLogEntity(personId = 1, at = at, kind = AlertKinds.ASHA_REFERRAL, capacities = "MOBILITY", text = "")
        assertEquals(1, Impact.compute(emptyList(), listOf(ref(t(10, 0)), ref(t(10, 23))), emptySet(), zone = zone).referralsSent)
        assertEquals(2, Impact.compute(emptyList(), listOf(ref(t(10, 4)), ref(t(11, 4))), emptySet(), zone = zone).referralsSent)
    }
}
