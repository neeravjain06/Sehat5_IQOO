package com.team1032.sehat5

import com.team1032.sehat5.core.voice.VoiceGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VoiceGateTest {
    @Before fun clean() = VoiceGate.done(null, now = 0)

    @Test fun openWhenQuiet() = assertTrue(VoiceGate.open(now = 1_000))

    @Test fun shutWhileSpeakingAndForTheTail() {
        VoiceGate.speaking("s1")
        assertFalse(VoiceGate.open(now = 5_000))
        VoiceGate.done("s1", now = 5_000)
        assertFalse(VoiceGate.open(now = 5_000 + VoiceGate.TAIL_MS - 1))
        assertTrue(VoiceGate.open(now = 5_000 + VoiceGate.TAIL_MS))
    }

    @Test fun lateStopOfACutOffLineKeepsItShut() {
        VoiceGate.speaking("s1")
        VoiceGate.speaking("s2")              // "hear again" flushed s1
        VoiceGate.done("s1", now = 5_000)     // s1's onStop arrives late
        assertFalse(VoiceGate.open(now = 60_000))
        VoiceGate.done("s2", now = 60_000)
        assertTrue(VoiceGate.open(now = 61_000))
    }

    @Test fun stopAllOpensAfterTail() {
        VoiceGate.speaking("s1")
        VoiceGate.done(null, now = 5_000)
        assertTrue(VoiceGate.open(now = 6_000))
    }

    @Test fun reopensIfTheEngineNeverReportsTheEnd() {
        VoiceGate.speaking("s1", now = 1_000)
        assertFalse(VoiceGate.open(now = 1_000 + VoiceGate.MAX_SHUT_MS - 1))
        assertTrue(VoiceGate.open(now = 1_000 + VoiceGate.MAX_SHUT_MS))
    }
}
