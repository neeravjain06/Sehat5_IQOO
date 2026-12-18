package com.team1032.sehat5.sensing.pose

import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthetic side-on person in a 480x640 upright frame. Knee fixed at (300, 460) px, ankle 100 px below it,
 * thigh 100 px. phi = thigh angle above horizontal: 0 = seated (knee 90°), 90 = standing (knee 180°).
 */
private object Synth {
    const val W = 480
    const val H = 640
    const val FRAME_MS = 66L // ~15 FPS, the planned camera cap

    fun frame(t: Long, phiDeg: Double, vis: Float = 0.95f, noisePx: Double = 0.0, rnd: Random = Random(1)): PoseFrame {
        val phi = phiDeg * PI / 180
        fun n() = if (noisePx == 0.0) 0.0 else (rnd.nextDouble() * 2 - 1) * noisePx
        fun lm(x: Double, y: Double, v: Float) = Landmark(((x + n()) / W).toFloat(), ((y + n()) / H).toFloat(), v)
        val l = MutableList(33) { Landmark(0.5f, 0.5f, 0.2f) }
        l[23] = lm(300 - 100 * cos(phi), 460 - 100 * sin(phi), vis) // left hip (near side)
        l[25] = lm(300.0, 460.0, vis)                                 // left knee
        l[27] = lm(300.0, 560.0, vis)                                 // left ankle
        for (i in listOf(24, 26, 28)) l[i] = l[i - 1].copy(visibility = 0.3f) // far side, poorly seen
        return PoseFrame(t, l, W, H)
    }

    /** Seated [calibS], then one sinusoidal stand-and-sit per entry of [peaks] (peak phi), then seated [tailS]. */
    fun session(
        peaks: List<Double>, periodS: Double = 2.4, calibS: Double = 2.5, tailS: Double = 12.0,
        noisePx: Double = 0.0, hidden: ClosedRange<Double>? = null,
    ): Pair<List<PoseFrame>, Long> {
        val startMs = (calibS * 1000).toLong()
        val totalMs = startMs + (peaks.size * periodS * 1000).toLong() + (tailS * 1000).toLong()
        val rnd = Random(42)
        val frames = (0..totalMs step FRAME_MS).map { t ->
            val sinceStart = (t - startMs) / 1000.0
            val rep = (sinceStart / periodS).toInt()
            val phi = if (sinceStart < 0 || rep >= peaks.size) 0.0
            else peaks[rep] * (1 - cos(2 * PI * (sinceStart - rep * periodS) / periodS)) / 2
            val vis = if (hidden != null && t / 1000.0 in hidden) 0.1f else 0.95f
            frame(t, phi, vis, noisePx, rnd)
        }
        return frames to startMs
    }
}

/** Inverse of [Synth.frame] for the near-side hip, to re-time a generated session. */
private fun phiOf(f: PoseFrame) =
    Math.toDegrees(kotlin.math.asin(((460 - f.landmarks[23].y * Synth.H) / 100.0).coerceIn(-1.0, 1.0)))

/** Feeds frames like the camera loop will: start() at the cue once calibrated. */
private fun runDetector(frames: List<PoseFrame>, startMs: Long, cfg: DetectorConfig = DetectorConfig()): Pair<SitToStandDetector, List<StsEvent>> {
    val d = SitToStandDetector(cfg)
    val events = mutableListOf<StsEvent>()
    var started = false
    for (f in frames) {
        if (!started && d.calibrated && f.tMs >= startMs) { d.start(f.tMs); started = true }
        d.onFrame(f)?.let { events += it }
    }
    return d to events
}

/** Time of the frame on which the detector finished. */
private fun finishTime(frames: List<PoseFrame>, startMs: Long): Long {
    val d = SitToStandDetector()
    var started = false
    for (f in frames) {
        if (!started && d.calibrated && f.tMs >= startMs) { d.start(f.tMs); started = true }
        if (d.onFrame(f) is StsEvent.Finished) return f.tMs
    }
    error("never finished")
}

class SitToStandDetectorTest {
    private val five = List(5) { 90.0 }

    @Test fun fiveNormalRisesTimedWithinHalfSecondOfStopwatch() {
        val period = 2.4
        val (frames, start) = Synth.session(five, period)
        val (d, events) = runDetector(frames, start)
        val r = d.result!!
        assertTrue(r.completed)
        assertEquals(5, r.rises)
        assertEquals((1..5).toList(), events.filterIsInstance<StsEvent.Rise>().map { it.count })
        // A stopwatch stops at the 5th full stand (the peak) and at the 5th sit (end of the 5th cycle).
        assertEquals(4.5 * period, r.tStand5S!!, 0.5)
        assertEquals(5 * period, r.tFull5S!!, 0.5)
    }

    @Test fun accurateAtTheWhoCutoffSpeed() {
        // 3.11 s per rep puts the true 5th stand at 14.0 s: the error here decides who gets flagged.
        for (period in listOf(2.0, 3.11, 3.5)) {
            val (frames, start) = Synth.session(five, period)
            val r = runDetector(frames, start).first.result!!
            assertEquals("period $period", 4.5 * period, r.tStand5S!!, 0.25)
        }
    }

    @Test fun slowRisesAreTimedForTheWhoFlag() {
        val (frames, start) = Synth.session(five, periodS = 3.4)
        val r = runDetector(frames, start).first.result!!
        assertTrue(r.completed)
        assertTrue("t_stand5 ${r.tStand5S}", r.tStand5S!! > 14.0)
    }

    @Test fun partialStandsAreNotCounted() {
        val (frames, start) = Synth.session(List(5) { 35.0 }) // hip rises ~0.57 thigh: never "standing"
        val r = runDetector(frames, start).first.result!!
        assertEquals(0, r.rises)
        assertFalse(r.completed)
        assertFalse(r.trackingLost)
    }

    @Test fun hipRiseWithBentKneeIsNotAStand() {
        // phi 50: hip rises 0.77 thigh (past 0.65) but the knee only reaches 140° (< 145°): leaning, not standing.
        val (frames, start) = Synth.session(List(5) { 50.0 })
        assertEquals(0, runDetector(frames, start).first.result!!.rises)
    }

    @Test fun measuresInPixelsNotNormalisedUnits() {
        // Same pixels re-expressed in a 640x480 frame. Measuring in normalised units would stretch the
        // vertical rise and straighten the knee, wrongly counting these leaning reps as stands.
        val (frames, start) = Synth.session(List(5) { 50.0 })
        val wide = frames.map { f ->
            PoseFrame(f.tMs, f.landmarks.map { it.copy(x = it.x * 480f / 640f, y = it.y * 640f / 480f) }, 640, 480)
        }
        assertEquals(0, runDetector(wide, start).first.result!!.rises)
    }

    @Test fun kneesNotFullyStraightStillCount() {
        val (frames, start) = Synth.session(List(5) { 62.0 }) // knee peaks ~152°, rise ~0.88
        assertEquals(5, runDetector(frames, start).first.result!!.rises)
    }

    @Test fun stoppingAfterThreeEndsAsNotCompletedAfterTenSeconds() {
        val period = 2.4
        val (frames, start) = Synth.session(List(3) { 90.0 }, period, tailS = 15.0)
        val (d, events) = runDetector(frames, start)
        val r = d.result!!
        assertEquals(3, r.rises)
        assertFalse(r.completed)
        assertNull(r.tStand5S)
        assertTrue(events.last() is StsEvent.Finished)
        // Last change is the 3rd sit (just under 3 periods in); the stall must fire ~10 s after it, not earlier.
        val finishedAt = finishTime(frames, start)
        assertEquals(3 * period + 10.0, (finishedAt - start) / 1000.0, 1.0)
    }

    @Test fun stallAfterFifthStandStillCompletesWithoutPower() {
        // Up to the 5th peak, then the person stays standing: t_stand5 known, t_full5 not.
        val (frames, start) = Synth.session(five, tailS = 0.0)
        val cut = frames.filter { it.tMs <= start + (4.5 * 2400).toLong() }
        val standing = (1..200).map { i -> Synth.frame(cut.last().tMs + i * Synth.FRAME_MS, 90.0) }
        val r = runDetector(cut + standing, start).first.result!!
        assertTrue(r.completed)
        assertNotNull(r.tStand5S)
        assertNull(r.tFull5S)
    }

    @Test fun shortOcclusionPausesThenResumes() {
        val (frames, start) = Synth.session(five, hidden = 5.0..8.0) // 3 s hidden, mid-test
        val (d, events) = runDetector(frames, start)
        assertTrue(events.any { it is StsEvent.TrackingPaused })
        assertTrue(events.any { it is StsEvent.TrackingResumed })
        assertFalse(d.result!!.trackingLost)
    }

    @Test fun leavingTheFrameForTenSecondsIsTrackingLost() {
        val (frames, start) = Synth.session(five, hidden = 5.0..17.0)
        val r = runDetector(frames, start).first.result!!
        assertTrue(r.trackingLost)
        assertFalse(r.completed)
    }

    @Test fun jitterDoesNotAddRises() {
        val (frames, start) = Synth.session(five, noisePx = 4.0)
        val r = runDetector(frames, start).first.result!!
        assertEquals(5, r.rises)
        assertTrue(r.completed)
    }

    @Test fun calibrationWaitsForStillness() {
        // Fidgeting (phi swinging 0..20°) for 3 s, then still: calibration must land after the fidget.
        val fidget = (0..3000L step Synth.FRAME_MS).map { t -> Synth.frame(t, 10 + 10 * sin(t / 150.0)) }
        val still = (3000L + Synth.FRAME_MS..6000L step Synth.FRAME_MS).map { t -> Synth.frame(t, 0.0) }
        val d = SitToStandDetector()
        var calibratedAt = -1L
        for (f in fidget + still) if (d.onFrame(f) == StsEvent.Calibrated) calibratedAt = f.tMs
        // 2 s still after the fidget ends at 3.0 s; one frame of slack for the fidget's last sample.
        assertTrue("calibrated at $calibratedAt", calibratedAt >= 4900)
    }

    @Test fun picksTheVisibleSide() {
        val (frames, start) = Synth.session(five)
        assertEquals(5, runDetector(frames, start).first.result!!.rises)
        val mirrored = frames.map { f ->
            val l = f.landmarks.toMutableList()
            for (i in listOf(23, 25, 27)) { val a = l[i]; l[i] = l[i + 1]; l[i + 1] = a }
            PoseFrame(f.tMs, l, f.width, f.height)
        }
        assertEquals(5, runDetector(mirrored, start).first.result!!.rises)
    }

    @Test fun cancelStopsCounting() {
        val (frames, start) = Synth.session(five)
        val d = runDetector(frames.take(frames.size / 3), start).first
        assertNull(d.result)
        d.cancel()
        assertNull(d.onFrame(frames.last()))
        assertFalse(d.result!!.completed)
    }

    @Test fun alreadyStandingAtTheCueDoesNotCount() {
        // Seated calibration, then up 1 s early and still standing at the cue, sits, then does 5 proper rises.
        val (reps, _) = Synth.session(five, calibS = 0.0)
        val calib = (0L until 2500L step Synth.FRAME_MS).map { Synth.frame(it, 0.0) }
        val early = (2500L until 4000L step Synth.FRAME_MS).map { Synth.frame(it, 90.0) }
        val sit = (4000L until 5000L step Synth.FRAME_MS).map { Synth.frame(it, 0.0) }
        val r = runDetector(calib + early + sit + reps.map { Synth.frame(it.tMs + 5000, phiOf(it)) }, startMs = 3000).first.result!!
        assertEquals(5, r.rises)
        // The 5th real stand peaks 2 s (wait) + 4.5 periods after the cue; a counted early stand ends a rep sooner.
        assertEquals(2.0 + 4.5 * 2.4, r.tStand5S!!, 0.5)
    }

    @Test fun stopIsNotDoneNeverAWhoFlag() {
        val (frames, start) = Synth.session(five)
        val d = runDetector(frames.take(frames.size / 3), start).first
        d.cancel()
        val amma = Person(1, "Amma", 72, "F", 160, 60.0, consentAt = 0)
        val m = d.result!!.toMeasurements(amma, 7, 1f).single()
        assertTrue(m.notDone)
        assertEquals(NotDoneReasons.STOP, m.notDoneReason)
        assertNull(m.whoFlag)
    }

    @Test fun startBeforeCalibrationIsRejected() {
        assertTrue(runCatching { SitToStandDetector().start(0) }.isFailure)
    }

    @Test fun kneeAngle() {
        assertEquals(90.0, angleDeg(0.0 to 0.0, 1.0 to 0.0, 1.0 to 1.0), 1e-9)
        assertEquals(180.0, angleDeg(0.0 to 0.0, 1.0 to 0.0, 2.0 to 0.0), 1e-9)
    }
}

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
