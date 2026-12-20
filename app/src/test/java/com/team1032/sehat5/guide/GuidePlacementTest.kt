package com.team1032.sehat5.guide

import androidx.compose.ui.geometry.Rect
import com.team1032.sehat5.ui.guide.GuideObstacle
import com.team1032.sehat5.ui.guide.GuidePlacement
import com.team1032.sehat5.ui.guide.GuidePlacement.around
import com.team1032.sehat5.ui.guide.GuidePlacement.bestTop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A 400 x 800 screen with a 100 px bear at the right edge (left = 290). */
class GuidePlacementTest {
    private fun button(top: Float, bottom: Float, left: Float = 20f, right: Float = 380f) = GuideObstacle(Rect(left, top, right, bottom), button = true)
    private fun top(wanted: Float, vararg o: GuideObstacle) = bestTop(290f, 100f, 40f, 700f, wanted, o.toList())
    private fun bear(top: Float) = Rect(290f, top, 390f, top + 100f)

    @Test fun staysWhereItWasPutWhenNothingIsInTheWay() = assertEquals(300f, top(300f), 0.01f)

    @Test fun stepsOffAButtonItWasDroppedOn() {
        val o = button(300f, 370f)
        val t = top(310f, o)
        assertTrue("still covers it at $t", GuidePlacement.clear(bear(t), listOf(o)))
    }

    @Test fun staysOnTheScreen() {
        assertEquals(40f, top(-200f), 0.01f)
        assertEquals(700f, top(5000f), 0.01f)
    }

    @Test fun coversTextBeforeAButton() {
        val text = GuideObstacle(Rect(20f, 40f, 380f, 400f), button = false)
        val t = top(500f, text, button(400f, 800f))
        assertTrue("covers a button at $t", t + 100f <= 400f)
    }

    /** A wall of wide buttons has no clear spot, but a small button (a "Remove") must never be hidden. */
    @Test fun neverHidesASmallButton() {
        val wall = (0..8).map { button(40f + it * 85f, 110f + it * 85f) }
        val small = button(380f, 440f, left = 300f, right = 380f)
        val t = bestTop(290f, 100f, 40f, 700f, 370f, wall + small)
        assertFalse(bear(t).overlaps(small.bounds))
    }

    @Test fun noRoomAtAllDoesNotCrash() = assertEquals(20f, bestTop(0f, 100f, 40f, 20f, 300f, emptyList()), 0.01f)

    @Test fun bubbleAboveAndBarAtTheBottom() {
        val a = around(Rect(20f, 400f, 380f, 470f), height = 800f, bubble = 120f, bar = 90f, gap = 30f)
        assertTrue(a.bubbleAbove)
        assertEquals(250f, a.bubbleTop, 0.01f)
        assertEquals(710f, a.barTop, 0.01f)
    }

    /** A button at the very bottom (Start check): the bar must not sit on it. */
    @Test fun barMovesUpWhenTheButtonIsAtTheBottom() =
        assertEquals(0f, around(Rect(20f, 700f, 380f, 780f), 800f, 120f, 90f, 30f).barTop, 0.01f)

    /** A button at the very top: the bubble goes below it. */
    @Test fun bubbleGoesBelowWhenThereIsNoRoomAbove() {
        val a = around(Rect(20f, 60f, 380f, 130f), 800f, 120f, 90f, 30f)
        assertFalse(a.bubbleAbove)
        assertEquals(160f, a.bubbleTop, 0.01f)
    }

    /** Bar at the top and bubble above must not collide: checked over every button position. */
    @Test fun nothingEverCoversTheButton() {
        for (y in 0..730) {
            val target = Rect(20f, y.toFloat(), 380f, y + 70f)
            val a = around(target, 800f, 120f, 90f, 30f)
            assertFalse("bubble at $y", Rect(20f, a.bubbleTop, 380f, a.bubbleTop + 120f).overlaps(target))
            assertFalse("bar at $y", Rect(20f, a.barTop, 380f, a.barTop + 90f).overlaps(target))
            assertFalse("bubble and bar at $y", a.barTop < a.bubbleTop + 120f && a.bubbleTop < a.barTop + 90f)
        }
    }
}
