package com.team1032.sehat5.steps.memory

/**
 * The words chosen for the check in progress, shared by the learn step (step 2) and the recall
 * step (step 7). The orchestrator calls [newCheck] when a check starts.
 */
object MemorySession {
    @Volatile var targets: List<Int> = MemoryScoring.pick(0)
        private set

    fun newCheck(seed: Long) { targets = MemoryScoring.pick(seed) }
}
