package com.team1032.sehat5

import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.AsrResult
import com.team1032.sehat5.core.voice.hearWords
import com.team1032.sehat5.ui.components.TapGuard
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HearWordsTest {
    private var t = 0L

    /** Each phrase takes [gapMs]; when the script runs out, the rest of the time passes in silence. */
    private inner class Script(private val phrases: List<String?>, private val gapMs: Long = 2_000) : Asr {
        var calls = 0
        override suspend fun listen(grammar: List<String>, timeoutMs: Long): AsrResult {
            val p = phrases.getOrNull(calls++)
            if (p == null) { t += timeoutMs; return AsrResult(null, 0f) }
            t += minOf(gapMs, timeoutMs)
            return AsrResult(p, 0.9f)
        }
    }

    @Test fun wordsSaidWithPausesAllCount() = runTest {
        val seen = mutableListOf<Set<Int>>()
        val got = Script(listOf("फूल", "दाल", "कुर्सी")).hearWords(10_000, { t }, { it.containsAll(setOf(0, 5, 7)) }) { seen += it }
        assertEquals(setOf(0, 5, 7), got)
        assertEquals(listOf(setOf(0), setOf(0, 5), setOf(0, 5, 7)), seen)
        assertEquals(6_000, t)  // moved on as soon as all were heard
    }

    @Test fun stopsWhenTheTimeIsUp() = runTest {
        val s = Script(List(50) { "फूल" })
        assertEquals(setOf(0), s.hearWords(10_000, { t }, { false }))
        assertTrue(t in 9_000..10_000)
    }

    @Test fun noMicMeansTapsOnlyWithoutSpinning() = runTest {
        var calls = 0
        val none = object : Asr { override suspend fun listen(grammar: List<String>, timeoutMs: Long): AsrResult { calls++; return AsrResult(null, 0f) } }
        assertEquals(emptySet<Int>(), none.hearWords(10_000, { t }, { false }))
        assertEquals(1, calls)
    }

    @Test fun dontKnowWordsAreNotAnswers() = runTest {
        assertEquals(emptySet<Int>(), Script(listOf("मुझे याद नहीं")).hearWords(8_000, { t }, { false }))
    }

    @Test fun doubleTapAnswersOnce() {
        var now = 0L
        val g = TapGuard(600) { now }
        assertFalse(g.allow())           // the question has only just appeared
        now = 700; assertTrue(g.allow())
        now = 850; assertFalse(g.allow())  // second half of a double tap
        now = 1_250; assertFalse(g.allow())
        now = 1_300; assertTrue(g.allow())
        g.touch(); now = 1_500; assertFalse(g.allow())  // answered by voice, then tapped
    }
}
