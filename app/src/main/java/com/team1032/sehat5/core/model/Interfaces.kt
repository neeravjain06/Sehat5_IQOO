package com.team1032.sehat5.core.model

import androidx.compose.runtime.Composable

// SHARED CONTRACT (TECH_STACK §5).

/** One step of the check. Pose, hearing and room: Neerav. Memory and questions: Sahil. */
interface MeasurementTest {
    val id: String

    @Composable
    fun Run(
        person: Person,
        perf: PerfSink,
        onResult: (List<Measurement>) -> Unit,
        onAbort: (reason: String) -> Unit,
    )
}

/** Pure Kotlin, all constants in Thresholds.kt. Implemented by Neerav in `scoring/`. */
interface ScoringEngine {
    fun assess(history: List<Measurement>, now: Long): List<CapacityAssessment>
    fun decide(history: List<Measurement>, mode: Mode, now: Long): AlertDecision
}

/** Grammar-limited offline speech. Implemented by Sahil in `core/voice/`. */
interface Asr {
    suspend fun listen(grammar: List<String>, timeoutMs: Long): AsrResult
}

data class AsrResult(val text: String?, val confidence: Float)

/** Every check step reports here. Implemented by Neerav in `perf/`. */
interface PerfSink {
    fun mark(step: String, extra: Map<String, Number> = emptyMap())
}
