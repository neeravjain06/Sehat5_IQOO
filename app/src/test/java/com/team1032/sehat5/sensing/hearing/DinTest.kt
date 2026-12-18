package com.team1032.sehat5.sensing.hearing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.random.Random

class DinTest {
    @Test fun staircaseStepsAndSrtUsesTriplets5On() {
        val s = DinStaircase()
        // Scripted listener: right on even triplets, wrong on odd ones -> oscillates 0, -2, 0, -2...
        repeat(Din.TRIPLETS) { s.answer(it % 2 == 0) }
        assertTrue(s.done)
        assertEquals(listOf(0.0, -2.0, 0.0, -2.0), s.snrs.take(4))
        assertEquals(-1.0, s.srt()!!, 1e-9)  // triplets 5..10: three 0s, three -2s
    }

    @Test fun srtIgnoresTheFirstFourTriplets() {
        val s = DinStaircase()
        repeat(4) { s.answer(true) }   // 0, -2, -4, -6
        repeat(Din.TRIPLETS - 4) { s.answer(false) } // -8 then climbs: -8, -6, ...
        val expected = s.snrs.drop(4).average()
        assertEquals(expected, s.srt()!!, 1e-9)
        assertEquals(-8.0, s.snrs[4], 0.0)
    }

    @Test fun clampHoldsAtBothEnds() {
        val good = DinStaircase(); repeat(Din.TRIPLETS) { good.answer(true) }
        assertTrue(good.snrs.all { it >= Din.MIN_DB })
        assertTrue(good.snr >= Din.MIN_DB)
        val bad = DinStaircase(); repeat(Din.TRIPLETS) { bad.answer(false) }
        assertEquals(Din.MAX_DB, bad.snr, 0.0)
        assertEquals(Din.MAX_DB, bad.snrs.max(), 0.0)
    }

    @Test fun noSrtBeforeTheLastTripletAndNoAnswerAfter() {
        val s = DinStaircase(); repeat(Din.TRIPLETS - 1) { s.answer(true) }
        assertNull(s.srt()); assertFalse(s.done)
        s.answer(true)
        assertTrue(runCatching { s.answer(true) }.isFailure)
    }

    @Test fun tripletIsThreeDifferentDigitsInUse() {
        val r = Random(1)
        repeat(200) {
            val t = Din.triplet(r)
            assertEquals(3, t.toSet().size)
            assertTrue(t.all { it in 1..9 })
        }
    }

    private fun tone(hz: Double, n: Int, amp: Double, rate: Int = 16_000) =
        FloatArray(n) { (amp * sin(2 * PI * hz * it / rate)).toFloat() }

    @Test fun trimDropsSilenceAndEqualisesRms() {
        val x = FloatArray(1000) + tone(300.0, 4000, 0.2) + FloatArray(1000)
        val y = Din.trimAndEqualise(x)
        assertTrue(y.size in 3990..4000)
        assertEquals(1.0, Din.rms(y), 1e-3)
    }

    @Test fun mixHasTheRequestedSnrAndNeverClips() {
        val rnd = Random(7)
        val digits = listOf(tone(300.0, 4000, 1.0), tone(500.0, 4000, 1.0), tone(700.0, 4000, 1.0)).map(Din::trimAndEqualise)
        val noise = Din.speechShapedNoise(digits, 32_000, rnd)
        assertEquals(1.0, Din.rms(noise), 1e-3)
        for (snr in listOf(Din.MIN_DB, -8.0, 0.0, Din.MAX_DB)) {
            val zeroNoise = FloatArray(noise.size)
            val sOnly = Din.mix(digits, zeroNoise, snr, 16_000, Random(3))
            val full = Din.mix(digits, noise, snr, 16_000, Random(3))
            assertTrue("clips at $snr", full.all { abs(it) <= 0.99f + 1e-6f })
            // Noise alone at the lead-in is at NOISE_DBFS unless the clip guard scaled the mix.
            val lead = full.copyOfRange(0, 8000)
            val noiseDb = 20 * log10(Din.rms(lead))
            assertTrue("noise level $noiseDb at $snr", noiseDb <= Din.NOISE_DBFS + 1.5)
            if (snr <= 0) assertEquals(Din.NOISE_DBFS, noiseDb, 1.5)
            // Speech level: from the speech-only mix.
            val speechDb = 20 * log10(Din.rms(sOnly.copyOfRange(8000, 12000)))
            if (snr <= 0) assertEquals(Din.NOISE_DBFS + snr, speechDb, 0.5)
        }
    }

    @Test fun parsesTtsStyleWav() {
        val pcm = shortArrayOf(0, 16384, -16384, 32767)
        val bb = ByteBuffer.allocate(44 + pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()).putInt(36 + pcm.size * 2).put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(24_000).putInt(48_000).putShort(2).putShort(16)
        bb.put("data".toByteArray()).putInt(pcm.size * 2)
        pcm.forEach { bb.putShort(it) }
        val (rate, x) = Din.parseWav(bb.array())!!
        assertEquals(24_000, rate)
        assertEquals(4, x.size)
        assertEquals(0.5f, x[1], 1e-4f)
        assertEquals(-0.5f, x[2], 1e-4f)
        assertNull(Din.parseWav(ByteArray(10)))
    }
}
