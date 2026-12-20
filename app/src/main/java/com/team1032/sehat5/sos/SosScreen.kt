package com.team1032.sehat5.sos

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.components.ignoreTouchesAtFirst
import com.team1032.sehat5.ui.theme.LocalSpeaker
import com.team1032.sehat5.ui.theme.Sehat

/** Opening this screen starts the countdown. Doing nothing sends the SOS; Cancel or back stops it. */
@Composable
fun SosScreen(sos: Sos, person: PersonEntity, onNoContacts: () -> Unit, onClose: () -> Unit) {
    val ctl = sos.controller
    val r by ctl.run.collectAsState()
    // Saved, because Android may close this screen while the call covers it: coming back must show the result
    // (or just leave, if the whole app was closed), never start a second SOS.
    var begun by rememberSaveable { mutableStateOf(false) }
    val resumed = trackOnScreen(ctl)
    KeepAwake()
    LaunchedEffect(Unit) {
        if (begun) { if (ctl.run.value.phase == SosPhase.IDLE) onClose() }
        else if (sos.begin(person)) begun = true
        else onNoContacts()
    }

    // The second half of a double tap on SOS must not land on Cancel and quietly stop a real SOS.
    Box(Modifier.ignoreTouchesAtFirst(r.id, r.phase)) {
        when (r.phase) {
            SosPhase.IDLE -> { if (begun) BackHandler(onBack = onClose) }
            SosPhase.COUNTDOWN -> Countdown(r) { if (ctl.cancel()) onClose() }
            SosPhase.SENDING -> {
                BackHandler { }  // a moment only
                ElderScreen(title = stringResource(R.string.sos_sending), speak = null) {}
            }
            SosPhase.DONE -> Result(sos, r, resumed) { ctl.close(); onClose() }
        }
    }
}

@Composable
private fun Countdown(r: SosRun, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    val ctx = LocalContext.current
    val speaker = LocalSpeaker.current
    val names = r.rows.joinToString(", ") { label(it.contact) }
    val body = stringResource(if (r.demo) R.string.sos_countdown_demo else R.string.sos_countdown_body, names)
    LaunchedEffect(r.secondsLeft) {
        tick(ctx)
        if (r.secondsLeft <= 2) speaker?.say("${r.secondsLeft}")  // the first three seconds belong to "press Cancel"
    }
    ElderScreen(
        title = stringResource(R.string.sos_countdown_title),
        speak = stringResource(R.string.sos_countdown_speak),
        primary = stringResource(R.string.sos_cancel) to onCancel,
    ) {
        Text(
            "${r.secondsLeft}", fontSize = 120.sp, lineHeight = 130.sp, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.displayLarge, color = Sehat.colors.stop, modifier = Modifier.fillMaxWidth(),
        )
        Para(body)
    }
}

@Composable
private fun Result(sos: Sos, r: SosRun, resumed: Boolean, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val title = stringResource(if (r.demo) R.string.sos_done_demo_title else R.string.sos_done_title)
    if (r.demo) {
        val body = stringResource(R.string.sos_done_demo_body)
        ElderScreen(title = title, speak = "$title. $body", primary = stringResource(R.string.done) to onDone) { Para(body) }
        return
    }
    val first = label(r.rows.first().contact)
    val lines = buildList {
        r.rows.forEach { row ->
            when (row.sms) {
                SmsState.SENT -> add(stringResource(R.string.sos_sms_sent, label(row.contact)))
                SmsState.WAITING -> add(stringResource(R.string.sos_sms_waiting, label(row.contact)))
                SmsState.FAILED -> add(stringResource(R.string.sos_sms_failed, label(row.contact)))
                SmsState.NOT_TRIED -> add(stringResource(R.string.sos_sms_not_tried, label(row.contact)))
            }
        }
        when (r.call) {
            CallState.PLACED -> add(stringResource(R.string.sos_call_placed, first))
            CallState.DIALER -> add(stringResource(R.string.sos_call_dialer, first))
            CallState.FAILED, CallState.NONE -> add(stringResource(R.string.sos_call_failed, first))
        }
        if (sos.phone.airplaneMode) add(stringResource(R.string.sos_airplane))
        else if (r.rows.all { it.sms == SmsState.FAILED }) add(stringResource(R.string.sos_no_signal))
    }
    // Silent while the call covers the app; the summary is read when the person comes back.
    ElderScreen(
        title = title, speak = if (resumed) (listOf(title) + lines).joinToString(" ") else null,
        secondary = stringResource(R.string.done) to onDone,
    ) {
        lines.forEach { Para(it) }
        r.rows.forEach { row ->
            BigButton(stringResource(R.string.sos_call_name, label(row.contact)), {
                if (!(sos.phone.canCall && sos.phone.call(row.contact.phone))) sos.phone.dial(row.contact.phone)
            })
        }
        val unsent = r.rows.filter { it.sms == SmsState.FAILED || it.sms == SmsState.NOT_TRIED }
        if (unsent.isNotEmpty()) {
            if (sos.phone.canSms) BigButton(stringResource(R.string.sos_send_again), { sos.controller.resend() }, outlined = true)
            unsent.forEach { row ->
                BigButton(stringResource(R.string.sos_open_sms, label(row.contact)), { sos.phone.openSms(row.contact.phone, r.message) }, outlined = true)
            }
        }
        BigButton(stringResource(R.string.sos_call_112), { sos.phone.dial("112") }, outlined = true)
    }
}

private fun label(c: SosContact) = c.name.ifBlank { c.phone }

/** Heard on the alarm stream, so a phone with its media volume down still warns before it sends. */
private fun tick(ctx: Context) {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 300)
    }
    runCatching { ctx.getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE)) }
}

/** Tells the controller whether a call may start, and returns whether this screen is in front. */
@Composable
private fun trackOnScreen(ctl: SosController): Boolean {
    val owner = LocalLifecycleOwner.current
    var front by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, _ ->
            front = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            ctl.onScreen = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); ctl.onScreen = false }
    }
    return front
}

@Composable
private fun KeepAwake() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
