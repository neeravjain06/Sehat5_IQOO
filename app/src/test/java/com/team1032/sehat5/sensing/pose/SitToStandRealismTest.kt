package com.team1032.sehat5.sensing.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Harder synthetic elders, closer to what MediaPipe gives on a real phone, until recorded fixtures exist.
 * Each rep: quick rise, short hold, slower sit, short seated pause (smoothstep curves, not a sine).
 * Adds Gaussian landmark jitter on hip, knee and ankle, random visibility dropouts, uneven frame timing,
 * low frame rates and a person turned away from side-on (horizontal distances foreshortened by cos(view)).
 */
private data class Elder(
    val riseS: Double, val holdS: Double, val sitS: Double, val seatS: Double,
    val peakDeg: Double,      // 90 = straight knees; ~60 = can't fully straighten
    val viewDeg: Double,      // 0 = exactly side-on
    val jitterPx: Double,     // per-landmark Gaussian sigma
    val dropout: Double,      // chance a frame has low visibility
    val fps: Double,
) {
    val repS get() = riseS + holdS + sitS + seatS
    /** Stopwatch: 5th stand ends when the 5th rise phase ends; t_full5 when the 5th sit ends. */
    val trueStand5 get() = 4 * repS + riseS
    val trueFull5 get() = 4 * repS + riseS + holdS + sitS
}

private fun smooth(u: Double) = u.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }

private fun Elder.phiAt(sinceStartS: Double, reps: Int): Double {
    if (sinceStartS < 0) return 0.0
    val rep = (sinceStartS / repS).toInt()
    if (rep >= reps) return 0.0
    val u = sinceStartS - rep * repS
    return when {
        u < riseS -> peakDeg * smooth(u / riseS)
        u < riseS + holdS -> peakDeg
        u < riseS + holdS + sitS -> peakDeg * (1 - smooth((u - riseS - holdS) / sitS))
        else -> 0.0
    }
}

/** Seated 2.5 s, 5 reps (or [reps]), seated tail. Returns frames and the cue time. */
private fun Elder.session(seed: Int, reps: Int = 5, tailS: Double = 12.0): Pair<List<PoseFrame>, Long> {
    val rnd = Random(seed)
    val w = 480; val h = 640
    val startMs = 2500L
    val endMs = startMs + ((reps * repS + tailS) * 1000).toLong()
    fun g() = rnd.nextDouble().let { u1 -> rnd.nextDouble().let { u2 -> kotlin.math.sqrt(-2 * kotlin.math.ln(1 - u1)) * cos(2 * PI * u2) } }
    val foreshorten = cos(viewDeg * PI / 180)
    val frames = mutableListOf<PoseFrame>()
    var t = 0.0
    while (t < endMs) {
        val phi = phiAt((t - startMs) / 1000.0, reps) * PI / 180
        val vis = if (rnd.nextDouble() < dropout) 0.2f else 0.9f
        fun lm(x: Double, y: Double) = Landmark(((x + jitterPx * g()) / w).toFloat(), ((y + jitterPx * g()) / h).toFloat(), vis)
        val l = MutableList(33) { Landmark(0.5f, 0.5f, 0.2f) }
        l[23] = lm(300 - 100 * cos(phi) * foreshorten, 460 - 100 * sin(phi))
        l[25] = lm(300.0, 460.0)
        l[27] = lm(300.0, 560.0)
        frames += PoseFrame(t.toLong(), l, w, h)
        t += 1000 / fps * (0.8 + 0.4 * rnd.nextDouble()) // ±20 % frame-interval jitter
    }
    return frames to startMs
}

private fun run(frames: List<PoseFrame>, startMs: Long): StsResult {
    val d = SitToStandDetector()
    var started = false
    for (f in frames) {
        if (!started && d.calibrated && f.tMs >= startMs) { d.start(f.tMs); started = true }
        d.onFrame(f)
    }
    return d.result ?: error("never finished (calibrated=${d.calibrated}, rises=${d.rises})")
}

class SitToStandRealismTest {

    private fun randomElder(r: Random, harsh: Boolean = false) = Elder(
        riseS = 0.7 + r.nextDouble() * 0.9,  // 0.7..1.6 s up
        holdS = 0.1 + r.nextDouble() * 0.5,
        sitS = 0.9 + r.nextDouble() * 1.0,
        seatS = 0.15 + r.nextDouble() * 0.5,
        peakDeg = 60.0 + r.nextDouble() * 30, // includes elders who can't straighten fully
        viewDeg = r.nextDouble() * (if (harsh) 45 else 30),
        jitterPx = 2.0 + r.nextDouble() * (if (harsh) 6 else 4), // MediaPipe lite at 640x480: a few px
        dropout = r.nextDouble() * (if (harsh) 0.10 else 0.05),
        fps = listOf(8.0, 10.0, 12.0, 15.0)[r.nextInt(4)],
    )

    /** PRD §5.2 acceptance, on 60 random elders: reps right and t_stand5 within ±0.5 s of a stopwatch. */
    @Test fun monteCarloAcceptance() = monteCarlo(Random(2026), harsh = false, minRate = 0.97, maxAbsErr = 0.45)

    /** Turned up to 45°, jitter up to 8 px, 10 % dropout: past what we expect, must still mostly work. */
    @Test fun monteCarloHarsh() = monteCarlo(Random(31337), harsh = true, minRate = 0.95, maxAbsErr = 0.6)

    private fun monteCarlo(r: Random, harsh: Boolean, minRate: Double, maxAbsErr: Double) {
        var repsRight = 0
        var timeOk = 0
        val errs = mutableListOf<Double>()
        val fails = mutableListOf<String>()
        val n = 60
        repeat(n) { i ->
            val e = randomElder(r, harsh)
            val (frames, start) = e.session(seed = i)
            val res = runCatching { run(frames, start) }.getOrElse { fails += "#$i $e -> ${it.message}"; return@repeat }
            val repsOk = res.completed && res.rises == 5
            if (repsOk) repsRight++
            val err = res.tStand5S?.let { it - e.trueStand5 }
            if (err != null) errs += err
            if (repsOk && err != null && abs(err) <= 0.5) timeOk++ else fails += "#$i $e -> $res err=$err"
        }
        println("REALISM harsh=$harsh reps=$repsRight/$n time=$timeOk/$n meanErr=${"%.3f".format(errs.average())} " +
            "maxAbsErr=${"%.3f".format(errs.maxOf { abs(it) })}")
        fails.forEach { println("REALISM FAIL $it") }
        // PRD wants 9/10 on real runs; demand more of synthetic data so real-world loss has headroom.
        assertTrue("reps right $repsRight/$n", repsRight >= n * minRate)
        assertTrue("timing within 0.5 s $timeOk/$n", timeOk >= n * minRate)
        // Worst case, not just the pass rate: one stray 0.7 s error is a real stopwatch disagreement.
        assertTrue("worst |err| ${errs.maxOf { abs(it) }}", errs.maxOf { abs(it) } <= maxAbsErr)
    }

    @Test fun worstCaseBudgetPhoneSlowBentKneesTurned() {
        val e = Elder(riseS = 1.6, holdS = 0.1, sitS = 1.9, seatS = 0.2, peakDeg = 60.0, viewDeg = 30.0,
            jitterPx = 6.0, dropout = 0.05, fps = 8.0)
        val res = run(e.session(seed = 7).first, 2500)
        assertEquals(5, res.rises)
        assertEquals(e.trueStand5, res.tStand5S!!, 0.5)
    }

    @Test fun fastElderOnBudgetPhoneIsNotMissed() {
        // ~1.5 s per rep at 8 FPS: the stand lasts only a few frames.
        val e = Elder(riseS = 0.6, holdS = 0.1, sitS = 0.6, seatS = 0.2, peakDeg = 85.0, viewDeg = 10.0,
            jitterPx = 4.0, dropout = 0.0, fps = 8.0)
        val res = run(e.session(seed = 3).first, 2500)
        assertEquals(5, res.rises)
        assertEquals(e.trueStand5, res.tStand5S!!, 0.5)
    }

    @Test fun shallowLeansNeverCountEvenWithNoiseAndAngle() {
        // Forward leans that lift the hip a bit (phi 40) on a turned, noisy, slow camera: zero rises.
        val e = Elder(riseS = 1.0, holdS = 0.4, sitS = 1.0, seatS = 0.4, peakDeg = 40.0, viewDeg = 30.0,
            jitterPx = 6.0, dropout = 0.03, fps = 10.0)
        val res = run(e.session(seed = 11).first, 2500)
        assertEquals(0, res.rises)
    }

    @Test fun stoppingAfterThreeOnNoisyCameraIsThreeNotCompleted() {
        val e = Elder(riseS = 1.0, holdS = 0.3, sitS = 1.2, seatS = 0.3, peakDeg = 80.0, viewDeg = 20.0,
            jitterPx = 5.0, dropout = 0.03, fps = 10.0)
        val res = run(e.session(seed = 5, reps = 3, tailS = 14.0).first, 2500)
        assertEquals(3, res.rises)
        assertTrue(!res.completed && !res.trackingLost)
    }
}
