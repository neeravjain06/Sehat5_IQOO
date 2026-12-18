package com.team1032.sehat5

import com.team1032.sehat5.steps.memory.MemoryScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MemoryScoringTest {
    private val ist = ZoneId.of("Asia/Kolkata")
    // Thursday 17 Dec 2026, 23:30 IST
    private val now = ZonedDateTime.of(2026, 12, 17, 23, 30, 0, 0, ist).toInstant().toEpochMilli()

    @Test fun allThreeWordsNoFlag() { assertEquals(3, MemoryScoring.recall(setOf(0, 1, 2))); assertFalse(MemoryScoring.recallFlag(3)) }
    @Test fun distractorsDontCountOrSubtract() = assertEquals(2, MemoryScoring.recall(setOf(0, 2, 4, 5)))
    @Test fun twoWordsFlags() = assertTrue(MemoryScoring.recallFlag(2))

    @Test fun orientationAllRight() = assertEquals(3, MemoryScoring.orientation(12, 4, "home", now, zone = ist))
    @Test fun wrongWeekdayFlags() {
        val c = MemoryScoring.orientation(12, 5, "home", now, zone = ist)
        assertEquals(2, c)
        assertTrue(MemoryScoring.orientationFlag(c))
    }
    @Test fun timeZoneMatters() {
        // 23:30 IST on Thursday is still Thursday in IST but Thursday 18:00 UTC; just after midnight IST it is Friday.
        val friday = ZonedDateTime.of(2026, 12, 18, 0, 10, 0, 0, ist).toInstant().toEpochMilli()
        assertEquals(5, MemoryScoring.truth(friday, ist).second)
    }
    @Test fun gridIsShuffledButComplete() {
        val g = MemoryScoring.gridOrder(42)
        assertEquals((0..8).toSet(), g.toSet())
        assertFalse(g.take(3).toSet() == setOf(0, 1, 2))
    }
}
