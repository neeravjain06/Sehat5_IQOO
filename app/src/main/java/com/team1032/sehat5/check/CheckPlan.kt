package com.team1032.sehat5.check

import com.team1032.sehat5.BuildConfig
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics

/**
 * One step of the check (PRD §4 P0.3). [notDoneMetrics] are what gets recorded as NOT_DONE when
 * the step is stopped or skipped, so a stop never looks like a decline and two in a row show WATCH.
 */
data class StepDef(
    val id: String,
    val capacity: Capacity?,
    val notDoneMetrics: List<String>,
    /** Physical tests only start after the safety gate, and show STOP prominently. */
    val physical: Boolean = false,
    /** Owner, for the stub label until the real step lands. */
    val owner: String,
)

object CheckPlan {
    val steps = listOfNotNull(
        StepDef("room", null, emptyList(), owner = "Neerav"),
        StepDef("memory_learn", Capacity.COGNITION, emptyList(), owner = "Sahil"),
        StepDef("chair_rise", Capacity.MOBILITY, listOf(Metrics.STS_TIME_S), physical = true, owner = "Neerav"),
        StepDef("hearing", Capacity.HEARING, listOf(Metrics.DIN_SRT_DB), owner = "Neerav"),
        StepDef("mood", Capacity.MOOD, listOf(Metrics.MOOD_YES), owner = "Sahil"),
        StepDef("vitality", Capacity.VITALITY, listOf(Metrics.VITALITY_YES), owner = "Sahil"),
        // Experimental and unscored until GripTest.VALIDATED; left out of builds made with -Psehat5.grip=false.
        if (BuildConfig.GRIP) StepDef("grip", Capacity.VITALITY, listOf(Metrics.GRIP_INDEX), physical = true, owner = "Neerav") else null,
        // Vision before recall, so recall keeps the longest delay after learning the words.
        StepDef("vision", Capacity.VISION, listOf(com.team1032.sehat5.steps.questions.Vision.VISION_YES), owner = "Sahil"),
        StepDef("memory_recall", Capacity.COGNITION, listOf(Metrics.RECALL_WORDS, Metrics.ORIENTATION_CORRECT), owner = "Sahil"),
    )

    /** Battery below this warns before starting (rule 7). */
    const val MIN_BATTERY_PCT = 15

    fun notDone(step: StepDef, reason: String, personId: Long, sessionId: Long, now: Long): List<Measurement> {
        val cap = step.capacity ?: return emptyList()
        return step.notDoneMetrics.map { metric ->
            Measurement(
                personId = personId, sessionId = sessionId, capacity = cap, metric = metric,
                value = 0.0, unit = "", whoFlag = null, quality = 0f,
                notDone = true, notDoneReason = reason, takenAt = now,
            )
        }
    }
}

enum class RunPhase { PRECHECK, RUNNING, STOPPED, PAUSED, SAVING, DONE }

/** The orchestrator's state, kept as plain data so the flow is unit-testable. */
data class CheckRun(
    val phase: RunPhase = RunPhase.PRECHECK,
    val index: Int = 0,
    val collected: List<Measurement> = emptyList(),
    val startedAt: Long = 0L,
    val sessionId: Long = 0L,
    val lowBattery: Boolean = false,
    /** Ended or abandoned before the last step: the rows count, the check itself doesn't count as finished. */
    val endedEarly: Boolean = false,
) {
    val step: StepDef get() = CheckPlan.steps[index]
    val total: Int get() = CheckPlan.steps.size
    val isLast: Boolean get() = index == CheckPlan.steps.lastIndex

    /** Only the step on screen may end itself, and only once: a late or repeated result is dropped. */
    fun accepts(stepId: String): Boolean = phase == RunPhase.RUNNING && step.id == stepId

    /** A step finished with results: keep them and move on (or finish). */
    fun completed(results: List<Measurement>): CheckRun =
        if (phase == RunPhase.RUNNING) advance(collected + results) else this

    /**
     * The helper pressed STOP (or system back): this step is saved as NOT_DONE "stop" and we ask
     * "next step or end the check?". Skips and lost tracking don't come here: the step itself ends
     * via onResult with a notDone row (convention agreed 12-18).
     */
    fun stopped(personId: Long, now: Long): CheckRun =
        if (phase != RunPhase.RUNNING && phase != RunPhase.PAUSED) this
        else copy(collected = collected + CheckPlan.notDone(step, "stop", personId, sessionId, now), phase = RunPhase.STOPPED)

    /** A step called onAbort: abandon the whole check. This step is saved as NOT_DONE [reason]; later steps are not recorded. */
    fun abandoned(reason: String, personId: Long, now: Long): CheckRun =
        if (phase != RunPhase.RUNNING) this
        else copy(collected = collected + CheckPlan.notDone(step, reason, personId, sessionId, now), phase = RunPhase.SAVING, endedEarly = !isLast)

    /** After a STOP, the helper chose to carry on with the next step (after the last one, the check is over). */
    fun continueAfterStop(): CheckRun = if (phase == RunPhase.STOPPED) advance(collected) else this

    /** After a STOP, the helper chose to end the check. Remaining steps are not recorded. */
    fun endNow(): CheckRun = if (phase == RunPhase.STOPPED) copy(phase = RunPhase.SAVING, endedEarly = !isLast) else this

    private fun advance(all: List<Measurement>): CheckRun =
        if (isLast) copy(collected = all, phase = RunPhase.SAVING)
        else copy(collected = all, index = index + 1, phase = RunPhase.RUNNING)
}
