package com.team1032.sehat5

import android.util.Log
import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.AsrResult
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Mode
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.ScoringEngine

// Placeholders so both branches compile from Day 0. Each owner swaps theirs in AppContainer
// and then deletes the stub here.

/** TODO(Neerav): replace with PerfLogger in `perf/`. */
class NoopPerfSink : PerfSink {
    override fun mark(step: String, extra: Map<String, Number>) {
        Log.d(TAG, "perf $step $extra")
    }
}

/** TODO(Neerav): replace with the real engine in `scoring/`. Says nothing is wrong. */
class StubScoringEngine : ScoringEngine {
    override fun assess(history: List<Measurement>, now: Long): List<CapacityAssessment> = emptyList()

    override fun decide(history: List<Measurement>, mode: Mode, now: Long) =
        AlertDecision(familyAlert = false, ashaReferral = false, capacities = emptyList(), reasonKeys = emptyList())
}

/** TODO(Sahil): replace with the Vosk grammar recogniser in `core/voice/`. Always "heard nothing". */
class StubAsr : Asr {
    override suspend fun listen(grammar: List<String>, timeoutMs: Long) = AsrResult(text = null, confidence = 0f)
}

const val TAG = "Sehat5"
