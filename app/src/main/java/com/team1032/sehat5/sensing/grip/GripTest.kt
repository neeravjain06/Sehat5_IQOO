package com.team1032.sehat5.sensing.grip

import androidx.compose.foundation.layout.fillMaxWidth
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
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.Capacity
import com.team1032.sehat5.core.model.Measurement
import com.team1032.sehat5.core.model.MeasurementTest
import com.team1032.sehat5.core.model.Metrics
import com.team1032.sehat5.core.model.NotDoneReasons
import com.team1032.sehat5.core.model.PerfSink
import com.team1032.sehat5.core.model.Person
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.delay

/**
 * Grip (PRD §5.6, P1, experimental): seated, three rounds of a light hold and a hard squeeze while the phone
 * buzzes. In the check only with `-Psehat5.grip=true`. Until [VALIDATED], rows are saved below the scoring
 * quality, so they can never reach a result or an alert.
 */
class GripTest(private val now: () -> Long = System::currentTimeMillis) : MeasurementTest {
    override val id = "grip"

    private enum class Phase { INTRO, MEASURE, RESULT }

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        val ctx = LocalContext.current
        val sensor = remember { GripSensor(ctx) }
        // A phone without the right motor can never do this step: nothing to record, like a room check without a mic.
        if (!sensor.supported) { LaunchedEffect(Unit) { onResult(emptyList()) }; return }

        val speaker = LocalSpeaker.current
        var phase by remember { mutableStateOf(Phase.INTRO) }
        var round by remember { mutableIntStateOf(1) }
        var cue by remember { mutableIntStateOf(R.string.grip_light) }
        var out by remember { mutableStateOf(emptyList<Measurement>()) }
        fun notDone(reason: String) = listOf(Measurement(person.id, 0, Capacity.VITALITY, Metrics.GRIP_INDEX, 0.0, "", null, 0f,
            notDone = true, notDoneReason = reason, takenAt = now()))

        when (phase) {
            Phase.INTRO -> {
                val intro = stringResource(R.string.grip_intro)
                LaunchedEffect(Unit) { speaker?.say(intro) }
                Para(intro)
                BigButton(stringResource(R.string.precheck_start), { speaker?.stop(); phase = Phase.MEASURE })
                BigButton(stringResource(R.string.grip_skip), { onResult(notDone(NotDoneReasons.SKIP)) }, outlined = true)
                Para(stringResource(R.string.grip_experimental))
            }
            Phase.MEASURE -> {
                val light = stringResource(R.string.grip_light)
                val firm = stringResource(R.string.grip_firm)
                val rest = stringResource(R.string.grip_rest)
                LaunchedEffect(Unit) {
                    val trials = mutableListOf<Double?>()
                    repeat(TRIALS) { i ->
                        round = i + 1
                        cue = R.string.grip_light; speaker?.sayAndWait(light); delay(SETTLE_MS)
                        val l = sensor.hold()
                        cue = R.string.grip_firm; speaker?.sayAndWait(firm); delay(SETTLE_MS)
                        val s = sensor.hold()
                        trials += GripMath.index(l, s)
                        cue = R.string.grip_rest; speaker?.sayAndWait(rest); delay(REST_MS)
                    }
                    val index = GripMath.result(trials)
                    perf.mark("grip", mapOf("trials" to trials.count { it != null }))
                    out = if (index == null) notDone(NotDoneReasons.TRACKING) else listOf(
                        Measurement(person.id, 0, Capacity.VITALITY, Metrics.GRIP_INDEX, index, "index", whoFlag = null,
                            quality = if (VALIDATED) 1f else UNVALIDATED_QUALITY, takenAt = now()),
                    )
                    phase = Phase.RESULT
                }
                Para(stringResource(R.string.grip_round, round, TRIALS))
                Text(stringResource(cue), style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Phase.RESULT -> {
                val text = stringResource(if (out.single().notDone) R.string.grip_failed else R.string.grip_done)
                LaunchedEffect(Unit) { speaker?.say(text) }
                Para(text)
                Para(stringResource(R.string.grip_experimental))
                BigButton(stringResource(R.string.next), { onResult(out) })
            }
        }
    }

    companion object {
        const val TRIALS = 3
        /** Set to true only after the acceptance trial passes on the test phone (GripMath.passes, 9 of 10). */
        const val VALIDATED = false
        /** Below Thresholds.MIN_QUALITY on purpose. */
        const val UNVALIDATED_QUALITY = 0.4f
        private const val SETTLE_MS = 900L
        private const val REST_MS = 1_500L
    }
}
