package com.team1032.sehat5.steps.questions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.team1032.sehat5.scoring.Vitality
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.StepperCard
import com.team1032.sehat5.ui.theme.Sehat
import com.team1032.sehat5.ui.components.Para
import com.team1032.sehat5.ui.theme.LocalSpeaker
import kotlinx.coroutines.launch

/**
 * Step 6, vitality: a weekly weight (tap +/-, no typing) when one is due, then the two ICOPE questions.
 * The weight's WHO flag comes from Neerav's `Vitality.weightLossFlag` (> 3 kg lost in 90 days).
 * A new weight also updates the profile, so leg power uses the current weight.
 */
class VitalityTest(
    private val asr: Asr?,
    private val history: suspend (personId: Long) -> List<Measurement>,
    private val saveProfileWeight: suspend (personId: Long, kg: Double) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) : MeasurementTest {
    override val id = "vitality"
    private val questions = QuestionsTest.vitality(asr)

    private enum class Phase { LOADING, WEIGHT, QUESTIONS }

    @Composable
    override fun Run(person: Person, perf: PerfSink, onResult: (List<Measurement>) -> Unit, onAbort: (reason: String) -> Unit) {
        var phase by remember { mutableStateOf(Phase.LOADING) }
        var past by remember { mutableStateOf<List<Measurement>>(emptyList()) }
        var kg by remember { mutableDoubleStateOf(55.0) }
        var weightRow by remember { mutableStateOf<Measurement?>(null) }
        val scope = rememberCoroutineScope()
        val speaker = LocalSpeaker.current

        LaunchedEffect(Unit) {
            past = history(person.id)
            val last = past.filter { it.metric == Metrics.WEIGHT_KG && !it.notDone }.maxByOrNull { it.takenAt }
            kg = WeightSchedule.start(last?.value, person.weightKg)
            phase = if (WeightSchedule.due(last?.takenAt, now())) Phase.WEIGHT else Phase.QUESTIONS
        }

        when (phase) {
            Phase.LOADING -> Unit
            Phase.WEIGHT -> {
                val prompt = stringResource(R.string.weight_prompt)
                LaunchedEffect(Unit) { speaker?.say(prompt) }
                Text(prompt, style = MaterialTheme.typography.bodyLarge, color = Sehat.colors.muted)
                val shown = String.format(java.util.Locale.US, "%.1f", kg)
                StepperCard(
                    value = shown, unit = stringResource(R.string.unit_kg), desc = stringResource(R.string.weight_value, shown),
                    minusLabel = stringResource(R.string.weight_less), plusLabel = stringResource(R.string.weight_more),
                    onMinus = { kg = WeightSchedule.step(kg, -1.0) }, onPlus = { kg = WeightSchedule.step(kg, 1.0) },
                ) {
                    // Half-kilo steps stay one tap away, as before.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(-0.5 to "−½", 0.5 to "+½").forEach { (d, label) ->
                            BigButton(label, { kg = WeightSchedule.step(kg, d) }, modifier = Modifier.weight(1f), outlined = true, compact = true)
                        }
                    }
                }
                BigButton(stringResource(R.string.weight_confirm), {
                    val t = now()
                    weightRow = Measurement(
                        personId = person.id, sessionId = 0, capacity = Capacity.VITALITY, metric = Metrics.WEIGHT_KG,
                        value = kg, unit = "kg", whoFlag = Vitality.weightLossFlag(past, kg, t), quality = 1f, takenAt = t,
                    )
                    perf.mark("vitality_weight")
                    scope.launch { saveProfileWeight(person.id, kg) }
                    phase = Phase.QUESTIONS
                })
                BigButton(stringResource(R.string.weight_skip), { phase = Phase.QUESTIONS }, outlined = true)
            }
            Phase.QUESTIONS -> questions.Run(person, perf, { rows -> onResult(listOfNotNull(weightRow) + rows) }, onAbort)
        }
    }
}
