package com.team1032.sehat5.sensing.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replays real phone runs (FixtureRecorder output, landmarks only, rounded) through the detector.
 * front_5_rises_dec18: front-on camera, 5 full stands. side_2_rises_dec19: side-on camera, 2 stands that the
 * hip-rise rule alone missed. standing_at_calibration_dec19: person stood still before the start cue.
 */
class SitToStandFixtureTest {
    private class Rec(val startMs: Long, val frames: List<PoseFrame>)

    private fun load(name: String): Rec {
        val text = javaClass.classLoader!!.getResource("sts/$name.json")!!.readText()
        val startMs = Regex("\"startMs\":(\\d+)").find(text)!!.groupValues[1].toLong()
        val frames = Regex("\\{\"t\":(\\d+),\"w\":(\\d+),\"h\":(\\d+),\"lm\":\\[([^\\]]*)]}").findAll(text).map { m ->
            val v = m.groupValues[4].takeIf { it.isNotEmpty() }?.split(',')?.map { it.toFloat() } ?: emptyList()
            PoseFrame(m.groupValues[1].toLong(), v.chunked(3).map { Landmark(it[0], it[1], it[2]) },
                m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }.toList()
        return Rec(startMs, frames)
    }

    /** Feeds every frame; starts timing at the recorded cue, as soon as the detector is calibrated. */
    private fun replay(r: Rec): SitToStandDetector {
        val d = SitToStandDetector()
        var started = false
        for (f in r.frames) {
            d.onFrame(f)
            if (!started && d.calibrated && f.tMs >= r.startMs) { d.start(f.tMs); started = true }
        }
        return d
    }

    @Test fun `front-on run still counts 5 with the same time`() {
        val d = replay(load("front_5_rises_dec18"))
        val res = d.result!!
        assertTrue(res.completed)
        assertEquals(5, res.rises)
        assertEquals(22.1, res.tStand5S!!, 0.5)
    }

    @Test fun `side-on stands are counted`() {
        assertEquals(2, replay(load("side_2_rises_dec19")).rises)
    }

    @Test fun `standing still never calibrates as seated`() {
        assertFalse(replay(load("standing_at_calibration_dec19")).calibrated)
    }
}
