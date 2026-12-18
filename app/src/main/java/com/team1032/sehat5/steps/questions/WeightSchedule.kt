package com.team1032.sehat5.steps.questions

/** The weight step runs at most once a week (decision 12-18: weekly weight, ICOPE > 3 kg in 3 months). */
object WeightSchedule {
    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
    const val MIN_KG = 25.0
    const val MAX_KG = 200.0

    fun due(lastWeighedAt: Long?, now: Long): Boolean = lastWeighedAt == null || now - lastWeighedAt >= WEEK_MS

    /** Start the picker from the last weight, else the profile, else a typical adult weight. */
    fun start(lastKg: Double?, profileKg: Double?): Double = (lastKg ?: profileKg ?: 55.0).coerceIn(MIN_KG, MAX_KG)

    fun step(kg: Double, delta: Double): Double = (Math.round((kg + delta) * 2) / 2.0).coerceIn(MIN_KG, MAX_KG)
}
