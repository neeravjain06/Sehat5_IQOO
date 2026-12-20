package com.team1032.sehat5.guide

import com.team1032.sehat5.ui.guide.Guide
import com.team1032.sehat5.ui.guide.GuideIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GuideIntentTest {
    /** The routes that really exist, read from AppNav so a renamed screen fails here and not on a phone. */
    private val routes = Regex("composable\\(\"([^\"]+)\"").findAll(File("src/main/java/com/team1032/sehat5/ui/AppNav.kt").readText())
        .map { it.groupValues[1] }.toSet()

    @Test fun everyRouteExists() {
        assertTrue("AppNav not parsed", "home" in routes && "check" in routes)
        assertEquals(emptySet<String>(), GuideIntent.entries.mapNotNull { it.route }.toSet() - routes)
        assertEquals(emptySet<String>(), Guide.SCREENS - routes)
    }

    /** Never near a test or STOP, over a camera, on a medicine reminder or while setting up a person. */
    @Test fun hiddenWhereItMustNotDisturb() {
        listOf("check", "meds_scan", "meds_strip", "medtime/{slot}/{day}", "add_person", null).forEach {
            assertFalse("$it", Guide.visibleOn(it, withdrawn = false))
        }
    }

    @Test fun hiddenAfterConsentIsWithdrawn() = routes.forEach { assertFalse(it, Guide.visibleOn(it, withdrawn = true)) }

    /** Wherever it can take someone, it is still there to help. */
    @Test fun visibleOnEveryPlaceItLeadsTo() = GuideIntent.entries.mapNotNull { it.route }.forEach { assertTrue(it, Guide.visibleOn(it, false)) }

    @Test fun neverLeadsStraightIntoTheCheck() = assertTrue(GuideIntent.entries.none { it.route == "check" })

    @Test fun callNeedsASavedContact() {
        assertTrue(GuideIntent.CALL_FAMILY in Guide.choices(asha = false, hasContact = true).first)
        assertFalse(GuideIntent.CALL_FAMILY in Guide.choices(asha = false, hasContact = false).all)
    }

    @Test fun ashaGetsPeopleAndReferralsInsteadOfMedicinesAndCall() {
        val asha = Guide.choices(asha = true, hasContact = true)
        assertEquals(listOf(GuideIntent.CHECK, GuideIntent.PEOPLE, GuideIntent.RESULTS, GuideIntent.REFERRALS), asha.first)
        assertFalse(GuideIntent.CALL_FAMILY in asha.all)
        val family = Guide.choices(asha = false, hasContact = true).all
        assertFalse(GuideIntent.PEOPLE in family || GuideIntent.REFERRALS in family)
    }

    @Test fun atMostFourChoicesAPageAndNoneTwice() = listOf(true, false).forEach { asha ->
        val c = Guide.choices(asha, hasContact = true)
        assertTrue(c.first.size <= 4 && c.more.size <= 4)
        assertEquals(c.all.size, c.all.toSet().size)
    }
}
