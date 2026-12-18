package com.team1032.sehat5.scoring

import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

const val DAY = 86_400_000L

/** Chair-rise time on [day] (session id = day). [who] defaults to the ICOPE cut-off. */
fun sts(day: Int, secs: Double, quality: Float = 0.9f, who: Boolean = secs > Thresholds.STS_WHO_MAX_S) = Measurement(
    personId = 1, sessionId = day.toLong(), capacity = Capacity.MOBILITY, metric = Metrics.STS_TIME_S,
    value = secs, unit = "s", whoFlag = who, quality = quality, takenAt = day * DAY,
)

fun stsNotDone(day: Int) = sts(day, 0.0).copy(notDone = true, notDoneReason = NotDoneReasons.STOP, whoFlag = null)

fun mood(day: Int, yes: Boolean) = Measurement(
    personId = 1, sessionId = day.toLong(), capacity = Capacity.MOOD, metric = Metrics.MOOD_YES,
    value = if (yes) 1.0 else 0.0, unit = "", whoFlag = yes, quality = 1f, takenAt = day * DAY,
)

class RulesScoringEngineTest {
    private val engine = RulesScoringEngine()
    private val baseline = listOf(sts(0, 10.0), sts(3, 10.0), sts(6, 10.0))
    private fun mobility(h: List<Measurement>, now: Long = 1000 * DAY) =
        engine.assess(h, now).single { it.capacity == Capacity.MOBILITY }

    @Test fun okWithinThreshold() {
        val a = mobility(baseline + sts(9, 11.9)) // +19%
        assertEquals(Status.OK, a.status)
        assertEquals(10.0, a.baseline!!, 1e-9)
        assertEquals(19.0, a.deltaPct!!, 1e-6)
    }

    @Test fun singleBadDayIsWatchNeverAlert() {
        val h = baseline + sts(9, 12.0) // exactly +20% -> past
        assertEquals(Status.WATCH, mobility(h).status)
        assertEquals("mobility_watch_change", mobility(h).reasonKey)
        assertFalse(engine.decide(h, Mode.FAMILY, 1000 * DAY).familyAlert)
    }

    @Test fun lowQualityIsIgnored() {
        val h = baseline + sts(9, 13.0) + sts(12, 13.0) + sts(15, 13.0, quality = 0.4f) + sts(18, 13.0, quality = 0.2f)
        // Only 2 valid past-threshold checks -> not sustained; latest valid one is past -> WATCH.
        assertEquals(Status.WATCH, mobility(h).status)
        assertFalse(engine.decide(h, Mode.FAMILY, 1000 * DAY).familyAlert)
    }

    @Test fun lowQualityNeverEntersBaseline() {
        val h = listOf(sts(0, 30.0, quality = 0.3f)) + baseline + sts(9, 10.0)
        assertEquals(10.0, mobility(h).baseline!!, 1e-9)
    }

    @Test fun sustainedThreeOfLastFourOverSevenDays() {
        val h = baseline + sts(9, 12.5) + sts(12, 10.0) + sts(14, 12.5) + sts(16, 12.5) // hits day 9..16 = 7 d
        val a = mobility(h)
        assertEquals(Status.NEEDS_ATTENTION, a.status)
        assertEquals("mobility_sustained_change", a.reasonKey)
        val d = engine.decide(h, Mode.FAMILY, 1000 * DAY)
        assertTrue(d.familyAlert)
        assertEquals(listOf(Capacity.MOBILITY), d.capacities)
    }

    @Test fun noisyBaselineCheckIsNotAHit() {
        // Baseline median 10; the 12.5 inside the baseline must not count toward "3 of last 4".
        val h = listOf(sts(0, 10.0), sts(3, 12.5), sts(6, 10.0), sts(9, 12.5), sts(12, 12.5))
        assertEquals(Status.WATCH, mobility(h).status)
    }

    @Test fun timeOfDayDoesNotBreakDaySpans() {
        val h = 3_600_000L
        // WHO repeat: day 0 10:00 -> day 3 09:00 is 2.96 d, counts as 3.
        assertEquals(Status.NEEDS_ATTENTION, mobility(listOf(sts(0, 15.0).copy(takenAt = 10 * h), sts(3, 16.0).copy(takenAt = 3 * DAY + 9 * h))).status)
        // Sustained: hits day 9 11:00 -> day 16 09:00 is 6.9 d, counts as 7.
        val s = baseline + sts(9, 12.5).copy(takenAt = 9 * DAY + 11 * h) + sts(12, 12.5) + sts(16, 12.5).copy(takenAt = 16 * DAY + 9 * h)
        assertEquals(Status.NEEDS_ATTENTION, mobility(s).status)
    }

    @Test fun sustainedNeedsSevenDaySpan() {
        val h = baseline + sts(9, 12.5) + sts(11, 12.5) + sts(15, 12.5) // hits span 6 d
        assertEquals(Status.WATCH, mobility(h).status)
    }

    @Test fun lowerIsWorseForPower() {
        fun p(day: Int, v: Double) = sts(day, 0.0).copy(metric = Metrics.STS_POWER_WKG, value = v, whoFlag = null)
        val h = listOf(p(0, 2.0), p(3, 2.0), p(6, 2.0), p(9, 1.7), p(12, 1.7), p(16, 1.6)) // -15%, -15%, -20%
        assertEquals(Status.NEEDS_ATTENTION, mobility(h).status)
        assertEquals(-20.0, mobility(h).deltaPct!!, 1e-6)
    }

    @Test fun absoluteThresholdsForSrtAndRecall() {
        fun srt(day: Int, v: Double) = Measurement(1, day.toLong(), Capacity.HEARING, Metrics.DIN_SRT_DB, v, "dB", false, 1f, takenAt = day * DAY)
        val h = listOf(srt(0, -8.0), srt(3, -9.0), srt(6, -10.0), srt(9, -6.0)) // baseline -9, +3 dB
        val a = engine.assess(h, 1000 * DAY).single()
        assertEquals(Status.WATCH, a.status)
        assertEquals(3.0, a.deltaPct!!, 1e-9)

        fun recall(day: Int, v: Double) = Measurement(1, day.toLong(), Capacity.COGNITION, Metrics.RECALL_WORDS, v, "words", v < 3, 1f, takenAt = day * DAY)
        val r = engine.assess(listOf(recall(0, 3.0), recall(3, 3.0), recall(6, 3.0), recall(9, 2.0)), 1000 * DAY).single()
        assertEquals(Status.WATCH, r.status)
        assertEquals(-1.0, r.deltaPct!!, 1e-9)
    }

    @Test fun onlyWhoFlagsBeforeThreeValidChecks() {
        assertEquals(Status.OK, mobility(listOf(sts(0, 10.0), sts(3, 13.9))).status) // +39% but no baseline yet
        assertNull(mobility(listOf(sts(0, 10.0), sts(3, 13.9))).baseline)
        assertEquals("mobility_watch_who", mobility(listOf(sts(0, 15.0))).reasonKey)
    }

    @Test fun whoFlagTwiceThreeDaysApartIsSustained() {
        assertEquals(Status.NEEDS_ATTENTION, mobility(listOf(sts(0, 15.0), sts(3, 16.0))).status)
        assertEquals("mobility_sustained_who", mobility(listOf(sts(0, 15.0), sts(3, 16.0))).reasonKey)
        assertEquals(Status.WATCH, mobility(listOf(sts(0, 15.0), sts(2, 16.0))).status) // only 2 days apart
        assertEquals(Status.WATCH, mobility(listOf(sts(0, 15.0), sts(3, 10.0), sts(6, 16.0))).status) // not in a row
    }

    @Test fun notDoneOnceThenTwice() {
        assertEquals(Status.NOT_DONE, mobility(baseline + stsNotDone(9)).status)
        val twice = mobility(baseline + stsNotDone(9) + stsNotDone(12))
        assertEquals(Status.WATCH, twice.status)
        assertEquals("mobility_not_done_twice", twice.reasonKey)
        assertFalse(engine.decide(baseline + stsNotDone(9) + stsNotDone(12), Mode.FAMILY, 1000 * DAY).familyAlert)
    }

    @Test fun noiseRowDoesNotMaskNotDone() {
        fun srtStopped(day: Int) = Measurement(1, day.toLong(), Capacity.HEARING, Metrics.DIN_SRT_DB, 0.0, "dB", null, 0f,
            notDone = true, notDoneReason = NotDoneReasons.STOP, takenAt = day * DAY)
        fun noise(day: Int) = srtStopped(day).copy(metric = Metrics.NOISE_DBFS, value = -40.0, quality = 1f, notDone = false, notDoneReason = null)
        val a = engine.assess(listOf(srtStopped(0), noise(0), srtStopped(7), noise(7)), 1000 * DAY).single()
        assertEquals("hearing_not_done_twice", a.reasonKey)
    }

    @Test fun notDoneNeverCountsAsDecline() {
        val h = baseline + stsNotDone(9) + stsNotDone(12) + stsNotDone(15) + sts(18, 10.0)
        assertEquals(Status.OK, mobility(h).status)
    }

    @Test fun chairRiseNotCompletedIsWhoFlagOnly() {
        // Convention: no sts_time_s row, sts_rises = n with whoFlag = true.
        fun rises(day: Int, n: Double) = sts(day, n).copy(metric = Metrics.STS_RISES, whoFlag = n < 5)
        val h = baseline + rises(9, 3.0)
        assertEquals(Status.WATCH, mobility(h).status)
        assertEquals("mobility_watch_who", mobility(h).reasonKey)
        assertEquals(10.0, mobility(h).baseline!!, 1e-9) // time baseline untouched
    }

    @Test fun ashaReferralOnAnyWhoFlagNow() {
        val h = baseline + sts(9, 15.0)
        val asha = engine.decide(h, Mode.ASHA, 1000 * DAY)
        assertTrue(asha.ashaReferral)
        assertFalse(asha.familyAlert)
        assertEquals(listOf(Capacity.MOBILITY), asha.capacities)
        assertFalse(engine.decide(h, Mode.FAMILY, 1000 * DAY).ashaReferral)
        assertFalse(engine.decide(baseline + sts(9, 15.0) + sts(12, 10.0), Mode.ASHA, 1000 * DAY).ashaReferral)
    }

    @Test fun ashaReferralIgnoresLowQualityFlag() {
        assertFalse(engine.decide(baseline + sts(9, 15.0, quality = 0.3f), Mode.ASHA, 1000 * DAY).ashaReferral)
    }

    @Test fun baselineResetRebuildsFromNextThreeChecks() {
        val h = baseline + sts(9, 13.0) + sts(12, 13.0) + sts(16, 13.0) + sts(20, 13.0)
        assertEquals(Status.NEEDS_ATTENTION, mobility(h).status)
        val reset = applyResets(h, mapOf(Metrics.STS_TIME_S to 9 * DAY))
        val a = mobility(reset)
        assertEquals(Status.OK, a.status) // 13 s is the new usual
        assertEquals(13.0, a.baseline!!, 1e-9)
        assertEquals(h, applyResets(h, mapOf(Metrics.DIN_SRT_DB to 9 * DAY))) // other metrics untouched
    }

    @Test fun moodYesOnceWatchTwiceNeedsAttention() {
        assertEquals(Status.WATCH, engine.assess(listOf(mood(0, false), mood(7, true)), 1000 * DAY).single().status)
        assertEquals(Status.NEEDS_ATTENTION, engine.assess(listOf(mood(0, true), mood(7, true)), 1000 * DAY).single().status)
    }

    @Test fun futureMeasurementsIgnored() {
        assertEquals(Status.OK, mobility(baseline + sts(9, 20.0, who = false), now = 8 * DAY).status)
    }

    @Test fun emptyHistory() {
        assertTrue(engine.assess(emptyList(), 0).isEmpty())
        assertFalse(engine.decide(emptyList(), Mode.ASHA, 0).ashaReferral)
    }
}
