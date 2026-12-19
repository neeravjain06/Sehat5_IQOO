package com.team1032.sehat5.sensing.pose

import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** One MediaPipe landmark, normalised to the (already rotated) image like MediaPipe gives it. */
data class Landmark(val x: Float, val y: Float, val visibility: Float)

/** 33 pose landmarks for one frame. [width]/[height] are the upright image size in pixels. */
class PoseFrame(val tMs: Long, val landmarks: List<Landmark>, val width: Int, val height: Int)

/** Tuning knobs (TECH_STACK §7.1). Real elders and real cameras will need these adjusted on the phone. */
data class DetectorConfig(
    val emaAlpha: Double = 0.3,          // per frame at emaRefMs; scaled by real frame time so 8 FPS lags no more
    val emaRefMs: Double = 1000.0 / 15,  // than 15 FPS in seconds
    val standRise: Double = 0.65,        // hip risen this many thigh lengths...
    val standKneeDeg: Double = 145.0,    // ...and knee at least this straight (relaxed for elders)
    val sitRise: Double = 0.25,
    // Side-on camera (the recommended set-up): the hip only rises ~0.4-0.6 thigh lengths on screen and the seat
    // baseline drifts as the person shifts, so a stand is also counted when the thigh turns vertical. Baseline-free:
    // (knee y - hip y) / thigh is ~0.9 standing, ~0.1-0.35 seated side-on (fixtures sts_1797681677837, 19 Dec).
    val standThighVert: Double = 0.82,   // real side stands ~0.88; a 40° partial rise on a 30°-turned camera ~0.74
    val sitThighVert: Double = 0.45,
    val standKneeSideDeg: Double = 110.0, // knee must also be fairly open on the side path
    val seatKneeMaxDeg: Double = 125.0,   // calibrate only on a seated pose: a standing baseline counts nothing
    val calibMs: Long = 2_000,
    val calibStillFrac: Double = 0.05,   // std dev of 5-frame-averaged hip height, as a fraction of the thigh
    val calibGapMs: Long = 500,          // tracking gap this long restarts calibration (single dropped frames don't)
    val minVisibility: Float = 0.5f,
    val pauseAfterMs: Long = 2_000,      // low visibility this long -> ask to step back into view
    val trackingLostMs: Long = 10_000,   // ...this long -> NOT_DONE (tracking)
    val stallMs: Long = 10_000,          // no stand/sit change this long -> stop
    val targetRises: Int = 5,
    val peakTol: Double = 0.05,          // t_stand5 = first frame within this (thigh lengths) of the 5th stand's peak
)

sealed interface StsEvent {
    data object Calibrated : StsEvent
    data class Rise(val count: Int) : StsEvent
    data object TrackingPaused : StsEvent
    data object TrackingResumed : StsEvent
    data class Finished(val result: StsResult) : StsEvent
}

/**
 * [tStand5S]: time from start to the 5th full stand (WHO flag). [tFull5S]: to the sit after it (leg power).
 * [completed] = 5 stands seen. [trackingLost] / [stopped] = NOT_DONE; otherwise not completed is an ICOPE flag.
 */
data class StsResult(
    val rises: Int,
    val tStand5S: Double?,
    val tFull5S: Double?,
    val completed: Boolean,
    val trackingLost: Boolean = false,
    val stopped: Boolean = false,
)

/**
 * Five-times sit-to-stand from side-on pose landmarks. Feed every frame to [onFrame]; it calibrates while
 * the person sits still, then counts once [start] is called (when the spoken "start" cue ends).
 * Pure Kotlin: no Android, no MediaPipe types, so it is unit-tested on synthetic and recorded landmarks.
 */
class SitToStandDetector(private val cfg: DetectorConfig = DetectorConfig()) {
    private class Sample(val t: Long, val hipY: Double, val thigh: Double, val knee: Double)

    private var side = 0 // 0 = left (23, 25, 27), 1 = right (24, 26, 28)
    private val calib = ArrayDeque<Sample>()
    private var hipYSeat = 0.0
    private var thigh = 0.0
    var calibrated = false
        private set

    private var startMs = -1L
    private var prevT = -1L
    private var rise: Double? = null
    private var knee: Double? = null
    private var vert: Double? = null
    private var standing = false
    private var viaSide = false // this stand was counted on the thigh-vertical path, so it ends on that path too
    var rises = 0
        private set
    private var tStand5: Long? = null
    private val fifthStand = mutableListOf<Pair<Long, Double>>() // (t, smoothed rise) during the 5th stand
    private var stallMs = 0L
    private var lowMs = 0L
    private var paused = false
    var result: StsResult? = null
        private set

    /** Begin timing. Only valid once [calibrated]. */
    fun start(tMs: Long) {
        check(calibrated) { "start() before calibration" }
        startMs = tMs
        prevT = tMs
    }

    fun onFrame(f: PoseFrame): StsEvent? {
        if (result != null) return null
        if (!calibrated) return calibrate(f)
        if (startMs < 0) return null // calibrated, waiting for the start cue
        val dt = (f.tMs - prevT).coerceAtLeast(0)
        prevT = f.tMs

        val pts = sidePoints(f, side)
        if (pts == null) {
            lowMs += dt
            if (lowMs > cfg.trackingLostMs) return finish(trackingLost = true)
            if (lowMs > cfg.pauseAfterMs && !paused) { paused = true; return StsEvent.TrackingPaused }
            return null
        }
        lowMs = 0
        val resumed = paused.also { paused = false }

        val (hip, kn, ank) = pts
        val rawRise = (hipYSeat - hip.second) / thigh
        val rawKnee = angleDeg(hip, kn, ank)
        val rawVert = (kn.second - hip.second) / thigh
        // Already up when the cue ends (jumped the gun): that stand doesn't count; they must sit first.
        if (rise == null) {
            val frontUp = rawRise > cfg.standRise && rawKnee > cfg.standKneeDeg
            val sideUp = rawVert > cfg.standThighVert && rawKnee > cfg.standKneeSideDeg
            standing = frontUp || sideUp
            viaSide = !frontUp && sideUp
        }
        rise = ema(rise, rawRise, dt)
        knee = ema(knee, rawKnee, dt)
        vert = ema(vert, rawVert, dt)

        var event: StsEvent? = if (resumed) StsEvent.TrackingResumed else null
        val front = rise!! > cfg.standRise && knee!! > cfg.standKneeDeg
        val side = vert!! > cfg.standThighVert && knee!! > cfg.standKneeSideDeg
        val nowStanding = when {
            !standing && (front || side) -> true.also { viaSide = !front }
            standing && !viaSide && rise!! < cfg.sitRise -> false
            standing && viaSide && vert!! < cfg.sitThighVert -> false
            else -> standing
        }
        if (nowStanding != standing) {
            standing = nowStanding
            stallMs = 0
            if (standing) {
                rises++
                if (rises == cfg.targetRises) tStand5 = f.tMs // refined to "fully up" in finish()
                event = StsEvent.Rise(rises)
            } else if (rises >= cfg.targetRises) {
                return finish(fullMs = f.tMs)
            }
        } else {
            stallMs += dt
            if (stallMs > cfg.stallMs) return finish()
        }
        if (standing && rises == cfg.targetRises) fifthStand += f.tMs to rise!!
        return event
    }

    /** STOP pressed: becomes NOT_DONE (stop) in toMeasurements, never a "not completed" WHO flag. */
    fun cancel() { result = StsResult(rises, null, null, completed = false, stopped = true) }

    private fun finish(fullMs: Long? = null, trackingLost: Boolean = false): StsEvent {
        val sec = { t: Long? -> t?.let { (it - startMs) / 1000.0 } }
        // The rise is counted at the threshold crossing, but a stopwatch stops when the person is fully up.
        // Crossing time runs early by a fixed fraction of each rep, so it under-flags slow (WHO-relevant) elders.
        if (fifthStand.isNotEmpty()) {
            // 3-frame average so one jittery frame can't inflate the peak and push the time late.
            val avg = fifthStand.indices.map { i ->
                fifthStand.subList(maxOf(0, i - 1), minOf(fifthStand.size, i + 2)).map { it.second }.average()
            }
            val peak = avg.max()
            tStand5 = fifthStand[avg.indexOfFirst { it >= peak - cfg.peakTol }].first
        }
        val r = StsResult(
            rises = rises,
            tStand5S = sec(tStand5),
            tFull5S = sec(fullMs),
            completed = tStand5 != null && !trackingLost,
            trackingLost = trackingLost,
        )
        result = r
        return StsEvent.Finished(r)
    }

    private fun calibrate(f: PoseFrame): StsEvent? {
        // Pick the side facing the camera and stay on it while it is visible, so the thigh length stays valid.
        val s = if (calib.isNotEmpty() && sideVisibility(f, side) >= cfg.minVisibility) side
        else (0..1).maxBy { sideVisibility(f, it) }
        val pts = sidePoints(f, s) ?: return null // a dropped frame is skipped, not a restart
        if (calib.isNotEmpty() && (s != side || f.tMs - calib.last().t > cfg.calibGapMs)) calib.clear()
        side = s
        val (hip, kn, _) = pts
        calib.addLast(Sample(f.tMs, hip.second, dist(hip, kn), angleDeg(hip, kn, pts.third)))
        // Keep the shortest tail that still spans calibMs; the window slides until the person is still.
        while (calib.size > 1 && f.tMs - calib[1].t >= cfg.calibMs) calib.removeFirst()
        if (f.tMs - calib.first().t < cfg.calibMs) return null

        val ys = calib.map { it.hipY }
        val th = median(calib.map { it.thigh })
        // MediaPipe jitters a few px every frame even on a still person: average 5 frames to drop the jitter,
        // keep real movement (fidgeting), then use the std dev rather than the range.
        val ma = ys.indices.map { i -> ys.subList(maxOf(0, i - 2), minOf(ys.size, i + 3)).average() }
        val mean = ma.average()
        val sd = kotlin.math.sqrt(ma.sumOf { (it - mean) * (it - mean) } / ma.size)
        if (th <= 0 || sd > cfg.calibStillFrac * th) return null
        if (median(calib.map { it.knee }) > cfg.seatKneeMaxDeg) return null // standing still: wait until seated
        hipYSeat = median(ys)
        thigh = th
        calibrated = true
        return StsEvent.Calibrated
    }

    /** 0 when MediaPipe found no body (it returns an empty landmark list), so that reads as "not visible". */
    private fun sideVisibility(f: PoseFrame, s: Int) =
        if (f.landmarks.size < 33) 0f else listOf(HIP, KNEE, ANKLE).minOf { f.landmarks[it + s].visibility }

    /** Hip, knee, ankle in pixels, or null if any is below the visibility threshold. */
    private fun sidePoints(f: PoseFrame, s: Int): Triple<Pair<Double, Double>, Pair<Double, Double>, Pair<Double, Double>>? {
        if (sideVisibility(f, s) < cfg.minVisibility) return null
        // Normalised x and y are scaled by different sides of the image: convert to pixels before measuring.
        val px = { i: Int -> f.landmarks[i + s].let { it.x * f.width.toDouble() to it.y * f.height.toDouble() } }
        return Triple(px(HIP), px(KNEE), px(ANKLE))
    }

    private fun ema(prev: Double?, x: Double, dtMs: Long): Double {
        if (prev == null) return x
        val a = 1 - Math.pow(1 - cfg.emaAlpha, dtMs.coerceAtLeast(1) / cfg.emaRefMs)
        return prev + a * (x - prev)
    }

    private companion object {
        const val HIP = 23
        const val KNEE = 25
        const val ANKLE = 27
    }
}

private fun dist(a: Pair<Double, Double>, b: Pair<Double, Double>) = hypot(a.first - b.first, a.second - b.second)

/** Angle at [b] between b->a and b->c, in degrees. */
internal fun angleDeg(a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>): Double {
    val (ux, uy) = a.first - b.first to a.second - b.second
    val (vx, vy) = c.first - b.first to c.second - b.second
    val den = hypot(ux, uy) * hypot(vx, vy)
    if (den == 0.0) return 0.0
    return Math.toDegrees(acos(max(-1.0, min(1.0, (ux * vx + uy * vy) / den))))
}

private fun median(xs: List<Double>): Double = xs.sorted().let { s ->
    if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2.0
}
