package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalityTest {
    private fun w(day: Int, kg: Double, notDone: Boolean = false) = Measurement(
        1, day.toLong(), Capacity.VITALITY, Metrics.WEIGHT_KG, kg, "kg", whoFlag = null, quality = 1f,
        notDone = notDone, takenAt = day * DAY,
    )

    @Test fun moreThan3kgWithin90DaysFlags() {
        val h = listOf(w(0, 60.0), w(7, 59.5), w(14, 58.8))
        assertTrue(Vitality.weightLossFlag(h, 56.9, 21 * DAY))   // 3.1 kg below the heaviest
        assertFalse(Vitality.weightLossFlag(h, 57.0, 21 * DAY))  // exactly 3 kg: not more than 3
    }

    @Test fun slowSlideCountsAgainstTheHeaviestNotTheLast() {
        val h = (0..8).map { w(it * 7, 60.0 - it * 0.4) }       // 60.0 down to 56.8 over 8 weeks
        assertTrue(Vitality.weightLossFlag(h, 56.8, 63 * DAY))
    }

    @Test fun weightsOlderThan90DaysAndNotDoneDontCount() {
        val h = listOf(w(0, 65.0), w(100, 60.0, notDone = true), w(95, 59.0))
        assertFalse(Vitality.weightLossFlag(h, 57.0, 120 * DAY)) // 65 kg is 120 days old
        assertFalse(Vitality.weightLossFlag(emptyList(), 50.0, 10 * DAY))
    }
}
