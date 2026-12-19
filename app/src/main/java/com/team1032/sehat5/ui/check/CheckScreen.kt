package com.team1032.sehat5.ui.check

import android.view.WindowManager
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.team1032.sehat5.R
import com.team1032.sehat5.check.CheckViewModel
import com.team1032.sehat5.check.RunPhase
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.components.ignoreTouchesAtFirst
import com.team1032.sehat5.ui.theme.Brand
import com.team1032.sehat5.ui.theme.LocalSpeaker

private val stepTitles = mapOf(
    "room" to R.string.step_room, "memory_learn" to R.string.step_memory_learn,
    "chair_rise" to R.string.step_chair_rise, "hearing" to R.string.step_hearing,
    "mood" to R.string.step_mood, "vitality" to R.string.step_vitality, "vision" to R.string.step_vision,
    "memory_recall" to R.string.step_memory_recall, "grip" to R.string.step_grip,
)

/** Steps where the app talking over the mic or the earphones would spoil the measurement. */
private val NO_REPLAY = setOf("room", "hearing")

@Composable
fun CheckScreen(vm: CheckViewModel, onExit: () -> Unit, onDone: () -> Unit) {
    val r by vm.run.collectAsState()
    KeepScreenOn()
    PauseWhenBackgrounded(onStop = vm::pause)
    val speaker = LocalSpeaker.current
    var attempt by remember { mutableIntStateOf(0) }  // bumps on resume so the step restarts cleanly

    when (r.phase) {
        RunPhase.PRECHECK -> {
            val title = stringResource(R.string.precheck_title)
            val body = stringResource(if (r.lowBattery) R.string.precheck_low_battery else R.string.precheck_body)
            val mic = stringResource(R.string.precheck_mic)
            // Ask for the mic when it's first needed; the check starts whatever the answer (taps always work).
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start() }
            val ctx = LocalContext.current
            ElderScreen(
                title = title, speak = "$title. $body $mic", onBack = onExit,
                primary = stringResource(R.string.precheck_start) to {
                    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.start()
                    else ask.launch(Manifest.permission.RECORD_AUDIO)
                },
            ) {
                Para(body)
                Para(mic)
                // A phone without a Hindi voice would run the whole check in silence (captions only).
                val hindi by (speaker?.hindiVoice ?: kotlinx.coroutines.flow.MutableStateFlow(true)).collectAsState()
                if (hindi == false && !androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("en")) {
                    NoVoiceNote()
                }
            }
        }
        RunPhase.RUNNING -> {
            BackHandler { vm.stopPressed() }  // system back acts like STOP: recorded, never lost
            val test = vm.tests.getValue(r.step.id)
            // "Hear again" replays the last spoken line. Not in the room check (it measures the room's noise)
            // or the hearing test (its audio must stay clean).
            val repeat: (() -> Unit)? = if (r.step.id in NO_REPLAY) null else ({ speaker?.repeatLast() })
            StepFrame(index = r.index, attempt = attempt, total = r.total, title = stringResource(stepTitles.getValue(r.step.id)), onStop = {
                speaker?.stop(); vm.stopPressed()
            }, onRepeat = repeat) {
                key(r.index, attempt) {
                    val stepId = remember { r.step.id }
                    LaunchedEffect(Unit) { vm.stepStarted() }
                    test.Run(vm.thePerson, vm.perf, { vm.onResult(stepId, it) }, { vm.onAbort(stepId, it) })
                }
            }
        }
        RunPhase.STOPPED -> {
            val title = stringResource(R.string.stopped_title)
            val body = stringResource(R.string.stopped_body)
            BackHandler { vm.endNow() }  // leaving here still closes the check, so what was done gets scored
            val end = stringResource(R.string.stopped_end) to vm::endNow
            ElderScreen(
                title = title, speak = "$title. $body",
                primary = if (r.isLast) end else stringResource(R.string.stopped_continue) to vm::continueAfterStop,
                secondary = if (r.isLast) null else end,
            ) { Para(body) }
        }
        RunPhase.PAUSED -> {
            val title = stringResource(R.string.paused_title)
            val body = stringResource(R.string.paused_body)
            BackHandler { vm.stopPressed() }
            ElderScreen(
                title = title, speak = "$title. $body",
                primary = stringResource(R.string.paused_resume) to { attempt++; vm.resume() },
            ) { Para(body) }
        }
        RunPhase.SAVING -> {
            BackHandler { }  // a moment only; leaving now would lose the end of the check
            ElderScreen(title = stringResource(R.string.saving), speak = null) {}
        }
        RunPhase.DONE -> {
            BackHandler(onBack = onDone)
            val title = stringResource(R.string.check_saved_title)
            val body = stringResource(R.string.check_saved_body)
            val ctx = LocalContext.current
            // The weekly reminder needs notifications (Android 13+). Ask here, right after a check, when it makes sense.
            var canNotify by remember {
                androidx.compose.runtime.mutableStateOf(
                    android.os.Build.VERSION.SDK_INT < 33 ||
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                )
            }
            val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it }
            ElderScreen(
                title = title, speak = "$title. $body",
                primary = stringResource(R.string.done) to onDone,
            ) {
                Para(body)
                if (vm.weeklyReminder && !canNotify) {
                    com.team1032.sehat5.ui.components.BigButton(stringResource(R.string.check_remind_weekly), {
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }, outlined = true)
                }
                Para(stringResource(R.string.screening_disclaimer))
            }
        }
    }
}

/** Progress, step name and the always-visible STOP for the helper (rule 3). */
@Composable
private fun StepFrame(index: Int, attempt: Int, total: Int, title: String, onStop: () -> Unit, onRepeat: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.step_progress, index + 1, total), style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { (index + 1f) / total },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 10.dp),
                        color = Brand.Steel,
                        trackColor = Brand.GlacierDeep,
                    )
                }
                Button(
                    onClick = onStop,
                    modifier = Modifier.heightIn(min = 72.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Attention),
                ) { Text(stringResource(R.string.stop), style = MaterialTheme.typography.titleLarge) }
            }
            // Each step starts at the top, and the second half of a double tap never answers the new step.
            val scroll = key(index, attempt) { rememberScrollState() }
            Column(
                Modifier.weight(1f).ignoreTouchesAtFirst(index, attempt).verticalScroll(scroll).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
                if (onRepeat != null) {
                    androidx.compose.material3.OutlinedButton(onRepeat, Modifier.heightIn(min = 64.dp), shape = RoundedCornerShape(20.dp)) {
                        Text(stringResource(R.string.hear_again), style = MaterialTheme.typography.titleMedium)
                    }
                }
                content()
            }
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(Unit) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

/** A call or switching apps sends the activity to ON_STOP; the current step restarts on resume. */
@Composable
private fun PauseWhenBackgrounded(onStop: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) onStop() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}

/** Shown before the check when the phone has no Hindi text-to-speech voice. */
@Composable
private fun NoVoiceNote() {
    val ctx = LocalContext.current
    Surface(color = Brand.Lemon, contentColor = Brand.Navy, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.no_hindi_voice), style = MaterialTheme.typography.bodyLarge)
            com.team1032.sehat5.ui.components.BigButton(stringResource(R.string.no_hindi_voice_fix), {
                runCatching { ctx.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS")) }
            }, outlined = true)
        }
    }
}
