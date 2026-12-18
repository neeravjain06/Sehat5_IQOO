package com.team1032.sehat5.alerts

import com.team1032.sehat5.core.data.db.MedicineEntity
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.CapacityAssessment
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.Status
import com.team1032.sehat5.meds.MedicineReview
import com.team1032.sehat5.steps.questions.Vision

data class SheetValue(val metric: String, val takenAt: Long, val value: Double)

data class SheetRow(
    val capacity: Capacity,
    val status: Status?,
    val reasonKey: String?,
    /** A WHO ICOPE Step 1 cut-off was crossed on the latest check of this capacity. */
    val whoFlag: Boolean,
    val baseline: Double?,
    /** The trend number's last 3 valid values, oldest first. Empty for hearing (rule 5: trend, not grade). */
    val recent: List<SheetValue>,
    /** Latest valid value of each supporting number (leg power, orientation, weight, answers). */
    val extras: List<SheetValue>,
)

data class SheetModel(
    val name: String, val age: Int, val sex: String,
    val firstCheck: Long?, val lastCheck: Long?, val checks: Int,
    val rows: List<SheetRow>,
    val medicines: List<MedicineEntity>,
    val medsReview: Boolean,
    val isDemo: Boolean,
    val madeAt: Long,
) {
    /** Capacities to suggest for a full ICOPE Step 2 assessment: flagged or needing attention. */
    val forStep2: List<Capacity> get() = rows.filter { it.whoFlag || it.status == Status.NEEDS_ATTENTION }.map { it.capacity }
}

/**
 * The one-page summary a family or ASHA shows a doctor: ICOPE Step 1 results over time plus the
 * medicine list. Pure, so it is unit-tested; [DoctorSheetPdf] draws it. Words come from strings*.xml
 * (NoDiagnosisLanguageTest), never from here.
 */
object DoctorSheet {
    val ORDER = listOf(Capacity.MOBILITY, Capacity.COGNITION, Capacity.HEARING, Capacity.VISION, Capacity.MOOD, Capacity.VITALITY)

    /** The number each capacity's trend uses; hearing has one but it is never printed as a value. */
    fun trendMetric(c: Capacity): String? = when (c) {
        Capacity.MOBILITY -> Metrics.STS_TIME_S
        Capacity.COGNITION -> Metrics.RECALL_WORDS
        else -> null
    }

    fun extraMetrics(c: Capacity): List<String> = when (c) {
        Capacity.MOBILITY -> listOf(Metrics.STS_POWER_WKG, Metrics.STS_RISES)
        Capacity.COGNITION -> listOf(Metrics.ORIENTATION_CORRECT)
        Capacity.VISION -> listOf(Vision.VISION_YES)
        Capacity.MOOD -> listOf(Metrics.MOOD_YES)
        Capacity.VITALITY -> listOf(Metrics.WEIGHT_KG, Metrics.VITALITY_YES)
        Capacity.HEARING -> emptyList()
    }

    private fun valid(m: Measurement) = !m.notDone && m.quality >= 0.5f

    fun build(
        name: String, age: Int, sex: String, isDemo: Boolean,
        history: List<Measurement>, assessments: List<CapacityAssessment>,
        medicines: List<MedicineEntity>, medsCountBand: Int?, now: Long,
    ): SheetModel {
        val rows = ORDER.map { cap ->
            val mine = history.filter { it.capacity == cap }
            val a = assessments.firstOrNull { it.capacity == cap }
            val latestSession = mine.maxByOrNull { it.takenAt }?.sessionId
            val recent = trendMetric(cap)?.let { metric ->
                mine.filter { it.metric == metric && valid(it) }.sortedBy { it.takenAt }.takeLast(3).map { SheetValue(metric, it.takenAt, it.value) }
            }.orEmpty()
            val extras = extraMetrics(cap).mapNotNull { metric ->
                mine.filter { it.metric == metric && valid(it) }.maxByOrNull { it.takenAt }?.let { SheetValue(metric, it.takenAt, it.value) }
            }
            SheetRow(
                capacity = cap, status = a?.status, reasonKey = a?.reasonKey,
                whoFlag = mine.any { it.sessionId == latestSession && it.whoFlag == true },
                baseline = if (trendMetric(cap) != null) a?.baseline else null,
                recent = recent, extras = extras,
            )
        }
        val sessions = history.map { it.sessionId }.distinct()
        return SheetModel(
            name = name, age = age, sex = sex,
            firstCheck = history.minOfOrNull { it.takenAt }, lastCheck = history.maxOfOrNull { it.takenAt },
            checks = sessions.size, rows = rows,
            medicines = medicines.filter { it.active },
            medsReview = MedicineReview.needsReview(medicines.count { it.active }, medsCountBand),
            isDemo = isDemo, madeAt = now,
        )
    }
}
