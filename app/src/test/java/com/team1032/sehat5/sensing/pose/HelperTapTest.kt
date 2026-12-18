package com.team1032.sehat5.sensing.pose

import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelperTapTest {
    private val amma = Person(1, "A", 72, "F", heightCm = 155, weightKg = 58.0, consentAt = 1)

    @Test fun fifthTapGivesTimeFromStart() {
        val h = HelperTap(startMs = 1_000)
        repeat(4) { assertNull(h.tap(2_000L + it * 2_000)) }
        val r = h.tap(16_500)!!
        assertEquals(15.5, r.tStand5S!!, 1e-9)
        assertTrue(r.completed)
        assertNull(h.tap(20_000))  // extra taps ignored
    }

    @Test fun tapModeHasFlagButNoPower() {
        val h = HelperTap(0)
        var r: StsResult? = null
        repeat(5) { r = h.tap((it + 1) * 3_000L) }
        val ms = r!!.toMeasurements(amma, 0, quality = 0.5f)
        assertEquals(true, ms.first { it.metric == Metrics.STS_TIME_S }.whoFlag)  // 15 s > 14 s
        assertTrue(ms.none { it.metric == Metrics.STS_POWER_W })
        assertTrue(ms.all { it.quality == 0.5f })
    }

    @Test fun couldNotFinishIsAWhoFlagNotNotDone() {
        val h = HelperTap(0)
        h.tap(2_000); h.tap(5_000)
        val ms = h.couldNotFinish().toMeasurements(amma, 0, 0.5f)
        assertEquals(1, ms.size)
        assertEquals(Metrics.STS_RISES, ms[0].metric)
        assertEquals(2.0, ms[0].value, 0.0)
        assertEquals(true, ms[0].whoFlag)
        assertEquals(false, ms[0].notDone)
    }
}
