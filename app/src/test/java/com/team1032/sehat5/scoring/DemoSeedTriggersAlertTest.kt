package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The video depends on Amma's alert firing on the next live check. Guards the seed shape.
 * TODO(Neerav): call Sahil's `demo.DemoSeed.measurements(personId, now)` once it lands, delete [referenceSeed].
 */
class DemoSeedTriggersAlertTest {
    private val engine = RulesScoringEngine()

    /** 3 weeks, every 2 to 4 days: 3 baseline checks around 10.5 s, then the last 3 slower by 25 to 30 %, spanning 9 days. */
    private fun referenceSeed(): List<Measurement> =
        listOf(0 to 10.4, 3 to 10.6, 6 to 10.5, 9 to 10.8, 12 to 13.1, 16 to 13.4, 21 to 13.6)
            .map { (day, s) -> sts(day, s) }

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
