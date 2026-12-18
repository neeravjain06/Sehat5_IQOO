package com.team1032.sehat5

import com.team1032.sehat5.core.voice.Grammars
import com.team1032.sehat5.steps.memory.MemoryScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses the exact outputs Vosk gave on the synthetic-speech probe (scripts/voice/asr_probe.py). */
class GrammarsTest {
    @Test fun recallFromProbeSentence() = assertEquals(setOf(0, 1, 2), Grammars.recall("फूल दरवाज़ा और चावल"))
    @Test fun dontRememberIsNothing() = assertTrue(Grammars.recall("मुझे याद नहीं").isEmpty())
    @Test fun unsureButOneWord() = assertEquals(setOf(0), Grammars.recall("पता नहीं फूल"))
    @Test fun unkIgnored() = assertEquals(setOf(8), Grammars.recall("[unk] रोटी"))
    @Test fun recallOrderMatchesScoring() = assertEquals(MemoryScoring.WORD_KEYS.size, Grammars.RECALL_WORDS.size)

    @Test fun yes() = assertEquals(true, Grammars.yesNo("हां जी"))
    @Test fun no() = assertEquals(false, Grammars.yesNo("नहीं नहीं"))
    @Test fun bothIsUnclear() = assertNull(Grammars.yesNo("हां नहीं"))
    @Test fun silenceIsUnclear() = assertNull(Grammars.yesNo(null))

    @Test fun december() = assertEquals(12, Grammars.month("दिसंबर"))
    @Test fun thursdayAlternatives() {
        assertEquals(4, Grammars.weekday("गुरुवार"))
        assertEquals(4, Grammars.weekday("वीरवार"))
        assertEquals(7, Grammars.weekday("इतवार"))
    }
    @Test fun home() = assertEquals("home", Grammars.place("घर"))

    @Test fun jsonIsRawUtf8() {
        val j = Grammars.json(listOf("घर", Grammars.UNK))
        assertEquals("[\"घर\",\"[unk]\"]", j)
        assertFalse(j.contains("\\u"))
    }

    @Test fun oneSpellingPerAnswer() {
        // Lesson from the probe: two spellings of one answer split the confidence below the gate.
        assertFalse(Grammars.YES_NO.contains("हाँ"))
        assertEquals(Grammars.YES_NO.size, Grammars.YES_NO.toSet().size)
    }
}
