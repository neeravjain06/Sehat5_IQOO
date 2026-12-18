package com.team1032.sehat5

import android.util.Log
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.AsrResult
import com.team1032.sehat5.core.model.PerfSink

// Placeholders so both branches compile from Day 0. Each owner swaps theirs in AppContainer
// and then deletes the stub here.

/** TODO(Neerav): replace with PerfLogger in `perf/`. */
class NoopPerfSink : PerfSink {
    override fun mark(step: String, extra: Map<String, Number>) {
        Log.d(TAG, "perf $step $extra")
    }
}

/** TODO(Sahil): replace with the Vosk grammar recogniser in `core/voice/`. Always "heard nothing". */
class StubAsr : Asr {
    override suspend fun listen(grammar: List<String>, timeoutMs: Long) = AsrResult(text = null, confidence = 0f)
}

const val TAG = "Sehat5"
