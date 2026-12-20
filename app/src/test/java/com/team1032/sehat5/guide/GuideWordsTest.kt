package com.team1032.sehat5.guide

import com.team1032.sehat5.core.voice.Grammars
import com.team1032.sehat5.ui.guide.Guide
import com.team1032.sehat5.ui.guide.GuideIntent
import com.team1032.sehat5.ui.guide.GuideIntent.*
import com.team1032.sehat5.ui.guide.GuideWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideWordsTest {
    private val family = Guide.choices(asha = false, hasContact = true).all
    private val asha = Guide.choices(asha = true, hasContact = false).all
    private fun fam(text: String?) = GuideWords.match(text, family)

    @Test fun plainRequests() {
        val want = mapOf(
            "जांच करना है" to CHECK, "मेरी दवा" to MEDICINES, "दवाई" to MEDICINES, "गोली" to MEDICINES, "मेरे नतीजे" to RESULTS,
            "रिपोर्ट" to RESULTS, "बेटे को फोन करो" to CALL_FAMILY, "परिवार" to CALL_FAMILY, "तारीख" to GuideIntent.STRIP_DATE,
            "समय" to GuideIntent.REMINDER_TIMES, "डॉक्टर" to GuideIntent.DOCTOR_SHEET, "सेटिंग" to SETTINGS,
        )
        want.forEach { (said, intent) -> assertEquals(said, intent, fam(said)) }
    }

    @Test fun theMoreExactWordWins() {
        assertEquals(GuideIntent.STRIP_DATE, fam("दवा की तारीख"))
        assertEquals(GuideIntent.REMINDER_TIMES, fam("दवा का समय"))
        assertEquals(RESULTS, fam("जांच के नतीजे"))
        assertEquals(GuideIntent.DOCTOR_SHEET, fam("डॉक्टर के नतीजे"))
        assertEquals(PEOPLE, GuideWords.match("दूसरे की जांच", asha))
    }

    /** It asks again instead of guessing. "डॉक्टर को फोन" must never ring the family. */
    @Test fun unclearIsNotGuessed() = listOf("डॉक्टर को फोन", "दवा और नतीजे", "फोन नहीं", "मदद", "[unk]", "", null).forEach { assertNull("$it", fam(it)) }

    @Test fun onlyWhatIsOfferedHere() {
        assertNull(GuideWords.match("फोन", asha))
        assertNull(fam("सूची"))
    }

    @Test fun everyChoiceCanBeSaid() = (family + asha).forEach { i ->
        assertTrue("$i", GuideWords.GRAMMAR.any { GuideWords.match(it, listOf(i)) == i })
    }

    @Test fun oneSpellingPerWord() {
        assertEquals(GuideWords.GRAMMAR.size, GuideWords.GRAMMAR.toSet().size)
        assertTrue(Grammars.UNK in GuideWords.GRAMMAR && "जाँच" !in GuideWords.GRAMMAR)
    }
}
