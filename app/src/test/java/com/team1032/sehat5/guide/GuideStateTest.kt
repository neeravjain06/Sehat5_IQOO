package com.team1032.sehat5.guide

import com.team1032.sehat5.ui.guide.GuideAction
import com.team1032.sehat5.ui.guide.GuideIntent
import com.team1032.sehat5.ui.guide.GuideState
import com.team1032.sehat5.ui.guide.GuideState.Closed
import com.team1032.sehat5.ui.guide.GuideState.Open
import com.team1032.sehat5.ui.guide.GuideState.Pointing
import com.team1032.sehat5.ui.guide.GuideTarget
import com.team1032.sehat5.ui.guide.choose
import com.team1032.sehat5.ui.guide.listen
import com.team1032.sehat5.ui.guide.micRefused
import com.team1032.sehat5.ui.guide.movedTo
import com.team1032.sehat5.ui.guide.notUnderstood
import com.team1032.sehat5.ui.guide.open
import com.team1032.sehat5.ui.guide.showMore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideStateTest {
    /** Rule 2: opening the sheet never opens the mic by itself. */
    @Test fun micOpensOnlyWhenAsked() {
        assertFalse((Closed.open() as Open).listening)
        assertTrue((Closed.open().listen() as Open).listening)
        assertEquals(Closed, Closed.listen())
    }

    @Test fun oneReminderThenTapsOnly() {
        val once = Closed.open().listen().notUnderstood() as Open
        assertTrue(once.unsure); assertFalse(once.tapsOnly)
        val twice = once.listen().notUnderstood() as Open
        assertTrue(twice.tapsOnly)
        assertEquals(twice, twice.listen())
    }

    @Test fun refusedMicLeavesOnlyTaps() {
        assertTrue((Closed.open().listen().micRefused() as Open).tapsOnly)
        assertEquals(Closed, Closed.micRefused())
    }

    @Test fun morePageClosesTheMicAndStartsFresh() = assertEquals(Open(more = true), Closed.open().listen().showMore(true))

    @Test fun choiceWithAButtonPoints() {
        val (s, a) = Open().choose(GuideIntent.STRIP_DATE)
        assertEquals(Pointing("meds", GuideTarget.STRIP_DATE), s)
        assertEquals(GuideAction.Go("meds"), a)
    }

    @Test fun plainChoiceJustOpens() = assertEquals(Closed to GuideAction.Go("results"), Open().choose(GuideIntent.RESULTS))
    @Test fun callOpensTheDialler() = assertEquals(Closed to GuideAction.CallFamily, Open(listening = true).choose(GuideIntent.CALL_FAMILY))

    /** The mic can answer a moment after the person tapped Close. */
    @Test fun lateVoiceAnswerDoesNothing() {
        assertEquals(Closed to null, Closed.choose(GuideIntent.CALL_FAMILY))
        assertEquals(Closed, Closed.notUnderstood())
        assertEquals(Open(), Open().notUnderstood())
    }

    @Test fun pointingEndsWhenTheyLeaveTheScreen() {
        val p = Pointing("meds", GuideTarget.STRIP_DATE)
        assertEquals(p, p.movedTo("meds"))
        assertEquals(Closed, p.movedTo("meds_strip"))
        assertEquals(Open(), Open().movedTo("home"))
    }
}
