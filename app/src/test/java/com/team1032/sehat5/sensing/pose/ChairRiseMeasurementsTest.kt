package com.team1032.sehat5.sensing.pose

import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChairRiseMeasurementsTest {
    private val amma = Person(1, "Amma", 72, "F", heightCm = 160, weightKg = 60.0, chairCm = 45, consentAt = 0)

    @Test fun legPowerAlcazar() {
        // 0.9 · 60 · 9.81 · (0.80 − 0.45) / (12 · 0.1) = 154.5 W
        assertEquals(154.5075, legPowerW(60.0, 160, 45, 12.0)!!, 1e-3)
        assertNull(legPowerW(null, 160, 45, 12.0))
        assertNull(legPowerW(60.0, null, 45, 12.0))
        assertNull(legPowerW(60.0, 160, 45, null))
        assertNull(legPowerW(60.0, 80, 45, 12.0)) // chair above half height: no honest number
    }

    @Test fun completedEmitsTimePowerAndFlag() {
        val ms = StsResult(5, tStand5S = 15.2, tFull5S = 16.0, completed = true).toMeasurements(amma, 7, 1f)
        val byMetric = ms.associateBy { it.metric }
        assertEquals(true, byMetric.getValue(Metrics.STS_TIME_S).whoFlag)
        assertEquals(16.0, byMetric.getValue(Metrics.STS_FULL_TIME_S).value, 1e-9)
        assertEquals(byMetric.getValue(Metrics.STS_POWER_W).value / 60.0, byMetric.getValue(Metrics.STS_POWER_WKG).value, 1e-9)
        assertTrue(ms.all { it.sessionId == 0L && it.takenAt == 7L && !it.notDone })
        val fast = StsResult(5, 9.0, 10.0, true).toMeasurements(amma.copy(heightCm = null), 7, 1f)
        assertEquals(false, fast.single { it.metric == Metrics.STS_TIME_S }.whoFlag)
        assertTrue(fast.none { it.metric == Metrics.STS_POWER_W }) // height unknown
    }

    @Test fun notCompletedIsRisesWithWhoFlagOnly() {
        val m = StsResult(3, null, null, completed = false).toMeasurements(amma, 7, 1f).single()
        assertEquals(Metrics.STS_RISES, m.metric)
        assertEquals(3.0, m.value, 1e-9)
        assertEquals(true, m.whoFlag)
    }

    @Test fun trackingLostIsNotDone() {
        val m = StsResult(2, null, null, completed = false, trackingLost = true).toMeasurements(amma, 7, 1f).single()
        assertTrue(m.notDone)
        assertEquals(NotDoneReasons.TRACKING, m.notDoneReason)
        assertNull(m.whoFlag)
    }

    @Test fun completedButNoSitHasNoPower() {
        val ms = StsResult(5, 11.0, null, completed = true).toMeasurements(amma, 7, 1f)
        assertTrue(ms.none { it.metric == Metrics.STS_POWER_W || it.metric == Metrics.STS_FULL_TIME_S })
        assertTrue(abs(ms.single { it.metric == Metrics.STS_TIME_S }.value - 11.0) < 1e-9)
    }
}
