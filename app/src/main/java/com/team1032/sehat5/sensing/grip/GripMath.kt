package com.team1032.sehat5.sensing.grip

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** One steady hold while the phone buzzes: how strongly the case still shakes, and how fast we sampled it. */
data class GripHold(val rms: Double, val hz: Double)

/**
 * Grip from vibration damping (PRD §5.6, TECH_STACK §7.4). The motor buzzes at a constant strength; the
 * harder the hand squeezes, the less the case shakes. index = 1 - squeeze / light hold, so 0 means "no
 * different from a light hold" and higher means firmer. It compares a person with themselves on one phone
 * and is never a force in kg. Related work: Barry & Wang, arXiv 2512.03186. Pure Kotlin, unit-tested.
 */
object GripMath {
    const val CUTOFF_HZ = 20.0       // removes gravity, posture and hand tremor (4 to 12 Hz); the motor runs far above
    /** The slowest rated accelerometer we accept. */
    const val MIN_HZ = 100.0
    /** A sensor rated at 100 Hz often measures 99.9, so a recording may run a little under its rating. */
    private const val RATE_SLACK = 0.9
    /** The motor needs time to reach full strength, and the filter to settle. */
    const val SKIP_MS = 400L
    const val MIN_SAMPLES = 100
    /** Below this (m/s²) the light hold is not really buzzing: vibration blocked or phone on a soft surface. */
    const val MIN_LIGHT_RMS = 0.3
    /** Fixed before any trial: a squeeze is "told apart" when the case shakes at least this much less. */
    const val TOLD_APART = 0.10
    /** PRD gate: at least this many of 10 rounds told apart on the test phone. */
    const val GATE = 9

    /** [tNs] sensor timestamps in order; x, y, z in m/s². Null when the recording is too short or too slow to use. */
    fun hold(tNs: LongArray, x: FloatArray, y: FloatArray, z: FloatArray, n: Int = tNs.size): GripHold? {
        if (n < 2) return null
        val secs = (tNs[n - 1] - tNs[0]) / 1e9
        if (secs <= 0) return null
        val hz = (n - 1) / secs
        if (hz < MIN_HZ * RATE_SLACK) return null
        // Each axis is filtered on its own. Filtering |a| instead would lose any shaking at right angles to gravity.
        val axes = listOf(x, y, z).map { highPass(it, n, hz) }
        val from = tNs[0] + SKIP_MS * 1_000_000
        var sum = 0.0
        var used = 0
        for (i in 0 until n) if (tNs[i] >= from) { for (a in axes) sum += a[i] * a[i]; used++ }
        if (used < MIN_SAMPLES) return null
        return GripHold(sqrt(sum / used), hz)
    }

    /** Second-order Butterworth high-pass, started at the first sample so gravity causes no jump. */
    private fun highPass(v: FloatArray, n: Int, hz: Double): DoubleArray {
        val w = 2 * PI * CUTOFF_HZ / hz
        val alpha = sin(w) / sqrt(2.0)
        val a0 = 1 + alpha
        val b0 = (1 + cos(w)) / 2 / a0
        val b1 = -(1 + cos(w)) / a0
        val a1 = -2 * cos(w) / a0
        val a2 = (1 - alpha) / a0
        val out = DoubleArray(n)
        var x1 = v[0].toDouble(); var x2 = x1; var y1 = 0.0; var y2 = 0.0
        for (i in 0 until n) {
            val x0 = v[i].toDouble()
            val y0 = b0 * x0 + b1 * x1 + b0 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x0; y2 = y1; y1 = y0
            out[i] = y0
        }
        return out
    }

    /** Null when the light hold was not really buzzing, so nothing can be compared. */
    fun index(light: GripHold?, squeeze: GripHold?): Double? {
        if (light == null || squeeze == null || light.rms < MIN_LIGHT_RMS) return null
        return 1 - squeeze.rms / light.rms
    }

    /** Median of the usable trials; two of three are needed. */
    fun result(trials: List<Double?>): Double? {
        val ok = trials.filterNotNull().sorted()
        if (ok.size < 2) return null
        return if (ok.size % 2 == 1) ok[ok.size / 2] else (ok[ok.size / 2 - 1] + ok[ok.size / 2]) / 2
    }

    /** One round of the acceptance trial: light, squeeze, light again. */
    data class Round(val before: GripHold?, val squeeze: GripHold?, val after: GripHold?) {
        /** Squeeze against the average of the light holds on both sides of it, which cancels a slow drift of the motor. */
        val index: Double? = if (before == null || after == null) null else index(GripHold((before.rms + after.rms) / 2, before.hz), squeeze)
        /** Light against light: what the method reads when nothing changed. */
        val control: Double? = index(before, after)
        /** The squeeze must stand out, and by more than two light holds differ from each other. */
        val toldApart: Boolean = index != null && control != null && index >= TOLD_APART && index > abs(control)
    }

    /** Rounds that failed to record count as misses, so a flaky sensor can't pass. */
    fun passes(rounds: List<Round>): Boolean = rounds.size >= 10 && rounds.count { it.toldApart } * 10 >= rounds.size * GATE
}
