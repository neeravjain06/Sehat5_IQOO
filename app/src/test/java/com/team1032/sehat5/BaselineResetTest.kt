package com.team1032.sehat5

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.demo.DemoSeed
import com.team1032.sehat5.scoring.RulesScoringEngine
import com.team1032.sehat5.scoring.applyResets
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings → "Reset my usual level" (PRD §6), as the app wires it: a reset for every metric at that moment. */
class BaselineResetTest {
    private val engine = RulesScoringEngine()
    private val now = 1_800_000_000_000L
    private val seed = DemoSeed.measurements(1, now)
    private fun resetAll(at: Long) = seed.map { it.metric }.distinct().associateWith { at }

    @Test fun beforeResetTheDemoAlertFires() = assertTrue(engine.decide(seed, Mode.FAMILY, now).familyAlert)

    @Test fun afterResetOldChecksNoLongerAlert() {
        val h = applyResets(seed, resetAll(now))
        assertFalse(engine.decide(h, Mode.FAMILY, now + 1).familyAlert)
    }

    @Test fun oneNewNormalCheckAfterResetDoesNotAlert() {
        val live = Measurement(1, 99, Capacity.MOBILITY, Metrics.STS_TIME_S, 11.0, "s", false, 0.9f, takenAt = now + 60_000)
        val h = applyResets(seed + live, resetAll(now))
        assertFalse(engine.decide(h, Mode.FAMILY, now + 120_000).familyAlert)
    }
}
