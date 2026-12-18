package com.team1032.sehat5

import com.team1032.sehat5.core.voice.VoiceQuality
import com.team1032.sehat5.steps.questions.WeightSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalityStepTest {
    private val day = 24L * 3600 * 1000

    @Test fun firstEverWeightIsDue() = assertTrue(WeightSchedule.due(null, 100 * day))
    @Test fun notDueWithinAWeek() = assertFalse(WeightSchedule.due(10 * day, 16 * day))
    @Test fun dueAfterAWeek() = assertTrue(WeightSchedule.due(10 * day, 17 * day))

    @Test fun startsFromLastThenProfile() {
        assertEquals(61.5, WeightSchedule.start(61.5, 58.0), 0.0)
        assertEquals(58.0, WeightSchedule.start(null, 58.0), 0.0)
        assertEquals(55.0, WeightSchedule.start(null, null), 0.0)
    }

    @Test fun stepsInHalfKilosWithinLimits() {
        assertEquals(58.5, WeightSchedule.step(58.0, 0.5), 0.0)
        assertEquals(57.0, WeightSchedule.step(58.0, -1.0), 0.0)
        assertEquals(WeightSchedule.MIN_KG, WeightSchedule.step(25.0, -1.0), 0.0)
    }

    @Test fun noisyRoomOnlyLowersVoiceAnswers() {
        assertEquals(1f, VoiceQuality.of(usedVoice = false, noisyRoom = true))
        assertEquals(1f, VoiceQuality.of(usedVoice = true, noisyRoom = false))
        assertEquals(0.6f, VoiceQuality.of(usedVoice = true, noisyRoom = true))
        assertTrue(VoiceQuality.NOISY_VOICE >= 0.5f)  // still a valid check for scoring
    }
}
