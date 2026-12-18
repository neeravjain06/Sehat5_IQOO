package com.team1032.sehat5.meds

/**
 * Polypharmacy nudge. Taking 5 or more different medicines a day is a known falls-risk factor, and a
 * medicine review is standard ICOPE follow-up. Sehat5 only suggests asking the doctor for a review;
 * it never judges a medicine, a dose or a combination (COMPLIANCE §2).
 */
object MedicineReview {
    const val THRESHOLD = 5

    /** Count bands for families who'd rather not list names: 0, 1 (1-2), 3 (3-4), 5 (5+). */
    val BANDS = listOf(0, 1, 3, 5)

    fun needsReview(activeCount: Int, band: Int?): Boolean = activeCount >= THRESHOLD || (band ?: 0) >= THRESHOLD
}
