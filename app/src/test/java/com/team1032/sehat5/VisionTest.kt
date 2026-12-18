package com.team1032.sehat5

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.scoring.RulesScoringEngine
import com.team1032.sehat5.steps.questions.Vision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The 6th capacity flows through the existing scoring rules with no engine change. */
class VisionTest {
    private val day = 24L * 3600 * 1000
    private val engine = RulesScoringEngine()
    private fun yes(sid: Long, t: Long) = Measurement(1, sid, Capacity.VISION, Vision.VISION_YES, 1.0, "yes_count", true, 1f, takenAt = t)

    @Test fun oneYesIsWatchAndAshaReferral() {
        val h = listOf(yes(1, 10 * day))
        assertEquals(Status.WATCH, engine.assess(h, 10 * day).single().status)
        assertTrue(engine.decide(h, Mode.ASHA, 10 * day).ashaReferral)
    }

    @Test fun twoYesThreeDaysApartNeedsAttention() {
        val h = listOf(yes(1, 10 * day), yes(2, 14 * day))
        assertEquals(Status.NEEDS_ATTENTION, engine.assess(h, 14 * day).single().status)
        assertTrue(engine.decide(h, Mode.FAMILY, 14 * day).familyAlert)
    }
}
