package com.team1032.sehat5

import android.content.Context
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.ScoringEngine
import com.team1032.sehat5.scoring.RulesScoringEngine

/**
 * Manual DI: one instance per app, created in [App]. No Hilt.
 * Each line names its owner. Swap your own stub for the real thing; leave the other owner's lines alone.
 */
class AppContainer(val context: Context) {
    val perf: PerfSink = NoopPerfSink()             // Neerav: PerfLogger
    val scoring: ScoringEngine = RulesScoringEngine() // Neerav: scoring engine
    val asr: Asr = StubAsr()                         // Sahil: Vosk Asr
}
