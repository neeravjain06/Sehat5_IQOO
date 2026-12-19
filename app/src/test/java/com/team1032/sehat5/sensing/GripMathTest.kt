package com.team1032.sehat5.sensing

import com.team1032.sehat5.scoring.Thresholds
import com.team1032.sehat5.sensing.grip.GripHold
import com.team1032.sehat5.sensing.grip.GripMath
import com.team1032.sehat5.sensing.grip.GripTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class GripMathTest {
    /** A buzzing phone: gravity, the motor along [dir], slow hand tremor, sensor noise and uneven sample times. */
    private fun rec(
        motor: Double, dir: DoubleArray = doubleArrayOf(1.0, 0.0, 0.0), hz: Double = 417.0, motorHz: Double = 175.0,
        tremor: Double = 0.5, noise: Double = 0.03, ms: Long = 2_200, seed: Long = 1,
    ): GripHold? {
        val r = Random(seed)
        val n = (ms / 1000.0 * hz).toInt()
        val t = LongArray(n) { ((it / hz + r.nextGaussian() * 1e-5) * 1e9).toLong() + 5_000_000_000 }
        val len = sqrt(dir.sumOf { it * it })
        val g = doubleArrayOf(0.0, 4.0, 8.9)
        val ax = List(3) { a -> FloatArray(n) { i ->
            val s = (t[i] - t[0]) / 1e9
            (g[a] + motor * dir[a] / len * sin(2 * PI * motorHz * s) + tremor * sin(2 * PI * 8 * s + a) + noise * r.nextGaussian()).toFloat()
        } }
        return GripMath.hold(t, ax[0], ax[1], ax[2])
    }

    @Test fun readsTheMotorNotGravityOrTremor() {
        assertEquals(3.0 / sqrt(2.0), rec(3.0, tremor = 0.0)!!.rms, 0.06)
        assertEquals(rec(3.0, tremor = 0.0)!!.rms, rec(3.0, tremor = 1.0)!!.rms, 0.06)
        assertTrue(rec(0.0, tremor = 0.0)!!.rms < 0.1)
    }

    @Test fun howThePhoneIsTurnedDoesNotMatter() {
        val flat = rec(3.0)!!.rms
        for (d in listOf(doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.0, 1.0), doubleArrayOf(0.0, 8.9, -4.0), doubleArrayOf(1.0, 1.0, 1.0)))
            assertEquals(flat, rec(3.0, d)!!.rms, 0.05)
    }

    @Test fun indexFollowsTheDamping() {
        for (left in listOf(1.0, 0.9, 0.7, 0.5, 0.3))
            assertEquals(1 - left, GripMath.index(rec(3.0, seed = 2), rec(3.0 * left, seed = 3))!!, 0.04)
    }

    @Test fun worksAcrossPhoneSampleRates() {
        for (hz in listOf(200.0, 250.0, 400.0, 500.0, 1000.0))
            assertEquals(0.4, GripMath.index(rec(3.0, hz = hz), rec(1.8, hz = hz))!!, 0.05)
    }

    /** Found on the emulator: a 100 Hz sensor measured 99.99 and half the holds were thrown away. */
    @Test fun aSensorRunningJustUnderItsRatingIsUsable() {
        for (hz in listOf(99.99, 99.0, 95.0)) assertEquals(hz, rec(3.0, hz = hz, motorHz = 30.0)!!.hz, 0.5)
        assertNull(rec(3.0, hz = 80.0))
    }

    @Test fun unusableRecordings() {
        assertNull(rec(3.0, hz = 50.0))                 // too slow
        assertNull(rec(3.0, ms = 500))                  // stopped early
        assertNull(GripMath.hold(LongArray(0), FloatArray(0), FloatArray(0), FloatArray(0)))
        assertNull(GripMath.hold(LongArray(500), FloatArray(500), FloatArray(500), FloatArray(500)))  // broken clock
        assertNull(GripMath.index(rec(0.0, tremor = 0.0), rec(0.0, tremor = 0.0)))  // vibration blocked by the phone
        assertNull(GripMath.index(null, rec(3.0)))
    }

    @Test fun medianNeedsTwoOfThree() {
        assertEquals(0.4, GripMath.result(listOf(0.9, 0.4, 0.3))!!, 1e-9)
        assertEquals(0.35, GripMath.result(listOf(0.4, null, 0.3))!!, 1e-9)
        assertNull(GripMath.result(listOf(0.4, null, null)))
    }

    private fun h(rms: Double) = GripHold(rms, 400.0)

    @Test fun theGateIsNotPassedByDriftOrNoise() {
        assertTrue(GripMath.Round(h(3.0), h(2.0), h(3.0)).toldApart)
        assertFalse(GripMath.Round(h(3.0), h(2.9), h(3.0)).toldApart)     // no real squeeze
        assertFalse(GripMath.Round(h(3.0), h(2.4), h(1.8)).toldApart)     // a motor that just keeps weakening
        assertFalse(GripMath.Round(h(3.0), h(3.6), h(3.0)).toldApart)     // louder, not quieter
        assertFalse(GripMath.Round(h(3.0), null, h(3.0)).toldApart)
        val yes = GripMath.Round(h(3.0), h(2.0), h(3.0)); val no = GripMath.Round(h(3.0), h(3.0), h(3.0))
        assertTrue(GripMath.passes(List(9) { yes } + no))
        assertFalse(GripMath.passes(List(8) { yes } + no + no))
        assertFalse(GripMath.passes(List(9) { yes }))                     // not ten rounds
        assertFalse(GripMath.passes(emptyList()))
    }

    @Test fun untilValidatedRowsStayBelowTheScoringQuality() = assertTrue(GripTest.UNVALIDATED_QUALITY < Thresholds.MIN_QUALITY)
}
