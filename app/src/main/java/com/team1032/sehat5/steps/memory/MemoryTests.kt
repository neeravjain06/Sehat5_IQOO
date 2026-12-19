package com.team1032.sehat5.steps.memory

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.team1032.sehat5.core.voice.hearWords
import com.team1032.sehat5.sensing.room.RoomNoise
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.components.TapGuard
import com.team1032.sehat5.ui.theme.Brand
import com.team1032.sehat5.ui.theme.LocalSpeaker

/**
 * Step 2: learn three words (new ones each check, from MemorySession). Nothing is scored here;
 * recall happens at step 7. In Hindi the step listens while they repeat the words and moves on once
 * all three are heard; the words can be played again, as an ICOPE examiner would repeat them.
 */
class MemoryLearnTest(private val asr: Asr? = null) : MeasurementTest {
    override val id = "memory_learn"

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        val all = stringArrayResource(R.array.memory_words)
        val targets = remember { MemorySession.targets }
        val words = targets.map { all[it] }
        val prompt = stringResource(R.string.mem_learn_prompt, words[0], words[1], words[2])
        val speaker = LocalSpeaker.current
        var replays by remember { mutableIntStateOf(0) }
        LaunchedEffect(replays) {
            speaker?.sayAndWait(prompt)
            val a = asr ?: return@LaunchedEffect
            val heard = a.hearWords(LEARN_LISTEN_MS, enough = { it.containsAll(targets) })
            if (heard.containsAll(targets)) onResult(emptyList())
        }
        Para(prompt)
        words.forEach { w ->
            Surface(color = Brand.Glacier, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Text(w, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
            }
        }
        BigButton(stringResource(R.string.mem_learn_done), { onResult(emptyList()) })
        BigButton(stringResource(R.string.mem_learn_again), { replays++ }, outlined = true)
    }

    private companion object { const val LEARN_LISTEN_MS = 8_000L }
}

/** Step 7: recall the three words, then month, weekday and place (PRD §5.4). Tap grids; voice comes with Asr. */
class MemoryRecallTest(private val asr: Asr? = null, private val now: () -> Long = System::currentTimeMillis) : MeasurementTest {
    override val id = "memory_recall"

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        val speaker = LocalSpeaker.current
        var part by remember { mutableIntStateOf(0) }  // 0 words, 1 month, 2 weekday, 3 place
        var picked by remember { mutableStateOf(setOf<Int>()) }
        var month by remember { mutableIntStateOf(0) }
        var weekday by remember { mutableIntStateOf(0) }
        var byVoice by remember { mutableStateOf(false) }
        val order = remember { MemoryScoring.gridOrder(now()) }
        val taps = remember { TapGuard() }  // a double tap must not answer the next question too
        val words = stringArrayResource(R.array.memory_words)
        val months = stringArrayResource(R.array.months)
        val days = stringArrayResource(R.array.weekdays)
        val places = stringArrayResource(R.array.places)

        val prompt = stringResource(
            when (part) { 0 -> R.string.mem_recall_prompt; 1 -> R.string.mem_month_prompt; 2 -> R.string.mem_weekday_prompt; else -> R.string.mem_place_prompt },
        )
        fun finish(placeKey: String) {
            val t = now()
            val recalled = MemoryScoring.recall(picked, MemorySession.targets)
            val oriented = MemoryScoring.orientation(month, weekday, placeKey, t, usualPlace = "home")
            perf.mark("memory_recall_done", mapOf("recalled" to recalled, "oriented" to oriented))
            onResult(
                listOf(
                    Measurement(person.id, 0, Capacity.COGNITION, Metrics.RECALL_WORDS, recalled.toDouble(), "words",
                        whoFlag = MemoryScoring.recallFlag(recalled), quality = VoiceQuality.of(byVoice, RoomNoise.penalised), takenAt = t),
                    Measurement(person.id, 0, Capacity.COGNITION, Metrics.ORIENTATION_CORRECT, oriented.toDouble(), "of_3",
                        whoFlag = MemoryScoring.orientationFlag(oriented), quality = VoiceQuality.of(byVoice, RoomNoise.penalised), takenAt = t),
                ),
            )
        }

        // Speak, then listen. Words: voice adds to the taps and the person confirms with the button.
        // Month, weekday, place: a confident voice answer moves on, exactly like a tap.
        LaunchedEffect(part) {
            taps.touch()
            speaker?.sayAndWait(prompt)
            val a = asr ?: return@LaunchedEffect
            when (part) {
                // People say the words with gaps between them: keep listening, adding each as it is heard.
                0 -> a.hearWords(RECALL_MS, enough = { it.containsAll(MemorySession.targets) }) { new -> byVoice = true; picked = picked + new }
                1 -> Grammars.month(a.listen(Grammars.MONTH, ANSWER_MS).text)?.let { byVoice = true; month = it; part = 2 }
                2 -> Grammars.weekday(a.listen(Grammars.WEEKDAY, ANSWER_MS).text)?.let { byVoice = true; weekday = it; part = 3 }
                else -> Grammars.place(a.listen(Grammars.PLACE, ANSWER_MS).text)?.let { byVoice = true; finish(it) }
            }
        }
        Para(prompt)

        when (part) {
            0 -> {
                TileGrid(order.map { words[it] }, selected = { order[it] in picked }, cols = 3) { i ->
                    val w = order[i]
                    picked = if (w in picked) picked - w else picked + w
                }
                BigButton(stringResource(R.string.mem_recall_done), { if (taps.allow()) part = 1 })
            }
            1 -> TileGrid(months.toList(), selected = { false }, cols = 3) { i -> if (taps.allow()) { month = i + 1; part = 2 } }
            2 -> TileGrid(days.toList(), selected = { false }, cols = 2) { i -> if (taps.allow()) { weekday = i + 1; part = 3 } }
            else -> TileGrid(places.toList(), selected = { false }, cols = 1) { i -> if (taps.allow()) finish(PLACE_KEYS[i]) }
        }
    }

    private companion object {
        /** Keys matching R.array.places order. "home" is the usual place set at onboarding. */
        val PLACE_KEYS = listOf("home", "hospital", "market", "temple", "relative")
        const val RECALL_MS = 10_000L
        const val ANSWER_MS = 6_000L
    }
}

/** Big tap tiles in a grid; at least 72dp tall. */
@Composable
private fun TileGrid(labels: List<String>, selected: (Int) -> Boolean, cols: Int, onTap: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        labels.indices.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { i ->
                    val on = selected(i)
                    Surface(
                        onClick = { onTap(i) },
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (on) Brand.Navy else Brand.Glacier,
                        contentColor = if (on) Brand.Snow else Brand.Navy,
                        border = BorderStroke(2.dp, if (on) Brand.Navy else Brand.GlacierDeep),
                    ) {
                        Text(labels[i], style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 18.dp, horizontal = 4.dp))
                    }
                }
                repeat(cols - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
