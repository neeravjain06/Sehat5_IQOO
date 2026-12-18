package com.team1032.sehat5.core.model

// SHARED CONTRACT (TECH_STACK §5).

data class Measurement(
    val personId: Long,
    val sessionId: Long,
    val capacity: Capacity,
    /** One of [Metrics]. */
    val metric: String,
    val value: Double,
    val unit: String,
    /** null = this metric has no WHO cut-off. */
    val whoFlag: Boolean?,
    /** 0..1 */
    val quality: Float,
    val notDone: Boolean = false,
    /** "stop" | "skip" | "tracking" | "safety" */
    val notDoneReason: String? = null,
    val takenAt: Long,
    /** Derived numbers only, never media. */
    val rawJson: String? = null,
)

/** Metric names used in [Measurement.metric]. */
object Metrics {
    const val STS_TIME_S = "sts_time_s"
    const val STS_FULL_TIME_S = "sts_full_time_s"
    const val STS_RISES = "sts_rises"
    const val STS_POWER_W = "sts_power_w"
    const val STS_POWER_WKG = "sts_power_wkg"
    const val DIN_SRT_DB = "din_srt_db"
    const val RECALL_WORDS = "recall_words"
    const val ORIENTATION_CORRECT = "orientation_correct"
    const val MOOD_YES = "mood_yes"
    const val VITALITY_YES = "vitality_yes"
    const val GRIP_INDEX = "grip_index"
    const val NOISE_DBFS = "noise_dbfs"
    /** Weekly weight in the vitality step (ICOPE: > 3 kg lost in 3 months). Agreed 12-18, Sahil + Neerav. */
    const val WEIGHT_KG = "weight_kg"
}

/** Values for [Measurement.notDoneReason]. */
object NotDoneReasons {
    const val STOP = "stop"
    const val SKIP = "skip"
    const val TRACKING = "tracking"
    const val SAFETY = "safety"
}
