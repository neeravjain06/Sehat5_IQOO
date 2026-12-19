package com.team1032.sehat5

import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.demo.DemoSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Shape checks on the demo data. The real guard, DemoSeedTriggersAlertTest (Neerav), runs the
 * ScoringEngine on it and asserts the family alert fires (PRD §6).
 */
class DemoSeedTest {
    private val day = 24L * 3600 * 1000
    private val now = 1_800_000_000_000L
    private val seed = DemoSeed.measurements(personId = 7, now = now)

    private fun sts() = seed.filter { it.metric == Metrics.STS_TIME_S }.sortedBy { it.takenAt }
    private fun baseline() = sts().take(3).map { it.value }.sorted()[1]

    @Test fun sevenChecksOverThreeWeeks() {
        val times = seed.map { it.takenAt }.distinct().sorted()
        assertEquals(7, times.size)
        assertTrue(now - times.first() >= 20 * day)
        assertTrue(times.last() < now)
    }

    @Test fun lastThreePastTwentyPercentSpanningNineDays() {
        val last3 = sts().takeLast(3)
        assertTrue(last3.all { it.value >= baseline() * 1.2 })
        assertTrue(last3.last().takenAt - last3.first().takenAt >= 9 * day)
    }

    @Test fun stillSustainedAfterOneNormalLiveCheck() {
        // The filmed check is normal; the last 4 are then 3 slow + 1 normal, and the 3 slow span >= 7 days.
        val lastFour = sts().takeLast(3).map { it.value to it.takenAt } + (11.0 to now)
        val past = lastFour.filter { it.first >= baseline() * 1.2 }
        assertEquals(3, past.size)
        assertTrue(past.last().second - past.first().second >= 7 * day)
    }

    @Test fun noGripAndEverythingElseSteady() {
        assertTrue(seed.none { it.metric == Metrics.GRIP_INDEX })
        assertTrue(seed.filter { it.metric == Metrics.RECALL_WORDS }.all { it.value == 3.0 })
        assertTrue(seed.all { it.personId == 7L && !it.notDone && it.quality >= 0.5f })
    }

    @Test fun leavingDemoAlwaysFindsARealPerson() {
        assertEquals(3L, com.team1032.sehat5.demo.DemoSeeder.restore(3, listOf(2, 3)))
        assertEquals(2L, com.team1032.sehat5.demo.DemoSeeder.restore(99, listOf(5, 2)))  // 99 was a demo person, now deleted
        assertEquals(2L, com.team1032.sehat5.demo.DemoSeeder.restore(null, listOf(2)))
        assertEquals(null, com.team1032.sehat5.demo.DemoSeeder.restore(99, emptyList()))
    }
}
