package com.team1032.sehat5.sensing.pose

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ChoiceTile
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker

/**
 * Step 3, chair rise (PRD §5.2): safety gate, then camera (pose + SitToStandDetector), with helper-tap as the
 * fallback. STOP is drawn by the orchestrator. A "no" at the gate is NOT_DONE (safety), never a flag.
 */
class ChairRiseTest(private val now: () -> Long = System::currentTimeMillis) : MeasurementTest {
    override val id = "chair_rise"

    private enum class Phase { GATE, CAMERA, TAP, RESULT }

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        var phase by remember { mutableStateOf(Phase.GATE) }
        var out by remember { mutableStateOf(emptyList<Measurement>()) }
        var msg by remember { mutableIntStateOf(R.string.cr_done) }
        fun finish(r: StsResult, quality: Float) {
            out = r.toMeasurements(person, now(), quality)
            msg = when { r.trackingLost -> R.string.cr_tracking_lost; r.completed -> R.string.cr_done; else -> R.string.cr_not_completed }
            phase = Phase.RESULT
        }
        when (phase) {
            Phase.GATE -> SafetyGate(
                onGo = { phase = Phase.CAMERA },
                onNo = { out = listOf(notDone(person, now(), NotDoneReasons.SAFETY)); msg = R.string.cr_gate_no; phase = Phase.RESULT },
            )
            Phase.CAMERA -> CameraRun(perf, onTap = { phase = Phase.TAP }, onDone = { finish(it, 1f) })
            Phase.TAP -> TapRun(perf, onDone = { finish(it, 0.5f) })
            Phase.RESULT -> {
                val text = stringResource(msg)
                val speaker = LocalSpeaker.current
                LaunchedEffect(text) { speaker?.say(text) }
                Para(text)
                BigButton(stringResource(R.string.next), { onResult(out) })
            }
        }
    }
}

private val REQUIRED = setOf(0, 1)

/** Spoken checklist: chair and floor ticked and a "yes" before the physical test starts (rule 3). */
@Composable
private fun SafetyGate(onGo: () -> Unit, onNo: () -> Unit) {
    val items = listOf(stringResource(R.string.cr_gate_chair), stringResource(R.string.cr_gate_floor), stringResource(R.string.cr_gate_helper))
    val question = stringResource(R.string.cr_gate_question)
    val intro = stringResource(R.string.cr_gate_intro)
    val speaker = LocalSpeaker.current
    LaunchedEffect(Unit) { speaker?.say((listOf(intro) + items + question).joinToString(". ")) }
    var ticked by remember { mutableStateOf(setOf<Int>()) }
    var canStand by remember { mutableStateOf<Boolean?>(null) }
    // The intro is spoken, not shown: on a 6.4" screen with the demo banner the yes/no fell below the fold.
    com.team1032.sehat5.ui.components.ElderCard {
        items.forEachIndexed { i, s ->
            com.team1032.sehat5.ui.components.CheckRow(s, i in ticked, divider = i > 0) { on -> ticked = if (on) ticked + i else ticked - i }
        }
    }
    Text(question, style = MaterialTheme.typography.titleLarge, color = com.team1032.sehat5.ui.theme.Sehat.colors.heading)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ChoiceTile(stringResource(R.string.yes), canStand == true, { canStand = true }, modifier = Modifier.weight(1f))
        ChoiceTile(stringResource(R.string.no), canStand == false, { canStand = false; onNo() }, modifier = Modifier.weight(1f))
    }
    // Chair and floor are required; a helper beside them is recommended, not required (many elders live alone).
    BigButton(stringResource(R.string.next), onGo, enabled = ticked.containsAll(REQUIRED) && canStand == true)
}

/** Holder for state touched on the camera thread; recreated when the camera is switched. */
private class CamRun(val det: SitToStandDetector, val rec: FixtureRecorder, val t0: Long) {
    @Volatile var startAt = -1L
    var started = false
    var frames = 0
    var windowStart = 0L
    var inferSum = 0L
    var windows = 0
}

@Composable
private fun CameraRun(perf: PerfSink, onTap: () -> Unit, onDone: (StsResult) -> Unit) {
    val ctx = LocalContext.current
    val speaker = LocalSpeaker.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; denied = !it }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    if (!granted) {
        if (denied) {
            Para(stringResource(R.string.cr_no_camera))
            BigButton(stringResource(R.string.cr_tap_mode), onTap)
        }
        return
    }

    var front by remember { mutableStateOf(true) }
    var calibrated by remember(front) { mutableStateOf(false) }
    var started by remember(front) { mutableStateOf(false) }
    var rises by remember(front) { mutableIntStateOf(0) }
    var paused by remember(front) { mutableStateOf(false) }
    var offerTap by remember { mutableStateOf(false) }
    val run = remember(front) { CamRun(SitToStandDetector(), FixtureRecorder(ctx), SystemClock.elapsedRealtime()) }
    val main = remember { ContextCompat.getMainExecutor(ctx) }

    val instruction = stringResource(R.string.cr_instruction)
    val startWord = stringResource(R.string.cr_start_word)
    LaunchedEffect(calibrated) {
        if (!calibrated) return@LaunchedEffect
        speaker?.sayAndWait(instruction)
        speaker?.say(startWord)
        run.startAt = SystemClock.elapsedRealtime()  // same clock as the frame timestamps
        started = true
    }

    PoseCamera(
        front = front,
        modifier = Modifier.fillMaxWidth().height(420.dp),
        onFrame = { f, inferMs ->  // camera thread
            run.rec.add(f)
            if (run.windowStart == 0L) run.windowStart = f.tMs
            run.frames++; run.inferSum += inferMs
            if (run.frames == 15) {
                val fps = 15_000.0 / (f.tMs - run.windowStart).coerceAtLeast(1)
                perf.mark("chair_rise", mapOf("fps" to fps, "inferMs" to run.inferSum / 15.0))
                // The first window includes model start-up (GPU init), so it would always look slow.
                if (run.windows++ > 0 && fps < 8 && !run.started) main.execute { offerTap = true }
                run.frames = 0; run.inferSum = 0; run.windowStart = f.tMs
            }
            if (!run.det.calibrated && f.tMs - run.t0 > 20_000) main.execute { offerTap = true }
            if (!run.started && run.startAt > 0 && run.det.calibrated) { run.det.start(run.startAt); run.started = true }
            when (val e = run.det.onFrame(f)) {
                StsEvent.Calibrated -> main.execute { calibrated = true }
                is StsEvent.Rise -> main.execute { rises = e.count; speaker?.say(e.count.toString()) }
                StsEvent.TrackingPaused -> main.execute { paused = true }
                StsEvent.TrackingResumed -> main.execute { paused = false }
                is StsEvent.Finished -> {
                    run.rec.save(if (run.started) run.startAt else null, e.result)
                    main.execute { onDone(e.result) }
                }
                null -> Unit
            }
        },
        onError = { offerTap = true },
    )

    val status = stringResource(
        when {
            paused -> R.string.cr_step_back
            started -> R.string.cr_counting
            calibrated -> R.string.cr_get_ready
            else -> R.string.cr_place
        },
    )
    // Only "sit in the frame" and "step back" are spoken here: once calibrated, the instruction above owns the
    // voice, and a second say() would cut it off and fire "start" before the person heard what to do.
    LaunchedEffect(status) { if (paused || !calibrated) speaker?.say(status) }
    if (started) Text(stringResource(R.string.cr_count, rises), style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Para(status)
    if (!started) BigButton(stringResource(R.string.cr_switch_camera), { front = !front }, outlined = true)
    if (offerTap && !started) {
        Para(stringResource(R.string.cr_tap_offer))
        BigButton(stringResource(R.string.cr_tap_mode), onTap, outlined = true)
    }
}

/** Helper taps once per full stand. Timing starts at the spoken "start", as with the camera. */
@Composable
private fun TapRun(perf: PerfSink, onDone: (StsResult) -> Unit) {
    val speaker = LocalSpeaker.current
    var tap by remember { mutableStateOf<HelperTap?>(null) }
    var taps by remember { mutableIntStateOf(0) }
    val body = stringResource(R.string.cr_tap_body)
    val instruction = stringResource(R.string.cr_instruction)
    val startWord = stringResource(R.string.cr_start_word)
    LaunchedEffect(Unit) {
        perf.mark("chair_rise", mapOf("tapMode" to 1))
        speaker?.sayAndWait("$body $instruction")
        speaker?.say(startWord)
        tap = HelperTap(SystemClock.elapsedRealtime())
    }
    Text(body, style = MaterialTheme.typography.bodyLarge, color = com.team1032.sehat5.ui.theme.Sehat.colors.muted)
    Text(stringResource(R.string.cr_count, taps), style = MaterialTheme.typography.displayLarge, color = com.team1032.sehat5.ui.theme.Sehat.colors.heading)
    BigButton(stringResource(R.string.cr_tap_button), {
        val h = tap ?: return@BigButton
        val r = h.tap(SystemClock.elapsedRealtime())
        taps = h.taps
        r?.let(onDone)
    }, modifier = Modifier.height(200.dp), enabled = tap != null, shape = com.team1032.sehat5.ui.components.Card)
    BigButton(stringResource(R.string.cr_tap_cannot), { onDone((tap ?: HelperTap(0)).couldNotFinish()) }, outlined = true)
}
