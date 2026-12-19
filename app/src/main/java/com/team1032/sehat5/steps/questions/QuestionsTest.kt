package com.team1032.sehat5.steps.questions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Asr
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.core.voice.Grammars
import com.team1032.sehat5.core.voice.VoiceQuality
import com.team1032.sehat5.sensing.room.RoomNoise
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.components.TapGuard
import com.team1032.sehat5.ui.theme.Brand
import com.team1032.sehat5.ui.theme.LocalSpeaker

/**
 * ICOPE mood and vitality questions (PRD §5.5): two yes/no questions each; a yes to either flags
 * that capacity. Tap answers now; voice हाँ/नहीं (grammar-limited Asr) comes with core/voice.
 * The orchestrator stamps personId and sessionId on the results.
 */
class QuestionsTest(
    override val id: String,
    private val capacity: Capacity,
    private val metric: String,
    private val questions: List<Int>,
    /** Shown after a yes (mood only): support message with Tele-MANAS. */
    private val supportOnYes: Int? = null,
    private val asr: Asr? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : MeasurementTest {

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        var i by remember { mutableIntStateOf(0) }
        val answers = remember { mutableStateListOf<Boolean>() }
        var showSupport by remember { mutableStateOf(false) }
        var byVoice by remember { mutableStateOf(false) }
        val speaker = LocalSpeaker.current
        val taps = remember { TapGuard() }  // a double tap must not answer the next question too

        fun finish() {
            val yes = answers.count { it }
            perf.mark("${id}_done", mapOf("yes" to yes))
            onResult(
                listOf(
                    Measurement(
                        personId = person.id, sessionId = 0, capacity = capacity, metric = metric,
                        value = yes.toDouble(), unit = "yes_count", whoFlag = yes > 0,
                        quality = VoiceQuality.of(byVoice, RoomNoise.penalised), takenAt = now(),
                    ),
                ),
            )
        }

        if (showSupport && supportOnYes != null) {
            val msg = stringResource(supportOnYes)
            LaunchedEffect(msg) { speaker?.say(msg) }
            Surface(color = Brand.Glacier, shape = MaterialTheme.shapes.large) {
                Text(msg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
            }
            BigButton(stringResource(R.string.next), { if (taps.allow()) finish() })
            return
        }

        val q = stringResource(questions[i])
        val retry = stringResource(R.string.voice_retry_yes_no)

        fun answer(value: Boolean) {
            taps.touch()
            answers.add(value)
            if (i < questions.lastIndex) i++
            else if (answers.any { it } && supportOnYes != null) showSupport = true
            else finish()
        }

        // Speak, then listen for हां / नहीं; one reprompt, then taps only (TECH_STACK §7.6).
        // Keyed on the question: a tap moves on and cancels this, which closes the mic.
        LaunchedEffect(i) {
            speaker?.sayAndWait(q)
            if (asr == null) return@LaunchedEffect
            repeat(2) { attempt ->
                if (attempt == 1) speaker?.sayAndWait(retry)
                val heard = Grammars.yesNo(asr.listen(Grammars.YES_NO, LISTEN_MS).text)
                if (heard != null) { byVoice = true; answer(heard); return@LaunchedEffect }
            }
        }
        Para(q)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(true to R.string.yes, false to R.string.no).forEach { (value, label) ->
                BigButton(stringResource(label), { if (taps.allow()) answer(value) }, modifier = Modifier.weight(1f), outlined = !value)
            }
        }
    }

    companion object {
        const val LISTEN_MS = 6000L

        fun mood(asr: Asr? = null) = QuestionsTest(
            id = "mood", capacity = Capacity.MOOD, metric = Metrics.MOOD_YES,
            questions = listOf(R.string.q_mood_down, R.string.q_mood_interest),
            supportOnYes = R.string.q_mood_support,
            asr = asr,
        )

        /** ICOPE Step 1 vision question, worded without naming any condition (rule 4). */
        fun vision(asr: Asr? = null) = QuestionsTest(
            id = "vision", capacity = Capacity.VISION, metric = Vision.VISION_YES,
            questions = listOf(R.string.q_vision),
            asr = asr,
        )

        fun vitality(asr: Asr? = null) = QuestionsTest(
            id = "vitality", capacity = Capacity.VITALITY, metric = Metrics.VITALITY_YES,
            questions = listOf(R.string.q_vitality_weight, R.string.q_vitality_appetite),
            asr = asr,
        )
    }
}
