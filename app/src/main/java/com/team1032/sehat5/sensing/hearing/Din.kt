package com.team1032.sehat5.sensing.hearing

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** Digits-in-noise maths (PRD §5.3, TECH_STACK §7.2). Pure Kotlin, unit-tested. */
object Din {
    /** PRD said 20; cut to 10 after phone testing (20 felt long). Fewer triplets = a noisier SRT. */
    const val TRIPLETS = 10
    /**
     * Weighted staircase (Kaernbach 1991): 2 dB harder after a right triplet, 6 dB easier after a wrong one, so
     * it settles where the person gets about 3 in 4 right (6/(2+6)), not 1 in 2. PRD said 1-up/1-down 2 dB from
     * 0 dB; changed after phone testing, because a 50% staircase felt too hard even for young listeners.
     */
    const val STEP_DOWN_DB = 2.0
    const val STEP_UP_DB = 6.0
    const val START_DB = 2.0
    const val MIN_DB = -20.0
    const val MAX_DB = 10.0
    /** SRT = mean SNR of triplets 5..10 (1-based); the first 4 walk down from the 0 dB start. */
    const val SRT_FROM = 5

    /**
     * Noise stays at a fixed level and the speech moves, so the room never gets louder at hard SNRs.
     * (TECH_STACK said speech fixed at −25 dBFS, but then −20 dB SNR needs noise at −5 dBFS RMS, which clips.)
     */
    const val NOISE_DBFS = -24.0
    /** Digits in use. Drop any digit the team pilot shows is almost always heard (TECH_STACK §7.2). 0 is excluded. */
    val DIGITS = (1..9).toList()

    fun dbToGain(db: Double) = 10.0.pow(db / 20)

    fun rms(x: FloatArray): Double = if (x.isEmpty()) 0.0 else sqrt(x.sumOf { it.toDouble() * it } / x.size)

    /** Three different digits from [digits]. */
    fun triplet(rnd: Random, digits: List<Int> = DIGITS): List<Int> = digits.shuffled(rnd).take(3)

    /** Trim leading and trailing silence (below [threshold] of the peak), then scale to unit RMS. */
    fun trimAndEqualise(x: FloatArray, threshold: Float = 0.05f): FloatArray {
        val peak = x.maxOfOrNull { abs(it) } ?: return x
        if (peak == 0f) return x
        val lim = peak * threshold
        val a = x.indexOfFirst { abs(it) > lim }
        val b = x.indexOfLast { abs(it) > lim }
        val t = x.copyOfRange(a, b + 1)
        val g = (1 / rms(t)).toFloat()
        return FloatArray(t.size) { t[it] * g }
    }

    /**
     * Speech-shaped noise: many randomly shifted, randomly flipped copies of the digits added together.
     * The sum tends to Gaussian noise with the digits' long-term spectrum. Scaled to unit RMS.
     */
    fun speechShapedNoise(digits: List<FloatArray>, length: Int, rnd: Random, copies: Int = 40): FloatArray {
        val src = digits.fold(FloatArray(0)) { acc, d -> acc + d }
        val out = FloatArray(length)
        if (src.isEmpty()) return out
        repeat(copies) {
            val off = rnd.nextInt(src.size)
            val sign = if (rnd.nextBoolean()) 1f else -1f
            for (i in 0 until length) out[i] += sign * src[(off + i) % src.size]
        }
        val g = (1 / rms(out)).toFloat()
        for (i in out.indices) out[i] *= g
        return out
    }

    /**
     * One triplet of unit-RMS [digits] over unit-RMS [noise] (looped from a random point) at [snrDb].
     * Noise sits at [NOISE_DBFS]; if a peak would clip, the whole mix is scaled down, which keeps the SNR.
     */
    fun mix(digits: List<FloatArray>, noise: FloatArray, snrDb: Double, rate: Int, rnd: Random): FloatArray {
        val lead = rate / 2; val gap = rate / 4
        val len = lead * 2 + digits.sumOf { it.size } + gap * (digits.size - 1)
        val n = dbToGain(NOISE_DBFS).toFloat()
        val s = dbToGain(NOISE_DBFS + snrDb).toFloat()
        val off = rnd.nextInt(noise.size.coerceAtLeast(1))
        val out = FloatArray(len) { noise[(off + it) % noise.size] * n }
        var p = lead
        digits.forEach { d -> for (i in d.indices) out[p + i] += d[i] * s; p += d.size + gap }
        val peak = out.maxOf { abs(it) }
        if (peak > 0.99f) { val g = 0.99f / peak; for (i in out.indices) out[i] *= g }
        return out
    }

    /** Reads a mono or stereo PCM16 WAV (as TextToSpeech writes them). Returns rate and mono samples in −1..1. */
    fun parseWav(bytes: ByteArray): Pair<Int, FloatArray>? {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 12 || String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") return null
        var pos = 12; var rate = 0; var ch = 1; var bits = 16
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4); val size = bb.getInt(pos + 4); val body = pos + 8
            when (id) {
                "fmt " -> { ch = bb.getShort(body + 2).toInt(); rate = bb.getInt(body + 4); bits = bb.getShort(body + 14).toInt() }
                "data" -> {
                    if (bits != 16 || rate <= 0 || ch < 1) return null
                    // TTS engines writing a stream may leave the size at 0 or 0xFFFFFFFF: read to the end.
                    val end = if (size <= 0) bytes.size else minOf(bytes.size, body + size)
                    val frames = (end - body) / (2 * ch)
                    return rate to FloatArray(frames) { bb.getShort(body + it * 2 * ch) / 32768f }
                }
            }
            if (size < 0) return null
            pos = body + size + (size and 1)
        }
        return null
    }
}

/** Weighted up-down staircase on whole-triplet correctness, clamped to [MIN_DB, MAX_DB]. */
class DinStaircase {
    val snrs = mutableListOf<Double>()
    var snr = Din.START_DB
        private set
    val done get() = snrs.size >= Din.TRIPLETS

    /** Record the answer for the triplet just played at [snr]. */
    fun answer(correct: Boolean) {
        check(!done)
        snrs += snr
        snr = (snr + if (correct) -Din.STEP_DOWN_DB else Din.STEP_UP_DB).coerceIn(Din.MIN_DB, Din.MAX_DB)
    }

    /** Mean SNR of triplets SRT_FROM..TRIPLETS; null until all are done. Lower = better. */
    fun srt(): Double? = if (!done) null else snrs.drop(Din.SRT_FROM - 1).average()
}
