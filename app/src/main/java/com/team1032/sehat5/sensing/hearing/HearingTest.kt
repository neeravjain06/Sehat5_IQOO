package com.team1032.sehat5.sensing.hearing

import android.media.AudioManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.sensing.room.RoomNoise
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.Card
import com.team1032.sehat5.ui.components.ElderCard
import com.team1032.sehat5.ui.components.ElderRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

/**
 * Step 4, digits in noise (PRD §5.3). Hearing is a trend against the person's own baseline, never a grade,
 * so whoFlag is null. Speaker mode (no earphones) runs with quality 0.5; a noisy room lowers it too.
 */
class HearingTest(private val now: () -> Long = System::currentTimeMillis) : MeasurementTest {
    override val id = "hearing"

    private enum class Phase { INTRO, RUN, DONE, FAILED }

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        val ctx = LocalContext.current
        val speaker = LocalSpeaker.current
        val scope = rememberCoroutineScope()
        val words = stringArrayResource(R.array.din_digit_words).toList()
        var phase by remember { mutableStateOf(Phase.INTRO) }
        var bank by remember { mutableStateOf<DigitBank?>(null) }
        val stair = remember { DinStaircase() }
        val rnd = remember { Random(now()) }
        var noise by remember { mutableStateOf(FloatArray(0)) }
        var current by remember { mutableStateOf(emptyList<Int>()) }
        var entered by remember { mutableStateOf(emptyList<Int>()) }
        var playing by remember { mutableStateOf(false) }
        var replayed by remember { mutableStateOf(false) }
        var triplet by remember { mutableIntStateOf(0) }
        var earphones by remember { mutableStateOf(hasEarphones(ctx)) }
        var mix by remember { mutableStateOf(FloatArray(0)) }
        var job by remember { mutableStateOf<Job?>(null) }

        LaunchedEffect(Unit) {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            val locale = if (tag.startsWith("en")) Locale("en", "IN") else Locale("hi", "IN")
            bank = runCatching { loadDigits(ctx, locale, words) }.getOrNull()
            if (bank == null) phase = Phase.FAILED
            else noise = Din.speechShapedNoise(bank!!.digits.values.toList(), bank!!.rate * 6, rnd)
        }

        // Lock the media volume for the test and always put it back, even on STOP or pause.
        val running = phase == Phase.RUN
        DisposableEffect(running) {
            val am = ctx.getSystemService(AudioManager::class.java)
            val before = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (running) am.setStreamVolume(AudioManager.STREAM_MUSIC, (am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * VOLUME).toInt(), 0)
            onDispose { if (running) am.setStreamVolume(AudioManager.STREAM_MUSIC, before, 0) }
        }

        fun playCurrent() {
            val b = bank ?: return
            job?.cancel()
            job = scope.launch { playing = true; try { play(mix, b.rate) } finally { playing = false } }
        }
        fun nextTriplet() {
            val b = bank ?: return
            current = Din.triplet(rnd)
            entered = emptyList(); replayed = false
            mix = Din.mix(current.map { b.digits.getValue(it) }, noise, stair.snr, b.rate, rnd)
            playCurrent()
        }
        fun finish() {
            val srt = stair.srt()!!
            val quality = (if (earphones) 1f else 0.5f) * (if (RoomNoise.penalised) 0.7f else 1f)
            perf.mark("hearing", mapOf("srt" to srt, "earphones" to (if (earphones) 1 else 0)))
            val raw = "{\"earphones\":$earphones,\"roomDbfs\":${RoomNoise.lastDbfs},\"digits\":\"tts\",\"snrs\":${stair.snrs}}"
            onResult(listOf(Measurement(person.id, 0, Capacity.HEARING, Metrics.DIN_SRT_DB, srt, "dB", whoFlag = null,
                quality = quality, takenAt = now(), rawJson = raw)))
        }

        when (phase) {
            Phase.INTRO -> {
                val intro = stringResource(R.string.din_intro)
                val ear = stringResource(if (earphones) R.string.din_earphones_yes else R.string.din_earphones_no)
                // Speak only once the digits are rendered: the TTS engine is shared, and speaking the intro while
                // rendering made the digits queue behind it and time out (phone run 1).
                val ready = bank != null
                LaunchedEffect(ready, earphones) { if (ready) speaker?.say("$intro $ear") }
                Text(intro, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                ElderCard { ElderRow(ear, divider = false, bold = true) }
                if (!earphones) BigButton(stringResource(R.string.din_check_again), { earphones = hasEarphones(ctx) }, outlined = true)
                when {
                    bank == null -> Para(stringResource(R.string.din_preparing))
                    else -> BigButton(stringResource(R.string.din_start), { speaker?.stop(); phase = Phase.RUN; nextTriplet() })
                }
            }
            Phase.RUN -> {
                Text(stringResource(R.string.din_progress, triplet + 1, Din.TRIPLETS), style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                Text(stringResource(if (playing) R.string.din_listen else R.string.din_tap), style = MaterialTheme.typography.bodyLarge)
                AnswerSlots(entered)
                // No auto-submit on the third digit: a wrong tap can be erased, then Done sends the answer.
                Keypad(enabled = !playing && entered.size < 3) { d -> entered = entered + d }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigButton(stringResource(R.string.din_erase), { entered = entered.dropLast(1) }, Modifier.weight(1f),
                        outlined = true, enabled = entered.isNotEmpty() && !playing, leading = { com.team1032.sehat5.ui.components.EraseIcon() })
                    BigButton(stringResource(R.string.din_ok), {
                        stair.answer(entered == current)
                        triplet++
                        if (stair.done) { phase = Phase.DONE; finish() } else nextTriplet()
                    }, Modifier.weight(1f), enabled = entered.size == 3 && !playing)
                }
                BigButton(stringResource(R.string.din_replay), { replayed = true; entered = emptyList(); playCurrent() },
                    outlined = true, enabled = !replayed && !playing)
            }
            Phase.DONE -> Para(stringResource(R.string.din_done))
            Phase.FAILED -> {
                val msg = stringResource(R.string.din_no_voice)
                LaunchedEffect(Unit) { speaker?.say(msg) }
                Para(msg)
                BigButton(stringResource(R.string.next), {
                    onResult(listOf(Measurement(person.id, 0, Capacity.HEARING, Metrics.DIN_SRT_DB, 0.0, "dB", null, 0f,
                        notDone = true, notDoneReason = NotDoneReasons.SKIP, takenAt = now())))
                })
            }
        }
    }

    private companion object {
        /** Fixed media volume during the test, as a fraction of max (TECH_STACK §7.2). Tune on the phone. */
        const val VOLUME = 0.6
    }
}

/** The three answer boxes; the next one to fill has a dark outline. Read out as "7, blank, blank". */
@Composable
private fun AnswerSlots(entered: List<Int>) {
    val c = Sehat.colors
    val desc = (0 until 3).joinToString(", ") { entered.getOrNull(it)?.toString() ?: "–" }
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = desc }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        (0 until 3).forEach { i ->
            val next = i == entered.size
            Box(
                Modifier.weight(1f).heightIn(min = 80.dp).background(c.surface, Card)
                    .border(2.dp, if (next || i < entered.size) c.heading else c.outline, Card),
                contentAlignment = Alignment.Center,
            ) { Text(entered.getOrNull(i)?.toString() ?: "", style = MaterialTheme.typography.displayLarge, color = c.heading) }
        }
    }
}

/** 3×3 keypad, digits 1..9, big targets. */
@Composable
private fun Keypad(enabled: Boolean, onDigit: (Int) -> Unit) {
    val c = Sehat.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Din.DIGITS.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { d ->
                    Surface(
                        onClick = { onDigit(d) }, enabled = enabled,
                        modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                        shape = Card,
                        color = if (enabled) c.surface else c.chip,
                        contentColor = if (enabled) c.heading else c.muted,
                        border = BorderStroke(2.dp, c.outline),
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(d.toString(), style = MaterialTheme.typography.headlineLarge) }
                    }
                }
            }
        }
    }
}
