package com.team1032.sehat5.sensing.room

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class RoomNoiseTest {
    @Test fun fullScaleSineIsAbout3dbBelowFullScale() {
        val pcm = ShortArray(16_000) { (32767 * sin(2 * PI * 440 * it / 16_000)).toInt().toShort() }
        assertEquals(-3.01, RoomNoise.dbfs(pcm), 0.05)
    }

    @Test fun tenthScaleIsMinus20MoreThanFull() {
        val pcm = ShortArray(16_000) { (3277 * sin(2 * PI * 440 * it / 16_000)).toInt().toShort() }
        assertEquals(-23.0, RoomNoise.dbfs(pcm), 0.1)
    }

    @Test fun silenceAndEmptyHitTheFloor() {
        assertEquals(RoomNoise.FLOOR_DBFS, RoomNoise.dbfs(ShortArray(100)), 0.0)
        assertEquals(RoomNoise.FLOOR_DBFS, RoomNoise.dbfs(ShortArray(100), 0), 0.0)
    }

    @Test fun onlyTheFirstNSamplesCount() {
        val pcm = ShortArray(200) { if (it < 100) 0 else 32767 }
        assertEquals(RoomNoise.FLOOR_DBFS, RoomNoise.dbfs(pcm, 100), 0.0)
    }
}
