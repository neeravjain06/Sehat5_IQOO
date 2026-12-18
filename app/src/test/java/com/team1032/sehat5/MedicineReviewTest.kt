package com.team1032.sehat5

import com.team1032.sehat5.meds.MedicineReview
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicineReviewTest {
    @Test fun fourListedIsFine() = assertFalse(MedicineReview.needsReview(4, null))
    @Test fun fiveListedNeedsReview() = assertTrue(MedicineReview.needsReview(5, null))
    @Test fun bandFivePlusNeedsReview() = assertTrue(MedicineReview.needsReview(0, 5))
    @Test fun bandThreeIsFine() = assertFalse(MedicineReview.needsReview(0, 3))
    @Test fun listWinsOverLowBand() = assertTrue(MedicineReview.needsReview(6, 1))
}
