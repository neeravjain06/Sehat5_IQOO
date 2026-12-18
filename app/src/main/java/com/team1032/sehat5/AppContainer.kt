package com.team1032.sehat5

import android.content.Context
import android.util.Log
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.ScoringEngine
import com.team1032.sehat5.perf.PerfLogger
import com.team1032.sehat5.perf.androidDeviceStats
import com.team1032.sehat5.scoring.RulesScoringEngine

/**
 * Manual DI: one instance per app, created in [App]. No Hilt.
 * Each line names its owner. Swap your own stub for the real thing; leave the other owner's lines alone.
 */
class AppContainer(val context: Context) {
    // Neerav: PerfLogger. A PerfSink for the steps; the orchestrator also calls perf.sessionJson() for perfJson.
    val perf = PerfLogger(device = androidDeviceStats(context), log = { Log.d(TAG, it) })
    val scoring: ScoringEngine = RulesScoringEngine() // Neerav: scoring engine
    val asr: Asr = StubAsr()                         // Sahil: Vosk Asr
}
