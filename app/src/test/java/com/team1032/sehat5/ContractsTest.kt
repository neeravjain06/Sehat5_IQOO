package com.team1032.sehat5

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ContractsTest {
    @Test
    fun measurementDefaultsToDoneWithNoMedia() {
        val m = Measurement(
            personId = 1, sessionId = 1, capacity = Capacity.MOBILITY, metric = Metrics.STS_TIME_S,
            value = 11.2, unit = "s", whoFlag = false, quality = 0.9f, takenAt = 0,
        )
        assertFalse(m.notDone)
        assertNull(m.notDoneReason)
        assertNull(m.rawJson)
    }

    @Test
    fun sixCapacities() = assertEquals(6, Capacity.entries.size)

    @Test
    fun stubScoringNeverAlerts() {
        val d = StubScoringEngine().decide(emptyList(), Mode.FAMILY, now = 0)
        assertFalse(d.familyAlert)
        assertFalse(d.ashaReferral)
    }
}
