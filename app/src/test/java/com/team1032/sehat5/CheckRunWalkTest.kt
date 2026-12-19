package com.team1032.sehat5

import com.team1032.sehat5.check.CheckPlan
import com.team1032.sehat5.check.CheckRun
import com.team1032.sehat5.check.RunPhase
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The check can be tapped, stopped, paused and double tapped in any order; it must always reach an end. */
class CheckRunWalkTest {
    private fun row() = Measurement(1, 9, Capacity.COGNITION, Metrics.RECALL_WORDS, 3.0, "words", false, 1f, takenAt = 5)
    private fun at(id: String, phase: RunPhase = RunPhase.RUNNING) = CheckRun(phase = phase, index = CheckPlan.steps.indexOfFirst { it.id == id }, sessionId = 9)

    @Test fun stopOnTheLastStepThenNextEndsTheCheck() {
        val r = at("memory_recall").stopped(1, 5).continueAfterStop()
        assertEquals(RunPhase.SAVING, r.phase)
    }

    @Test fun lateResultAfterStopDoesNotUndoTheStop() {
        val stopped = at("chair_rise").stopped(1, 5)
        assertFalse(stopped.accepts("chair_rise"))
        assertEquals(stopped, stopped.completed(listOf(row())))
    }

    @Test fun secondResultFromTheSameStepDoesNotSkipTheNext() {
        val next = at("mood").completed(listOf(row()))
        assertFalse(next.accepts("mood"))
        assertTrue(next.accepts("vitality"))
    }

    @Test fun doubleStopRecordsOnce() = assertEquals(1, at("hearing").stopped(1, 5).stopped(1, 6).collected.size)

    @Test fun stopFromThePausedScreen() = assertEquals(RunPhase.STOPPED, at("hearing", RunPhase.PAUSED).stopped(1, 5).phase)

    @Test fun nothingMovesAFinishedCheck() {
        for (p in listOf(RunPhase.SAVING, RunPhase.DONE, RunPhase.PRECHECK)) {
            val r = at("hearing", p)
            assertEquals(r, r.completed(listOf(row())))
            assertEquals(r, r.stopped(1, 5))
            assertEquals(r, r.abandoned("safety", 1, 5))
            assertEquals(r, r.continueAfterStop())
            assertEquals(r, r.endNow())
        }
    }

    @Test fun randomWalksAlwaysEndAndNeverLoseOrRepeatAStep() {
        repeat(20_000) { seed ->
            val rnd = Random(seed)
            var r = CheckRun(phase = RunPhase.RUNNING, sessionId = 9)
            val ended = mutableListOf<String>()  // steps that finished or were stopped, in order
            var moves = 0
            while (r.phase != RunPhase.SAVING) {
                assertTrue("stuck at ${r.step.id} ${r.phase}", ++moves < 2_000)
                val before = r
                r = when (rnd.nextInt(7)) {
                    0, 1 -> {
                        val from = CheckPlan.steps[rnd.nextInt(CheckPlan.steps.size)].id.takeIf { rnd.nextInt(3) == 0 } ?: r.step.id
                        if (r.accepts(from)) { ended += from; r.completed(listOf(row())) } else r
                    }
                    2 -> r.stopped(1, 5).also { if (it != before) ended += before.step.id }
                    3 -> if (r.phase == RunPhase.RUNNING) r.copy(phase = RunPhase.PAUSED) else r
                    4 -> if (r.phase == RunPhase.PAUSED) r.copy(phase = RunPhase.RUNNING) else r
                    5 -> r.continueAfterStop()
                    else -> if (rnd.nextInt(10) == 0) r.endNow() else r
                }
                assertTrue(r.index - before.index in 0..1)
                assertTrue(r.collected.size >= before.collected.size)
            }
            assertEquals(CheckPlan.steps.take(ended.size).map { it.id }, ended)
        }
    }

    @Test fun onlyAFullCheckCountsAsFinished() {
        assertTrue(at("mood").stopped(1, 5).endNow().endedEarly)
        assertTrue(at("chair_rise").abandoned("safety", 1, 5).endedEarly)
        assertFalse(at("memory_recall").stopped(1, 5).endNow().endedEarly)   // every step was offered
        assertFalse(at("memory_recall").completed(listOf(row())).endedEarly)
    }
}
