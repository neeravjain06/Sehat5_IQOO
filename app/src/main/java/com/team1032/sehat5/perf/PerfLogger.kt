package com.team1032.sehat5.perf

import com.team1032.sehat5.core.model.PerfSink

/** Device readings at one moment. Any of them can be unknown on a given phone. */
data class DeviceSnapshot(
    val batteryPct: Int?,
    val batteryTempC: Double?,
    val thermalStatus: Int?, // PowerManager.THERMAL_STATUS_*: 0 none, 1 light, 2 moderate, 3 severe ...
    val pssMb: Double?,
)

data class PerfSample(val tMs: Long, val step: String, val device: DeviceSnapshot?, val extra: Map<String, Number>)

/** One check's numbers for the Diagnostics screen and the README performance table (PRD §7). */
data class PerfSummary(
    val checkS: Double?,
    val stepS: Map<String, Double>,
    val batteryDropPct: Int?,
    val maxTempC: Double?,
    val maxThermal: Int?,
    val peakPssMb: Double?,
    val fpsMean: Double?,
    val fpsMin: Double?,
    val inferMsMean: Double?,
    val asrMsMean: Double?,
)

/**
 * PerfSink for the whole check (TECH_STACK §7.8). Mark convention, agreed with the orchestrator:
 * - "check:start" begins a fresh session, "check:end" closes it
 * - "<stepId>:start" / "<stepId>:end" time a step
 * - anything else is a sample; extras named "fps", "inferMs", "asrMs" feed the summary
 * Device readings are taken on every :start/:end mark and at most every [deviceEveryMs] otherwise,
 * because reading PSS costs a few ms and pose marks arrive on the camera thread.
 */
class PerfLogger(
    private val device: () -> DeviceSnapshot,
    private val clock: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
    private val deviceEveryMs: Long = 5_000,
    private val maxSamples: Int = 5_000, // ponytail: hard cap so a stuck loop can't grow memory; oldest dropped
) : PerfSink {
    private val samples = ArrayDeque<PerfSample>()
    private var lastDeviceMs = Long.MIN_VALUE / 2

    @Synchronized
    override fun mark(step: String, extra: Map<String, Number>) {
        val t = clock()
        if (step == CHECK_START) samples.clear()
        val boundary = step.endsWith(":start") || step.endsWith(":end")
        val snap = if (boundary || t - lastDeviceMs >= deviceEveryMs) {
            lastDeviceMs = t
            runCatching(device).getOrNull() // a failing reading must never break the check
        } else null
        samples.addLast(PerfSample(t, step, snap, extra))
        if (samples.size > maxSamples) samples.removeFirst()
        log("perf $step $extra${snap?.let { " $it" } ?: ""}")
    }

    @Synchronized
    fun samples(): List<PerfSample> = samples.toList()

    @Synchronized
    fun summary(): PerfSummary {
        val s = samples.toList()
        fun timeOf(step: String) = s.firstOrNull { it.step == step }?.tMs
        val checkS = timeOf(CHECK_START)?.let { a -> s.lastOrNull { it.step == CHECK_END }?.let { (it.tMs - a) / 1000.0 } }

        // Walk in order; an :end closes the latest open :start of that step (a restarted step counts once).
        val stepS = linkedMapOf<String, Double>()
        val open = mutableMapOf<String, Long>()
        for (p in s) {
            if (p.step == CHECK_START || p.step == CHECK_END) continue
            when {
                p.step.endsWith(":start") -> open[p.step.removeSuffix(":start")] = p.tMs
                p.step.endsWith(":end") -> {
                    val id = p.step.removeSuffix(":end")
                    open.remove(id)?.let { stepS[id] = (stepS[id] ?: 0.0) + (p.tMs - it) / 1000.0 }
                }
            }
        }

        val dev = s.mapNotNull { it.device }
        val battery = dev.mapNotNull { it.batteryPct }
        fun extra(name: String) = s.mapNotNull { it.extra[name]?.toDouble() }
        val fps = extra("fps")
        return PerfSummary(
            checkS = checkS,
            stepS = stepS,
            batteryDropPct = if (battery.size >= 2) battery.first() - battery.last() else null,
            maxTempC = dev.mapNotNull { it.batteryTempC }.maxOrNull(),
            maxThermal = dev.mapNotNull { it.thermalStatus }.maxOrNull(),
            peakPssMb = dev.mapNotNull { it.pssMb }.maxOrNull(),
            fpsMean = fps.averageOrNull(),
            fpsMin = fps.minOrNull(),
            inferMsMean = extra("inferMs").averageOrNull(),
            asrMsMean = extra("asrMs").averageOrNull(),
        )
    }

    /** Saved as check_session.perfJson and exported from Diagnostics. Derived numbers only. */
    @Synchronized
    fun sessionJson(): String {
        val sum = summary()
        val summaryJson = Json.obj(
            "checkS" to sum.checkS, "stepS" to Json.Raw(Json.obj(sum.stepS)), "batteryDropPct" to sum.batteryDropPct,
            "maxTempC" to sum.maxTempC, "maxThermal" to sum.maxThermal, "peakPssMb" to sum.peakPssMb,
            "fpsMean" to sum.fpsMean, "fpsMin" to sum.fpsMin, "inferMsMean" to sum.inferMsMean, "asrMsMean" to sum.asrMsMean,
        )
        val sampleJson = samples.joinToString(",", "[", "]") { p ->
            Json.obj(
                "t" to p.tMs, "step" to p.step,
                "battery" to p.device?.batteryPct, "tempC" to p.device?.batteryTempC,
                "thermal" to p.device?.thermalStatus, "pssMb" to p.device?.pssMb,
                "extra" to Json.Raw(Json.obj(p.extra)),
            )
        }
        return """{"summary":$summaryJson,"samples":$sampleJson}"""
    }

    companion object {
        const val CHECK_START = "check:start"
        const val CHECK_END = "check:end"
    }
}

private fun List<Double>.averageOrNull() = if (isEmpty()) null else average()

/** Just enough JSON for numbers, strings, nulls and nested objects; no library for ~15 lines. */
internal object Json {
    /** Already-encoded JSON (a nested object), inserted as is. */
    class Raw(val json: String)

    fun obj(vararg pairs: Pair<String, Any?>): String = obj(pairs.toMap())

    fun obj(map: Map<String, Any?>): String =
        map.entries.joinToString(",", "{", "}") { (k, v) -> "${str(k)}:${value(v)}" }

    private fun value(v: Any?): String = when (v) {
        null -> "null"
        is Raw -> v.json
        is String -> str(v)
        is Double -> if (v.isFinite()) v.toString() else "null"
        is Float -> if (v.isFinite()) v.toString() else "null"
        is Number -> v.toString()
        else -> str(v.toString())
    }

    fun str(s: String) = buildString {
        append('"')
        for (c in s) when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
        append('"')
    }
}
