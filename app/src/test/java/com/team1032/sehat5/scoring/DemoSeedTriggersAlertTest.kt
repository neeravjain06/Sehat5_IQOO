package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.demo.DemoSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The video depends on Amma's alert firing on the next live check. Guards the seed shape.
 * Runs on Sahil's real seed (`demo.DemoSeed`), so a seed edit that breaks the alert fails here.
 */
class DemoSeedTriggersAlertTest {
    private val engine = RulesScoringEngine()

    private val now = 21 * DAY
    private fun referenceSeed(): List<Measurement> = DemoSeed.measurements(personId = 1, now = now)

    @Test fun seedAloneAlerts() {
        val d = engine.decide(referenceSeed(), Mode.FAMILY, 21 * DAY)
        assertTrue(d.familyAlert)
        assertEquals(listOf(Capacity.MOBILITY), d.capacities)
    }

    @Test fun alertFiresWhateverTheLiveCheckScores() {
        for (live in listOf(8.0, 10.5, 13.5, 20.0)) {
            val h = referenceSeed() + sts(22, live)
            assertTrue("live check $live s", engine.decide(h, Mode.FAMILY, 22 * DAY).familyAlert)
        }
        val stopped = referenceSeed() + stsNotDone(22)
        assertTrue("live check stopped", engine.decide(stopped, Mode.FAMILY, 22 * DAY).familyAlert)
    }
}
