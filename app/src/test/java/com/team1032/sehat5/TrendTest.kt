package com.team1032.sehat5

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.demo.DemoSeed
import com.team1032.sehat5.ui.results.TrendKind
import com.team1032.sehat5.ui.results.formatValue
import com.team1032.sehat5.ui.results.trendPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendTest {
    private fun m(metric: String, v: Double, t: Long, notDone: Boolean = false, q: Float = 1f) =
        Measurement(1, t, Capacity.MOBILITY, metric, v, "s", null, q, notDone = notDone, takenAt = t)

    @Test fun skipsNotDoneAndLowQualityAndSorts() {
        val pts = trendPoints(listOf(m(Metrics.STS_TIME_S, 12.0, 3), m(Metrics.STS_TIME_S, 11.0, 1),
            m(Metrics.STS_TIME_S, 0.0, 2, notDone = true), m(Metrics.STS_TIME_S, 30.0, 4, q = 0.3f)), Metrics.STS_TIME_S)
        assertEquals(listOf(11.0, 12.0), pts.map { it.value })
    }

    @Test fun demoSeedShowsTheSlowdown() {
        val pts = trendPoints(DemoSeed.measurements(1, 1_800_000_000_000L), Metrics.STS_TIME_S)
        assertEquals(7, pts.size)
        assertTrue(pts.last().value > pts.first().value * 1.2)
    }

    @Test fun hearingIsTrendOnly() = assertFalse(TrendKind.HEARING.showNumber)   // rule 5
    @Test fun moodHasNoLine() = assertNull(TrendKind.of(Capacity.MOOD))
    @Test fun formats() { assertEquals("14.6", formatValue(TrendKind.STANDING, 14.6)); assertEquals("3", formatValue(TrendKind.RECALL, 3.0)) }
}
