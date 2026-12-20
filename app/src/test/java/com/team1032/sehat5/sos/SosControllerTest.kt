package com.team1032.sehat5.sos

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SosControllerTest {
    private val raju = SosContact("Raju", "+919876543210")
    private val meena = SosContact("Meena", "9000000001")

    private class FakePhone(
        override val telephony: Boolean = true, override var canSms: Boolean = true, override val canCall: Boolean = true,
        val callWorks: Boolean = true, override val airplaneMode: Boolean = false, val clock: () -> Long = { 0 }, var answer: suspend (String) -> Boolean = { true },
    ) : SosPhone {
        val texts = mutableListOf<String>(); val calls = mutableListOf<String>(); val dials = mutableListOf<String>()
        var calledAt = -1L
        override suspend fun sms(phone: String, text: String): Boolean { texts += phone; return answer(phone) }
        override fun call(phone: String): Boolean { calls += phone; calledAt = clock(); return callWorks }
        override fun dial(phone: String): Boolean { dials += phone; return true }
    }

    private val logged = mutableListOf<String>()
    private fun TestScope.sos(p: SosPhone, front: Boolean = true) =
        SosController(backgroundScope, p, log = { _, _, t -> logged += t }, now = { 42 }).apply { onScreen = front }
    private fun SosController.go(demo: Boolean = false, to: List<SosContact> = listOf(raju, meena)) = start(1, demo, to) { "help $it" }

    @Test fun doingNothingTextsEveryoneAndCallsTheFirst() = runTest {
        val p = FakePhone(); val c = sos(p)
        assertTrue(c.go())
        advanceTimeBy(4_999); runCurrent()
        assertEquals(SosPhase.COUNTDOWN, c.run.value.phase); assertEquals(1, c.run.value.secondsLeft)
        assertTrue(p.texts.isEmpty() && p.calls.isEmpty())
        advanceTimeBy(2); runCurrent()
        assertEquals(listOf(raju.phone, meena.phone), p.texts); assertEquals(listOf(raju.phone), p.calls)
        assertEquals(SosPhase.DONE, c.run.value.phase); assertEquals(CallState.PLACED, c.run.value.call)
        assertTrue(c.run.value.rows.all { it.sms == SmsState.SENT }); assertEquals(listOf("help 42"), logged)
    }

    @Test fun cancelAtEverySecondSendsNothing() = runTest {
        for (s in 0..4) {
            val p = FakePhone(); val c = sos(p)
            c.go(); advanceTimeBy(s * 1_000L + 500); runCurrent()
            assertTrue(c.cancel())
            advanceTimeBy(60_000); runCurrent()
            assertTrue("second $s", p.texts.isEmpty() && p.calls.isEmpty() && p.dials.isEmpty())
            assertEquals(SosPhase.IDLE, c.run.value.phase)
        }
        assertTrue(logged.isEmpty())
    }

    @Test fun cancelIsTooLateOnceSending() = runTest {
        val p = FakePhone(answer = { awaitCancellation() }); val c = sos(p)
        c.go(); advanceTimeBy(5_100); runCurrent()
        assertEquals(SosPhase.SENDING, c.run.value.phase); assertFalse(c.cancel())
    }

    @Test fun demoNeverTouchesThePhone() = runTest {
        val p = FakePhone(); val c = sos(p)
        c.go(demo = true); advanceTimeBy(60_000); runCurrent(); c.resend(); advanceTimeBy(60_000); runCurrent()
        assertTrue(p.texts.isEmpty() && p.calls.isEmpty() && p.dials.isEmpty() && logged.isEmpty())
        assertEquals(SosPhase.DONE, c.run.value.phase); assertTrue(c.run.value.demo)
    }

    @Test fun doubleTapSendsOnce() = runTest {
        val p = FakePhone(); val c = sos(p)
        assertTrue(c.go()); assertFalse(c.go())
        advanceTimeBy(20_000); runCurrent()
        assertEquals(2, p.texts.size); assertEquals(1, p.calls.size)
    }

    @Test fun slowNetworkDoesNotHoldUpTheCallAndIsReportedLater() = runTest {
        val p = FakePhone(clock = { currentTime }, answer = { if (it == raju.phone) { delay(10_000); true } else false }); val c = sos(p)
        c.go(); advanceTimeBy(8_100); runCurrent()
        assertEquals(8_000, p.calledAt)  // 5 s countdown + 3 s head start
        assertEquals(listOf(SmsState.WAITING, SmsState.FAILED), c.run.value.rows.map { it.sms })
        advanceTimeBy(10_000); runCurrent()
        assertEquals(listOf(SmsState.SENT, SmsState.FAILED), c.run.value.rows.map { it.sms })
    }

    @Test fun aTextNeverConfirmedCountsAsFailed() = runTest {
        val c = sos(FakePhone(answer = { awaitCancellation() }))
        c.go(); advanceTimeBy(70_000); runCurrent()
        assertTrue(c.run.value.rows.all { it.sms == SmsState.FAILED }); assertEquals(CallState.PLACED, c.run.value.call)
    }

    @Test fun aCrashWhileTextingStillCalls() = runTest {
        val p = FakePhone(answer = { error("radio") }); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent()
        assertEquals(listOf(raju.phone), p.calls); assertTrue(c.run.value.rows.all { it.sms == SmsState.FAILED })
    }

    @Test fun inTheBackgroundItTextsButDoesNotCall() = runTest {
        val p = FakePhone(); val c = sos(p, front = false)
        c.go(); advanceTimeBy(6_000); runCurrent()
        assertEquals(2, p.texts.size); assertTrue(p.calls.isEmpty() && p.dials.isEmpty()); assertEquals(CallState.FAILED, c.run.value.call)
    }

    @Test fun refusedPermissionsOpenTheDialer() = runTest {
        val p = FakePhone(canSms = false, canCall = false); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent()
        assertTrue(p.texts.isEmpty() && p.calls.isEmpty()); assertEquals(listOf(raju.phone), p.dials)
        assertEquals(CallState.DIALER, c.run.value.call); assertTrue(c.run.value.rows.all { it.sms == SmsState.NOT_TRIED })
        assertTrue("nothing went out, so nothing is recorded", logged.isEmpty())
    }

    @Test fun airplaneModeIsNeverReportedAsACall() = runTest {
        val p = FakePhone(airplaneMode = true, answer = { false }); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent()
        assertEquals(CallState.FAILED, c.run.value.call); assertTrue(c.run.value.rows.all { it.sms == SmsState.FAILED })
    }

    @Test fun aCallThatWontStartOpensTheDialer() = runTest {
        val p = FakePhone(callWorks = false); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent()
        assertEquals(listOf(raju.phone), p.dials); assertEquals(CallState.DIALER, c.run.value.call)
    }

    @Test fun sendAgainOnlyTextsThoseWhoMissedIt() = runTest {
        val p = FakePhone(answer = { it == raju.phone }); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent()
        p.texts.clear(); p.answer = { true }
        c.resend(); runCurrent()
        assertEquals(listOf(meena.phone), p.texts); assertTrue(c.run.value.rows.all { it.sms == SmsState.SENT }); assertEquals(1, p.calls.size)
    }

    @Test fun canStartAgainAfterClosing() = runTest {
        val p = FakePhone(); val c = sos(p)
        c.go(); advanceTimeBy(6_000); runCurrent(); c.close()
        assertEquals(SosPhase.IDLE, c.run.value.phase); assertTrue(c.go()); advanceTimeBy(6_000); runCurrent()
        assertEquals(2, p.calls.size)
    }

    @Test fun nobodyToContact() = runTest { assertFalse(sos(FakePhone()).go(to = emptyList())) }
}
