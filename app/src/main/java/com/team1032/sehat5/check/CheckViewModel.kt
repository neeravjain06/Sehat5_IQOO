package com.team1032.sehat5.check

import android.content.Context
import android.os.BatteryManager
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.steps.memory.MemorySession
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/**
 * CheckOrchestrator: runs the 7 steps in order, saves every result, and never loses a stop.
 * The session row is created when the first step starts, so cancelling at "Ready?" stores nothing.
 */
class CheckViewModel(
    private val c: AppContainer,
    private val person: Person,
    private val settings: AppSettings,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    /** Family mode with the weekly reminder on: the done screen may offer to allow notifications. */
    val weeklyReminder: Boolean get() = settings.mode != com.team1032.sehat5.core.model.Mode.ASHA && settings.checkReminderOn


    /** Step id to implementation; wired in [AppContainer.stepTests]. */
    val tests: Map<String, MeasurementTest> get() = c.stepTests

    private val _run = MutableStateFlow(CheckRun(lowBattery = batteryPct(c.context) in 0 until CheckPlan.MIN_BATTERY_PCT))
    val run: StateFlow<CheckRun> = _run

    val perf get() = c.perf
    val thePerson get() = person

    private var starting = false
    private var finishing = false
    private val saves = mutableListOf<Job>()

    /** A double tap on Start must not open two sessions. */
    fun start() {
        if (starting || _run.value.phase != RunPhase.PRECHECK) return
        starting = true
        viewModelScope.launch { begin() }
    }

    private suspend fun begin() {
        val t = now()
        MemorySession.newCheck(t)  // 3 new words for this check
        val sid = c.health.startSession(person.id, settings.mode, t, isDemo = person.isDemo)
        c.perf.mark("check:start")  // PerfLogger convention (Neerav, 12-18): starts a fresh perf session
        _run.update { it.copy(phase = RunPhase.RUNNING, startedAt = t, sessionId = sid) }
        Log.i(TAG, "check: session $sid started")
    }

    /** Called when a step's UI starts, including again after a pause, so step times stay honest. */
    fun stepStarted() = c.perf.mark("${_run.value.step.id}:start")

    /** [stepId] is the step that is reporting: a late answer from a step already stopped or finished is dropped. */
    fun onResult(stepId: String, results: List<Measurement>) {
        val r = _run.value
        if (!r.accepts(stepId)) { Log.w(TAG, "check: late result from $stepId ignored (${r.phase}, ${r.step.id})"); return }
        // Tests don't know the session; stamp ids here so every row lands in the right check.
        val stamped = results.map { it.copy(personId = person.id, sessionId = r.sessionId) }
        c.perf.mark("${r.step.id}:end")
        persist(stamped)
        _run.update { it.completed(stamped) }
        finishIfDone()
    }

    /** The helper pressed STOP (or back). Saved as NOT_DONE "stop"; then "next step or end?". */
    fun stopPressed() {
        if (_run.value.phase != RunPhase.RUNNING && _run.value.phase != RunPhase.PAUSED) return
        c.perf.mark("${_run.value.step.id}:end")
        Log.i(TAG, "check: ${_run.value.step.id} stopped by helper")
        val before = _run.value.collected.size
        _run.update { it.stopped(person.id, now()) }
        persist(_run.value.collected.drop(before))
    }

    /** A step's onAbort: abandon the whole check (e.g. safety). The step is saved as NOT_DONE [reason]. */
    fun onAbort(stepId: String, reason: String) {
        if (!_run.value.accepts(stepId)) return
        c.perf.mark("${_run.value.step.id}:end")
        Log.i(TAG, "check: abandoned at ${_run.value.step.id} ($reason)")
        val before = _run.value.collected.size
        _run.update { it.abandoned(reason, person.id, now()) }
        persist(_run.value.collected.drop(before))
        finishIfDone()
    }

    fun continueAfterStop() { _run.update { it.continueAfterStop() }; finishIfDone() }

    fun endNow() { _run.update { it.endNow() }; finishIfDone() }

    fun pause() = _run.update { if (it.phase == RunPhase.RUNNING) it.copy(phase = RunPhase.PAUSED) else it }

    fun resume() = _run.update { if (it.phase == RunPhase.PAUSED) it.copy(phase = RunPhase.RUNNING) else it }

    /** Each step is saved as soon as it ends, so a crash or a killed app never loses a finished step. */
    private fun persist(rows: List<Measurement>) {
        if (rows.isEmpty()) return
        saves += viewModelScope.launch { c.health.saveMeasurements(rows) }
    }

    private fun finishIfDone() {
        val r = _run.value
        if (r.phase != RunPhase.SAVING || finishing) return
        finishing = true
        viewModelScope.launch {
            saves.joinAll()  // the results screen scores what is stored, so every row goes in first
            val secs = ((now() - r.startedAt) / 1000).toInt()
            c.perf.mark("check:end")
            c.health.finishSession(r.sessionId, secs, perfJson = c.perf.sessionJson(), completed = !r.endedEarly)  // Neerav's PerfLogger, for Diagnostics
            Log.i(TAG, "check: session ${r.sessionId} saved, ${r.collected.size} rows, ${secs}s")
            _run.update { it.copy(phase = RunPhase.DONE) }
            runCatching { c.checkReminder.checkDone() }  // next week's reminder counts from this check
        }
    }

    private companion object {
        fun batteryPct(ctx: Context): Int =
            (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
}
