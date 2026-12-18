package com.team1032.sehat5

import com.team1032.sehat5.alerts.DoctorSheet
import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.data.db.Slots
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.demo.DemoSeed
import com.team1032.sehat5.scoring.RulesScoringEngine
import com.team1032.sehat5.steps.questions.Vision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoctorSheetTest {
    private val day = 24L * 3600 * 1000
    private fun m(session: Long, cap: Capacity, metric: String, v: Double, atDay: Int, flag: Boolean? = null, notDone: Boolean = false) =
        Measurement(1, session, cap, metric, v, "", flag, 1f, notDone = notDone, takenAt = atDay * day)

    private val history = listOf(
        m(1, Capacity.MOBILITY, Metrics.STS_TIME_S, 10.0, 1), m(1, Capacity.MOBILITY, Metrics.STS_POWER_WKG, 2.4, 1),
        m(2, Capacity.MOBILITY, Metrics.STS_TIME_S, 11.0, 8), m(3, Capacity.MOBILITY, Metrics.STS_TIME_S, 12.0, 15),
        m(4, Capacity.MOBILITY, Metrics.STS_TIME_S, 15.0, 22, flag = true), m(4, Capacity.MOBILITY, Metrics.STS_POWER_WKG, 1.9, 22),
        m(5, Capacity.MOBILITY, Metrics.STS_TIME_S, 0.0, 29, notDone = true),
        m(4, Capacity.VISION, Vision.VISION_YES, 1.0, 22, flag = true),
        m(4, Capacity.MOOD, Metrics.MOOD_YES, 0.0, 22, flag = false),
        m(4, Capacity.HEARING, Metrics.DIN_SRT_DB, -8.0, 22),
    )
    private val assessments = listOf(
        CapacityAssessment(Capacity.MOBILITY, Status.NEEDS_ATTENTION, 10.0, 15.0, 50.0, "mobility_sustained_who"),
        CapacityAssessment(Capacity.MOOD, Status.OK, null, 0.0, null, "mood_ok"),
    )
    private fun meds(n: Int) = (1..n).map { MedicineEntity(it.toLong(), 1, "Med $it", Slots.MORNING, createdAt = 0) }

    private val sheet = DoctorSheet.build("Amma", 72, "F", false, history, assessments, meds(2), null, 30 * day)

    @Test fun allSixInWhoOrder() = assertEquals(DoctorSheet.ORDER, sheet.rows.map { it.capacity })

    @Test fun mobilityShowsLastThreeValidOldestFirst() {
        val r = sheet.rows.first { it.capacity == Capacity.MOBILITY }
        assertEquals(listOf(11.0, 12.0, 15.0), r.recent.map { it.value })  // the not-done check is left out
        assertEquals(10.0, r.baseline)
        assertEquals(listOf(1.9), r.extras.map { it.value })               // latest leg power only
        assertEquals(Status.NEEDS_ATTENTION, r.status)
    }

    @Test fun whoFlagIsFromTheLatestCheck() {
        // The latest mobility row is the not-done one (session 5), so no flag on the latest check.
        assertFalse(sheet.rows.first { it.capacity == Capacity.MOBILITY }.whoFlag)
        assertTrue(sheet.rows.first { it.capacity == Capacity.VISION }.whoFlag)
        assertFalse(sheet.rows.first { it.capacity == Capacity.MOOD }.whoFlag)
    }

    @Test fun hearingNeverPrintsANumber() {
        val r = sheet.rows.first { it.capacity == Capacity.HEARING }
        assertTrue(r.recent.isEmpty() && r.extras.isEmpty())
    }

    @Test fun step2ListsFlaggedAndAttention() =
        assertEquals(listOf(Capacity.MOBILITY, Capacity.VISION), sheet.forStep2)

    @Test fun periodAndCount() {
        assertEquals(5, sheet.checks)
        assertEquals(1 * day, sheet.firstCheck)
        assertEquals(29 * day, sheet.lastCheck)
    }

    @Test fun medicinesAndReview() {
        assertFalse(sheet.medsReview)
        val five = DoctorSheet.build("Amma", 72, "F", false, history, assessments, meds(5), null, 30 * day)
        assertTrue(five.medsReview)
        assertEquals(5, five.medicines.size)
        val inactive = meds(5).mapIndexed { i, med -> if (i == 0) med.copy(active = false) else med }
        assertFalse(DoctorSheet.build("A", 70, "F", false, history, assessments, inactive, null, 0).medsReview)
    }

    @Test fun demoSeedMakesAFlaggedSheet() {
        val now = 30 * day
        val h = DemoSeed.measurements(1, now)
        val s = DoctorSheet.build(DemoSeed.NAME, DemoSeed.AGE, "F", true, h, RulesScoringEngine().assess(h, now), emptyList(), null, now)
        assertTrue(s.isDemo)
        assertEquals(3, s.rows.first { it.capacity == Capacity.MOBILITY }.recent.size)
        assertTrue(Capacity.MOBILITY in s.forStep2)
    }
}
