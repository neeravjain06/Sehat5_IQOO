package com.team1032.sehat5

import com.team1032.sehat5.check.CheckPlan
import com.team1032.sehat5.check.CheckRun
import com.team1032.sehat5.check.RunPhase
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckRunTest {
    private fun run(at: String) = CheckRun(phase = RunPhase.RUNNING, index = CheckPlan.steps.indexOfFirst { it.id == at }, sessionId = 9)

    @Test
    fun stepsInOrderRecallLast() = assertEquals(
        // The experimental grip step is only in builds made with -Psehat5.grip=true.
        listOfNotNull("room", "memory_learn", "chair_rise", "hearing", "mood", "vitality", "grip".takeIf { BuildConfig.GRIP }, "vision", "memory_recall"),
        CheckPlan.steps.map { it.id },
    )

    @Test
    fun stopOnChairRiseIsNotDoneAndAsks() {
        val r = run("chair_rise").stopped(personId = 1, now = 5)
        assertEquals(RunPhase.STOPPED, r.phase)
        val m = r.collected.single()
        assertTrue(m.notDone)
        assertEquals("stop", m.notDoneReason)
        assertEquals(Capacity.MOBILITY, m.capacity)
        assertEquals(Metrics.STS_TIME_S, m.metric)
        assertEquals(9L, m.sessionId)
    }

    @Test
    fun continueAfterStopGoesToHearing() =
        assertEquals("hearing", run("chair_rise").stopped(1, 5).continueAfterStop().step.id)

    @Test
    fun skipComesAsNotDoneResultAndMovesOn() {
        // Convention 12-18: a skipped step ends via onResult with notDone rows.
        val step = CheckPlan.steps.first { it.id == "hearing" }
        val r = run("hearing").completed(CheckPlan.notDone(step, "skip", 1, 9, 5))
        assertEquals(RunPhase.RUNNING, r.phase)
        assertEquals("mood", r.step.id)
        assertEquals("skip", r.collected.single().notDoneReason)
    }

    @Test
    fun onAbortAbandonsTheWholeCheck() {
        val r = run("chair_rise").abandoned("safety", 1, 5)
        assertEquals(RunPhase.SAVING, r.phase)
        assertEquals("safety", r.collected.single().notDoneReason)
    }

    @Test
    fun recallStopRecordsBothMetrics() =
        assertEquals(2, run("memory_recall").stopped(1, 5).collected.size)

    @Test
    fun roomCheckStopRecordsNothing() = assertTrue(run("room").stopped(1, 5).collected.isEmpty())

    @Test
    fun lastStepFinishes() {
        val m = Measurement(1, 9, Capacity.COGNITION, Metrics.RECALL_WORDS, 3.0, "words", false, 1f, takenAt = 5)
        val r = run("memory_recall").completed(listOf(m))
        assertEquals(RunPhase.SAVING, r.phase)
        assertEquals(listOf(m), r.collected)
    }
}
