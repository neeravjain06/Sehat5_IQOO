package com.team1032.sehat5

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.demo.DemoSeed
import com.team1032.sehat5.scoring.RulesScoringEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * End to end on the real scoring engine: the video depends on Amma's seed raising the family alert,
 * about standing up only, both right after seeding and after one normal check is filmed.
 */
class DemoSeedAlertsTest {
    private val engine = RulesScoringEngine()
    private val now = 1_800_000_000_000L
    private val seed = DemoSeed.measurements(personId = 1, now = now)

    @Test fun seedAloneRaisesFamilyAlertForMobility() {
        val d = engine.decide(seed, Mode.FAMILY, now)
        assertTrue(d.familyAlert)
        assertEquals(listOf(Capacity.MOBILITY), d.capacities)
        assertEquals(Status.NEEDS_ATTENTION, engine.assess(seed, now).first { it.capacity == Capacity.MOBILITY }.status)
    }

    @Test fun stillAlertsAfterANormalLiveCheck() {
        val live = Measurement(1, 99, Capacity.MOBILITY, Metrics.STS_TIME_S, 11.0, "s", false, 0.9f, takenAt = now + 60_000)
        val d = engine.decide(seed + live, Mode.FAMILY, now + 120_000)
        assertTrue(d.familyAlert)
    }

    @Test fun nothingElseFlags() {
        val others = engine.assess(seed, now).filter { it.capacity != Capacity.MOBILITY }
        assertFalse(others.any { it.status == Status.NEEDS_ATTENTION || it.status == Status.WATCH })
    }
}
