package com.team1032.sehat5.perf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfLoggerTest {
    private var now = 0L
    private var deviceCalls = 0
    private var battery = 80
    private var temp = 30.0
    private var thermal = 0
    private var pss = 200.0
    private val logger = PerfLogger(
        device = { deviceCalls++; DeviceSnapshot(battery, temp, thermal, pss) },
        clock = { now },
        deviceEveryMs = 5_000,
    )

    private fun at(sec: Double, step: String, extra: Map<String, Number> = emptyMap()) {
        now = (sec * 1000).toLong()
        logger.mark(step, extra)
    }

    @Test fun timesTheCheckAndEachStep() {
        at(0.0, "check:start")
        at(1.0, "room:start"); at(11.0, "room:end")
        at(12.0, "chair_rise:start"); at(92.5, "chair_rise:end")
        at(93.0, "orphan:start") // never ended: not reported
        at(330.0, "check:end")
        val s = logger.summary()
        assertEquals(330.0, s.checkS!!, 1e-9)
        assertEquals(mapOf("room" to 10.0, "chair_rise" to 80.5), s.stepS)
    }

    @Test fun repeatedStepAccumulates() {
        at(0.0, "check:start")
        at(1.0, "hearing:start"); at(3.0, "hearing:end")
        at(10.0, "hearing:start"); at(15.0, "hearing:end") // resumed after an interruption
        assertEquals(7.0, logger.summary().stepS.getValue("hearing"), 1e-9)
    }

    @Test fun restartedStepIsNotDoubleCounted() {
        at(0.0, "check:start")
        at(1.0, "hearing:start")          // interrupted (call), no :end
        at(20.0, "hearing:start"); at(26.0, "hearing:end")
        at(26.5, "hearing:end")           // duplicate :end must not count the step again
        at(27.0, "stray:end")             // :end with no :start is ignored
        assertEquals(mapOf("hearing" to 6.0), logger.summary().stepS)
    }

    @Test fun checkStartBeginsAFreshSession() {
        at(0.0, "check:start"); at(1.0, "room:start"); at(2.0, "room:end"); at(3.0, "check:end")
        at(100.0, "check:start"); at(101.0, "memory:start"); at(104.0, "memory:end")
        val s = logger.summary()
        assertEquals(setOf("memory"), s.stepS.keys)
        assertNull(s.checkS) // the new check hasn't ended
        assertEquals(3, logger.samples().size)
    }

    @Test fun deviceReadOnBoundariesAndThrottledOtherwise() {
        at(0.0, "check:start")            // boundary: read
        at(1.0, "chair_rise:start")       // boundary: read
        for (i in 1..30) at(1.0 + i * 0.1, "chair_rise", mapOf("fps" to 15)) // 3 s of samples: no read
        at(7.0, "chair_rise", mapOf("fps" to 15)) // 6 s since last read: read
        at(8.0, "chair_rise:end")         // boundary: read
        assertEquals(4, deviceCalls)
    }

    @Test fun summaryAgainstPrdTargets() {
        at(0.0, "check:start")
        battery = 79; temp = 33.5; thermal = 1; pss = 640.0
        at(10.0, "chair_rise:start")
        at(11.0, "chair_rise", mapOf("fps" to 14.0, "inferMs" to 40))
        at(12.0, "chair_rise", mapOf("fps" to 16.0, "inferMs" to 30))
        battery = 78; temp = 32.0; thermal = 0; pss = 410.0
        at(90.0, "chair_rise:end")
        at(100.0, "memory", mapOf("asrMs" to 300))
        at(300.0, "check:end")
        val s = logger.summary()
        assertEquals(2, s.batteryDropPct)       // 80 -> 78
        assertEquals(33.5, s.maxTempC!!, 1e-9)
        assertEquals(1, s.maxThermal)
        assertEquals(640.0, s.peakPssMb!!, 1e-9)
        assertEquals(15.0, s.fpsMean!!, 1e-9)
        assertEquals(14.0, s.fpsMin!!, 1e-9)
        assertEquals(35.0, s.inferMsMean!!, 1e-9)
        assertEquals(300.0, s.asrMsMean!!, 1e-9)
    }

    @Test fun unknownReadingsStayUnknown() {
        val l = PerfLogger(device = { DeviceSnapshot(null, null, null, null) }, clock = { 0 })
        l.mark("check:start")
        val s = l.summary()
        assertNull(s.batteryDropPct); assertNull(s.maxTempC); assertNull(s.maxThermal); assertNull(s.fpsMean)
    }

    @Test fun aFailingReadingNeverBreaksTheCheck() {
        val l = PerfLogger(device = { error("BatteryManager died") }, clock = { 0 })
        l.mark("check:start")
        assertNull(l.samples().single().device)
    }

    @Test fun sampleCapDropsOldest() {
        val l = PerfLogger(device = { DeviceSnapshot(1, 1.0, 0, 1.0) }, clock = { 0 }, maxSamples = 3)
        listOf("a", "b", "c", "d").forEach { l.mark(it) }
        assertEquals(listOf("b", "c", "d"), l.samples().map { it.step })
    }

    @Test fun sessionJsonExact() {
        val l = PerfLogger(device = { DeviceSnapshot(80, 30.5, 1, 512.0) }, clock = { now })
        now = 0; l.mark("check:start")
        now = 2_000; l.mark("check:end", mapOf("fps" to 15))
        assertEquals(
            """{"summary":{"checkS":2.0,"stepS":{},"batteryDropPct":0,"maxTempC":30.5,"maxThermal":1,""" +
                """"peakPssMb":512.0,"fpsMean":15.0,"fpsMin":15.0,"inferMsMean":null,"asrMsMean":null},""" +
                """"samples":[{"t":0,"step":"check:start","battery":80,"tempC":30.5,"thermal":1,"pssMb":512.0,"extra":{}},""" +
                """{"t":2000,"step":"check:end","battery":80,"tempC":30.5,"thermal":1,"pssMb":512.0,"extra":{"fps":15}}]}""",
            l.sessionJson(),
        )
    }

    @Test fun jsonEscapesAndDropsNonFinite() {
        assertEquals("""{"a\"b":"x\ny\\","n":null,"i":null}""",
            Json.obj("a\"b" to "x\ny\\", "n" to Double.NaN, "i" to Float.POSITIVE_INFINITY))
        assertEquals("""{"s":"{not raw"}""", Json.obj("s" to "{not raw")) // a string is never spliced in as JSON
        assertTrue(Json.str("\u0001").contains("\\u0001"))
    }
}
