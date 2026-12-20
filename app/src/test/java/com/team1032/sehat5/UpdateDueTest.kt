package com.team1032.sehat5

import com.team1032.sehat5.link.updateUnsent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDueTest {
    @Test fun notLinkedNeverAsks() {
        assertFalse(updateUnsent(lastCheckAt = 1_000, lastSentAt = null, linked = false))
        assertFalse(updateUnsent(lastCheckAt = 2_000, lastSentAt = 1_000, linked = false))
    }

    @Test fun noCheckYetNothingToSend() {
        assertFalse(updateUnsent(lastCheckAt = null, lastSentAt = null, linked = true))
        assertFalse(updateUnsent(lastCheckAt = null, lastSentAt = 1_000, linked = true))
    }

    @Test fun neverSentAsks() = assertTrue(updateUnsent(lastCheckAt = 1_000, lastSentAt = null, linked = true))

    @Test fun checkAfterLastSendAsks() = assertTrue(updateUnsent(lastCheckAt = 2_000, lastSentAt = 1_000, linked = true))

    @Test fun sentAfterCheckDoesNotAsk() {
        assertFalse(updateUnsent(lastCheckAt = 1_000, lastSentAt = 2_000, linked = true))
        assertFalse(updateUnsent(lastCheckAt = 1_000, lastSentAt = 1_000, linked = true))
    }
}
