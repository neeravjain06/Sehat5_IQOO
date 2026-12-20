package com.team1032.sehat5.sos

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class SosPhase { IDLE, COUNTDOWN, SENDING, DONE }

/** NOT_TRIED: Sehat5 may not text by itself here, so the screen offers the SMS app. SENT: the network took it, not "read". */
enum class SmsState { NOT_TRIED, WAITING, SENT, FAILED }

/** PLACED: a call was started. Sehat5 cannot see whether anyone answered. */
enum class CallState { NONE, PLACED, DIALER, FAILED }

data class SosRow(val contact: SosContact, val sms: SmsState)

data class SosRun(
    val id: Int = 0,
    val phase: SosPhase = SosPhase.IDLE,
    val secondsLeft: Int = 0,
    val demo: Boolean = false,
    val rows: List<SosRow> = emptyList(),
    val call: CallState = CallState.NONE,
    val message: String = "",
)

/** The phone, as SOS sees it. Faked in tests, so no test can text or call anyone. */
interface SosPhone {
    val telephony: Boolean
    val canSms: Boolean
    val canCall: Boolean
    val airplaneMode: Boolean
    /** True once the network accepted every part of the text. */
    suspend fun sms(phone: String, text: String): Boolean
    /** Both return false if nothing could be opened. */
    fun call(phone: String): Boolean
    fun dial(phone: String): Boolean
}

/**
 * One SOS from countdown to result. Runs in the app's scope, not the screen's: the call covers the app,
 * and the texts must still go out and be reported when the person comes back.
 */
class SosController(
    private val scope: CoroutineScope,
    private val phone: SosPhone,
    /** Keeps a record for "Export my data". */
    private val log: suspend (personId: Long, at: Long, text: String) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _run = MutableStateFlow(SosRun())
    val run: StateFlow<SosRun> = _run
    private var job: Job? = null

    /** Set by the SOS screen. Android blocks starting a call from the background. */
    @Volatile var onScreen = false

    /** Starts the countdown. Ignored while another SOS is counting down or sending, so a double tap sends once. */
    @Synchronized
    fun start(personId: Long, demo: Boolean, contacts: List<SosContact>, message: (at: Long) -> String): Boolean {
        val before = _run.value
        if (contacts.isEmpty() || before.phase == SosPhase.COUNTDOWN || before.phase == SosPhase.SENDING) return false
        val id = before.id + 1
        _run.value = SosRun(id, SosPhase.COUNTDOWN, SosPlan.COUNTDOWN_S, demo, contacts.map { SosRow(it, SmsState.NOT_TRIED) })
        job = scope.launch {
            for (left in SosPlan.COUNTDOWN_S downTo 1) {
                _run.update { if (it.id == id && it.phase == SosPhase.COUNTDOWN) it.copy(secondsLeft = left) else it }
                delay(1_000)
            }
            val at = now()
            val text = message(at)
            if (!beginSending(id, text)) return@launch
            send(id, personId, demo, contacts, text, at)
        }
        return true
    }

    /** True if it was stopped in time. Once sending has begun there is nothing to cancel. */
    @Synchronized
    fun cancel(): Boolean {
        if (_run.value.phase != SosPhase.COUNTDOWN) return false
        job?.cancel()
        _run.update { SosRun(id = it.id) }
        return true
    }

    /** Leaves the result screen. */
    @Synchronized
    fun close() { if (_run.value.phase == SosPhase.DONE) _run.update { SosRun(id = it.id) } }

    /** Texts everyone whose message has not gone out, without a second call. */
    @Synchronized
    fun resend() {
        val r = _run.value
        if (r.phase != SosPhase.DONE || r.demo || !phone.canSms) return
        r.rows.filter { it.sms == SmsState.FAILED || it.sms == SmsState.NOT_TRIED }.forEach { row -> sendText(r.id, row.contact, r.message) }
    }

    @Synchronized
    private fun beginSending(id: Int, text: String): Boolean {
        val r = _run.value
        if (r.id != id || r.phase != SosPhase.COUNTDOWN) return false
        _run.value = r.copy(phase = SosPhase.SENDING, secondsLeft = 0, message = text)
        return true
    }

    private suspend fun send(id: Int, personId: Long, demo: Boolean, contacts: List<SosContact>, text: String, at: Long) {
        val plan = SosPlan.actions(demo, phone.telephony, phone.canSms, phone.canCall)
        if (plan.sms) {
            val jobs = contacts.map { sendText(id, it, text) }
            withTimeoutOrNull(SMS_HEAD_START_MS) { jobs.joinAll() }  // a slow network must not hold up the call
        }
        val first = contacts.first().phone
        val call = when {
            plan.call == CallWay.NONE -> CallState.NONE
            !onScreen -> CallState.FAILED
            // In airplane mode Android only offers to turn it off: worth showing, but nobody was called.
            plan.call == CallWay.AUTO && phone.call(first) -> if (phone.airplaneMode) CallState.FAILED else CallState.PLACED
            phone.dial(first) -> CallState.DIALER
            else -> CallState.FAILED
        }
        _run.update { if (it.id == id) it.copy(phase = SosPhase.DONE, call = call) else it }
        if (plan.sms || call == CallState.PLACED) try {
            log(personId, at, text)
        } catch (e: CancellationException) { throw e } catch (_: Exception) { }  // the record must never break an SOS
    }

    private fun sendText(id: Int, to: SosContact, text: String): Job {
        mark(id, to, SmsState.WAITING)
        return scope.launch {
            val ok = try {
                withTimeoutOrNull(SMS_GIVE_UP_MS) { phone.sms(to.phone, text) } == true
            } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
            mark(id, to, if (ok) SmsState.SENT else SmsState.FAILED)
        }
    }

    private fun mark(id: Int, to: SosContact, s: SmsState) = _run.update { r ->
        if (r.id != id) r else r.copy(rows = r.rows.map { if (it.contact == to) it.copy(sms = s) else it })
    }

    companion object {
        const val SMS_HEAD_START_MS = 3_000L
        const val SMS_GIVE_UP_MS = 60_000L
    }
}
